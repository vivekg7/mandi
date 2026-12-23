# Roadmap

What to build next, in order, and why. As of 2026-12-23 (app v1.0 released, v1.1 being prepared). "Done"
means built and in the working tree, not yet released.

The order weighs how much an item helps a farmer or trader against how much it
costs to build. Everything here keeps the app's promises: **no ads, no tracking,
no analytics, no account, no server beyond the static files on the `data`
branch**, and no permission that isn't plainly needed. If an idea breaks one of
those promises, it doesn't ship.

**Priority:** P1 next, P2 after that, P3 when there is time.
**Size:** S = a day or less, M = a few days, L = needs pipeline or data-format
work as well as app work.

| #   | Item                                         | Area     | Priority | Size | Status                                  |
| --- | -------------------------------------------- | -------- | -------- | ---- | --------------------------------------- |
| 1   | Translate the interface, Hindi first         | Language | P1       | M    | Done; all but Hindi await native review |
| 2   | In-app language picker                       | Language | P1       | S    | Done                                    |
| 3   | Commodity names in the state's language      | Language | P2       | M    | Done                                    |
| 4   | Romanised search (`pyaz`, `aloo`)            | Language | P1       | S    | Done                                    |
| 5   | State and district names in Hindi            | Language | P3       | M    | Done; awaits native review              |
| 6   | "Where should I sell?" comparison            | Feature  | P1       | S    | Done                                    |
| 7   | Sort search results by price                 | Feature  | P1       | S    | Done                                    |
| 8   | MSP reference and below-MSP flag             | Feature  | P1       | S    | Done                                    |
| 9   | Local price alerts                           | Feature  | P2       | M    | Done                                    |
| 10  | Share a price to WhatsApp                    | Feature  | P1       | S    | Done                                    |
| 11  | Home-screen widget                           | Feature  | P2       | M    | Done                                    |
| 12  | A year of history                            | Feature  | P3       | L    | Done; backfilled to November 2025       |
| 13  | Useful first launch (home district)          | UI/UX    | P1       | M    | Done                                    |
| 14  | Filter and group a market's commodities      | UI/UX    | P1       | S    | Done                                    |
| 15  | Readable trend chart                         | UI/UX    | P1       | S    | Done                                    |
| 16  | Large-text pass                              | UI/UX    | P2       | S    | Done                                    |
| 17  | Voice search                                 | UI/UX    | P2       | S    | Done                                    |
| 18  | Per-commodity files so search downloads less | Data     | P3       | L    | Done                                    |
| 19  | Publish on F-Droid                           | Reach    | P2       | S    | Ready to submit                         |
| 20  | List of all price alerts                     | Feature  | P1       | S    | Done                                    |
| 21  | Value of a load                              | Feature  | P2       | S    | Done                                    |
| 22  | Fresh prices on return, and a late-data note | UI/UX    | P1       | S    | Done                                    |

## Language

Most of the people the app is for don't read English comfortably. Before this
work the interface was English only, and Hindi appeared only in the 77
commodity names in `core/CommodityNames.kt`. This was the biggest single
barrier.

1. **Translate the interface.** Start with Hindi, then Marathi, Gujarati,
   Punjabi, Telugu, Kannada, Tamil and Bengali, the languages of the states that
   report the most rows. `strings.xml` holds only about 60 strings, so each
   language is a small, contained job. A native speaker should review machine
   translations before they ship. A wrong word in a price app costs trust.
   _Done:_ Hindi, plus Marathi, Gujarati, Punjabi, Bengali, Tamil, Telugu,
   Kannada and Malayalam (Malayalam added because Keralam reports more rows
   than any other state). All but Hindi are machine translations awaiting a
   native speaker's review. Counts are passed to strings
   as text, so they stay 0–9 next to prices, in languages whose default digits
   aren't (Marathi, Bengali).
2. **In-app language picker.** Many phones are set to English even when the
   user doesn't read it well, so the app can't rely on the system language.
   Android's per-app language setting (`LocaleManager`, available from API 33,
   with a locale config on API 31–32) lets the user choose a language without
   changing the whole phone.
3. **Commodity names in the state's language.** Show Tamil next to the English
   name in Tamil Nadu and Marathi in Maharashtra, not Hindi everywhere. This
   extends `CommodityNames` from one map to one map per language.
   _Done:_ Marathi, Gujarati, Punjabi (Gurmukhi), Bengali, Tamil, Telugu,
   Kannada and Malayalam, in `core/RegionalNames.kt`, searchable in their own
   scripts. The interface language wins when it is Indian; in English the
   state's language is shown (`core/StateLanguages.kt`); Hindi fills any gap.
   **The names still need review by native speakers**, ideally someone who
   knows the mandis in each state, before a release leans on them. The entries
   most likely to be wrong are marked `unsure` in the file; start there.
