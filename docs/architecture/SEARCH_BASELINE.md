# Search baseline (Sprint 1)

Status labels are defined in [README.md](README.md). This document **measures** the current Arabic search
and a normalized-key alternative, and the SQLite capabilities of the platform. **No application behavior
was changed in Sprint 1**: the measurement code is in the test sources.

## 1. What the platform's SQLite offers (measured on devices)

Instrumented test `PlatformSqliteInstrumentedTest`, run on two emulators (arm64, hosted on a Mac):

| Capability | API 24 (Android 7.0, minSdk) | API 36 (Android 16, target) |
|---|---|---|
| SQLite version | **3.9.2** | **3.44.3** |
| FTS3 / FTS4 | yes / yes | yes / yes |
| **FTS5** | **no** (`no such module: fts5`) | **no** (`no such module: fts5`) |
| FTS5 `trigram` tokenizer | no | no |
| JSON1 (`json_extract`) | no | yes |

**Consequence: FTS5 is not available in the platform SQLite, even on the newest Android tested.** The
earlier idea of using FTS5 (Sprint 0 documents) is only possible by bundling a SQLite build with the app
(extra native library, size, maintenance). FTS4 is available everywhere, but it matches whole tokens and
token prefixes, not substrings like today's `LIKE '%x%'`.

Two emulators are two data points, not a survey. Vendor builds of real devices may differ, but the API 24
result already says that the oldest supported devices have no FTS5 and no JSON1.

## 2. The current search on the device

The app's real search SQL (`KamusSql.search`, saraf rules on) was run on a copy of the bundled dictionary
on both emulators. **Result counts were identical on both platforms.** Median of 5 runs, milliseconds,
emulator on a fast Mac, so **indicative only; real-device latency is UNKNOWN**:

| Query | Rows | API 24 | API 36 |
|---|---|---|---|
| English `water` | 30 | 24.6 | 23.5 |
| English `book` | 30 | 26.8 | 22.9 |
| Malay `air` | 30 | 36.9 | 34.1 |
| Arabic `ماء` | 30 | 17.6 | 20.5 |
| Arabic `كتاب` | 30 | 35.1 | 36.9 |
| Arabic `ارسل` (plain alef) | 30 | 47.2 | 48.3 |
| Arabic `أرسل` (hamza) | 28 | 25.1 | 25.2 |
| Arabic `مدرسه` (ha for ta marbuta) | 30 | 20.0 | 22.0 |
| Arabic `اَرْسَلَ` (vocalized) | **0** | 31.0 | 30.7 |
| English `wa` (2 characters, smaller page) | 10 | 29.3 | 26.9 |

Also measured on the device: reading `arab_cari` and `arab_ori` of all 79,016 rows and normalizing both
with `ArabicNormalizer` (SEARCH level) takes **read 303 ms + normalize 307 ms on API 24** and
**198 ms + 664 ms on API 36**. A one-time build of normalized keys on first run is therefore plausible
(a few hundred milliseconds on an emulator; slower real phones will take longer: UNKNOWN).

## 3. Search lab: current search versus a normalized key

`SearchLabTest` (JVM, the real dictionary, the real SQL). Probes are derived from the dictionary itself:
entries spread evenly over the file, the first vocalized headword token of at least 3 letters, typed in
seven ways. The **target** of a probe is the entry it came from. 300 probes per type, 2,100 in total.
Three engines are compared:

- **current**: the app's real Arabic search (`KamusSql.search`, saraf rules on), first page (30 rows).
- **quick**: the current search, but the query is first normalized with `ArabicNormalizer` at the `MINIMAL`
  level (removes harakat and tatweel only). Nothing else changes.
- **prototype**: `NormalizedSearchPrototype` (test sources): a row matches when its `SEARCH`-level key of
  `arab_cari` contains the query's `SEARCH`-level key; simple five-tier ranking; first page (30 rows).

Hit = the target is on the first page. Results (hits out of 300):

| Probe type (how the headword is typed) | current | quick | prototype | prototype matches target at all | prototype ranking loss* |
|---|---|---|---|---|---|
| plain spelling, no harakat | 296 (98.7%) | 296 | 292 (97.3%) | 300 | 4 |
| **with harakat** | **0 (0%)** | **296 (98.7%)** | 292 (97.3%) | 300 | 0 |
| alef with hamza typed as plain alef | 248 (82.7%) | 248 | 286 (95.3%) | 300 | 3 |
| **plain alef typed as hamza (first letter)** | **1 (0.3%)** | 1 | **289 (96.3%)** | 300 | 0 |
| ha typed for ta marbuta | 275 (91.7%) | 275 | 290 (96.7%) | 300 | 5 |
| ya typed for alef maqsura | 243 (81.0%) | 243 | 256 (85.3%) | 300 | 10 |
| ta marbuta typed for ha | 267 (89.0%) | 267 | 285 (95.0%) | 300 | 7 |

