"""Tests for the normaliser and merge logic. Run: python3 -m unittest discover pipeline"""

import datetime as dt
import json
import shutil
import tempfile
import unittest
from http.client import IncompleteRead
from pathlib import Path
from unittest import mock

import fetch_mandi as fm


def record(**overrides):
    base = {
        "state": "Uttar Pradesh",
        "district": "Agra",
        "market": "Achnera",
        "commodity": "Wheat",
        "variety": "Dara",
        "grade": "FAQ",
        "arrival_date": "10/11/2026",
        "min_price": "2400",
        "max_price": "2500",
        "modal_price": "2450",
    }
    base.update(overrides)
    return base


NOW = dt.datetime(2026, 11, 10, 6, 0, tzinfo=dt.UTC)


class NormaliseTest(unittest.TestCase):
    def test_upstream_record(self):
        row = fm.normalise_record(record())
        self.assertEqual(row["date"], "2026-11-10")
        self.assertEqual((row["min"], row["max"], row["modal"]), (2400, 2500, 2450))
        self.assertEqual(row["state"], "Uttar Pradesh")

    def test_capitalised_and_x0020_field_names(self):
        row = fm.normalise_record(
            {
                "State": "Kerala",
                "District": "Ernakulam",
                "Market": "Aluva",
                "Commodity": "Banana",
                "Variety": "Nendra",
                "Grade": "FAQ",
                "Arrival_Date": "09/11/2026",
                "Min_x0020_Price": 3000,
                "Max_x0020_Price": 3600.0,
                "Modal_x0020_Price": "3250.50",
            }
        )
        self.assertEqual(row["modal"], 3250.5)
        self.assertEqual(row["max"], 3600)
        self.assertIsInstance(row["max"], int)

    def test_whitespace_is_collapsed(self):
        row = fm.normalise_record(
            record(market="  Agra  (F&V) ", state="Uttar  Pradesh")
        )
        self.assertEqual(row["market"], "Agra (F&V)")
        self.assertEqual(row["state"], "Uttar Pradesh")

    def test_unusable_records_are_dropped(self):
        self.assertIsNone(fm.normalise_record(record(modal_price="0")))
        self.assertIsNone(fm.normalise_record(record(modal_price="NR")))
        self.assertIsNone(fm.normalise_record(record(arrival_date="soon")))
        self.assertIsNone(fm.normalise_record(record(market="")))

    def test_missing_min_max_fall_back_to_modal(self):
        row = fm.normalise_record(record(min_price="", max_price=None))
        self.assertEqual((row["min"], row["max"]), (2450, 2450))

    def test_parse_price(self):
        self.assertEqual(fm.parse_price("1,250"), 1250)
        self.assertIsNone(fm.parse_price("nan"))
        self.assertIsNone(fm.parse_price(True))
        self.assertIsNone(fm.parse_price(-5))

    def test_slugify(self):
        self.assertEqual(fm.slugify("Andaman and Nicobar"), "andaman-and-nicobar")
        self.assertEqual(fm.slugify("NCT of Delhi"), "nct-of-delhi")