4. **Romanised search.** `CommodityNames.matches` only does substring matching on
   the English and Devanagari names, so `pyaj`, `pyaz`, `aloo`, `tamatar` or
   `lahsun` find nothing. A table of common spellings fixes this cheaply, and it
   is how people actually type on an English keyboard.
5. **State and district names in Hindi.** Lower priority because the English
   names are mostly recognisable already. This needs a curated table, since the
   upstream data is English only.
   _Done,_ for every interface language, not just Hindi: all 36 states and
   territories in all nine Indian languages, and about 800 districts (every
   current one, plus old names the data may still use) in Hindi, with each
   state's districts also in its own language (`core/StateLanguages.kt`): Tamil
   Nadu's in Tamil, Maharashtra's in Marathi. A district with no name in the
   interface language stays English, so in Tamil a Bihar district reads in
   English. A full table of nine languages by 800 districts would be 7,000
   names, mostly a Tamil spelling of a Bihar district no Tamil reader has seen
   written and no one could review; Hindi alone covers every district because
   it is the one second language most readers share and the one the
   government writes every district in. Market names stay English: there are
   thousands, and many have no settled spelling in any other script. Unlike
   commodity names, a place name replaces the English one, and only when the
   interface is in an Indian language; in English the names stay English. The
   tables are in `core/PlaceNames.kt` (states) and `core/DistrictNames*.kt`
   (districts, by region), keyed by the data's own spellings ("Hissar",
   "Medinipur(E)", "Kozhikode(Calicut)") with the official and older names as
   aliases (Ahmednagar, Gurugram, Bangalore). Lists of states and districts
   sort by the name shown, in the language's own order. **None of it has been
   reviewed by native speakers yet**; the least certain entries (44 districts,
   most in the north-east, and one territory's long name) are marked `unsure`.
   The search and market filter boxes match commodities only, so no filter
   needed the local names.

## Features

6. **"Where should I sell?"** On the detail screen, list the same commodity,
   variety and grade at other markets in the same district and state, sorted by
   modal price. A farmer's real question isn't "what is the price here" but
   "where do I get the most". The state file is already on the device, so this
   needs no new data.
7. **Sort search results by price.** `Search.kt` sorts by commodity, then date,
   then state and market alphabetically. A seller wants the highest price first
   and a buyer the lowest. Offer a sort toggle (highest, lowest, latest).
8. **MSP reference.** For crops with a Minimum Support Price (wheat, paddy,
   pulses, oilseeds, cotton), show the current MSP and flag a mandi price below
   it. It's a small yearly table bundled in the app, citing the government press
   release it came from, and it gives the farmer a fair-price baseline.
9. **Local price alerts.** WorkManager checks the published files every three
   hours, which catches each pipeline run (10:45, 13:45, 16:45 and 19:45 IST)
   within a few hours, and notifies when a price crosses a level the user set.
   The check runs on the phone, so there's no server and nothing about the user
   leaves the device. It needs the notification permission, which is asked for
   only when the user saves their first alert. Built for any price on its detail
   screen, starred or not, with an above and a below level. An alert on a
   percentage move was left out: "more than 5%" against what (yesterday, the day
   the alert was set?) needs explaining in a small dialog, and a rupee level
   says the same thing plainly.
10. **Share a price.** In rural India, prices travel by WhatsApp forward. A share
    button sends a short text through the system share sheet: commodity, market,
    price, date, "via Mandi". No permission is needed, and it spreads the app.
11. **Home-screen widget** (Glance) for starred prices, so people can see them
    without opening the app. Done: it reads only the saved files and leaves
    downloading to the app and to the background check in item 9.
12. **A year of history.** Thirty days can't show seasonal patterns. Weekly
    averages kept for a year would barely grow the files and would allow "same
    time last year". _Done:_ the pipeline keeps 60 weeks of weekly average modal
    prices in new files, `weekly/<state>/<district>.json`, beside the v1 files
    rather than in a v2 of them: v1.0 is installed and refuses a version it
    doesn't know, so a bump would have cost it the trend chart. Per district,
    because a year of Tamil Nadu in one file is about 1 MB gzipped; the largest
    district is under 100 kB. The detail screen fetches only its own district's
    file, and offers a 30 days / 1 year switch once a series has 8 reported
    weeks, plus "Same time last year" (52 weeks back, else 51 or 53) with the
    week it is from. Details in [data-format.md](data-format.md).
    `pipeline/backfill_weekly.py` filled the past year from data.gov.in's
    historical resource in December 2026: 93% of series have the 8 weeks the
    switch needs, and 61% have a price from a year before. Left out: how much higher or lower
    the price is than last year (a weekly average against one day's price
    needs care to word honestly), weekly min and max (the modal alone keeps the
    file small), and any use outside the detail screen (search, widget,
    alerts). The new strings are machine translations in every language,
    Hindi included.

13. **List of all price alerts.** An alert can be set on a price that isn't
    starred, and the only way back to it was to find that market again. Worse,
    once the market stopped reporting, its screen hid the alert, so it couldn't
    be removed at all. _Done:_ a bell on the home screen, shown once an alert
    exists, opens the list; and a price with no recent report keeps its alert
    and its past prices on screen.
14. **Value of a load.** Sellers think in loads, not quintals. _Done:_ a quantity
    in quintals or kg on the detail screen gives rupees at the modal, lowest and
    highest price. Left out: commission and transport, which aren't in the data,
    and a load-sized difference in "Where to sell". The new strings are machine
    translations in every language, Hindi included.

## UI/UX

13. **Useful first launch.** On first launch the home screen is empty, with two
    identical "Browse markets" buttons. Instead, ask once for the user's state
    and district, then show "Today in your district": the main crops at nearby
    markets, with favourites above them. Use the chosen state as the default
    search filter in place of the current guess (`MandiViewModel.homeState`,
    which counts favourites).
14. **Filter and group a market's commodities.** `MarketScreen` shows every
    commodity in one flat alphabetical list. A filter box, plus groups
    (vegetables, fruits, grains, pulses, oilseeds, spices), makes a big market
    usable.
15. **Readable trend chart.** The 30-day line has no price scale and can't be
    inspected. Add a few price labels and tap or drag to see one day's price.
16. **Large-text pass.** Many users are older and run large system fonts. Check
    every screen at 150–200% font scale, especially the price column in search
    results. _Done:_ checked at 200%. Price rows now put the price under the
    details when it would take more than 45% of the row, which also fixes
    Tamil's long unit at normal size; the detail facts, alert card and
    language list were fixed too. The widget hasn't been checked at large
    sizes.
17. **Voice search.** Add a mic button that starts the system speech recogniser
    (`RecognizerIntent`) in the app's language. The recogniser runs in its own
    process, so the app needs no microphone permission.

18. **Fresh prices on return, and a late-data note.** The app refreshed only when
    its process started, so opened the next morning it could still show last
    night's prices as today's. And when the pipeline stopped for a week in
    December 2026, nothing on screen said so. _Done:_ it refreshes on return
    after 15 minutes, and says when the published prices are over a day old.

## Data and reach

18. **Per-commodity files.** Search downloads every state's file. On a 2G
    connection that's slow, so the pipeline would also publish one small file
    per commodity for search to fetch instead. This needs a data-format
    addition. _Done:_ the pipeline also writes `commodities.json` (every
    commodity name and its file) and `commodities/<slug>.json` (that
    commodity's rows from every state), with their own format version. The
    state files are unchanged, so v1.0 keeps working. Search matches the query
    against the list, fetches the matching files in parallel and caches them;
    a first search for onion now downloads 9.6 KB gzipped instead of 99 KB
    (62 KB raw instead of 1.15 MB), tomato 8.3 KB, and "gourd", which matches
    nine gourds, 15.7 KB. Where the files are missing (the data branch until
    the pipeline runs this code) or can't be had offline, search reads the
    state files as before, with the same results. Downloads wait for a pause
    in typing, so the letters of a word don't each fetch their own matches.
    Details and measurements in [data-format.md](data-format.md).
19. **F-Droid.** It reaches exactly the privacy-minded audience this app is
    built for. _Ready to submit:_ the build is reproducible (identical unsigned
    APKs from different directories, CPU counts and F-Droid's own build
    container), so F-Droid can ship the developer-signed APK from GitHub; no
    dependency or anti-feature stands in the way; the recipe is drafted and
    passes `fdroid lint`; and the fastlane listing now has Hindi. What's left
    is the maintainer's part: push a `v1.0` tag, publish the APK as a GitHub
    release, and open the fdroiddata merge request. The steps and the recipe
    are in the README's "Releasing on F-Droid".

## Rejected for now

- **"Markets near me" by GPS.** It would add the location permission to an app
  whose pitch is that it asks for almost nothing. A home district chosen once
  (item 13) covers most of the need.
- **Arrival quantities.** The data.gov.in resource only has min, max and modal
  prices, not tonnage, so there's nothing to show.