\* Probes the current search finds on page 1 but the prototype ranks outside page 1 even though it matches
them. These are **ranking** differences (the prototype's ranking is deliberately simple), not recall
losses. **Probes the current search finds that the prototype does not match at all: 0 of 2,100.**

Orientation latency on a desktop JVM and SQLite, 210 probes: current 23.5 ms on average, prototype 8.4 ms
(an in-memory scan in Kotlin). This says nothing about a phone.

### How to read this

- The two biggest gaps in today's search are **vocalized input (0%)** and **hamza typed on the first letter
  (0.3%)**. The current rules only expand a plain first alef to a hamza form, never the reverse.
- **Normalizing only the query (`quick`) already fixes vocalized input** (0% to 98.7%) and changes nothing
  else, which makes it a very small, low-risk step. It does not touch the spelling asymmetries.
- A normalized key (prototype) fixes both. It lifts hamza typed on the first letter from 0.3% to 96.3% and the
  other spelling-variant types by about 4 to 13 points, with a ranking that still needs tuning (up to 10 of 300
  probes are matched but ranked outside page 1).

### Limits of this measurement (important)

- Probes come from the dictionary's own words, so the target can always be reached by substring. They test
  the normalizer and the ranking, **not what real users type**. No real query log exists.
- Only the Arabic search, only the first page, one target per probe.
- Headword probes do **not** exercise the current search's inflection rules (plural endings, the
  `ي`/`ت` first-letter swap, `checkSaraf` patterns). The prototype has none of these. **Before replacing
  the current rules, probes with inflected input must be added**; the prototype may lose there.
- Malay and English searches were not measured.
- Latencies are from emulators and a desktop. Real-device latency is UNKNOWN.

## 4. Options for the next step (PROPOSED; none implemented)

| Option | What | Cost / risk | Verdict |
|---|---|---|---|
| **E. Normalize the query only** | Run `ArabicNormalizer.MINIMAL` on the Arabic query before today's SQL | A few lines; no new data; fixes vocalized input (measured 0% to 98.7%) | **Recommended first step**, behind a golden test |
| A. Normalized key in a separate file | `mykamus_search.db` (`id`, key per row), built on first run; `LIKE` on the key | Same scan cost class as today; build time on real phones UNKNOWN; one more file to version | Candidate after a device benchmark |
| B. Keys held in memory | A key array scanned in Kotlin | Fast on a desktop (8.4 ms); memory (about 1.6 million key characters for both columns) and per-launch build UNKNOWN on devices | Candidate after a device benchmark |
| C. FTS4 on normalized text | Available on every API level | Token and prefix matching only: different results from today's substring search | Needs a hybrid; not a drop-in |
| D. Bundle SQLite with FTS5 | Own SQLite build, trigram tokenizer | Native library size, maintenance, build complexity | Only if A/B prove too slow |
| (Rejected) FTS5 from the platform | | Not available on API 24 nor on API 36 | Not possible |

Recommended order: **E first**, then decide between **A** and **B** with a benchmark on real devices (the
requirements are in `DATABASE_DESIGN.md` section 5), then tune ranking and add inflected-input probes.

## 5. Reproduce

```sh
# search lab: small sample always runs with the unit tests; the large run is opt-in
MYKAMUS_SEARCH_LAB=1 MYKAMUS_SEARCH_LAB_N=300 ./gradlew :app:testDebugUnitTest --tests "*SearchLabTest*"
# numbers appear in app/build/test-results/testDebugUnitTest/ as lines starting with SPRINT1-SEARCH-STAT

# platform SQLite and on-device timings (an emulator or device must be running)
./gradlew :app:connectedDebugAndroidTest
adb logcat -d -s SPRINT1-PROBE:I SPRINT1-TIMING:I
```

The API 24 emulator was created with
`avdmanager create avd -n w3a_api24 -k "system-images;android-24;default;arm64-v8a" -d pixel_2` after
`sdkmanager "system-images;android-24;default;arm64-v8a"`.
