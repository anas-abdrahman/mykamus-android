# Sprint 2 report: the first change to the app's search

Task status words: **COMPLETED**, **PARTIALLY COMPLETED**, **NOT STARTED**, **BLOCKED**. Component labels are
defined in [README.md](README.md).

## 1. Executive summary

Sprint 2 had no written brief; its scope came from "Recommended next sprint" in
[SPRINT_1_REPORT.md](SPRINT_1_REPORT.md). It is the **first sprint that changes what the app does**, in one
narrow way: an Arabic query that finds nothing is now retried on its plain spelling and then on its folded
spelling. Everything that found rows before returns exactly the same rows in the same order.

Results:

1. **Vocalized Arabic input now works** (0 of 300 probes found before, 296 now) and so does a **hamza typed on the
   first letter** (1 of 300 before, 252 now; 0 of 30 versus 29 of 30 in a second, separate test). Autocomplete
   understands vocalized input too.
2. **The current search's rules are worth keeping.** Probes typed with the definite article, plural endings or
   the first-letter swap are found 79% to 99% of the time by today's search and about 0% by a normalized-key
   prototype. Replacing the rules by a normalized key would be a large regression, so the change is additive.
3. **A key file is a speed option, not a recall option**: about 14.5 ms per query on both emulators against about 28 ms
   for the current search, 2.5 MB on disk, built in 0.45 to 0.82 s. **In-memory keys were rejected** (not faster, inconsistent
   timings, extra heap).
4. The remaining gaps are **ranking** problems inside result sets that are not empty (for example ya typed for
   alef maqsura 81%, `ال` forms 79%).

Verification: **150 unit tests** (1 opt-in skipped), **20 instrumented tests on each of two emulators**, debug,
`qa` (R8) and release builds, lint 0 errors and 120 warnings (unchanged), two mutation checks.

## 2. Starting point

- Branch `feature/mykamus-2-sprint2`, created from `feature/mykamus-2-sprint1` (`431a705`). The working tree was
  clean; no stashes.
- Baseline before any change: `:app:testDebugUnitTest --rerun` ran **136 tests, 0 failures** (1 skipped).
- Start 2026-11-29 11:34; end 2026-11-29 11:56. Nothing is committed.

## 3. What was done

| Item | Status |
|---|---|
| **S2-A** Arabic query fallback in the app (search and autocomplete), with golden tests and an end-to-end device test | **COMPLETED** |
| **S2-B** Search lab extended with inflected-form probes and the fallback engine | **COMPLETED** |
| **S2-C** Benchmark of a key file versus in-memory keys versus the current search on API 24 and API 36 emulators | **COMPLETED** (emulators only) |
| Ranking improvement, key file in the app | **NOT STARTED** (candidates for Sprint 3) |
| Malay and English changes (for example apostrophe-insensitive Malay) | **NOT STARTED** |
| Benchmark on real devices | **NOT STARTED** (no real device available) |

## 4. The behavior change, precisely

`KamusSql.queryVariants(text, language)` (new, pure, tested) returns the texts to look up. For Arabic it is up to
three, without duplicates and without empty strings: **as typed**, the **plain** spelling (`ArabicNormalizer`
MINIMAL: harakat, tatweel, invisible characters removed) and the **folded** spelling (SEARCH: alef variants, alef
maqsura, ta marbuta, hamza carriers). `KamusSql.firstNonEmpty` runs them in order and stops at the first one that
returns rows. `DatabaseHelper.getKamusData` (search) and `querySuggestion` (autocomplete) use it.

| Case | Before | Now |
|---|---|---|
| A query that finds rows as typed | those rows | **exactly the same rows, same order** (200 real tokens and 8 queries in 3 languages on a device) |
| Vocalized Arabic (`اَرْسَلَ`) | no result | the rows for the plain spelling |
| Hamza typed on the first letter, entry spelled with a plain alef | no result | found (29 of 30 in a test) |
| Autocomplete for vocalized input | none | suggestions for the plain spelling |
| Malay and English | unchanged | unchanged (never rewritten) |
| The text kept in history, the title "Total searches (n) : ...", the Lucene "Did you mean" | what the user typed | unchanged |
| A query that finds nothing in any spelling | no result | no result, **but up to 3 lookups instead of 1** (about 28 ms each on the emulators, so about three times as long for a miss: derived from the single-query medians, not measured as a whole) |

