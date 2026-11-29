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
| **E. Normalize the query only** | Run `ArabicNormalizer.MINIMAL` on the Arabic query before today's SQL | A few lines; no new data; fixes vocalized input (measured 0% to 98.7%) | **DONE in Sprint 2**, extended to a three-step fallback (section 6) |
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

## 6. Sprint 2 update: inflected forms, the fallback, and the key-file benchmark

### 6.1 The current rules matter: a normalized key alone would break them

The lab was extended with probes typed with the affixes the current search has rules for (synthetic forms
built on dictionary headwords; 300 per type; hits on page 1):

| Probe type | current search | normalized-key prototype |
|---|---|---|
| definite article `ال` + headword | 236 (78.7%) | 2 (0.7%) |
| headword + `ون` | 285 (95.0%) | 0 |
| headword + `ين` | 285 (95.0%) | 0 |
| headword + `ات` (ta marbuta replaced) | 283 (94.3%) | 0 |
| first-letter swap `ت` to `ي` | 298 (99.3%) | 0 |

The prototype matches by substring only and has none of these rules, so it finds almost nothing. **Replacing
the current rules by a normalized key would be a large regression.** Any new engine has to carry the rules, or
run after them. This is why the next step was made *additive*.

### 6.2 The fallback now in the app

`KamusSql.queryVariants` gives, for an Arabic query, up to three texts in order: **as typed**, then with harakat,
tatweel and invisible characters removed (MINIMAL), then folded (SEARCH: alef with hamza to plain alef, alef
maqsura to ya, ta marbuta to ha, hamza carriers). `DatabaseHelper` (search and autocomplete) uses the first
text that finds anything. **A later text is only tried when every earlier one found nothing**, so a query that
finds rows today returns exactly the same rows in the same order (tested on 200 real headword tokens, and on
a device for 8 queries in three languages). Malay and English are never rewritten.

Measured with the search lab (300 probes per type, hits on page 1):

| Probe type | before Sprint 2 | with the fallback |
|---|---|---|
| with harakat | 0 (0%) | 296 (98.7%) |
| hamza typed on the first letter | 1 (0.3%) | **252 (84.0%)** |
| ta marbuta typed for ha | 267 (89.0%) | 270 (90.0%) |
| all other base types and all affix types | unchanged | unchanged (a result existed, so no fallback ran) |

A separate unit test on the real dictionary: 30 entries spelled with a plain alef, typed with a hamza on the
first letter: **0 found before, 29 found now**.

What the fallback does **not** fix: queries that already return rows, but where the wanted entry is not on the
first page (ya typed for alef maqsura 81.0%, hamza omitted 82.7%, `ال` forms 78.7%). That is a **ranking**
problem, not an empty-result problem.

### 6.3 Benchmark: key file versus in-memory keys versus the current search

`SearchOptionsBenchmarkInstrumentedTest`, 10 Arabic queries, median of 5 runs each, on the two emulators
(indicative only; not real phones):

| | API 24 (SQLite 3.9.2) | API 36 (SQLite 3.44.3) |
|---|---|---|
| Current search (real SQL), average per query | 27.9 ms | 28.7 ms |
| **A, key file**: one-time build (read, normalize, insert 79,016 rows) | 823 ms | 450 ms |
| A, size on disk | 2,508 KB | 2,508 KB |
| **A, query** (`LIKE` with ranking on the key file) | **14.4 ms** | **14.7 ms** |
| **B, in-memory keys**: load from the key file | 364 ms | 138 ms |
| B, query (scan in Kotlin) | 14.9 ms | **46.5 ms** |
| B, heap growth | not reliable (the measurement went negative on API 24) | about 4 MB |
| Normalize all rows once (read + normalize), from the other test | 297 + 301 ms | 95 + 265 ms |

Reading: **A is consistent (about 14.5 ms, half of the current search, on both)**; B is not faster than A and
its timing varies a lot between the two platforms (14.9 vs 46.5 ms), so it adds memory and uncertainty for no
gain. A key file costs 2.5 MB and a first-run build under a second on these emulators.

### 6.4 Decisions this supports (PROPOSED)

1. Keep the current rules and extend by fallback (done: three steps). No new index is needed for recall.
2. Do **not** build an in-memory key array (option B).
3. A key file (option A) is worthwhile only if speed or ranking is wanted: it halves latency on the emulators,
   but it must run **after** the current rules, never instead of them. It is a Sprint 3 candidate together
   with a ranking improvement.
4. The remaining gaps are about ranking inside non-empty result sets.

Limits: the same as in section 3 (probes derived from the dictionary, Arabic only, emulator data). The affix
probes are synthetic. Real-device timings are still UNKNOWN.

## 7. Sprint 3 update: ranking, apostrophes and the first UI tests

### 7.1 Is ranking the problem? (rank diagnosis of the search before the fallback)

`SearchLabTest.rankDiagnosisForTheSearchBaselineReport` runs the current search without the page limit and records
where the target lands (150 probes per type, opt-in with `MYKAMUS_SEARCH_LAB=1`):

