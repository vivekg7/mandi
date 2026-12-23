#!/usr/bin/env python3
"""Fold past prices from data.gov.in's historical resource into the weekly files.

The daily pipeline (``fetch_mandi.py``) can only build weekly averages from the
days it has seen itself, so without this the one-year view would take a year to
fill. data.gov.in also publishes "Variety-wise Daily Market Prices Data of
Commodity" (resource HISTORICAL_RESOURCE_ID), the same Agmarknet reports going
back years, and its API takes a filter on the arrival date. This script asks for
it one day at a time, averages each series' modal prices per Monday-to-Sunday
week the same way the pipeline does, and writes them into ``weekly/``.

The API needs a key and answers only from an Indian IP address, so it runs on the
pipeline host. Because the filter's behaviour isn't documented, every record is
checked against the day asked for, and records for any other day are dropped.
(In the first full run, for the year to December 2026, the filter was exact.)

What it changes, so it can be rerun safely:

* Only empty weeks are filled. A week the pipeline already has a value for is
  never replaced, so running it twice, or over weeks the pipeline already
  covers, changes nothing.
* Only series the published files already know (from ``states/``, ``history/``
  or ``weekly/``) are filled. Upstream renamed most markets, and some districts
  and commodities, during 2026, so rows are also matched by ``loose_key``. What
  still matches nothing is counted and dropped instead of adding series nobody
  can open. ``--rename-state Kerala=Keralam`` maps a state name, which is needed
  for any day before Kerala was renamed.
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
import re
import sys
import time
from collections import Counter
from pathlib import Path

import fetch_mandi as fm

HISTORICAL_RESOURCE_ID = "35985678-0d79-46b4-9ed6-6f13308a1d24"
HISTORICAL_API_URL = f"https://api.data.gov.in/resource/{HISTORICAL_RESOURCE_ID}"
# A day is about 22,000 records. This resource serves 5,000 in about the time it
# takes to serve 1,000, so a day needs 5 requests and not 23.
HISTORICAL_PAGE_SIZE = 5000

Weekly = dict[str, dict[tuple, dict[str, int]]]


def fetch_day(
    api_key: str,
    day: dt.date,
    states: list[str],
    fetch=fm.fetch_page,
    page_size: int = HISTORICAL_PAGE_SIZE,
    pause: float = 0.0,
) -> list[dict]:
    """Every record reported on ``day``, for each of ``states`` or all of India."""
    records: list[dict] = []
    for state in states or [None]:
        filters = {"filters[Arrival_Date]": day.strftime("%d/%m/%Y")}
        if state:
            filters["filters[State]"] = state

        def get_page(offset: int, limit: int, filters=filters) -> dict:
            page = fetch(
                api_key, offset, limit, url=HISTORICAL_API_URL, filters=filters
            )
            if pause:
                time.sleep(pause)
            return page

        records.extend(fm.fetch_pages(get_page, page_size))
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


# Commodities renamed upstream by more than punctuation, as plain_name() leaves
# them. Only names that mean the same thing: a wrong pair would draw one crop's
# prices in another's chart.
RENAMED_COMMODITIES = {
    "arhar tur red gram whole": "red gram arhar tur whole",
    "arhar dal tur dal": "red gram split arhar dal tur dal",
    "elephant yam suran": "elephant yam suran amorphophallus",
    "jaggery": "gur jaggery",
    "mashrooms": "mushroom",
    "paddy dhan basmati": "paddy basmati",
    "paddy dhan common": "paddy common",
    "peas cod": "pea pod pea cod",
}


def plain_name(name: str) -> str:
    """``name`` without case, punctuation or spacing differences."""
    return " ".join(re.findall(r"[a-z0-9]+", name.lower()))


def loose_key(key: tuple) -> tuple:
    """What is left of a series key once upstream's respellings are ignored.

    Market names gained, lost or moved "APMC", "Market" and "Mandi" during 2026
    ("Hosur(Uzhavar Sandhai ) APMC", "Palakkad APMC" and then "Palakkad Market").
    Districts were respelled outright (Sholapur, Solapur), so they are left out.
    Variety and grade still have to match: another grade is another price.
    """
    _, market, commodity, variety, grade = key
    words = plain_name(market).split()
    place = " ".join(w for w in words if w not in ("apmc", "market", "mandi"))
    commodity = plain_name(commodity)
    return (
        place,
        RENAMED_COMMODITIES.get(commodity, commodity),
        plain_name(variety),
        grade,
    )


class Matcher:
    """Finds the published series a historical row belongs to."""

    def __init__(self, known: dict[str, set[tuple]]):
        self.known = known
        self.loose: dict[tuple[str, tuple], set[tuple]] = {}
        for state, keys in known.items():
            for key in keys:
                self.loose.setdefault((state, loose_key(key)), set()).add(key)

    def find(self, state: str, key: tuple) -> tuple | None:
        if key in self.known.get(state, ()):
            return key
        candidates = self.loose.get((state, loose_key(key)), ())
        # Two markets of one name in different districts: no telling which.
        return next(iter(candidates)) if len(candidates) == 1 else None


def fold(
    weekly: Weekly,
    rows: list[dict],
    matcher: Matcher,
    oldest: str,
    stats: Counter,
) -> None:
    """Average ``rows`` (normalised, any number of weeks) into empty weeks."""
    spelled: dict[tuple[str, tuple], dict[str, float]] = {}
    for row in rows:
        # One price per series and day, as in the pipeline's daily history.
        spelled.setdefault((row["state"], fm.series_key(row)), {})[row["date"]] = row[
            "modal"
        ]
    daily: dict[tuple[str, tuple], dict[str, float]] = {}
    for (state, key), points in spelled.items():
        found = matcher.find(state, key)
        if found is None:
            stats["unmatched series per week"] += 1
            stats[f"unmatched in {state}"] += 1
            continue
        merged = daily.setdefault((state, found), {})
        # Around a rename both spellings are reported; today's is preferred.
        if found == key:
            merged.update(points)
        else:
            stats["series matched by a former name"] += 1
            for day, modal in points.items():
                merged.setdefault(day, modal)
    for (state, key), points in daily.items():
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
    matcher = Matcher(known_series(out, weekly))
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
        fold(weekly, rows, matcher, oldest.isoformat(), stats)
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