class FetchTest(unittest.TestCase):
    """What the API does while upstream reloads the dataset."""

    @staticmethod
    def api(*totals, rows=5):
        """Serves ``rows`` records; call n reports totals[n], and 0 has no rows."""
        calls = iter(totals)

        def fetch(api_key, offset, limit):
            total = next(calls)
            records = [{"n": i} for i in range(rows)][offset : offset + limit]
            return {"total": total, "records": records if total else []}

        return fetch

    def test_retries_a_connection_lost_while_reading(self):
        # Both seen or possible after a 200, where urllib raises no URLError.
        failures = [ConnectionResetError(104, "reset"), IncompleteRead(b"{")]
        reply = {"total": 1, "records": [{}]}
        with (
            mock.patch.object(fm.urllib.request, "urlopen"),
            mock.patch.object(fm.json, "load", side_effect=[*failures, reply]),
            mock.patch.object(fm.time, "sleep") as sleep,
        ):
            self.assertEqual(fm.fetch_page("key", 0, 1), reply)
        self.assertEqual(sleep.call_count, 2)

    def test_pages_through_a_steady_dataset(self):
        got = fm.fetch_all("key", 2, self.api(5, 5, 5, 5))
        self.assertEqual([r["n"] for r in got], [0, 1, 2, 3, 4])

    def test_emptied_between_pages_is_rejected(self):
        # Seen live: "fetched 1000 of 0", which used to be published.
        with self.assertRaises(fm.IncompleteFetch):
            fm.fetch_all("key", 2, self.api(5, 0))

    def test_empty_dataset_is_rejected(self):
        with self.assertRaises(fm.IncompleteFetch):
            fm.fetch_all("key", 2, self.api(0))

    def test_refilling_dataset_is_rejected(self):
        with self.assertRaises(fm.IncompleteFetch):
            fm.fetch_all("key", 2, self.api(5, 9))
        # Only the closing check can see this one.
        with self.assertRaises(fm.IncompleteFetch):
            fm.fetch_all("key", 5, self.api(5, 9))

    def test_missing_rows_are_rejected(self):
        with self.assertRaises(fm.IncompleteFetch):
            fm.fetch_all("key", 5, self.api(8, 8, 8))

    def test_starts_over_until_the_dataset_is_whole(self):
        results = iter([fm.IncompleteFetch("empty"), [{"n": 1}]])
        waits = []

        def fetch(api_key):
            result = next(results)
            if isinstance(result, Exception):
                raise result
            return result

        got = fm.fetch_when_ready("key", 3, 300, fetch, waits.append)
        self.assertEqual(got, [{"n": 1}])
        self.assertEqual(waits, [300])

    def test_gives_up_after_the_last_attempt(self):
        def fetch(api_key):
            raise fm.IncompleteFetch("empty")

        waits = []
        with self.assertRaises(fm.IncompleteFetch):
            fm.fetch_when_ready("key", 3, 300, fetch, waits.append)
        self.assertEqual(len(waits), 2)


class PipelineTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.out = Path(self.tmp.name)

    def tearDown(self):
        self.tmp.cleanup()

    def load(self, relative):
        return json.loads((self.out / relative).read_text(encoding="utf-8"))

    def test_first_run_shapes(self):
        fm.run(self.out, [record(), record(market="Agra", modal_price="2500")], NOW)
        index = self.load("index.json")
        self.assertEqual(index["v"], 1)
        self.assertEqual(index["states"][0]["slug"], "uttar-pradesh")
        self.assertEqual(index["states"][0]["markets"], 2)
        self.assertEqual(index["states"][0]["latest"], "2026-11-10")
        rows = self.load("states/uttar-pradesh.json")["rows"]
        self.assertEqual(
            rows[0],
            [
                "Agra",
                "Achnera",
                "Wheat",
                "Dara",
                "FAQ",
                "2026-11-10",
                2400,
                2500,
                2450,
                None,
                None,
            ],
        )
        history = self.load("history/uttar-pradesh.json")
        self.assertEqual(history["days"], ["2026-11-10"])
        self.assertEqual(history["series"][0][5], [2450])

    def test_second_day_sets_previous_and_keeps_unreported_series(self):
        fm.run(
            self.out,
            [
                record(arrival_date="09/11/2026", modal_price="2400"),
                record(market="Agra", arrival_date="09/11/2026"),
            ],
            NOW,
        )
        fm.run(self.out, [record(modal_price="2450")], NOW)
        rows = self.load("states/uttar-pradesh.json")["rows"]
        by_market = {r[1]: r for r in rows}
        self.assertEqual(
            by_market["Achnera"][5:],
            ["2026-11-10", 2400, 2500, 2450, "2026-11-09", 2400],
        )
        # Agra did not report today but still shows yesterday's price.
        self.assertEqual(by_market["Agra"][5], "2026-11-09")
        history = self.load("history/uttar-pradesh.json")
        self.assertEqual(history["days"], ["2026-11-09", "2026-11-10"])
        series = {s[1]: s[5] for s in history["series"]}
        self.assertEqual(series["Achnera"], [2400, 2450])
        self.assertEqual(series["Agra"], [2450, None])

    def test_old_data_is_pruned(self):
        fm.run(self.out, [record(arrival_date="01/10/2026", market="Old")], NOW)
        fm.run(self.out, [record()], NOW)
        rows = self.load("states/uttar-pradesh.json")["rows"]
        self.assertEqual([r[1] for r in rows], ["Achnera"])
        history = self.load("history/uttar-pradesh.json")
        self.assertEqual(history["days"], ["2026-11-10"])

    def test_future_dates_are_ignored(self):
        fm.run(
            self.out, [record(), record(market="Typo", arrival_date="10/11/2027")], NOW
        )
        rows = self.load("states/uttar-pradesh.json")["rows"]
        self.assertEqual([r[1] for r in rows], ["Achnera"])

    def test_state_files_follow_the_index(self):
        fm.run(self.out, [record(arrival_date="01/10/2026", state="Goa")], NOW)
        self.assertTrue((self.out / "states/goa.json").exists())
        fm.run(self.out, [record()], NOW)
        self.assertFalse((self.out / "states/goa.json").exists())


