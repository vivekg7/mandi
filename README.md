# Mandi

Daily wholesale (APMC mandi) crop prices across India for farmers and traders, from
the government's open data on data.gov.in. Pick a state, district and market, or
search a commodity across every market. Star the ones you follow to see today's
price and the change since the last report on the home screen.

Mandi price apps on the Play Store are full of ads and trackers. This one is free,
open source (MIT), and has **no ads, no tracking, no analytics and no account**.

## Features

- In English, Hindi, Marathi, Gujarati, Punjabi, Bengali, Tamil, Telugu,
  Kannada or Malayalam (all but English and Hindi await a native speaker's
  review). Pick the language from the
  translate button on the home screen (or, on Android 13+, in the system's
  per-app language settings).
- Choose your state and district once (from a list, not GPS) to see "Today in
  Pune" (your district) on the home screen: the most widely reported commodities
  there, with the modal price range across its markets. Tap one to compare every
  market in your state.
- Browse state → district → market and see every commodity that market reported,
  with min, max and modal price, grouped (vegetables, fruits, cereals, pulses,
  oilseeds, spices, flowers) and with a filter box.
- Search a commodity across all markets in India, in English, Hindi or Hindi typed
  in English letters (`onion`, `प्याज` or `pyaz`), or in any of the regional
  languages below (`कांदा`, `வெங்காயம்`), narrowed to one state with a
  tap. Results show the highest price first, or the lowest or latest; prices two
  or more days old sort after fresh ones. Search starts in your home state, or the
  state most of your starred prices are in.
- Voice search: tap the mic in the search box and say the crop ("pyaz ka bhav",
  "प्याज का भाव", "onion price"). It listens in the app's language and, in all ten, drops words
  like price, rate, bhav and today and understands "of" endings ("कांद्याचा भाव").
  The mic only shows on phones that have a speech recogniser.
- Favourites (a commodity, variety and grade at a market) on the home screen with
  today's modal price and the change against the previous reported day.
- "Where to sell": the same commodity, variety and grade at other markets in the
  district and the rest of the state, highest modal price first, with the
  difference from this market.
- The Minimum Support Price for crops that have one (paddy, wheat, millets,
  pulses, oilseeds, cotton), for the marketing season of the arrival date, with a
  note when the mandi price is below it.
- "Value of your load": type a quantity in quintals or kg to see what it would
  fetch at the modal price, and at the market's lowest and highest. The quantity
  stays filled in as you open other markets.
- Share a price as a short text to WhatsApp or any app.
- A home-screen widget with up to five starred prices: commodity, market, modal
  price per quintal and arrival date, in Material You colours and the app's
  language. Tap a price to open it. While a widget is placed, the phone fetches
  the starred prices about every three hours.
- Price alerts: on any price, ask to be told when it goes above or below a rupee
  level. The phone checks the published files about every three hours and sends
  one notification per crossing; tapping it opens that price. The bell on the
  home screen lists every alert, with a button to remove it.
- Prices per quintal and per kg.
- A 30-day trend chart with a rupee scale. Tap or drag to see one day's price.
  Days the market did not report are shown as gaps, not filled in.
- A year of weekly average prices: once a price has two months of them, a
  switch on the trend chart shows the last year, and "Same time last year"
  gives the average for that week a year ago. Downloaded only on the detail
  screen, for that market's district.
- The arrival date is always shown. Markets report late and not every day, so a
  price two or more days old is highlighted.
- A price with no recent report, such as a crop out of season, still shows its
  past prices.
- Refreshes by itself when you come back to it after 15 minutes or more, and says
  so when the published prices are more than a day old.
- Works offline: the last downloaded prices stay on the device, and are shown
  while new ones download, so a weak connection never hides them.
- Local names next to common commodities, in Hindi, Marathi, Gujarati, Punjabi,
  Bengali, Tamil, Telugu, Kannada or Malayalam: the app's language if it is one
  of these, otherwise the language of the market's state ("Onion · कांदा" in
  Maharashtra, "Onion · வெங்காயம்" in Tamil Nadu), and Hindi where that language
  has no word of its own. Shared prices carry the same name.
- State and district names in the app's language when it is Indian ("Lasalgaon,
  नासिक, महाराष्ट्र" in Hindi), on every screen, in shared prices and in alerts,
  and lists of them sorted in that language's order. Every district has Hindi;
  the other languages have their own states' districts, and others stay in
  English. Market names stay in English.
