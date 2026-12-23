#!/usr/bin/env python3
"""Fill days the pipeline missed, from data.gov.in's historical resource.

The daily resource only holds today, so a day on which every run failed leaves a
hole in the 30-day chart and skews that week's average. The historical resource
(see ``backfill_weekly.py``) still has those days. This script fetches them and
hands them to the pipeline's own merge, so the state, history, commodity and
weekly files all come out as if the runs had worked.

* A price the pipeline already has for a day is never replaced, so rerunning
  this changes nothing.
* Only series the published files already know are filled, for the reason
  ``backfill_weekly.py`` gives: the two resources may spell a market differently.
* Days before the daily history window are skipped; ``backfill_weekly.py`` covers
  those.

The window counts back from the newest arrival date, and moves when newer days
are added. When the published files are many days old, first fill up to the date
they reach and then the days after it. The weeks about to leave the window are
then averaged from all their days before they are pruned.

Usage (on the pipeline host; see README, "Filling days the pipeline missed")::

    DATA_GOV_IN_API_KEY=... python3 pipeline/backfill_daily.py --out DIR \\
        --from 2026-12-01 --to 2026-12-15 [--rename-state Kerala=Keralam]

Standard library only, like the pipeline.
"""

from __future__ import annotations

import argparse
import datetime as dt
import os
import sys
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import backfill_weekly as bw
import fetch_mandi as fm

# Days fetched at once. Three did not slow the API down; its rate limit is not
# documented, so this stays low.
WORKERS = 3


def missing_records(
    out: Path,
    records_by_day: dict[dt.date, list[dict]],
    renames: dict[str, str],
    stats: Counter,
) -> list[dict]:
    """The records that fill a hole, with the state named as published."""
    previous = fm.load_previous(out)
    known = bw.known_series(out, fm.load_previous_weekly(out))
    kept = []
    for day, records in records_by_day.items():
        for record in records:
            row = fm.normalise_record(record)
            if row is None:
                stats["unusable records"] += 1
                continue
            if row["date"] != day.isoformat():
                stats["records for another day"] += 1
                continue
            row["state"] = renames.get(row["state"], row["state"])
            key = fm.series_key(row)
            history = previous.get(row["state"], {}).get("history", {})
            if key not in known.get(row["state"], ()):
                stats["unmatched prices"] += 1
            elif row["date"] in history.get(key, {}):
                stats["prices already there"] += 1
            else:
                stats["prices filled"] += 1
                kept.append({**row, "arrival_date": row["date"]} | _prices(row))
    return kept


def _prices(row: dict) -> dict:
    """A normalised row's prices under the names normalise_record reads."""
    return {f"{name}_price": row[name] for name in ("min", "max", "modal")}


def backfill(
    out: Path,
    api_key: str,
    start: dt.date,
    end: dt.date,
    renames: dict[str, str] | None = None,
    fetch=fm.fetch_page,
    now: dt.datetime | None = None,
) -> Counter:
    index = fm.read_json(out / "index.json") or {}
    _, daily_start, _ = bw.window(index)
    if start < daily_start:
        print(f"starting at {daily_start}, the oldest day kept", file=sys.stderr)
        start = daily_start
    days = [start + dt.timedelta(days=i) for i in range((end - start).days + 1)]
    with ThreadPoolExecutor(WORKERS) as pool:
        fetched = pool.map(lambda day: bw.fetch_day(api_key, day, [], fetch), days)
        records_by_day = dict(zip(days, fetched, strict=True))
    for day, records in records_by_day.items():
        print(f"{day}: {len(records)} records", file=sys.stderr)

    stats: Counter = Counter()
    records = missing_records(out, records_by_day, renames or {}, stats)
    if records:
        fm.run(out, records, now or dt.datetime.now(dt.UTC))
    return stats


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument(
        "--out", type=Path, required=True, help="a checkout of the data branch"
    )
    parser.add_argument(
        "--from", dest="start", type=dt.date.fromisoformat, required=True
    )
    parser.add_argument("--to", dest="end", type=dt.date.fromisoformat, required=True)
    parser.add_argument(
        "--rename-state",
        action="append",
        default=[],
        metavar="OLD=NEW",
        help="the historical resource's name for a state, and the current one",
    )
    args = parser.parse_args()

    api_key = os.environ.get("DATA_GOV_IN_API_KEY", "").strip()
    if not api_key:
        print("DATA_GOV_IN_API_KEY is not set", file=sys.stderr)
        return 2
    renames = dict(r.split("=", 1) for r in args.rename_state)
    stats = backfill(args.out, api_key, args.start, args.end, renames)
    for name, count in sorted(stats.items()):
        print(f"{name}: {count}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
