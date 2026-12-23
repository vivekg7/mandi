# Published data format

`pipeline/publish.sh` (run from cron) writes these files to the `data` branch. The app
reads them from
`https://raw.githubusercontent.com/vivekg7/mandi/data/<path>`. The producer is
`pipeline/fetch_mandi.py`; the consumer is
`app/src/main/java/com/crylo/mandi/core/MandiJson.kt`. Change both together and
bump `v` if a row layout changes: the app refuses a version it does not know
rather than misreading prices. `index.json`, `states/` and `history/` share one
version, 1; the commodity and weekly files have their own (see below).

All prices are rupees per quintal (100 kg), as reported upstream. Dates are ISO
(`yyyy-mm-dd`) arrival dates, i.e. the day the market reported. `generated` is
the UTC time of the run and is the same in every file of one run. The app uses
it to decide whether a cached state file is still current.

Rows are positional arrays, not objects. Field names repeated on every row
would make up most of the file.

A **series** is one `(district, market, commodity, variety, grade)` within a
state.

## `index.json`

```json
{
  "v": 1,
  "generated": "2026-11-10T08:00:05+00:00",
  "source": "data.gov.in resource 9ef84268-d588-465a-a308-a864a43d0070",
  "states": [
    {
      "slug": "uttar-pradesh",
      "name": "Uttar Pradesh",
      "markets": 251,
      "rows": 3120,
      "latest": "2026-11-10"
    }
  ]
}
```

`slug` is the state name lower-cased, with every run of non-alphanumerics
replaced by `-`. It names the two files below.

## `states/<slug>.json`

The latest observation of every series reported in the last 7 days (counted
back from the newest arrival date in the whole dataset), with the previous
reported day's modal price from history.

```json
{
  "v": 1,
  "state": "Uttar Pradesh",
  "generated": "…",
  "rows": [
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
      "2026-11-09",
      2400
    ]
  ]
}
```

Row: `district, market, commodity, variety, grade, arrival_date, min, max,
modal, previous_date, previous_modal`. The last two are `null` when history has
no earlier day.

Why 7 days: the upstream dataset only holds the current reports, and many
markets report late, skip holidays or close on Sundays. Without carrying the
last price forward, a market would vanish from the app each morning until it
reported again. The arrival date is always shown, so an old price is never
mistaken for today's.

## `history/<slug>.json`

Up to 30 days of modal prices per series, for the trend lines.

```json
{
  "v": 1,
  "state": "Goa",
  "generated": "…",
  "days": ["2026-11-08", "2026-11-09", "2026-11-10"],
  "series": [["North Goa", "Mapusa", "Onion", "Red", "FAQ", [2000, null, 2100]]]
}
```

Each series' value list is aligned with `days`. `null` means no report that
day. The history is built up by the pipeline itself, run by run. data.gov.in
does not provide it, so it starts empty and fills over the first month. Days on
which no run succeeded can be filled afterwards with
`pipeline/backfill_daily.py` (README, "Filling days the pipeline missed").

## Commodity files, for search

Search matches commodity names only, but without these files it has to
download every state's file to find them. The two files below hold the same
rows regrouped by commodity, so a search downloads only the commodities that
match. They are built from the state files of the same run
(`build_commodity_outputs`), never from their own data, so the two can't
disagree. Nothing reads them back: the next run starts from `states/` and
`history/` as before.

They sit beside the state files rather than replacing them. App v1.0 reads
`index.json`, `states/` and `history/` and nothing else, and the home screen,
the market lists, the detail screen's comparison card, price alerts and the
widget all need a whole state anyway. So those files keep `v: 1` and their
exact layout.

The commodity files carry **their own `v`** (`COMMODITY_FORMAT_VERSION` in the
pipeline, `MandiJson.COMMODITY_VERSION` in the app), separate from the state
files' version. Only search reads them, so their layout can change without
bumping the files every installed app depends on. An app that doesn't know the
version searches the state files instead.

### `commodities.json`

Every commodity name that appears in any state file, with the slug of its
file, sorted by name:

