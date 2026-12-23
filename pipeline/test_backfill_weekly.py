"""Tests for backfill_weekly.py against a fake of the historical API.

The fake answers the way resource 35985678-... does: capitalised field names,
``Arrival_Date`` as dd/mm/yyyy, and ``filters[...]`` query parameters.
"""

import datetime as dt
import json
import tempfile
import unittest
from pathlib import Path

import backfill_weekly as bw
import fetch_mandi as fm


def historical(day: str, modal: int, **overrides) -> dict:
    """A historical record arriving on ``day`` (yyyy-mm-dd)."""
    y, m, d = day.split("-")
    base = {
        "State": "Uttar Pradesh",
        "District": "Agra",
        "Market": "Achnera",
        "Commodity": "Wheat",
        "Variety": "Dara",
        "Grade": "FAQ",
        "Arrival_Date": f"{d}/{m}/{y}",
        "Min_Price": str(modal - 100),
        "Max_Price": str(modal + 100),
        "Modal_Price": str(modal),
        "Commodity_Code": "1",
    }
    base.update(overrides)
    return base


class FakeApi:
    """Serves ``records`` filtered by Arrival_Date and State, a page at a time."""

    def __init__(self, records, honour_date_filter=True):
        self.records = records
        self.honour_date_filter = honour_date_filter
        self.calls = []

    def __call__(self, api_key, offset, limit, url, filters):
        self.calls.append(dict(filters, offset=offset))
        assert url == bw.HISTORICAL_API_URL
        matching = [
            r
            for r in self.records
            if (
                not self.honour_date_filter
                or r["Arrival_Date"] == filters["filters[Arrival_Date]"]
            )
            and r["State"] == filters.get("filters[State]", r["State"])
        ]
        return {"total": len(matching), "records": matching[offset : offset + limit]}