- Material You colours, dark theme, Android 12+.

What comes next, and why, is in [docs/roadmap.md](docs/roadmap.md).

## Permissions

| Permission               | Why                                                                                                                        |
| ------------------------ | -------------------------------------------------------------------------------------------------------------------------- |
| `INTERNET`               | Download the published price files from `raw.githubusercontent.com`. There are no other network calls of any kind.         |
| `POST_NOTIFICATIONS`     | Price alerts. On Android 13+ the app asks for it only when you save your first alert, and works without it.                |
| `ACCESS_NETWORK_STATE`   | Added by WorkManager: the alert check waits until there is a network.                                                      |
| `RECEIVE_BOOT_COMPLETED` | Added by WorkManager: keeps the alert check scheduled after the phone restarts.                                            |
| `WAKE_LOCK`              | Added by WorkManager: keeps the phone awake for the few seconds a check takes. Foreground-service support is stripped out. |

There is no microphone permission. Voice search hands over to the phone's speech
recogniser, which records under its own permission and returns only text. The
manifest's `<queries>` entry lets the app check that a recogniser exists; it
grants nothing.

## How the data gets to the app

```
data.gov.in API ──(cron on a host in India, pipeline/publish.sh)──▶ data branch ──(raw.githubusercontent.com)──▶ app
```

The source is the dataset _Current Daily Price of Various Commodities from Various
Markets (Mandi)_ (resource `9ef84268-d588-465a-a308-a864a43d0070`, from Agmarknet).
Its API needs a personal key, and a key built into an open-source APK is a public
key that anyone could copy and get rate-limited or revoked. So the app never
talks to data.gov.in:

- `pipeline/publish.sh` runs from cron four times a day, at 10:45, 13:45, 16:45
  and 19:45 IST, when markets report. It runs the pipeline's tests, fetches the
  previous output from the `data` branch, runs the fetch and pushes the result.
  The morning run also fills in the last three days' late reports, with
  `pipeline/backfill_daily.py`. `.github/workflows/check-data-age.yml` checks once a day that this is working.
- `pipeline/fetch_mandi.py` (Python standard library only) pages through the whole
  dataset and normalises names, dates and prices. It merges the result with the
  previous run's files and writes compact JSON: an index, one file per state, a
  rolling 30-day history per state, about a year of weekly averages per
  district, and the same rows regrouped into one file per commodity for search.
  The format is in [docs/data-format.md](docs/data-format.md).
- The output is force-pushed as a single commit to the `data` branch. History
  lives inside the files, so keeping a commit per run would only make the
  repository grow forever.

**Why not GitHub Actions:** api.data.gov.in refuses connections from GitHub's
runners, which run outside India (connection refused, then timeouts, on every
attempt), while the same request from an Indian connection answers at once. So
the fetch runs from cron on an always-on Linux machine in India, and Actions only
runs the pipeline's unit tests (`.github/workflows/test-pipeline.yml`). Any
Linux host in India with Python 3.11+ and git works the same way.

**Why raw.githubusercontent.com and not GitHub Pages:** it serves any branch of a
public repository with no Pages setup, it supports gzip, and its five-minute cache
is short compared with the three-hour schedule. Pages would add a deploy step and
a setting to switch on, and gain nothing for a few JSON files.

**Why prices are carried forward for 7 days:** the upstream dataset only holds the
current reports, and markets often report late, skip holidays and close on Sundays.
Without carrying prices forward, half the markets would vanish from the app every
morning. The arrival date is shown on every price so an old price is never
mistaken for today's.

**Why the runs are at a quarter to:** data.gov.in reloads the dataset at half past
the hour, and it is empty for up to a minute. Cron used to run at exactly that
moment.

**Why a run may start over for half an hour:** during a reload the API goes on answering 200 with a total of 0 or a total that
climbs. The first version of the pipeline believed that total, so for its first
six weeks most runs found nothing and half of the rest published a day cut off
after a few thousand rows. Now every page must report the same total, all its
rows must arrive, and the total must still hold after the last page. If not, the
run throws the download away and starts over five minutes later, up to six times.
If it never gets a whole dataset it publishes nothing, and the last prices stay.

**Why the morning run tops up past days:** many markets report after the evening
run, and the daily dataset drops a day at midnight, so on a good day about a tenth
of the prices never reached the charts. The historical dataset has the whole day
by about 05:00. If the top-up fails, the run still publishes today's prices.

