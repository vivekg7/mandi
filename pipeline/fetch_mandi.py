#!/usr/bin/env python3
"""Fetch the data.gov.in mandi price dataset and publish compact JSON for the app.

The app cannot call data.gov.in itself: the API needs a key, and a key shipped
inside an open-source APK is a published key. So this script runs from cron on a
host in India (``publish.sh``; data.gov.in refuses GitHub's runners) with the key
from the environment, and writes plain JSON files that the app downloads from the
repository's ``data`` branch.

Output layout (all inside ``--out``)::

    index.json            states with row counts and their latest arrival date
    states/<slug>.json    latest price per series, with the previous day's modal
    history/<slug>.json   up to HISTORY_DAYS of modal prices per series
    commodities.json      every commodity name with the slug of its file
    commodities/<slug>.json  one commodity's rows from every state, for search

A *series* is one (district, market, commodity, variety, grade) combination.

The upstream dataset only holds the current day's reports, and markets report
late or not at all on holidays. So each run merges what it fetches into the
files the previous run published: a series that did not report today keeps its
last price for up to LATEST_MAX_AGE_DAYS (the app shows its arrival date), and
history accumulates day by day.

Daily history is pruned to HISTORY_DAYS, so for a year's view the run also keeps
weekly averages in ``weekly/<state slug>/<district slug>.json``, which persist on
their own: see "weekly averages" below.

Standard library only, so the host needs no ``pip install`` step.
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import http.client
import json
import math
import os
import re
import statistics
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

RESOURCE_ID = "9ef84268-d588-465a-a308-a864a43d0070"
API_URL = f"https://api.data.gov.in/resource/{RESOURCE_ID}"
PAGE_SIZE = 1000
HISTORY_DAYS = 30
LATEST_MAX_AGE_DAYS = 7
# Upstream empties the dataset while it reloads. Half an hour of retries outlasts
# a reload and still ends long before the next cron run, three hours later.
FETCH_ATTEMPTS = 7
FETCH_RETRY_SECONDS = 300
FORMAT_VERSION = 1
# The commodity files are versioned on their own: only search reads them, and
# only app versions that know them, so their layout can change without bumping
# (and breaking) the files every installed app reads.
COMMODITY_FORMAT_VERSION = 1
IST = dt.timezone(dt.timedelta(hours=5, minutes=30))
USER_AGENT = "Mandi/1.0"

# Field names have changed case between dataset revisions ("state" vs "State",
# "Min_x0020_Price"), so records are read through this alias table after their
# keys are lower-cased.
FIELD_ALIASES = {
    "state": ("state",),
    "district": ("district",),
    "market": ("market",),
    "commodity": ("commodity",),
    "variety": ("variety",),
    "grade": ("grade",),
    "date": ("arrival_date",),
    "min": ("min_price", "min_x0020_price"),
    "max": ("max_price", "max_x0020_price"),
    "modal": ("modal_price", "modal_x0020_price"),
}

# A row of a state file: series key, then the latest observation and the
# previous one (None when there is no earlier day in history).
#   [district, market, commodity, variety, grade, date, min, max, modal,
#    prev_date, prev_modal]
SERIES_FIELDS = 5


# --------------------------------------------------------------------- normalise


def clean_text(value: object) -> str:
    """Trim and collapse whitespace; the upstream data is inconsistent about both."""
    if value is None:
        return ""
    return re.sub(r"\s+", " ", str(value)).strip()


def parse_date(value: object) -> str | None:
    """Return an ISO date for ``dd/mm/yyyy`` (upstream) or ``yyyy-mm-dd`` input."""
    text = clean_text(value)
    for fmt in ("%d/%m/%Y", "%Y-%m-%d", "%d-%m-%Y"):
        try:
            return dt.datetime.strptime(text, fmt).date().isoformat()
        except ValueError:
            continue
    return None


def parse_price(value: object) -> int | float | None:
    """Prices arrive as strings or numbers in rupees per quintal.

    Whole values become ints so the JSON stays short. Zero, negative or
    unparseable prices are treated as missing.
    """
    if value is None or isinstance(value, bool):
        return None
    try:
        number = float(str(value).replace(",", "").strip())
    except ValueError:
        return None
    if not math.isfinite(number) or number <= 0:
        return None
    return int(number) if number.is_integer() else round(number, 2)


def slugify(name: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-")


def normalise_record(record: dict) -> dict | None:
    """Turn one upstream record into a clean row, or None if it is unusable."""
    lowered = {str(k).strip().lower(): v for k, v in record.items()}

    def field(name: str) -> object:
        for alias in FIELD_ALIASES[name]:
            if alias in lowered:
                return lowered[alias]
        return None

    row = {
        name: clean_text(field(name))
        for name in ("state", "district", "market", "commodity", "variety", "grade")
    }
    if not (row["state"] and row["market"] and row["commodity"]):
        return None
    row["date"] = parse_date(field("date"))
    modal = parse_price(field("modal"))
    if row["date"] is None or modal is None:
        return None
    row["modal"] = modal
    row["min"] = parse_price(field("min")) or modal
    row["max"] = parse_price(field("max")) or modal
    return row


def series_key(row: dict) -> tuple:
    return (
        row["district"],
        row["market"],
        row["commodity"],
        row["variety"],
        row["grade"],
    )


# ------------------------------------------------------------------------- fetch


def fetch_page(
    api_key: str,
    offset: int,
    limit: int,
    attempts: int = 5,
    url: str = API_URL,
    filters: dict[str, str] | None = None,
) -> dict:
    """One page of a data.gov.in resource. ``url`` and ``filters`` are for
    ``backfill_weekly.py``, which reads a different resource one day at a time."""
    params = {"api-key": api_key, "format": "json", "offset": offset, "limit": limit}
    params.update(filters or {})
    query = urllib.parse.urlencode(params)
    request = urllib.request.Request(
        f"{url}?{query}", headers={"User-Agent": USER_AGENT}
    )
    delay = 5.0
    for attempt in range(1, attempts + 1):
        try:
            with urllib.request.urlopen(request, timeout=90) as response:
                return json.load(response)
        # OSError covers URLError, timeouts and a connection reset while reading the
        # body, which urllib does not wrap; HTTPException covers a body cut short.
        except (OSError, http.client.HTTPException, json.JSONDecodeError) as error:
            # 403 means a bad key; retrying will not help.
            if isinstance(error, urllib.error.HTTPError) and error.code == 403:
                raise
            if attempt == attempts:
                raise
            print(
                f"offset {offset}: {error}; retrying in {delay:.0f}s", file=sys.stderr
            )
            time.sleep(delay)
            delay *= 2
    raise AssertionError("unreachable")


class IncompleteFetch(Exception):
    """The API did not serve one whole, unchanging dataset."""


def fetch_pages(get_page, page_size: int = PAGE_SIZE) -> list[dict]:
    """Every record of a resource, or IncompleteFetch.

    ``get_page(offset, limit)`` returns one API response. The API keeps answering
    200 while upstream reloads a dataset, with a total that drops to 0 or climbs
    as rows come back. Trusting that total published days cut off after a page or
    two, so every page has to report the same one and all its rows have to arrive.
    An empty dataset is not an error here: the caller knows if it can be empty.
    """
    records: list[dict] = []
    expected: int | None = None
    while expected is None or len(records) < expected:
        page = get_page(len(records), page_size)
        batch = page.get("records") or []
        total = int(page.get("total") or 0)
        if expected is None:
            expected = total
        records.extend(batch)
        if total != expected:
            raise IncompleteFetch(f"total changed from {expected} to {total}")
        if not batch and len(records) < expected:
            raise IncompleteFetch(f"stopped at {len(records)} of {expected}")
    if len(records) != expected:
        raise IncompleteFetch(f"got {len(records)} records of {expected}")
    return records


def fetch_all(api_key: str, page_size: int = PAGE_SIZE, fetch=fetch_page) -> list[dict]:
    """The whole current dataset, which is never empty when it is healthy."""
    records = fetch_pages(
        lambda offset, limit: fetch(api_key, offset, limit), page_size
    )
    if not records:
        raise IncompleteFetch("the dataset is empty")
    # A reload can begin or be under way without any page showing it, so ask once
    # more: a total that is still moving means the rows above are not all of them.
    total = int(fetch(api_key, 0, 1).get("total") or 0)
    if total != len(records):
        raise IncompleteFetch(f"total changed from {len(records)} to {total}")
    print(f"fetched {len(records)} of {total}", file=sys.stderr)
    return records


def fetch_when_ready(
    api_key: str,
    attempts: int = FETCH_ATTEMPTS,
    wait: float = FETCH_RETRY_SECONDS,
    fetch=fetch_all,
    sleep=time.sleep,
) -> list[dict]:
    """fetch_all, started over after a wait while upstream is reloading."""
    for attempt in range(1, attempts + 1):
        try:
            return fetch(api_key)
        except IncompleteFetch as error:
            if attempt == attempts:
                raise
            print(f"{error}; starting over in {wait:.0f}s", file=sys.stderr)
            sleep(wait)
    raise AssertionError("unreachable")


# ------------------------------------------------------------------------- merge


def read_json(path: Path) -> dict | None:
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return None


def load_previous(out: Path) -> dict[str, dict]:
    """Rebuild per-state working data from the files the last run published.

    Returns {state name: {"latest": {key: row}, "history": {key: {date: modal}}}}.
    """
    states: dict[str, dict] = {}
    index = read_json(out / "index.json") or {}
    for entry in index.get("states", []):
        name, slug = entry.get("name"), entry.get("slug")
        if not name or not slug:
            continue
        data = states.setdefault(name, {"latest": {}, "history": {}})
        state_file = read_json(out / "states" / f"{slug}.json") or {}
        for r in state_file.get("rows", []):
            key = tuple(r[:SERIES_FIELDS])
            date, low, high, modal = r[SERIES_FIELDS : SERIES_FIELDS + 4]
            data["latest"][key] = dict(
                zip(
                    ("district", "market", "commodity", "variety", "grade"),
                    key,
                    strict=True,
                ),
                state=name,
                date=date,
                min=low,
                max=high,
                modal=modal,
            )
        history_file = read_json(out / "history" / f"{slug}.json") or {}
        days = history_file.get("days", [])
        for s in history_file.get("series", []):
            values = s[SERIES_FIELDS]
            points = {d: v for d, v in zip(days, values, strict=False) if v is not None}
            if points:
                data["history"][tuple(s[:SERIES_FIELDS])] = points
    return states


def merge(
    previous: dict[str, dict], rows: list[dict], today: dt.date
) -> dict[str, dict]:
    """Fold freshly fetched rows into the previous state and prune old data."""
    states = {
        name: {"latest": dict(d["latest"]), "history": dict(d["history"])}
        for name, d in previous.items()
    }
    # A date in the future is a data-entry error upstream; tomorrow is allowed
    # because the runner's clock and IST can straddle midnight.
    newest_allowed = (today + dt.timedelta(days=1)).isoformat()
    for row in rows:
        if row["date"] > newest_allowed:
            continue
        data = states.setdefault(row["state"], {"latest": {}, "history": {}})
        key = series_key(row)
        current = data["latest"].get(key)
        if current is None or row["date"] >= current["date"]:
            data["latest"][key] = row
        points = dict(data["history"].get(key, {}))
        points[row["date"]] = row["modal"]
        data["history"][key] = points

    all_dates = [r["date"] for d in states.values() for r in d["latest"].values()]
    if not all_dates:
        return {}
    newest = dt.date.fromisoformat(max(all_dates))
    latest_cutoff = (newest - dt.timedelta(days=LATEST_MAX_AGE_DAYS - 1)).isoformat()
    history_cutoff = (newest - dt.timedelta(days=HISTORY_DAYS - 1)).isoformat()

    result = {}
    for name, data in states.items():
        latest = {k: r for k, r in data["latest"].items() if r["date"] >= latest_cutoff}
        history = {}
        for key, points in data["history"].items():
            kept = {d: v for d, v in points.items() if d >= history_cutoff}
            if kept:
                history[key] = kept
        if latest:
            result[name] = {"latest": latest, "history": history}
    return result


def previous_point(points: dict[str, float], before: str) -> tuple[str, float] | None:
    earlier = [d for d in points if d < before]
    if not earlier:
        return None
    day = max(earlier)
    return day, points[day]


# ------------------------------------------------------------------------- write


def build_outputs(states: dict[str, dict], generated: str) -> dict[str, dict]:
    """Return {relative path: JSON document} for everything to publish."""
    files: dict[str, dict] = {}
    index_states = []
    for name in sorted(states):
        data = states[name]
        slug = slugify(name)
        rows = []
        for key in sorted(data["latest"]):
            r = data["latest"][key]
            prev = previous_point(data["history"].get(key, {}), r["date"])
            rows.append(
                [*key, r["date"], r["min"], r["max"], r["modal"]]
                + ([prev[0], prev[1]] if prev else [None, None])
            )
        files[f"states/{slug}.json"] = {
            "v": FORMAT_VERSION,
            "state": name,
            "generated": generated,
            "rows": rows,
        }

        days = sorted({d for points in data["history"].values() for d in points})
        series = [
            [*key, [data["history"][key].get(d) for d in days]]
            for key in sorted(data["history"])
        ]
        files[f"history/{slug}.json"] = {
            "v": FORMAT_VERSION,
            "state": name,
            "generated": generated,
            "days": days,
            "series": series,
        }

        index_states.append(
            {
                "slug": slug,
                "name": name,
                "markets": len({(k[0], k[1]) for k in data["latest"]}),
                "rows": len(rows),
                "latest": max(r["date"] for r in data["latest"].values()),
            }
        )
    files["index.json"] = {
        "v": FORMAT_VERSION,
        "generated": generated,
        "source": "data.gov.in resource " + RESOURCE_ID,
        "states": index_states,
    }
    files.update(build_commodity_outputs(files, generated))
    return files


def commodity_slug(name: str) -> str:
    # slugify keeps only a-z and 0-9; a name with neither still needs a file name.
    return slugify(name) or "c-" + hashlib.sha1(name.encode()).hexdigest()[:10]


def build_commodity_outputs(files: dict[str, dict], generated: str) -> dict[str, dict]:
    """Regroup the state files' rows by commodity, for search.

    Search matches commodity names only, so with these it downloads the few
    commodities that match instead of every state's file. Each row is a state
    file's row with the state name put in front; nothing is recomputed, so the
    two can never disagree. Names that slugify alike (upstream spelling drift
    such as "Bhindi(Ladies Finger)" and "Bhindi (Ladies Finger)") share one
    file, and the list maps each name to it.
    """
    by_slug: dict[str, list] = {}
    slugs: dict[str, str] = {}
    for path in sorted(files):
        if not path.startswith("states/"):
            continue
        state_file = files[path]
        for row in state_file["rows"]:
            slug = slugs.setdefault(row[2], commodity_slug(row[2]))
            by_slug.setdefault(slug, []).append([state_file["state"], *row])
    outputs: dict[str, dict] = {
        f"commodities/{slug}.json": {
            "v": COMMODITY_FORMAT_VERSION,
            "generated": generated,
            # By state name, then the state file's own order.
            "rows": sorted(rows, key=lambda r: r[0]),
        }
        for slug, rows in by_slug.items()
    }
    outputs["commodities.json"] = {
        "v": COMMODITY_FORMAT_VERSION,
        "generated": generated,
        "commodities": [[name, slugs[name]] for name in sorted(slugs)],
    }
    return outputs


def write_outputs(out: Path, files: dict[str, dict]) -> None:
    # Remove files of states that dropped out, so the branch mirrors the index.
    for folder in ("states", "history", "commodities"):
        for old in (out / folder).glob("*.json"):
            if f"{folder}/{old.name}" not in files:
                old.unlink()
    for relative, document in files.items():
        path = out / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        # Compact separators: these files are downloaded on mobile data.
        path.write_text(
            json.dumps(document, ensure_ascii=False, separators=(",", ":")),
            encoding="utf-8",
        )


# --------------------------------------------------------------- weekly averages
#
# The daily history covers HISTORY_DAYS, which cannot show a season. So weekly
# averages of the modal price are kept for WEEKLY_WEEKS: enough for the same week
# last year (52 weeks back, give or take one) with a few weeks to spare.
#
# A week runs Monday to Sunday by arrival date (the IST calendar day upstream
# reports) and is named by its Monday. Its value is the mean of the modal prices
# reported that week, one per reported day, in whole rupees.
#
# The daily history is the only source, and it forgets. So a week is recomputed
# from it only while all seven of its days are still inside the daily window,
# which folds in markets that report a few days late; after that its stored value
# is frozen. A week already partly pruned the first time it is seen (the oldest
# week when weekly averages began) is computed from the days that are left, and
# then frozen the same way.
#
# Weekly values are read back by globbing weekly/, not through index.json: a state
# with no reports for LATEST_MAX_AGE_DAYS drops out of the index, and its state and
# history files go with it, but its year has to survive until it reports again.
#
# They are separate files with their own format version, so the v1 files that
# released apps read keep their exact layout. And one file per district, not per
# state: Tamil Nadu has about 7,000 series, and a year of them is about 1 MB
# gzipped, to draw one line on one detail screen. See docs/data-format.md.

WEEKLY_WEEKS = 60
WEEKLY_FORMAT_VERSION = 1

# See drop_implausible_weeks.
IMPLAUSIBLE_FACTOR = 10
MIN_WEEKS_TO_JUDGE = 8
MIN_MARKETS_TO_JUDGE = 5


def week_start(day: str) -> str:
    """The Monday of the week ``day`` falls in."""
    date = dt.date.fromisoformat(day)
    return (date - dt.timedelta(days=date.weekday())).isoformat()


def weekly_path(state: str, district: str) -> str:
    # A district name with no letters or digits would leave an empty file name.
    return f"weekly/{slugify(state)}/{slugify(district) or '_'}.json"


def week_average(values: list[int | float]) -> int:
    # Half up rather than round()'s half to even, so a value never depends on
    # which side of an even number it fell.
    return int(sum(values) / len(values) + 0.5)


def newest_arrival(states: dict[str, dict]) -> str | None:
    """The newest arrival date of all, which every window here counts back from."""
    dates = [r["date"] for d in states.values() for r in d["latest"].values()]
    return max(dates) if dates else None


def load_previous_weekly(out: Path) -> dict[str, dict[tuple, dict[str, int]]]:
    """{state name: {series key: {monday: average}}} from every weekly file."""
    weekly: dict[str, dict[tuple, dict[str, int]]] = {}
    for path in sorted((out / "weekly").glob("*/*.json")):
        document = read_json(path) or {}
        state = document.get("state")
        if document.get("v") != WEEKLY_FORMAT_VERSION or not state:
            print(f"ignoring {path}: unreadable or unknown version", file=sys.stderr)
            continue
        weeks = document.get("weeks", [])
        series = weekly.setdefault(state, {})
        for s in document.get("series", []):
            values = s[SERIES_FIELDS]
            points = {
                w: v for w, v in zip(weeks, values, strict=False) if v is not None
            }
            if points:
                series.setdefault(tuple(s[:SERIES_FIELDS]), {}).update(points)
    return weekly


def roll_up_weekly(
    previous: dict[str, dict[tuple, dict[str, int]]], states: dict[str, dict]
) -> dict[str, dict[tuple, dict[str, int]]]:
    """Fold the merged daily history into the previous weekly values and prune."""
    weekly = {
        name: {key: dict(points) for key, points in series.items()}
        for name, series in previous.items()
    }
    newest = newest_arrival(states)
    if newest is None:
        return weekly
    # The same window merge() keeps: every day from here on is still in history.
    daily_start = (
        dt.date.fromisoformat(newest) - dt.timedelta(days=HISTORY_DAYS - 1)
    ).isoformat()
    for name, data in states.items():
        series = weekly.setdefault(name, {})
        for key, points in data["history"].items():
            by_week: dict[str, list] = {}
            for day, modal in points.items():
                by_week.setdefault(week_start(day), []).append(modal)
            stored = series.setdefault(key, {})
            for monday, values in by_week.items():
                if monday >= daily_start or monday not in stored:
                    stored[monday] = week_average(values)
    # A state that dropped out has no daily history above, so its stored weeks,
    # including recent ones, are carried as they are.

    oldest = (
        dt.date.fromisoformat(week_start(newest)) - dt.timedelta(weeks=WEEKLY_WEEKS - 1)
    ).isoformat()
    result = {}
    for name, series in weekly.items():
        kept = {}
        for key, points in series.items():
            recent = {w: v for w, v in points.items() if w >= oldest}
            if recent:
                kept[key] = recent
        if kept:
            result[name] = kept
    return result


def drop_implausible_weeks(
    weekly: dict[str, dict[tuple, dict[str, int]]],
) -> tuple[dict[str, dict[tuple, dict[str, int]]], int]:
    """``weekly`` without prices that must be typing errors, and how many went.

    Some markets report a price with extra or missing digits (apples at 10 lakh
    rupees a quintal). One such week flattens a year's chart. But a real price can
    also rise many times over out of season, so distance from a series' own usual
    price proves nothing by itself. A week is dropped only if it is at least
    IMPLAUSIBLE_FACTOR above both of these, or that far below both:

    * the series' own median. This keeps markets that quote per bunch or per
      piece, which are always far below the others.
    * the median of what all markets got for that commodity from the week before
      to the week after. This keeps seasonal prices, which rise everywhere.

    With too few weeks or markets to tell, the price is kept. Zero is the
    exception: an average that rounds to it is never a price.

    Dropping errors moves the medians, which can expose more of them, so this
    repeats until nothing goes. Otherwise each run would drop a few more.
    """
    total = 0
    while True:
        weekly, dropped = _drop_implausible_once(weekly)
        if not dropped:
            return weekly, total
        total += dropped


def _drop_implausible_once(
    weekly: dict[str, dict[tuple, dict[str, int]]],
) -> tuple[dict[str, dict[tuple, dict[str, int]]], int]:
    # {(commodity, monday): {(state, series key): price}}
    reports: dict[tuple[str, str], dict[tuple, int]] = {}
    for name, series in weekly.items():
        for key, points in series.items():
            for monday, price in points.items():
                reports.setdefault((key[2], monday), {})[(name, key)] = price

    def usual_elsewhere(commodity: str, monday: str) -> float | None:
        date = dt.date.fromisoformat(monday)
        prices: dict[tuple, list[int]] = {}
        for days in (-7, 0, 7):
            near = (date + dt.timedelta(days=days)).isoformat()
            for who, price in reports.get((commodity, near), {}).items():
                prices.setdefault(who, []).append(price)
        markets = {(name, key[0], key[1]) for name, key in prices}
        if len(markets) < MIN_MARKETS_TO_JUDGE:
            return None
        # A median per series first, so each counts once however often it reported.
        return statistics.median(statistics.median(p) for p in prices.values())

    dropped = 0
    result: dict[str, dict[tuple, dict[str, int]]] = {}
    for name, series in weekly.items():
        for key, points in series.items():
            own = statistics.median(points.values())
            kept = {}
            for monday, price in points.items():
                bad = price <= 0
                if not bad and len(points) >= MIN_WEEKS_TO_JUDGE:
                    high = price >= own * IMPLAUSIBLE_FACTOR
                    low = price * IMPLAUSIBLE_FACTOR <= own
                    if high or low:
                        others = usual_elsewhere(key[2], monday)
                        bad = others is not None and (
                            price >= others * IMPLAUSIBLE_FACTOR
                            if high
                            else price * IMPLAUSIBLE_FACTOR <= others
                        )
                if bad:
                    dropped += 1
                else:
                    kept[monday] = price
            if kept:
                result.setdefault(name, {})[key] = kept
    return result, dropped


def build_weekly(
    weekly: dict[str, dict[tuple, dict[str, int]]], generated: str
) -> dict[str, dict]:
    """Return {relative path: JSON document} for the weekly files."""
    buckets: dict[str, tuple[str, dict]] = {}
    for name in sorted(weekly):
        for key, points in weekly[name].items():
            buckets.setdefault(weekly_path(name, key[0]), (name, {}))[1][key] = points
    files = {}
    for path, (name, series) in sorted(buckets.items()):
        first = dt.date.fromisoformat(min(min(p) for p in series.values()))
        last = dt.date.fromisoformat(max(max(p) for p in series.values()))
        # Every Monday from the first to the last, so the app can space the line
        # by position and a week nobody reported shows as a gap.
        weeks = [
            (first + dt.timedelta(weeks=i)).isoformat()
            for i in range((last - first).days // 7 + 1)
        ]
        files[path] = {
            "v": WEEKLY_FORMAT_VERSION,
            "state": name,
            "generated": generated,
            "weeks": weeks,
            "series": [
                [*key, [series[key].get(w) for w in weeks]] for key in sorted(series)
            ],
        }
    return files


def remove_stale_weekly(out: Path, files: dict[str, dict]) -> None:
    """Delete weekly files with nothing left inside the window, and empty folders.

    Only those: a file whose state left the index is still in ``files`` while it
    holds a week worth keeping."""
    folder = out / "weekly"
    for old in folder.glob("*/*.json"):
        if old.relative_to(out).as_posix() not in files:
            old.unlink()
    for state_folder in folder.glob("*"):
        if state_folder.is_dir() and not any(state_folder.iterdir()):
            state_folder.rmdir()


def run(out: Path, records: list[dict], now: dt.datetime) -> dict[str, dict]:
    rows = [r for r in (normalise_record(rec) for rec in records) if r]
    print(f"{len(rows)} usable rows of {len(records)} records", file=sys.stderr)
    previous_weekly = load_previous_weekly(out)
    states = merge(load_previous(out), rows, now.astimezone(IST).date())
    generated = now.astimezone(dt.UTC).isoformat(timespec="seconds")
    files = build_outputs(states, generated)
    weekly, dropped = drop_implausible_weeks(roll_up_weekly(previous_weekly, states))
    print(f"dropped {dropped} implausible weekly prices", file=sys.stderr)
    files.update(build_weekly(weekly, generated))
    write_outputs(out, files)
    remove_stale_weekly(out, files)
    return files


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--out", type=Path, required=True, help="output directory")
    parser.add_argument(
        "--input", type=Path, help="read records from a saved API response instead"
    )
    args = parser.parse_args()

    if args.input:
        records = (read_json(args.input) or {}).get("records", [])
    else:
        api_key = os.environ.get("DATA_GOV_IN_API_KEY", "").strip()
        if not api_key:
            print("DATA_GOV_IN_API_KEY is not set", file=sys.stderr)
            return 2
        try:
            records = fetch_when_ready(api_key)
        except IncompleteFetch as error:
            print(f"{error}; leaving the previous output alone", file=sys.stderr)
            return 1
    if not records:
        # Publishing nothing would wipe the app's data; keep the last good run.
        print("no records fetched; leaving the previous output alone", file=sys.stderr)
        return 1
    args.out.mkdir(parents=True, exist_ok=True)
    files = run(args.out, records, dt.datetime.now(dt.UTC))
    print(f"wrote {len(files)} files to {args.out}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
