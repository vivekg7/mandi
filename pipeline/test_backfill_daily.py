"""Tests for backfill_daily.py against the fake historical API."""

import datetime as dt
import json
import tempfile
import unittest
from pathlib import Path

import backfill_daily as bd
import fetch_mandi as fm
from test_backfill_weekly import FakeApi, historical

NOW = dt.datetime(2026, 11, 12, 6, 0, tzinfo=dt.UTC)


class BackfillDailyTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.out = Path(self.tmp.name)
        fm.run(self.out, [historical("2026-11-10", 2450)], NOW)

    def load(self, relative):
        return json.loads((self.out / relative).read_text(encoding="utf-8"))

    def history(self):
        document = self.load("history/uttar-pradesh.json")
        return dict(zip(document["days"], document["series"][0][5], strict=True))

    def backfill(self, records, start="2026-11-09", end="2026-11-11", **kwargs):
        return bd.backfill(
            self.out,
            "key",
            dt.date.fromisoformat(start),
            dt.date.fromisoformat(end),
            fetch=FakeApi(records),
            now=NOW,
            **kwargs,
        )

    def test_fills_missing_days_everywhere(self):
        self.backfill([historical("2026-11-09", 2400), historical("2026-11-11", 2500)])
        self.assertEqual(
            self.history(),
            {"2026-11-09": 2400, "2026-11-10": 2450, "2026-11-11": 2500},
        )
        row = self.load("states/uttar-pradesh.json")["rows"][0]
        self.assertEqual(row[5:], ["2026-11-11", 2400, 2600, 2500, "2026-11-10", 2450])
        weekly = self.load("weekly/uttar-pradesh/agra.json")
        self.assertEqual(weekly["series"][0][5], [2450])

    def test_an_older_day_leaves_the_latest_price_alone(self):
        self.backfill([historical("2026-11-09", 2400)])
        row = self.load("states/uttar-pradesh.json")["rows"][0]
        self.assertEqual(row[5:], ["2026-11-10", 2350, 2550, 2450, "2026-11-09", 2400])

    def test_never_replaces_a_published_price(self):
        stats = self.backfill([historical("2026-11-10", 9999)])
        self.assertEqual(self.history(), {"2026-11-10": 2450})
        self.assertEqual(stats["prices already there"], 1)

    def test_unknown_series_are_dropped_unless_renamed(self):
        records = [historical("2026-11-09", 2400, State="UP")]
        stats = self.backfill(records)
        self.assertEqual(stats["unmatched prices"], 1)
        self.assertEqual(self.history(), {"2026-11-10": 2450})
        self.backfill(records, renames={"UP": "Uttar Pradesh"})
        self.assertEqual(self.history(), {"2026-11-09": 2400, "2026-11-10": 2450})

    def test_days_before_the_window_are_not_asked_for(self):
        api = FakeApi([])
        bd.backfill(
            self.out, "key", dt.date(2026, 10, 1), dt.date(2026, 10, 13), fetch=api
        )
        # 30 days back from 10 November.
        self.assertEqual(
            sorted(c["filters[Arrival_Date]"] for c in api.calls),
            ["12/10/2026", "13/10/2026"],
        )


if __name__ == "__main__":
    unittest.main()