**Why a check on the data's age:** a run that publishes nothing looks the same
from outside as a quiet day, and nobody noticed for a week. The _Check data age_
workflow fails, and GitHub emails the owner, when `index.json` is more than 24
hours old. It runs on GitHub and not on the host so that it also notices a dead
host. GitHub switches scheduled workflows off after 60 days without activity in a
public repository; the Actions tab switches it back on.

**Why history starts empty:** data.gov.in serves only the current day, so the
pipeline builds history itself, run by run. Trend lines fill in over the first
month after the pipeline starts running, and the weekly averages over the first
year, unless they are backfilled (below).

### Setting up the data pipeline (one-time, by hand)

1. Register at <https://data.gov.in> (top right, **Login / Register**). You can
   sign up with an email address and an OTP.
2. Once signed in, open **My Account** (your name, top right). Your API key is
   shown there; generate one if it is empty. It is a long hexadecimal string.
3. On the host (Linux, in India), create a deploy key and give it write access to
   this repository only:
   ```sh
   ssh-keygen -t ed25519 -N "" -C "mandi data push" -f ~/.ssh/mandi_deploy
   gh repo deploy-key add ~/.ssh/mandi_deploy.pub --repo vivekg7/mandi \
     --allow-write --title "mandi data push"   # from any machine with gh
   ```
4. Clone with that key and store the API key where only you can read it:
   ```sh
   export GIT_SSH_COMMAND="ssh -i $HOME/.ssh/mandi_deploy -o IdentitiesOnly=yes"
   git clone git@github.com:vivekg7/mandi.git ~/Developer/mandi
   mkdir -p ~/.config/mandi && chmod 700 ~/.config/mandi
   read -rs -p "API key: " k && printf 'DATA_GOV_IN_API_KEY=%s\n' "$k" > ~/.config/mandi/env
   chmod 600 ~/.config/mandi/env
   ```