```json
{
  "v": 1,
  "generated": "…",
  "commodities": [
    ["Bitter gourd", "bitter-gourd"],
    ["Onion", "onion"]
  ]
}
```

The app matches the query against these names (the same
`CommodityNames.matches` search uses on rows, so local scripts and romanised
spellings work), then fetches only the matching slugs' files. The slug is
`slugify(name)`, the same rule as state slugs. Names that slugify alike share
one file; a name with no a–z or 0–9 at all gets `c-` and a hash.

It is a separate file, not a field in `index.json`, because the index is
downloaded on every refresh: at every app start, every pull to refresh, and by
the background price check a few times a day. Most of those never search. The
list is about 5.9 KB raw (2.4 KB gzipped) for 176 commodities, which would
more than triple the index (2.4 KB raw) for everyone, including v1.0 phones that
can't use it. Separate, it costs one small download when search opens, once
per run. Its `generated` stamp is checked against the index's, as the state
files' stamps are.

### `commodities/<slug>.json`

```json
{
  "v": 1,
  "generated": "…",
  "rows": [
    [
      "Maharashtra",
      "Nashik",
      "Lasalgaon",
      "Onion",
      "Red",
      "FAQ",
      "2026-11-10",
      1800,
      2400,
      2200,
      "2026-11-09",
      2100
    ]
  ]
}
```

Row: the state name, then a state file row exactly
(`district, market, commodity, …, previous_modal`). Rows are by state name,
then in the state file's order. Its `generated` stamp is checked against the
list's.

### What search downloads

Measured on the published files of 2026-11-12 (26 states, 176 commodities),
for a first search with nothing cached. Gzipped sizes are what goes over the
air: raw.githubusercontent.com sends gzip and the app asks for it. HTTP headers
are not counted.

| Search   | Before: every state file  | After: list + matching files         | Saved (gzipped) |
| -------- | ------------------------- | ------------------------------------ | --------------- |
| `onion`  | 1,153 KB, 99.3 KB gzipped | 62.0 KB, 9.6 KB gzipped (3 files)    | 90%             |
| `tomato` | same                      | 45.8 KB, 8.3 KB gzipped (2 files)    | 92%             |
| `gourd`  | same                      | 100.4 KB, 15.7 KB gzipped (10 files) | 84%             |

`onion` also matches Onion Green, and `gourd` matches nine gourds. The largest
single commodity file is Tomato, 39.9 KB (5.9 KB gzipped); the median is
1.5 KB. A two-letter query matches more: `on` needs 17 files (23 KB gzipped),
`an` 31 files (31 KB gzipped), still under a third of the state files. So that
each prefix of a word being typed doesn't download its own files, the app waits
for a 0.4 s pause in typing before it downloads.

The trade: before, one search downloaded every state, and every later search
until the next run was free. Now each new commodity costs its own file. It
would take about 20 of the most reported crops (4–6 KB gzipped each) searched
in one three-hour run, or far more of the small ones, to cost as much as the
state files did.

### When the app falls back to the state files

Search reads the commodity file of each matching commodity where it is loaded,
and the loaded state files' rows for the rest (`Search.rows`). One source per
commodity, so no row is counted twice, and both hold the same rows, so the
results are the same either way: the same rows, totals, per-state counts and
order (`CommoditySearchTest`). It reads every state file, as before these files
existed, when:

- `commodities.json` can't be had: a data branch from before these files
  (404), an unknown `v`, or offline with no saved copy. It isn't asked for again
  until a new run's index or a refresh that goes through.
- a matching commodity's file can't be had: offline with no saved copy of it.
  Saved state files are then used as they always were.

The detail screen still loads the result's state file, for the comparison card.
Until it arrives it shows the row from the commodity file.

## `weekly/<state slug>/<district slug>.json`

Weekly average modal prices for about a year, for the detail screen's one-year
chart and its "Same time last year" price. One file per district that has
reported in that time; the district slug is made like the state's, or `_` if
the name has no letters or digits.