class BackfillTest(unittest.TestCase):
    WEEKLY = "weekly/uttar-pradesh/agra.json"
    WEEK = dt.date(2025, 11, 10)  # A Monday, 52 weeks before the week of 10 Nov 2026.

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.out = Path(self.tmp.name)
        # One published run: index, state and history files, and this week.
        fm.run(
            self.out,
            [
                {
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
            ],
            dt.datetime(2026, 11, 10, 6, 0, tzinfo=dt.UTC),
        )
        self.generated = self.load("index.json")["generated"]

    def tearDown(self):
        self.tmp.cleanup()

    def load(self, relative):
        return json.loads((self.out / relative).read_text(encoding="utf-8"))

    def weeks(self, market="Achnera"):
        document = self.load(self.WEEKLY)
        values = next(s[5] for s in document["series"] if s[1] == market)
        return {
            w: v
            for w, v in zip(document["weeks"], values, strict=True)
            if v is not None
        }

    def backfill(self, api, start=WEEK, end=WEEK, **kwargs):
        return bw.backfill(self.out, "key", start, end, fetch=api, **kwargs)

    def test_fills_an_empty_week_with_its_average(self):
        api = FakeApi([historical("2025-11-10", 1800), historical("2025-11-12", 2001)])
        stats = self.backfill(api)
        self.assertEqual(self.weeks(), {"2025-11-10": 1901, "2026-11-09": 2450})
        self.assertEqual(stats["weeks filled"], 1)
        # Stamped like the rest of the run, so phones don't fetch it again early.
        self.assertEqual(self.load(self.WEEKLY)["generated"], self.generated)
        # One request per day of the week, all India.
        self.assertEqual(
            [c["filters[Arrival_Date]"] for c in api.calls],
            [f"{d}/11/2025" for d in range(10, 17)],
        )

    def test_never_replaces_a_week_the_pipeline_has(self):
        self.backfill(FakeApi([historical("2025-11-10", 1800)]))
        stats = self.backfill(FakeApi([historical("2025-11-10", 9999)]))
        self.assertEqual(self.weeks()["2025-11-10"], 1800)
        self.assertEqual(stats["weeks already filled"], 1)
        self.assertEqual(stats["weeks filled"], 0)

    def test_unknown_series_are_dropped(self):
        api = FakeApi(
            [
                historical("2025-11-10", 1800, Market="Fatehpur Sikri"),
                historical("2025-11-10", 1800, State="Kerala", District="Ernakulam"),
            ]
        )
        stats = self.backfill(api)
        self.assertEqual(self.weeks(), {"2026-11-09": 2450})
        self.assertEqual(stats["unmatched series per week"], 2)
        self.assertEqual(stats["unmatched in Kerala"], 1)
        self.assertFalse((self.out / "weekly/kerala").exists())

    def test_a_former_spelling_matches(self):
        api = FakeApi(
            [
                historical(
                    "2025-11-10", 1800, District="Agra City", Market="ACHNERA  APMC"
                )
            ]
        )
        stats = self.backfill(api)
        self.assertEqual(self.weeks()["2025-11-10"], 1800)
        self.assertEqual(stats["series matched by a former name"], 1)

    def test_the_present_spelling_wins_over_a_former_one(self):
        now, before = (
            historical("2025-11-10", 1800),
            historical("2025-11-10", 9999, Market="Achnera APMC"),
        )
        for records in ([now, before], [before, now]):
            self.tearDown()
            self.setUp()
            self.backfill(FakeApi(records))
            self.assertEqual(self.weeks()["2025-11-10"], 1800)

    def test_another_variety_or_grade_does_not_match(self):
        api = FakeApi(
            [
                historical("2025-11-10", 1800, Grade="Medium"),
                historical("2025-11-11", 1800, Variety="Lokwan"),
            ]
        )
        self.assertEqual(self.backfill(api)["weeks filled"], 0)

    def test_an_ambiguous_former_name_is_dropped(self):
        a = ("Chittor", "Rompicherla APMC", "Onion", "Red", "FAQ")
        b = ("Palnadu", "Rompicherla APMC", "Onion", "Red", "FAQ")
        matcher = bw.Matcher({"Andhra Pradesh": {a, b}})
        old = ("Guntur", "Rompicherla", "Onion", "Red", "FAQ")
        self.assertIsNone(matcher.find("Andhra Pradesh", old))
        self.assertEqual(matcher.find("Andhra Pradesh", a), a)

    def test_renamed_commodities_point_at_plain_names(self):
        for old, new in bw.RENAMED_COMMODITIES.items():
            self.assertEqual((bw.plain_name(old), bw.plain_name(new)), (old, new))

    def test_a_renamed_state_matches(self):
        api = FakeApi([historical("2025-11-10", 1800, State="UP")])
        self.backfill(api, renames={"UP": "Uttar Pradesh"})
        self.assertEqual(self.weeks()["2025-11-10"], 1800)

    def test_records_for_another_day_are_dropped(self):
        # As if the API ignored the date filter and returned everything.
        api = FakeApi([historical("2025-11-03", 1000)], honour_date_filter=False)
        stats = self.backfill(api)
        self.assertNotIn("2025-11-10", self.weeks())
        self.assertEqual(stats["records for another day"], 7)

    def test_range_is_widened_to_whole_weeks(self):
        api = FakeApi([])
        self.backfill(api, start=dt.date(2025, 11, 12), end=dt.date(2025, 11, 18))
        days = [c["filters[Arrival_Date]"] for c in api.calls]
        self.assertEqual(days[0], "10/11/2025")
        self.assertEqual(days[-1], "23/11/2025")
        self.assertEqual(len(days), 14)

    def test_weeks_outside_the_window_are_ignored(self):
        old = dt.date(2025, 8, 4)
        stats = self.backfill(FakeApi([historical("2025-08-04", 1800)]), old, old)
        self.assertEqual(stats["weeks too old"], 1)
        self.assertEqual(self.weeks(), {"2026-11-09": 2450})

    def test_default_range_ends_before_the_daily_history(self):
        api = FakeApi([])
        bw.backfill(self.out, "key", fetch=api)
        days = [c["filters[Arrival_Date]"] for c in api.calls]
        # 60 weeks back from the week of 10 Nov 2026, up to the Sunday before
        # the 30-day daily window (12 Oct onwards).
        self.assertEqual(days[0], "22/09/2025")
        self.assertEqual(days[-1], "11/10/2026")

    def test_a_state_filter_asks_per_state(self):
        api = FakeApi([historical("2025-11-10", 1800)])
        self.backfill(api, states=["Uttar Pradesh"])
        self.assertTrue(all(c["filters[State]"] == "Uttar Pradesh" for c in api.calls))
        self.assertEqual(self.weeks()["2025-11-10"], 1800)

    def test_fetch_day_pages_through(self):
        records = [historical("2025-11-10", 1000 + i) for i in range(5)]
        api = FakeApi(records)
        got = bw.fetch_day("key", self.WEEK, [], api, page_size=2)
        self.assertEqual(len(got), 5)
        self.assertEqual([c["offset"] for c in api.calls], [0, 2, 4])

    def test_the_next_pipeline_run_keeps_backfilled_weeks(self):
        self.backfill(FakeApi([historical("2025-11-10", 1800)]))
        fm.run(
            self.out,
            [
                {
                    "state": "Uttar Pradesh",
                    "district": "Agra",
                    "market": "Achnera",
                    "commodity": "Wheat",
                    "variety": "Dara",
                    "grade": "FAQ",
                    "arrival_date": "11/11/2026",
                    "modal_price": "2550",
                }
            ],
            dt.datetime(2026, 11, 11, 6, 0, tzinfo=dt.UTC),
        )
        self.assertEqual(self.weeks(), {"2025-11-10": 1800, "2026-11-09": 2500})


if __name__ == "__main__":
    unittest.main()