5. Add a cron entry (`crontab -e`; the times assume the host's clock is IST). It
   pulls `main` first, so pipeline changes reach the host without logging in:
   ```cron
   45 10,13,16,19 * * * cd $HOME/Developer/mandi && set -a && . $HOME/.config/mandi/env && set +a && export GIT_SSH_COMMAND="ssh -i $HOME/.ssh/mandi_deploy -o IdentitiesOnly=yes" && git pull -q --ff-only && pipeline/publish.sh >> $HOME/mandi-data.log 2>&1
   ```
6. Run the same command once by hand to create the `data` branch, then check that
   <https://raw.githubusercontent.com/vivekg7/mandi/data/index.json> lists the
   states.

Until step 6 has run, the app shows "Could not load prices". If the host is down,
the app keeps showing the last published prices with their arrival dates.

To run the pipeline locally:

```sh
DATA_GOV_IN_API_KEY=… python3 pipeline/fetch_mandi.py --out local/data
python3 -m unittest discover -s pipeline        # normaliser and merge tests
```

The sample key on data.gov.in's API page does not work here: it returns only 10
records, which the pipeline rejects as an incomplete download.

### Filling days the pipeline missed

The morning run fills the last three days by itself. If the host was down for
longer, the older days are holes in the 30-day chart.
`pipeline/backfill_daily.py` fills it from the historical resource described
below, by passing the missing prices through the pipeline's own merge. It never
replaces a price that is there, and rerunning it is harmless. Run it between two
cron runs, against a fresh copy of the `data` branch:

```sh
export GIT_SSH_COMMAND="ssh -i $HOME/.ssh/mandi_deploy -o IdentitiesOnly=yes"
set -a && . ~/.config/mandi/env && set +a
git clone -q --depth 1 -b data git@github.com:vivekg7/mandi.git /tmp/mandi-data
python3 pipeline/backfill_daily.py --out /tmp/mandi-data --from 2026-12-01 --to 2026-12-15
cd /tmp/mandi-data && git add -A && git commit -q --amend --no-edit && git push -f origin data
```

If the branch is many days old, run it twice: first with `--to` set to the newest
date in `index.json`, then for the days after that. Newer days move the 30-day
window forward, and this order averages the oldest weeks from all their days
before they leave it. The historical resource gets a day's reports by the next
morning, so today can't be filled.

### Backfilling a year of weekly prices

The weekly averages behind the one-year chart start empty. data.gov.in's
_Variety-wise Daily Market Prices Data of Commodity_ (resource
`35985678-0d79-46b4-9ed6-6f13308a1d24`) holds the same Agmarknet reports going
back years. `pipeline/backfill_weekly.py` asks for it one day at a time and folds
the days into `weekly/`.

This was done in December 2026, back to the week of 3 November 2025. It is
needed again only if the `data` branch is lost. The API needs the key and an
Indian IP, so run it on the pipeline host, and check its counts before pushing.
It only fills weeks that are empty, and only for series the published files
already have, so rerunning it is harmless.

Upstream's typing errors come along with the rest. The next pipeline run leaves out
the prices that can't be right (docs/data-format.md, `weekly/`).

Upstream renamed most markets during 2026, and some districts and commodities
with them, so the script also matches former names: "Hosur(Uzhavar Sandhai ) APMC"
is today's "Hosur(Uzhavar Sandhai )". It ignores the district, and "APMC",
"Market", "Mandi", case and punctuation in the rest. The variety and grade must
still match, and a name that fits two markets is dropped. Prices that match
nothing, mostly crops, varieties and grades a market no longer reports, are
counted and left out: a gap in a chart is better than another crop's price. The
first run was checked by comparing prices across each change of name: they moved
no more than on any other day. The state's own name has to be mapped by hand, hence `--rename-state` below.

Run it between the 19:45 and 10:45 IST runs, so cron doesn't publish in the
middle, against a fresh copy of the `data` branch:

```sh
export GIT_SSH_COMMAND="ssh -i $HOME/.ssh/mandi_deploy -o IdentitiesOnly=yes"
set -a && . ~/.config/mandi/env && set +a
git clone -q --depth 1 -b data git@github.com:vivekg7/mandi.git /tmp/mandi-data
# A trial first: four weeks of one small state, then check the counts it prints.
python3 pipeline/backfill_weekly.py --out /tmp/mandi-data --state Goa --from 2026-01-05 --to 2026-02-01
python3 pipeline/backfill_weekly.py --out /tmp/mandi-data --rename-state Kerala=Keralam   # all India
cd /tmp/mandi-data && git add -A weekly && git commit -q --amend --no-edit && git push -f origin data
```

By default it covers the 60 weeks the pipeline keeps, up to the day before the
30-day daily history starts, widened to whole weeks: about 400 days, each paged
5,000 records at a time with a one-second pause (`--pause`), so all India takes a
few hours. Split it into a few nights with `--from` and `--to` if it would run past
10:45. It writes after every week, so an interrupted run keeps what it
fetched; restart it with `--from`. The next cron run carries the backfilled
weeks forward like any others. Format Python with
`ruff format pipeline && ruff check --fix pipeline`.

## Building the app

This machine has no system JDK; point `JAVA_HOME` at Android Studio's bundled JBR:

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug testDebugUnitTest
./gradlew assembleRelease   # unsigned unless keystore.properties exists
```

For a signed release, create `keystore.properties` (git-ignored) next to
`settings.gradle.kts` with `storeFile`, `storePassword`, `keyAlias` and
`keyPassword`.

## Releasing on Google Play

```sh
./gradlew lintRelease testDebugUnitTest
./scripts/archive-apk.sh            # build, verify, archive
./scripts/archive-apk.sh --force    # replace an existing archive
```

`scripts/archive-apk.sh` builds the release APK and AAB and copies them into
`local/releases/v<version>/` as `mandi-v<version>.apk` and `.aab`, each with a
`.sha256`, plus the R8 `mapping.txt` that turns a minified stack trace from that
build back into names. Upload the `.aab` to Play; the `.apk` is for sideloading.
The version is read from the built APK, so the name cannot disagree with what
shipped.

The script is not wired into `assembleRelease`, so a build made while working
cannot overwrite an archived release. It refuses an unsigned APK, and a bundle
signed with a different key from the APK. It archives a dirty tree as
`v<version>-dirty-g<commit>/`, and never replaces an existing archive without
`--force`. Bump `versionCode` and `versionName` in `app/build.gradle.kts` for each
release.

- **Signing.** The app uses Play App Signing: Google holds the key that signs what
  users install, and `keystore.properties` points at the _upload_ key. A lost
  upload key can be reset from the Play Console. A lost app signing key could not
  be, which is why Google keeps it. The R8 mapping file is inside the bundle, so
  Play deobfuscates crash reports without a separate upload. Once the app is on
  F-Droid, the upload key is also the key every F-Droid and GitHub install
  trusts, and nothing can reset it there (below), so keep it backed up.
- **Store listing.** Text, icon, feature graphic and screenshots are in
  [`fastlane/metadata/android/en-US/`](fastlane/metadata/android/en-US), with a
  Hindi listing (text only; it reuses the English images) in `hi-IN/`. F-Droid
  reads the same layout. Bump `versionCode` and add
  `changelogs/<versionCode>.txt` in both languages for every release.
- **Screenshots** must be no taller than 2:1. Most current phones are taller, so
  take them with the emulator's display set to `adb shell wm size 1080x2160`, and
  run `adb shell wm size reset` afterwards.
- **Not a government app.** Play requires an app that shows government data to say,
  in the app and in the listing, that it is not affiliated with the government, and
  to link the source. The note under every price list does this. Keep it if that
  screen is reworked.

## Releasing on F-Droid

Ready to submit; the merge request to
[fdroiddata](https://gitlab.com/fdroid/fdroiddata) hasn't been made. F-Droid
builds each version from source and publishes the APK from the GitHub release
only if its own build matches it apart from the signature (a
[reproducible build](https://f-droid.org/docs/Reproducible_Builds/)). So
F-Droid, GitHub and sideloaded installs are the same file under the same key,
and F-Droid never holds a key for the app. The key is the Play _upload_ key;
Play users run Google's re-signed copy, so switching between Play and F-Droid
means reinstalling.

**Why it qualifies** (checked against the
[inclusion policy](https://f-droid.org/docs/Inclusion_Policy/) and
[anti-features](https://f-droid.org/docs/Anti-Features/)):

- Every dependency is free software from Google Maven or Maven Central:
  AndroidX, Compose, Glance, WorkManager and kotlinx-serialization (Apache-2.0),
  with no Play Services, Firebase or other closed library. `fdroid scanner`
  finds nothing in the source or the APK.
- `dependenciesInfo` is off, so there is no Google-encrypted dependency block in
  the APK signing block, which F-Droid rejects.
- MIT licence ([LICENSE](LICENSE)). The mandi prices, under the Government Open
  Data License – India, are downloaded at run time, not shipped in the APK.
- No anti-feature applies. NonFreeNet is for apps that depend on a _proprietary_
  service: the app reads static files that this repository's own MIT pipeline
  builds from open data, and GitHub only hosts them. Requests carry no
  identifier, so it isn't Tracking. Voice search hands off to the phone's
  recogniser when one exists, so it isn't NonFreeDep. The one a reviewer could
  raise is TetheredNet, since the data URL is fixed (`MandiRepository.BASE_URL`);
  the answer is that anyone can run `pipeline/` and point a fork at their own
  branch. If they apply it anyway, accept it; the fix would be a setting for
  the data URL.

**Reproducibility, as checked.** Built from clean clones at the same commit
with no `keystore.properties`: two directories on macOS, again with one CPU
(`-XX:ActiveProcessorCount=1 --max-workers=1`), and with `fdroid build` in
F-Droid's own build container (Debian, JDK 21, 12 CPUs). The unsigned APKs were
identical, `assets/dexopt/baseline.prof` included, and the signature of an APK
signed by this build with a throwaway key copied onto them and verified
(`apksigcopier compare`), which is the check F-Droid runs.

If F-Droid's check ever fails on `assets/dexopt/baseline.prof` or `.profm`
(they can depend on the build machine's CPU count), F-Droid's documented fix is
to stop AGP writing them, in `app/build.gradle.kts`:

```kotlin
tasks.whenTaskAdded { if (name.contains("ArtProfile")) enabled = false }
```

It isn't applied now because the files have matched, and it would drop the
startup profile Compose ships for every install, Play's included.

**Submitting (once).**

1. Tag the commit the Play v1.0 APK was built from, which the APK records, and
   publish that APK on GitHub under the name the recipe expects:
   ```sh
   unzip -p local/releases/v1.0/mandi-v1.0.apk META-INF/version-control-info.textproto
   git tag v1.0 <revision from above> && git push origin v1.0
   gh release create v1.0 local/releases/v1.0/mandi-v1.0.apk --title "Mandi 1.0" \
     --notes-file fastlane/metadata/android/en-US/changelogs/1.txt
   ```
   To start F-Droid on the current features instead, release v1.1 first (below)
   and change `versionName`, `versionCode` and `commit` in the recipe.
2. Check it reproduces, from a clean clone at the tag with no
   `keystore.properties` (`pip install apksigcopier`; `apksigner` from the SDK's
   build-tools on `PATH`):
   ```sh
   git clone --branch v1.0 https://github.com/vivekg7/mandi /tmp/mandi-check
   (cd /tmp/mandi-check && ./gradlew -q assembleRelease)
   apksigcopier compare local/releases/v1.0/mandi-v1.0.apk \
     --unsigned /tmp/mandi-check/app/build/outputs/apk/release/app-release-unsigned.apk && echo match
   ```
3. Fork fdroiddata on GitLab, clone the fork to `~/fdroiddata`, and add
   `metadata/com.crylo.mandi.yml`, with `commit:` set to the full hash
   (`git rev-parse v1.0`), which fdroiddata prefers to a tag name:

   <!-- prettier-ignore -->
   ```yaml
   Categories:
     - Market & Price
   License: MIT
   AuthorName: Vivek Kumar Gupta
   SourceCode: https://github.com/vivekg7/mandi
   IssueTracker: https://github.com/vivekg7/mandi/issues
   Changelog: https://github.com/vivekg7/mandi/releases

   AutoName: Mandi

   RepoType: git
   Repo: https://github.com/vivekg7/mandi.git
   Binaries: https://github.com/vivekg7/mandi/releases/download/v%v/mandi-v%v.apk

   Builds:
     - versionName: '1.0'
       versionCode: 1
       commit: v1.0
       subdir: app
       gradle:
         - yes

   AllowedAPKSigningKeys: f1b53606d8561ae43072454b5b0e5abf82090ccc36cf928982dea78cc6d45dba

   AutoUpdateMode: Version
   UpdateCheckMode: Tags ^v[\d.]+$
   CurrentVersion: '1.0'
   CurrentVersionCode: 1
   ```

   `AllowedAPKSigningKeys` is the SHA-256 of the upload certificate
   (`apksigner verify --print-certs` on the archived APK).

4. Build it the way F-Droid will, in its container (Docker; add
   `--platform linux/amd64` on Apple silicon):
   ```sh
   git clone --depth=1 https://gitlab.com/fdroid/fdroidserver ~/fdroidserver
   docker run --rm -itu vagrant --entrypoint /bin/bash \
     -v ~/fdroiddata:/build:z -v ~/fdroidserver:/home/vagrant/fdroidserver:Z \
     registry.gitlab.com/fdroid/fdroidserver:buildserver
   # inside the container:
   . /etc/profile
   export PATH="$fdroidserver:$PATH" PYTHONPATH="$fdroidserver"
   export JAVA_HOME=$(java -XshowSettings:properties -version 2>&1 >/dev/null | grep java.home | awk -F= '{print $2}' | tr -d ' ')
   cd /build
   fdroid readmeta && fdroid rewritemeta com.crylo.mandi && fdroid lint com.crylo.mandi
   fdroid build -v -l com.crylo.mandi
   ```
   It should end with "compared built binary to supplied reference binary
   successfully".
5. Commit as `New App: com.crylo.mandi`, push a branch named after the app id,
   wait for the fork's pipeline to pass, and open the merge request, filling in
   its template.

**Every release after that.** Bump `versionCode` and `versionName`, add the
changelogs, then archive (above) from a clean tree at exactly the commit you
tag. Push the tag `v<versionName>` and create the GitHub release `v<versionName>`
with `mandi-v<versionName>.apk` attached. F-Droid finds new `v…` tags by itself
(`UpdateCheckMode: Tags`) and builds them, so a release with no tag, or no
higher `versionCode`, never reaches F-Droid, and one whose APK is missing from
its GitHub release or doesn't match is skipped. Never move a pushed tag. The
APK records the commit it was built from
(`META-INF/version-control-info.textproto`), so an APK built from any other
commit, or a dirty tree, can't match F-Droid's build.

## Design notes

- **Pure Kotlin core.** JSON parsing, rupee formatting with Indian digit grouping,
  per-kg conversion, the change calculation and commodity name lookup live in
  `core/`, with no Android imports, and are covered by JVM unit tests.
- **Positional JSON rows.** State files are arrays of arrays. Repeating field names
  on every row would make up most of the download.
- **Favourites are per series** (commodity + variety + grade at a market). One
  market often reports several varieties of the same crop at very different
  prices, and averaging them would be misleading.
- **No database.** The app only shows the last published files, so the cache is
  just those files on disk. Favourites are a string set in SharedPreferences.
- **Search is all-India, and downloads only what matches.** The pipeline also
  publishes each commodity's rows from every state in a file of its own, and a
  list of commodity names. Search matches the query against the list and fetches
  just those files, in parallel and cached until the next run: a first search
  for onion downloads 9.6 KB gzipped instead of every state's file (99 KB). Where
  those files are missing or can't be had offline, it reads the state files, with
  the same results. Measurements and fallback rules are in
  [docs/data-format.md](docs/data-format.md#commodity-files-for-search).
- **Search filters by state before it limits.** Results come 300 at a time, with
  "Showing 300 of N" and a button for more. Tamil Nadu reports more than half the
  rows for common vegetables, so a plain limit over the all-India list used to
  drop whole states without saying so, and left everyone else scrolling past
  Tamil Nadu to reach their own markets. No district filter: within one state a
  commodity rarely has more than a few dozen rows, and each row names its
  district.
- **Refusing unknown formats.** Every file carries a format version. An older app
  shows its cached data rather than misread a newer layout.
- **New data goes in new files.** The weekly averages were added after v1.0
  shipped, so they are a new path with their own version rather than a v2 of
  the history file, which installed apps would have refused. The app treats a
  missing weekly file as "no year view" and stays quiet. They are split by
  district because the detail screen draws one line, and a year of Tamil
  Nadu's 7,000 series is about 1 MB gzipped. A week is recomputed while all its
  days are still in the 30-day daily history and frozen after that, since the
  daily history is the only source and it forgets.
- **Romanised spellings are matched whole or from the start.** Most people type
  Hindi on an English keyboard with no fixed spelling (pyaz, pyaj, piyaz), so
  `core/CommodityNames.kt` keeps a list per crop. Many are short words that sit
  inside others, so a query must be a whole spelling or, from three letters, the
  start of one, and a whole spelling never also counts as the start of another
  crop's (`dhan` is paddy, not dhaniya).
- **Commodity names follow the reader, then the state.** An interface in an Indian
  language means the user reads it, so its names win wherever the market is. In
  English the reader could be anyone, and the likeliest is someone from the state
  they are looking at, so the name is in that state's language
  (`core/StateLanguages.kt`). Many phones are set to English for people who
  don't read it, so English doesn't mean "no local name". A missing name falls
  back to Hindi, the only list that covers every crop. The regional names in
  `core/RegionalNames.kt` are the words used at the mandi, not dictionary ones,
  and a crop is left out where a language just writes the English word (Tamil
  ஆப்பிள்). They are not yet reviewed by native speakers; the least certain are
  marked `unsure` in the file.
- **Place names follow the interface only.** States and districts show in the
  app's language when it is one of the nine Indian ones, replacing the English
  name rather than sitting beside it (a place line already holds three names).
  In English they stay English: a place's English name is one its people
  recognise, where a crop's local name is the word they actually use. Hindi has
  every district; each other language has only its own states' districts
  (`core/StateLanguages.kt`), since 7,000 names, most of them a Tamil spelling of
  a Bihar district, couldn't be reviewed and would rarely be missed. Lookups go
  by the data's English spelling, compared without case, punctuation or doubled
  letters, with official and old names as aliases, so a district the tables
  don't know shows in English rather than blank. Market names stay English: there
  are thousands, many with no settled local spelling. The tables
  (`core/PlaceNames.kt`, `core/DistrictNames*.kt`) await native review, from the
  `unsure` marks.
- **Old prices sort after fresh ones.** Prices are carried forward up to 7 days,
  so sorting by price alone would put a stale price on top exactly when the market
  has since moved. Price sorts list today's and yesterday's prices first.
- **MSP is a bundled table, not data.** Figures change once a year and are copied
  by hand from the Cabinet's PIB press releases, each season cited in
  `core/Msp.kt`. A crop that couldn't be verified is left out, and outside a
  listed season nothing is shown: a wrong MSP is worse than none.
- **The trend chart never invents a price.** Days with no report are bridged with
  a dashed line, and tapping one selects the nearest reported day. The price axis
  spans at least 5% of the price, so a ₹10 move doesn't look like a crash.
- **Home area by hand, not GPS.** Location would add a permission to an app that
  asks for almost nothing. "Today in" ranks commodities by how many markets
  reported them (the data has no arrival quantities), counting only reports within
  2 days of the area's newest, so week-old carried-forward prices don't widen the
  range. Categories are a curated table in `core/Categories.kt`; unknown names go
  to Other rather than being guessed.
- **Voice search uses the system recogniser, not `SpeechRecognizer`.** An
  in-app recogniser would need `RECORD_AUDIO`; `RecognizerIntent` opens the
  phone's own recogniser in its own process, under its own permission. It runs in
  `<language>-IN` (`hi-IN`, `en-IN`), from the app's language or else the phone's,
  so a new interface language needs only its filler words and endings. People say "pyaz ka bhav", not
  "pyaz", so `core/VoiceQuery.kt` drops filler words (a list that leaves out any
  word inside a commodity name, such as green or dal) and picks the first of the
  recogniser's guesses that names a commodity, falling back to the first guess,
  cleaned. A nukta (प्याज़) or an English plural (tomatoes) is stripped only when no
  guess matches as heard. The same goes for the endings most of these languages put
  on the crop itself (कांदा, कांद्याचा; পেঁয়াজ, পেঁয়াজের): `core/SpokenForms.kt` checks
  whether a known name with one of its own language's endings gives the word heard,
  rather than cutting words down, so a word that is no crop is left alone.
- **Alerts run on the phone, once per crossing.** WorkManager (`PriceCheckWorker`)
  downloads the state files for alerted prices into the app's own cache every
  three hours, and is scheduled only while an alert exists or a widget is
  placed. A server could push
  instead, but it would have to know who follows which price. Each alert
  remembers which side of its levels the last report was on, not the price, so
  a price that stays high, or a report carried forward for a week, notifies
  once (`core/Alerts.kt`). A new alert starts from the price on screen, so
  saving never notifies at once, and each level must be on its own side of
  that price.
- **Late data is said out loud.** The app can download perfectly well while the
  pipeline is stuck, as it was for a week in December 2026, and "Prices updated
  15 Dec" in grey looked normal. Once `generated` is 24 hours old, the limit the
  _Check data age_ workflow uses, the home screen says in red that updates are late.
- **Refresh on return, at most every 15 minutes.** Android keeps the app in memory
  for days, so refreshing only at launch showed last night's prices in the
  morning, still marked "Reported today". The limit is there because coming back
  from a share sheet or a rotation also counts as a return.
- **The load's value is before costs, and says so.** Commission, transport and
  other charges differ by market and aren't in the data, so the app doesn't guess
  them. The quantity is kept only while the app runs, and never leaves the phone.
- **Prices stay in 0–9 in every language.** Mandi boards and most users read
  prices that way, so `Money` builds digits from `Long.toString`, which never
  switches script. Counts go into strings the same way, as `%s` with
  `toString()`: `%d` would use the locale's digits (Devanagari in Marathi,
  Bengali digits in Bengali). `DigitsTest` fails on a `%d` in any language.
- **Language picker without AppCompat.** Android 13+ has per-app languages built
  in (`LocaleManager`). On Android 12 the choice is stored on the device and
  applied when the activity starts, which is about all AppCompat would do there.
  The system's language list is generated from the `values-xx` folders, and the
  bundle isn't split by language: Play would otherwise install only the phone's
  system languages, and the picker would have nothing to switch to.
- **The widget never downloads.** It draws only what the app has saved, and has
  no schedule of its own (its `updatePeriodMillis` is 0). The app redraws it
  after each download and when a star changes, and the alerts' background check
  (above) also fetches the starred prices' states and redraws it while a widget
  is placed, so there is one schedule, not two. With room for about five rows, starred prices that have a price
  come before those without one, and the header shows the oldest file's update
  time, so it never claims a fresher price than the stalest row. Rows show the
  arrival date, never "today": nothing redraws the widget at midnight.
- **The price moves under the details when it doesn't fit beside them.** At a
  large system text size (many users are older and raise it), or in a language
  that spells out quintal (Tamil's `/குவிண்டால்`), a price column beside the
  details squeezed the commodity and market to a few letters. Price rows
  measure the price (`PriceBeside` in `ui/LargeText.kt`) and stack it when it
  would take more than 45% of the row, which a font-size threshold alone would
  miss for the long units. Label-and-value layouts (the detail screen's facts,
  the alert card) stack from 150% text size.
- **Strings are split by area** (`values/strings_<area>.xml`), each with a copy
  per language in `values-<lang>/`. Lint's `MissingTranslation` is an error, so a
  new string without every translation fails `lintRelease`.

## Licence

MIT, see [LICENSE](LICENSE). Price data: Agmarknet via data.gov.in, under the
[Government Open Data License – India](https://data.gov.in/government-open-data-license-india).
