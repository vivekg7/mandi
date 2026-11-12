#!/usr/bin/env python3
"""Fold past prices from data.gov.in's historical resource into the weekly files.

The daily pipeline (``fetch_mandi.py``) can only build weekly averages from the
days it has seen itself, so without this the one-year view would take a year to
fill. data.gov.in also publishes "Variety-wise Daily Market Prices Data of
Commodity" (resource HISTORICAL_RESOURCE_ID), the same Agmarknet reports going
back years, and its API takes a filter on the arrival date. This script asks for
it one day at a time, averages each series' modal prices per Monday-to-Sunday
week the same way the pipeline does, and writes them into ``weekly/``.

**It has not been run against the live API.** The API needs a key and answers
only from an Indian IP address, so it runs on the pipeline host. It is tested
against fixtures shaped like the responses other projects document (field names
``State``, ``Arrival_Date`` in ``dd/mm/yyyy``, ``Modal_Price``...). Because the
filter's behaviour isn't documented, every record is checked against the day
asked for, and records for any other day are dropped.

What it changes, so it can be rerun safely:

* Only empty weeks are filled. A week the pipeline already has a value for is
  never replaced, so running it twice, or over weeks the pipeline already
  covers, changes nothing.
* Only series the published files already know (from ``states/``, ``history/``
  or ``weekly/``) are filled. The historical resource may spell a market or a
  state differently from the current one (Kerala and Keralam); such rows can't
  match what the app shows, and are counted and dropped instead of adding
  series nobody can open. ``--rename-state Kerala=Keralam`` maps a state name.
* Weeks outside the pipeline's WEEKLY_WEEKS window are ignored, since the next
  run would prune them.
* It writes weekly files only, stamped with the index's ``generated`` time, so
  phones that already hold this run's files don't download them again until the
  next run.

Usage (on the pipeline host; see README, "Backfilling a year of weekly prices")::

    DATA_GOV_IN_API_KEY=... python3 pipeline/backfill_weekly.py --out DIR \\
        [--from 2025-09-22] [--to 2026-10-12] [--state "Tamil Nadu"] \\
        [--rename-state Kerala=Keralam] [--pause 1]

``--from`` defaults to the oldest week the window keeps and ``--to`` to the day
before the daily history starts. Both are widened to whole weeks.

Standard library only, like the pipeline.
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import sys
import time
from collections import Counter
from pathlib import Path

import fetch_mandi as fm

HISTORICAL_RESOURCE_ID = "35985678-0d79-46b4-9ed6-6f13308a1d24"
HISTORICAL_API_URL = f"https://api.data.gov.in/resource/{HISTORICAL_RESOURCE_ID}"

Weekly = dict[str, dict[tuple, dict[str, int]]]


def fetch_day(
    api_key: str,
    day: dt.date,
    states: list[str],
    fetch=fm.fetch_page,
    page_size: int = fm.PAGE_SIZE,
    pause: float = 0.0,
) -> list[dict]:
    """Every record reported on ``day``, for each of ``states`` or all of India."""
    records: list[dict] = []
    for state in states or [None]:
        filters = {"filters[Arrival_Date]": day.strftime("%d/%m/%Y")}
        if state:
            filters["filters[State]"] = state
        offset = 0
        while True:
            page = fetch(
                api_key, offset, page_size, url=HISTORICAL_API_URL, filters=filters
            )
            batch = page.get("records") or []
            records.extend(batch)
            offset += len(batch)
            total = int(page.get("total") or 0)
            if pause:
                time.sleep(pause)
            if not batch or len(batch) < page_size or offset >= total:
                break
    return records


def known_series(out: Path, weekly: Weekly) -> dict[str, set[tuple]]:
    """Series keys the published files already hold, by state name."""
    known: dict[str, set[tuple]] = {name: set(s) for name, s in weekly.items()}
    for folder, field in (("states", "rows"), ("history", "series")):
        for path in (out / folder).glob("*.json"):
            document = fm.read_json(path) or {}
            name = document.get("state")
            if not name:
                continue
            keys = known.setdefault(name, set())
            for row in document.get(field, []):
                keys.add(tuple(row[: fm.SERIES_FIELDS]))
    return known


def fold(
    weekly: Weekly,
    rows: list[dict],
    known: dict[str, set[tuple]],
    oldest: str,
    stats: Counter,
) -> None:
    """Average ``rows`` (normalised, any number of weeks) into empty weeks."""
    daily: dict[tuple[str, tuple], dict[str, float]] = {}
    for row in rows:
        # One price per series and day, as in the pipeline's daily history.
        daily.setdefault((row["state"], fm.series_key(row)), {})[row["date"]] = row[
            "modal"
        ]
    for (state, key), points in daily.items():
        if key not in known.get(state, ()):
            stats["unmatched series per week"] += 1
            stats[f"unmatched in {state}"] += 1
            continue
        by_week: dict[str, list] = {}
        for day, modal in points.items():
            by_week.setdefault(fm.week_start(day), []).append(modal)
        stored = weekly.setdefault(state, {}).setdefault(key, {})
        for monday, values in by_week.items():
            if monday < oldest:
                stats["weeks too old"] += 1
            elif monday in stored:
                stats["weeks already filled"] += 1
            else:
                stored[monday] = fm.week_average(values)
                stats["weeks filled"] += 1


def write_weekly(out: Path, files: dict[str, dict]) -> None:
    for relative, document in files.items():
        path = out / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(
            json.dumps(document, ensure_ascii=False, separators=(",", ":")),
            encoding="utf-8",
        )


def window(index: dict) -> tuple[dt.date, dt.date, str]:
    """(oldest Monday kept, first day of daily history, generated) from the index."""
    latest = [s["latest"] for s in index.get("states", []) if s.get("latest")]
    if not latest:
        raise SystemExit("index.json lists no states; run fetch_mandi.py first")
    newest = dt.date.fromisoformat(max(latest))
    oldest = dt.date.fromisoformat(fm.week_start(newest.isoformat())) - dt.timedelta(
        weeks=fm.WEEKLY_WEEKS - 1
    )
    daily_start = newest - dt.timedelta(days=fm.HISTORY_DAYS - 1)
    return oldest, daily_start, index["generated"]


def backfill(
    out: Path,
    api_key: str,
    start: dt.date | None = None,
    end: dt.date | None = None,
    states: list[str] | None = None,
    renames: dict[str, str] | None = None,
    fetch=fm.fetch_page,
    pause: float = 0.0,
) -> Counter:
    index = fm.read_json(out / "index.json") or {}
    oldest, daily_start, generated = window(index)
    start = start or oldest
    end = end or daily_start - dt.timedelta(days=1)
    # Whole weeks: a week averaged from some of its days would look complete.
    monday = start - dt.timedelta(days=start.weekday())
    end = end + dt.timedelta(days=6 - end.weekday())
    renames = renames or {}

    weekly = fm.load_previous_weekly(out)
    known = known_series(out, weekly)
    stats: Counter = Counter()
    while monday <= end:
        rows = []
        for offset in range(7):
            day = monday + dt.timedelta(days=offset)
            for record in fetch_day(api_key, day, states or [], fetch, pause=pause):
                row = fm.normalise_record(record)
                if row is None:
                    stats["unusable records"] += 1
                    continue
                if row["date"] != day.isoformat():
                    stats["records for another day"] += 1
                    continue
                row["state"] = renames.get(row["state"], row["state"])
                rows.append(row)
        fold(weekly, rows, known, oldest.isoformat(), stats)
        # After every week, so an interrupted run keeps what it fetched.
        write_weekly(out, fm.build_weekly(weekly, generated))
        print(f"week of {monday}: {len(rows)} rows; {dict(stats)}", file=sys.stderr)
        monday += dt.timedelta(weeks=1)
    return stats


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument(
        "--out", type=Path, required=True, help="a checkout of the data branch"
    )
    parser.add_argument("--from", dest="start", type=dt.date.fromisoformat)
    parser.add_argument("--to", dest="end", type=dt.date.fromisoformat)
    parser.add_argument(
        "--state",
        action="append",
        default=[],
        help="only this state, as the API spells it (repeatable)",
    )
    parser.add_argument(
        "--rename-state",
        action="append",
        default=[],
        metavar="OLD=NEW",
        help="the historical resource's name for a state, and the current one",
    )
    parser.add_argument(
        "--pause", type=float, default=1.0, help="seconds between requests"
    )
    args = parser.parse_args()

    api_key = os.environ.get("DATA_GOV_IN_API_KEY", "").strip()
    if not api_key:
        print("DATA_GOV_IN_API_KEY is not set", file=sys.stderr)
        return 2
    renames = dict(r.split("=", 1) for r in args.rename_state)
    stats = backfill(
        args.out, api_key, args.start, args.end, args.state, renames, pause=args.pause
    )
    for name, count in sorted(stats.items()):
        print(f"{name}: {count}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