Not changed: `QueryUtils`, the saraf rules and the setting that switches them, the dictionary database, the Lucene
suggestions, the UI.

## 5. Findings (details in SEARCH_BASELINE.md section 6)

| Finding | Evidence |
|---|---|
| Inflected probes, current search versus normalized-key prototype (300 each): `ال` 78.7% vs 0.7%; `ون` 95.0% vs 0%; `ين` 95.0% vs 0%; `ات` 94.3% vs 0%; `ت` to `ي` swap 99.3% vs 0% | `SearchLabTest` large run (`SPRINT1-SEARCH-STAT affix300`) |
| Fallback: first-letter hamza 0.3% to 84.0%, vocalized 0% to 98.7%, ta-marbuta-for-ha 89.0% to 90.0%; nothing else moves because the fallback only runs on an empty result | same |
| A direct test on the real dictionary: hamza typed on the first letter, 30 entries: 0 found literally, 29 with the fallback | `ArabicQueryVariantsTest` (`SPRINT2-STAT`) |
| Key file: build 823 ms (API 24) and 450 ms (API 36), 2,508 KB, query 14.4 and 14.7 ms; current search 27.9 and 28.7 ms | `SearchOptionsBenchmarkInstrumentedTest` (`SPRINT2-BENCH`) |
| In-memory keys: load 364 and 138 ms, query 14.9 ms (API 24) and 46.5 ms (API 36): inconsistent, no gain over the key file; the heap measurement was unreliable | same |

## 6. Files

**Modified production code (2):**

| File | Change |
|---|---|
| `data/KamusSql.kt` | `queryVariants` and `firstNonEmpty` added (39 lines); `search`, `suggestions` and the escaping are unchanged |
| `data/DatabaseHelper.kt` | `getKamusData` and `querySuggestion` go through `firstNonEmpty` (12 lines changed) |

**Modified tests and docs:** `app/src/test/.../search/SearchLabTest.kt` (affix probes, three-step fallback engine);
docs `README.md`, `ARCHITECTURE.md`, `DATABASE_DESIGN.md`, `REPOSITORY_BASELINE.md`, `SEARCH_BASELINE.md`.

**Created (3):** `app/src/test/.../data/ArabicQueryVariantsTest.kt` (13 tests);
`app/src/androidTest/.../data/DatabaseHelperInstrumentedTest.kt` (5 tests);
`app/src/androidTest/.../data/SearchOptionsBenchmarkInstrumentedTest.kt` (1 test); this report.

No Gradle file, dependency, resource, manifest or asset changed. The original dictionary is unchanged
(SHA-256 `e3f2b38b...`).

## 7. Tests

| Kind | Result |
|---|---|
| Unit tests (JVM) | **150**, 0 failures, 0 errors, 1 skipped (the opt-in large lab run). 136 before, +13 `ArabicQueryVariantsTest`, +1 affix-probe smoke test |
| Instrumented, API 24 emulator (Android 7.0) | **20 tests, 0 failures** (Linguistic database 11, platform SQLite 3, `DatabaseHelper` 5, benchmark 1) |
| Instrumented, API 36 emulator (Android 16) | **20 tests, 0 failures** |
| Mutation check 1 | The fallback loop reduced to the first text only: 3 tests failed (vocalized found, same rows as plain spelling, hamza on the first letter) |
| Mutation check 2 | The typed text moved out of first place and the fallback loop disabled at the same time: 5 tests failed. The source was restored automatically and compared identical to the verified version both times |

## 8. Build results