```json
{
  "v": 1,
  "state": "Goa",
  "generated": "…",
  "weeks": ["2025-09-22", "2025-09-29", "…", "2026-11-09"],
  "series": [["North Goa", "Mapusa", "Onion", "Red", "FAQ", [2000, null, 2125]]]
}
```

A week runs Monday to Sunday by arrival date and is named by its Monday.
`weeks` lists every Monday from the file's first week to its last, so a
position is a week and `null` is a week the series had no report. A value is
the mean of the modal prices reported that week, one per reported day, rounded
half up to whole rupees.

`v` here is the weekly format's own version, independent of the other files'.

**Why a separate file, not a v2 of `history/`:** v1.0 is installed on phones
and refuses a version it doesn't know, so changing `history/` or `index.json`
would have cost every installed app its trend chart until it updated. A new
path is invisible to them. The same goes the other way: the app treats a
missing or unreadable weekly file as "no year view" and says nothing, so it
works against data published before these files existed.

**Why per district, not per state:** the screen draws one series, and Tamil
Nadu has about 7,000. Measured on the 12 Nov 2026 state files (10,263 series)
with 60 weeks of simulated prices for each, every week reported:

| File                              | Raw    | Gzipped |
| --------------------------------- | ------ | ------- |
| Median district (about 7 series)  | 3 kB   | 1 kB    |
| 90th percentile (about 80 series) | 31 kB  | 12 kB   |
| Largest, Salem (600 series)       | 231 kB | 89 kB   |
| Tamil Nadu as one file, for scale | 2.7 MB | 1.0 MB  |
| All of `weekly/` (337 files)      | 4.2 MB | 1.6 MB  |

Simulated prices vary more than real ones, so they gzip worse; on the other
hand a year holds more series than one week's snapshot (markets come and go),
so expect the raw total to be somewhat higher.

**When the app downloads it:** only on the detail screen, for that price's
district: when the screen opens, and again if a refresh brings a newer run
while it is open. It is cached on the device like history, by `generated`, so
it is fetched at most once per pipeline run (four a day), and a file that is
missing is asked for once per run, not once per screen. The home screen,
search, the widget and the background alert check never fetch it.

**How it is kept.** The daily history only covers 30 days, so the weekly values
persist on their own:

- A week is recomputed from daily history while all seven of its days are
  still inside the 30-day window, so reports that arrive a few days late are
  folded in. After that it is frozen at its stored value.
- A week already partly out of the window when it is first seen (the oldest
  week when weekly files began) is computed from the days that are left, then
  frozen. That one week may average fewer days than it had.
- 60 weeks are kept, counted back from the week of the newest arrival date:
  the week 52 weeks ago, the app's fallbacks of 51 and 53, and a few spare.
- The pipeline reads the previous weekly files by listing `weekly/`, not
  through `index.json`. A state with no report for 7 days leaves the index, and
  its state and history files are deleted, but its weekly files stay, frozen,
  until nothing in them is inside the 60 weeks.

**Prices that can't be right are left out.** Some markets mistype a price (Mapusa
reported apples at ₹1,64,286 to ₹10,00,000 a quintal for seven weeks), and one such week
flattens a year's chart. Distance from the usual price isn't proof, though: out of
season a crop can really cost 20 times as much. So on every run
`drop_implausible_weeks` leaves out a week only if its price is at least 10 times
above both the series' own median and what all markets got for that commodity
around that week, or that far below both. Markets that quote per bunch pass,
since they are always low, and so do seasonal rises, which show in other markets
too. It doesn't judge a series with fewer than 8 weeks or a commodity reported by fewer
than 5 markets. An average that rounds to zero always goes. On the files of 23 December
2026 this left out 766 of 929,000 values, and no mango price among them. Errors smaller
than 10 times still get through. `states/` and `history/` are not filtered: they show what
the market reported.

**Where the past year came from.** The one-year switch needs 8 reported weeks and
"Same time last year" needs a year, so the weeks from 3 November 2025 were
backfilled from data.gov.in's historical resource with
`pipeline/backfill_weekly.py` (README, "Backfilling a year of weekly prices").
Backfill fills only weeks that are empty, and only for series the published files
already have, so a series first reported later starts with no past.