class CommodityFilesTest(unittest.TestCase):
    """The per-commodity files search reads instead of every state file."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.out = Path(self.tmp.name)

    def tearDown(self):
        self.tmp.cleanup()

    def load(self, relative):
        return json.loads((self.out / relative).read_text(encoding="utf-8"))

    RECORDS = (
        record(),
        record(market="Agra", commodity="Onion", variety="Red"),
        record(state="Goa", district="North Goa", market="Mapusa", commodity="Onion"),
        record(
            state="Goa", district="North Goa", market="Mapusa", commodity="Bottle gourd"
        ),
    )

    def test_shapes(self):
        fm.run(self.out, self.RECORDS, NOW)
        listing = self.load("commodities.json")
        self.assertEqual(listing["v"], 1)
        self.assertEqual(listing["generated"], self.load("index.json")["generated"])
        self.assertEqual(
            listing["commodities"],
            [["Bottle gourd", "bottle-gourd"], ["Onion", "onion"], ["Wheat", "wheat"]],
        )
        onion = self.load("commodities/onion.json")
        self.assertEqual(onion["v"], 1)
        self.assertEqual(
            onion["rows"][0],
            ["Goa", "North Goa", "Mapusa", "Onion", "Dara", "FAQ", "2026-11-10"]
            + [2400, 2500, 2450, None, None],
        )
        self.assertEqual([r[0] for r in onion["rows"]], ["Goa", "Uttar Pradesh"])

    def test_rows_are_the_state_rows_with_the_state_in_front(self):
        fm.run(self.out, self.RECORDS, NOW)
        fm.run(self.out, [record(modal_price="2500")], NOW)  # adds a previous price
        from_states = sorted(
            [state["name"], *row]
            for state in self.load("index.json")["states"]
            for row in self.load(f"states/{state['slug']}.json")["rows"]
        )
        listing = self.load("commodities.json")["commodities"]
        from_commodities = sorted(
            row
            for slug in {slug for _, slug in listing}
            for row in self.load(f"commodities/{slug}.json")["rows"]
        )
        self.assertEqual(from_commodities, from_states)
        # Every name in the state files is listed, so search can find its file.
        self.assertEqual({name for name, _ in listing}, {r[3] for r in from_states})

    def test_names_that_slugify_alike_share_a_file(self):
        fm.run(
            self.out,
            [
                record(commodity="Bhindi(Ladies Finger)"),
                record(market="Agra", commodity="Bhindi (Ladies Finger)"),
            ],
            NOW,
        )
        listing = self.load("commodities.json")["commodities"]
        self.assertEqual({slug for _, slug in listing}, {"bhindi-ladies-finger"})
        self.assertEqual(len(listing), 2)
        rows = self.load("commodities/bhindi-ladies-finger.json")["rows"]
        self.assertEqual(len(rows), 2)

    def test_a_name_without_letters_still_gets_a_file(self):
        slug = fm.commodity_slug("चना")
        self.assertTrue(slug.startswith("c-"))
        self.assertEqual(slug, fm.commodity_slug("चना"))

    def test_files_of_commodities_no_longer_reported_are_removed(self):
        fm.run(self.out, [record(arrival_date="01/10/2026", commodity="Old")], NOW)
        self.assertTrue((self.out / "commodities/old.json").exists())
        fm.run(self.out, [record()], NOW)
        self.assertFalse((self.out / "commodities/old.json").exists())
        self.assertTrue((self.out / "commodities/wheat.json").exists())

    def test_the_files_installed_apps_read_are_unchanged(self):
        # v1.0 reads these; the commodity files are only added beside them.
        fm.run(self.out, self.RECORDS, NOW)
        index = self.load("index.json")
        self.assertEqual(set(index), {"v", "generated", "source", "states"})
        self.assertEqual(index["v"], 1)
        state = self.load("states/goa.json")
        self.assertEqual(set(state), {"v", "state", "generated", "rows"})
        self.assertEqual(state["v"], 1)
        self.assertEqual({len(r) for r in state["rows"]}, {11})


def at(day: str) -> dt.datetime:
    """A run on ``day`` (yyyy-mm-dd), 11:30 IST."""
    return dt.datetime.fromisoformat(day + "T06:00:00+00:00")


def on(day: str, modal: int, **overrides) -> dict:
    """A record arriving on ``day`` (yyyy-mm-dd)."""
    y, m, d = day.split("-")
    return record(arrival_date=f"{d}/{m}/{y}", modal_price=str(modal), **overrides)


class WeeklyTest(unittest.TestCase):
    WEEKLY = "weekly/uttar-pradesh/agra.json"

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.out = Path(self.tmp.name)

    def tearDown(self):
        self.tmp.cleanup()

    def load(self, relative):
        return json.loads((self.out / relative).read_text(encoding="utf-8"))

    def weeks(self, relative=WEEKLY, market="Achnera"):
        """{monday: value} of one series in a weekly file."""
        document = self.load(relative)
        values = next(s[5] for s in document["series"] if s[1] == market)
        return {
            w: v
            for w, v in zip(document["weeks"], values, strict=True)
            if v is not None
        }

    def test_week_start_is_monday(self):
        self.assertEqual(fm.week_start("2026-11-09"), "2026-11-09")  # Monday
        self.assertEqual(fm.week_start("2026-11-15"), "2026-11-09")  # Sunday
        self.assertEqual(fm.week_start("2026-11-16"), "2026-11-16")

    def test_first_run_shape_and_v1_files_unchanged(self):
        fm.run(
            self.out, [on("2026-11-09", 2400), on("2026-11-10", 2450)], at("2026-11-10")
        )
        document = self.load(self.WEEKLY)
        self.assertEqual(document["v"], 1)
        self.assertEqual(document["state"], "Uttar Pradesh")
        self.assertEqual(document["weeks"], ["2026-11-09"])
        # One value per reported day: (2400 + 2450) / 2, rounded half up.
        self.assertEqual(
            document["series"], [["Agra", "Achnera", "Wheat", "Dara", "FAQ", [2425]]]
        )
        # The released app's files keep their exact layout.
        self.assertEqual(
            set(self.load("index.json")), {"v", "generated", "source", "states"}
        )
        self.assertEqual(self.load("index.json")["v"], 1)

    def test_week_is_recomputed_while_inside_the_daily_window(self):
        fm.run(self.out, [on("2026-10-12", 2000)], at("2026-10-12"))
        fm.run(self.out, [on("2026-10-13", 2200)], at("2026-10-13"))
        fm.run(self.out, [on("2026-10-14", 2300)], at("2026-10-14"))
        # (2000 + 2200 + 2300) / 3 = 2166.67, rounded half up.
        self.assertEqual(self.weeks(), {"2026-10-12": 2167})

    def test_week_freezes_once_its_first_day_leaves_the_daily_window(self):
        fm.run(
            self.out, [on("2026-10-12", 2000), on("2026-10-13", 2200)], at("2026-10-13")
        )
        self.assertEqual(self.weeks(), {"2026-10-12": 2100})
        # 11 Nov: the daily window starts on 13 Oct, so 12 Oct is gone and the
        # week is frozen. A late report for 14 Oct reaches daily history but not
        # the week, which would otherwise be recomputed from two days of five.
        fm.run(
            self.out,
            [on("2026-11-11", 2450), on("2026-10-14", 9000)],
            at("2026-11-11"),
        )
        history = self.load("history/uttar-pradesh.json")
        self.assertIn("2026-10-14", history["days"])
        self.assertNotIn("2026-10-12", history["days"])
        self.assertEqual(self.weeks(), {"2026-10-12": 2100, "2026-11-09": 2450})
        # Weeks in between are listed as gaps, so positions stay one per week.
        document = self.load(self.WEEKLY)
        self.assertEqual(len(document["weeks"]), 5)
        self.assertEqual(document["series"][0][5], [2100, None, None, None, 2450])

    def test_partial_first_week_is_computed_from_what_is_left_then_frozen(self):
        # Daily history from before weekly files existed: 12 and 13 Oct.
        fm.run(
            self.out, [on("2026-10-12", 2000), on("2026-10-13", 2200)], at("2026-10-13")
        )
        shutil.rmtree(self.out / "weekly")
        # The first run with weekly files sees only 13 Oct of that week.
        fm.run(self.out, [on("2026-11-11", 2450)], at("2026-11-11"))
        self.assertEqual(self.weeks()["2026-10-12"], 2200)
        # A day later 13 Oct is pruned too, and the week keeps its value.
        fm.run(self.out, [on("2026-11-12", 2500)], at("2026-11-12"))
        history = self.load("history/uttar-pradesh.json")
        self.assertNotIn("2026-10-13", history["days"])
        self.assertEqual(self.weeks()["2026-10-12"], 2200)

    def test_weeks_older_than_the_window_are_pruned(self):
        self.write_weekly(
            "weekly/uttar-pradesh/agra.json",
            ["2025-08-04", "2025-11-10"],
            [["Agra", "Achnera", "Wheat", "Dara", "FAQ", [1500, 1800]]],
        )
        # A file with only old weeks has nothing left to keep.
        self.write_weekly(
            "weekly/uttar-pradesh/mathura.json",
            ["2025-08-04"],
            [["Mathura", "Kosi", "Wheat", "Dara", "FAQ", [1500]]],
        )
        fm.run(self.out, [on("2026-11-10", 2450)], at("2026-11-10"))
        # 2025-11-10 is 52 weeks before the week of 10 Nov 2026: last year's week.
        self.assertEqual(self.weeks(), {"2025-11-10": 1800, "2026-11-09": 2450})
        self.assertFalse((self.out / "weekly/uttar-pradesh/mathura.json").exists())
        self.assertEqual(self.load(self.WEEKLY)["weeks"][0], "2025-11-10")

    def test_a_state_that_drops_out_keeps_its_year(self):
        goa = {"state": "Goa", "district": "North Goa", "market": "Mapusa"}
        fm.run(
            self.out,
            [on("2026-10-13", 2000, **goa), on("2026-10-13", 2400)],
            at("2026-10-13"),
        )
        # Goa stops reporting: after 7 days it leaves the index, and its state and
        # history files are deleted, but not its weekly file.
        fm.run(self.out, [on("2026-10-27", 2400)], at("2026-10-27"))
        self.assertNotIn("goa", [s["slug"] for s in self.load("index.json")["states"]])
        self.assertFalse((self.out / "history/goa.json").exists())
        goa_weekly = "weekly/goa/north-goa.json"
        self.assertEqual(self.weeks(goa_weekly, "Mapusa"), {"2026-10-12": 2000})
        # Back a month later, its old week is still there.
        fm.run(
            self.out,
            [on("2026-11-24", 2100, **goa), on("2026-11-24", 2400)],
            at("2026-11-24"),
        )
        self.assertEqual(
            self.weeks(goa_weekly, "Mapusa"), {"2026-10-12": 2000, "2026-11-23": 2100}
        )

    def test_weekly_files_are_split_by_district(self):
        fm.run(
            self.out,
            [on("2026-11-10", 2450), on("2026-11-10", 2000, district="", market="X")],
            at("2026-11-10"),
        )
        self.assertTrue((self.out / self.WEEKLY).exists())
        self.assertTrue((self.out / "weekly/uttar-pradesh/_.json").exists())

    def write_weekly(self, relative, weeks, series):
        path = self.out / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(
            json.dumps(
                {
                    "v": 1,
                    "state": "Uttar Pradesh",
                    "generated": "g",
                    "weeks": weeks,
                    "series": series,
                }
            ),
            encoding="utf-8",
        )


class ImplausibleWeeksTest(unittest.TestCase):
    """Twenty weeks of one commodity in ten markets, each around 4,000."""

    WEEKS = tuple(
        (dt.date(2026, 1, 5) + dt.timedelta(weeks=i)).isoformat() for i in range(20)
    )

    def weekly(self, markets=10, price=4000):
        return {
            "Goa": {
                self.key(i): dict.fromkeys(self.WEEKS, price) for i in range(markets)
            }
        }

    def key(self, i):
        return ("District", f"Market {i}", "Mango", "Other", "FAQ")

    def check(self, weekly, dropped):
        result, count = fm.drop_implausible_weeks(weekly)
        self.assertEqual(count, dropped)
        return result["Goa"]

    def test_typing_errors_are_dropped_in_both_directions(self):
        weekly = self.weekly()
        weekly["Goa"][self.key(0)][self.WEEKS[3]] = 400000
        weekly["Goa"][self.key(1)][self.WEEKS[3]] = 40
        result = self.check(weekly, 2)
        self.assertNotIn(self.WEEKS[3], result[self.key(0)])
        self.assertNotIn(self.WEEKS[3], result[self.key(1)])
        self.assertEqual(len(result[self.key(0)]), 19)

    def test_an_off_season_rise_everywhere_is_kept(self):
        weekly = self.weekly()
        for points in weekly["Goa"].values():
            for week in self.WEEKS[-4:]:
                points[week] = 80000
        self.check(weekly, 0)

    def test_an_off_season_rise_steeper_than_elsewhere_is_kept(self):
        # 40 to 800 rupees a kg here, while the others only reach 100.
        weekly = self.weekly()
        for i, points in enumerate(weekly["Goa"].values()):
            for week in self.WEEKS[-4:]:
                points[week] = 80000 if i == 0 else 10000
        self.check(weekly, 0)

    def test_a_market_quoting_per_bunch_is_kept(self):
        weekly = self.weekly()
        weekly["Goa"][self.key(0)] = dict.fromkeys(self.WEEKS, 8)
        self.check(weekly, 0)

    def test_too_few_markets_or_weeks_to_judge(self):
        weekly = self.weekly(markets=4)
        weekly["Goa"][self.key(0)][self.WEEKS[3]] = 400000
        self.check(weekly, 0)
        weekly = self.weekly()
        short = dict.fromkeys(self.WEEKS[:7], 4000)
        short[self.WEEKS[3]] = 400000
        weekly["Goa"][self.key(0)] = short
        self.check(weekly, 0)

    def test_zero_is_always_dropped_and_an_empty_series_goes(self):
        weekly = self.weekly(markets=1)
        weekly["Goa"][self.key(1)] = {self.WEEKS[0]: 0}
        self.assertNotIn(self.key(1), self.check(weekly, 1))

    def test_a_second_run_changes_nothing(self):
        # 300 only looks wrong once the zeros no longer pull the median down.
        weekly = self.weekly()
        points = weekly["Goa"][self.key(0)]
        for week in self.WEEKS[:12]:
            points[week] = 0
        points[self.WEEKS[12]] = 300
        once, dropped = fm.drop_implausible_weeks(weekly)
        self.assertEqual(dropped, 13)
        self.assertEqual(fm.drop_implausible_weeks(once), (once, 0))


if __name__ == "__main__":
    unittest.main()