| Step | Result |
|---|---|
| `:app:testDebugUnitTest --rerun`, `assembleDebug`, `assembleQa` (R8), `assembleRelease`, `assembleDebugAndroidTest` | all succeeded |
| `:app:lintDebug` | 0 errors, 120 warnings (unchanged; none in the changed files) |
| APK sizes | `qa` 10,916,317 B and release (unsigned) 10,904,161 B, the same byte sizes as Sprint 0 and 1 (R8 tasks ran and the files are fresh, so this is the result of the build, not a stale file); debug 22,901,441 B |
| Original dictionary SHA-256 | `e3f2b38b...` (unchanged) |

## 9. Known limitations

- **Emulator data only.** Timings and the benchmark come from emulators on a fast Mac; real phones are slower. In-memory
  timings differed a lot between the two platforms and the heap measurement was unreliable.
- **The change was verified by unit tests on the real dictionary and by instrumented tests of `DatabaseHelper`.** It was
  **not** exercised by typing Arabic in the running UI (`adb` cannot type Arabic) and the R8 `qa` build was not run through the
  search screen after the change.
- The lab probes come from the dictionary itself (not real user queries), Arabic only, first page only; the affix probes are
  synthetic.
- A query that finds nothing costs up to three lookups (section 4). If that matters on slow phones, the fallback can be
  limited to the second step or made asynchronous.
- Ranking inside non-empty result sets is unchanged and remains the main weakness.

## 10. Risks and unresolved questions

1. Real-device latency, especially of the extra lookups for a miss, is UNKNOWN.
2. Whether a key file (for speed or ranking) is worth the extra file and build step is undecided.
3. Malay and English have no normalization at all (for example "bidah" does not find "Bid'Ah"); it needs its own
   normalizer and probes.
4. Dictionary defects still need the owner's decisions (from Sprint 1); content licence and provenance remain UNKNOWN;
   the backup rules must change before a user database ships (from Sprint 0).

## 11. Recommended next sprint (Sprint 3)

1. **Ranking** for non-empty result sets: probes show 79% to 83% on page 1 for several variant types. Start from the lab,
   change one thing at a time, keep a golden comparison against today's order.
2. **Malay and English**: a small normalizer (apostrophes, case) with the same fallback pattern and probes.
3. Decide on the **key file** after a real-device benchmark; if built, it runs after the current rules.
4. Click through the search screen on an emulator and on the `qa` (R8) build with Arabic input (a hardware keyboard or a test
   hook is needed).
5. Continue the older list: mapping tooling after the licence review, `mykamus_user.db` after the backup rules, CI that also
   runs the instrumented tests.

## 12. Reproduce

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew :app:testDebugUnitTest --rerun                       # 150 tests
MYKAMUS_SEARCH_LAB=1 MYKAMUS_SEARCH_LAB_N=300 ./gradlew :app:testDebugUnitTest --tests "*SearchLabTest*"   # about 6 minutes

# with an emulator running (API 24 and/or 36):
./gradlew :app:connectedDebugAndroidTest                       # 20 tests
adb logcat -d -s SPRINT2-BENCH:I SPRINT1-TIMING:I SPRINT1-PROBE:I

./gradlew :app:assembleDebug :app:assembleQa :app:assembleRelease
./gradlew :app:lintDebug
```

## 13. Work intentionally not performed

| Item | Why |
|---|---|
| A normalized key or index in the app | The rules it would replace are valuable (section 5) and recall is already improved without an index |
| Changing `QueryUtils` or the saraf rules | Not needed; the change is additive |
| Ranking changes | A separate, riskier step that needs its own measurements |
| Malay and English normalization | A separate normalizer and probe set |
| Commit, push, merge | Not requested yet |

## 14. Task status

| Task | Status |
|---|---|
| S2-A Arabic query fallback | **COMPLETED** |
| S2-B Lab: inflected probes and the fallback engine | **COMPLETED** |
| S2-C Key file versus in-memory benchmark | **COMPLETED** (emulators) |
| Documentation | **COMPLETED** |
| Ranking, key file, Malay/English | **NOT STARTED** |