| Probe type | empty result | on page 1 | rank 31 to 60 | rank 61 to 150 | later | not matched at all |
|---|---|---|---|---|---|---|
| plain | 0 | 150 | 0 | 0 | 0 | 0 |
| with harakat | 150 | 0 | 0 | 0 | 0 | 0 |
| hamza typed on the first letter | 131 | 0 | 0 | 0 | 0 | 19 |
| ha for ta marbuta | 10 | 132 | 1 | 0 | 0 | 7 |
| hamza omitted | 5 | 128 | 3 | 3 | 1 | 10 |
| ya for alef maqsura | 2 | 127 | 8 | 5 | 2 | 6 |
| ta marbuta for ha | 1 | 133 | 3 | 0 | 0 | 13 |
| `ال` + headword | 12 | 125 | 2 | 1 | 0 | 10 |
| headword + `ون` / `ين` / `ات` | 0 | 146 / 146 / 147 | 1 / 1 / 1 | 0 | 0 | 3 / 3 / 2 |
| first-letter swap | 0 | 150 | 0 | 0 | 0 | 0 |

Of the probes that return something but miss page 1, **54 are not matched at all and only 32 are ranked on page 2 or
later**. Better ranking could therefore recover at most about a third of those misses, and a page of 50 instead of 30
would recover very few. **No ranking change was made**: the larger gain is in matching (the empty results are handled by
the fallbacks), not in order.

### 7.2 Apostrophes in Malay and English

The dictionary writes the apostrophe in several ways inside the same language (`DICTIONARY_DATA_QUALITY.md`): Malay
uses `'` in 16 rows, a grave accent in 37 and a curly `’` in 12; English uses a grave accent in **668 rows**
("One`S", "Gentlemen`S Agreement") and a curly one in 1. A keyboard types `'`, so "gentlemen's agreement",
"bidah" and "mi'raj" found nothing.

`KamusSql.searchAttempts` now returns, for Malay and English, the search as typed first and, only if that finds nothing,
the same search with apostrophe-like characters removed from the query and from the column
(`KamusSql.searchIgnoringApostrophes`, a nested `REPLACE` over the three forms the data contains; a unit test fails if
another form ever appears). Queries that find rows are unchanged.

| Query | before | now |
|---|---|---|
| English `gentlemen's agreement` | no result | "Gentlemen`S Agreement" (id 301) |
| Malay `bidah` | no result | "Bid'Ah, ..." (id 16346); shown on the real UI of an R8 build on API 24 |
| Malay `mi'raj` | no result | "Mi’Raj" (id 5766) |

Cost on the emulators (median of 5, data layer only): a search that finds rows as typed is unchanged (English `water`
23.8 ms, Arabic `كتاب` 36.1 ms on API 36). The apostrophe attempt costs about 75 to 95 ms, so a **miss in English or Malay
now takes about 70 to 95 ms** (about 20 ms before), and an Arabic miss stays about 19 ms. Emulator figures:

| | API 24 | API 36 |
|---|---|---|
| Arabic, vocalized (fallback hit) | 78.9 ms | 78.3 ms |
| Arabic, miss (3 attempts) | 17.3 ms | 19.2 ms |
| English, apostrophe fallback hit | 71.4 ms | 74.5 ms |
| English, miss (2 attempts) | 78.2 ms | 86.2 ms |
| Malay, apostrophe fallback hit | 93.9 ms | 96.7 ms |
| Malay, miss (2 attempts) | 91.6 ms | 85.3 ms |

The first version removed seven forms from the column and cost about 110 to 130 ms; limiting it to the three forms
that exist roughly halved that.

### 7.3 UI tests and what they found

`app/src/androidTest/.../ui/SearchScreenSmokeTest.kt` (7 tests, Espresso, real touch and key events): English search,
Arabic vocalized search, no-result page, tapping the star saves and removes a bookmark, tapping a result opens the
details and Back returns, the result title survives the details screen, and a late autocomplete list does not cover the
results. On the API 36 emulator the 7 tests passed in 4 runs before the retry helper described below, and then in 6 consecutive runs with it. The full
suite of 29 passed once on API 36 (before the retry helper) and failed once there (1 of 29, the flake described below, again before the helper); after
the helper, the full suite of 29 passed on the API 24 emulator. The helper only touches the UI test file, and the 22 other tests were not run again
on API 36 after it.

They found, and this sprint fixed, three bugs that no other test could see:

1. **The app did not launch on Android 7.0 (API 24, the minimum).** The splash icon used a percentage inset that
   Android 7.0 cannot load, so the theme failed and the app crashed at start (`FATAL EXCEPTION`, `splash_logo`).
   It dates from the Phase 3 splash screen. Fix: a plain drawable for API 24 and 25 and the inset version for API 26+.
2. **Every search ran twice.** The keyboard's search button arrives as a key down and a key up, and the search bar searched
   on both (since the original 2018 code), flashing "Searching" twice. Sprint 3 first changed it to search on the key down only;
   the integration review then showed that this lost the search whenever the keyboard swallowed the DOWN (see
   [SPRINT_3_INTEGRATION_REVIEW.md](SPRINT_3_INTEGRATION_REVIEW.md)). It now searches once per press, on whichever of the
   press's DOWN and UP arrives first.
3. **A late autocomplete list popped up over the results.** If search was pressed within 400 ms of the last keystroke (a
   pasted text, a fast typist), the pending autocomplete lookup still completed afterwards and its list covered the result
   rows. Submitting a search now drops it.

Testing notes: an ad's WebView can block the main thread for seconds on an emulator, so the tests start the activity with
the debug-only extra `consent_debug=no_ads` (`AdConsent.NO_ADS`, ignored by release builds). In about 48 searches the key
press did not start a search twice (a screenshot showed the text typed and no search). Cause found in the integration review:
the key-down-only change above. The retry in the test helper was removed.
