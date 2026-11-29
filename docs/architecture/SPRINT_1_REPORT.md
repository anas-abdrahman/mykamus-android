# Sprint 1 report: verify and measure

Status words used for tasks: **COMPLETED**, **PARTIALLY COMPLETED**, **NOT STARTED**, **BLOCKED**. Component
labels are defined in [README.md](README.md).

## 1. Executive summary

Sprint 1 had no written brief; its scope was chosen from "Recommended next sprint" in
[SPRINT_0_REPORT.md](SPRINT_0_REPORT.md), taking the items that need no decision from the owner and change
no application behavior: verify the Sprint 0 Android code on devices, measure the search, and report on
the dictionary's data quality.

Main results:

1. **FTS5 is not available in Android's SQLite**, on the minSdk emulator (API 24, SQLite 3.9.2) nor on the
   target emulator (API 36, SQLite 3.44.3). The "FTS5 as the next search engine" idea is out unless a SQLite
   build is bundled. This corrects an open question left by Sprint 0.
2. **The Sprint 0 Android binding works on devices.** 11 instrumented tests of the linguistic database (creation,
   foreign keys, transactions, constraints, reopening, refusing a newer database, the repository end to end)
   pass on both emulators; so do 3 platform probes.
3. **The current Arabic search fails completely on vocalized input** (0 of 300 probes) and almost completely
   when a hamza is typed on the first letter (1 of 300). Normalizing only the query (a few lines) fixes the
   first (0% to 98.7%). A normalized-key prototype reaches 85% to 97% on every variant type and loses **no**
   entry the current search finds (0 of 2,100 recall losses; small ranking differences remain).
4. **Normalizing the whole dictionary on a device takes a few hundred milliseconds** on the emulators, so a
   one-time key build on first run is plausible.
5. **The dictionary's defects are listed by id** (`DICTIONARY_DATA_QUALITY.md`), read-only, with a script
   that reproduces the report.

Nothing in the app's behavior changed. Verification: **136 unit tests** (1 skipped: the opt-in large lab run), **14 instrumented tests
on each of two emulators**, debug/`qa`/release builds, lint 0 errors, 120 warnings (unchanged).

## 2. Starting point

- Branch `feature/mykamus-2-sprint1`, created from `feature/mykamus-2-foundation` (`b6e5f58`, Sprint 0,
  pushed). The working tree was clean; no stashes.
- Baseline before any change: `:app:testDebugUnitTest --rerun` ran **130 tests, 0 failures**.
- Start 2026-11-29 10:27; end 2026-11-29 11:23. Nothing is committed.

## 3. What was done

| Item | Status |
|---|---|
| **S1-A** Instrumented tests for the Android binding, run on API 24 and API 36 emulators; platform SQLite probe | **COMPLETED** |
| **S1-B** Search lab: current search versus a normalized key, with probes from the dictionary; on-device timings | **COMPLETED** (Arabic only; see limits) |
| **S1-C** Read-only dictionary data-quality report with a reproducible script | **COMPLETED** |
| Using the normalizer in the real search | **NOT STARTED** by design (a behavior change; the recommended next step) |
| FTS5 | **BLOCKED** by the platform (not available), see section 4 |
| Mapping tooling, user database, CI, UI tests | **NOT STARTED** (not in this sprint's scope) |

## 4. Key findings (details in SEARCH_BASELINE.md)

| Finding | Evidence |
|---|---|
| FTS5 and its trigram tokenizer: not available on API 24 (3.9.2) and API 36 (3.44.3); FTS4 available; JSON1 only on API 36 | `PlatformSqliteInstrumentedTest.reportSqliteVersionAndOptionalFeatures`, logcat `SPRINT1-PROBE` |
| The app's search SQL gives identical result counts on both platforms; 17 to 48 ms median on the emulators (indicative) | `PlatformSqliteInstrumentedTest.theBundledDictionary...` |
| Reading and normalizing all 79,016 rows x 2 columns: 303 + 307 ms (API 24), 198 + 664 ms (API 36) | `...normalizingTheWholeDictionary...` |
| Current search, hit on page 1, 300 probes per type: plain 98.7%, **vocalized 0%**, no-hamza 82.7%, **first-letter hamza 0.3%**, ha-for-ta-marbuta 91.7%, ya-for-maqsura 81.0%, ta-marbuta-for-ha 89.0% | `SearchLabTest` large run |
| Query-only normalization: vocalized 98.7%, everything else unchanged | same |
| Prototype: 97.3% (plain), 97.3% (vocalized), 95.3% (no-hamza), 96.3% (first-letter hamza), 96.7% (ha-for-ta-marbuta), 85.3% (ya-for-maqsura), 95.0% (ta-marbuta-for-ha); matches the target for all 2,100 probes; 0 recall losses; ranking differences up to 10 of 300 | same |
| Dictionary defects: 45 duplicate rows, 2 `#REF!`, 2 empty headwords, 2 soft hyphens, 491 more same-meaning groups, 2,868 headwords without harakat | `DICTIONARY_DATA_QUALITY.md` |

## 5. Files

**Modified (7):**

| File | Change |
|---|---|
| `gradle/libs.versions.toml` | Three test-only libraries: `androidx.test` ext-junit 1.3.0, runner 1.7.0, core 1.7.0 (latest stable) |
| `app/build.gradle.kts` | `testInstrumentationRunner` and three `androidTestImplementation` lines. No change to production dependencies, signing or build types |
| `docs/architecture/README.md`, `ARCHITECTURE.md`, `DATABASE_DESIGN.md`, `REPOSITORY_BASELINE.md`, `SPRINT_0_REPORT.md` | Corrected where Sprint 1 answered an open question (FTS5, the Android binding) and linked the new documents |

**Created (8):**

| File | Purpose |
|---|---|
| `app/src/androidTest/.../data/linguistic/LinguisticDatabaseInstrumentedTest.kt` | 11 tests of the Android binding on a device |
| `app/src/androidTest/.../data/PlatformSqliteInstrumentedTest.kt` | SQLite version/features, the app's search SQL on the platform, normalization throughput |
| `app/src/test/.../search/NormalizedSearchPrototype.kt` | Measurement prototype (test sources only, not shipped) |
| `app/src/test/.../search/SearchLabTest.kt` | The search lab (5 always-on tests, 1 opt-in large run) |
| `tools/dictionary_quality_report.py` | Read-only report generator |
| `docs/architecture/SEARCH_BASELINE.md`, `DICTIONARY_DATA_QUALITY.md`, `SPRINT_1_REPORT.md` | Documentation |

No production source file was touched. The original dictionary is unchanged (SHA-256 recorded below).

## 6. Tests

| Kind | Result |
|---|---|
| Unit tests (JVM) | **136**: the 130 existing, plus 6 in `SearchLabTest` (5 always-on; the large run is skipped unless `MYKAMUS_SEARCH_LAB=1`). 0 failures, 0 errors |
| Instrumented, API 24 emulator (Android 7.0) | **14 tests, 0 failures** |
| Instrumented, API 36 emulator (Android 16) | **14 tests, 0 failures** |
| Mutation check | Stopping the removal of harakat in the normalizer made 17 unit tests fail (7 normalizer, 3 dictionary, 5 repository, 2 search lab); the source was restored and compared identical to HEAD |

## 7. Build results

| Step | Result |
|---|---|
| `:app:testDebugUnitTest --rerun` | 136 tests, 0 failures |
| `:app:assembleDebug`, `:app:assembleQa` (R8), `:app:assembleRelease` | all three succeeded |
| `:app:lintDebug` | 0 errors, 120 warnings (unchanged) |
| APK sizes | `qa` 10,916,317 B and release (unsigned) 10,904,161 B, **identical to Sprint 0**; debug 22,853,549 B (24,554,693 B at Sprint 0; not investigated, debug only) |
| Original dictionary SHA-256 | `e3f2b38b…` (unchanged) |

## 8. Changes outside the repository (disclosure)

To test on the minimum supported version, the Android SDK on this Mac received **one extra system image**
(`system-images;android-24;default;arm64-v8a`, installed with `sdkmanager`) and **one new AVD**
(`w3a_api24`, in `~/.android/avd`). Nothing else outside the repository was changed. Both emulators were
shut down after use.

## 8.1 Problems found along the way

1. **An endless loop in my own test code.** `SearchLabTest.probes()` could loop forever when no probe could be
   derived. The mutation check exposed it (the run hung). The loop is now bounded to one pass of attempts, and
   the check was repeated: it finishes in about 17 seconds and fails the expected tests.
2. **A source file was left mutated for a while.** The first mutation run was moved to the background by the tool's
   time limit and was cut off before it restored `ArabicNormalizer.kt`. The file was restored with
   `git checkout` and verified identical to HEAD and to the pre-mutation backup before anything was
   committed; the final mutation run restores the file automatically.
3. **The documented lab numbers changed slightly after the loop fix** (the sampling of the rarer probe types
   differs by a few entries). The documents were updated to the final code's numbers; no conclusion changed.

## 9. Known limitations

- **Emulator data, not real devices.** Timings are from emulators on a fast Mac; real phones are slower.
  FTS5's absence was seen on two emulators only.
- The search lab uses **headword-derived probes**, not real user queries, and covers **Arabic only**, first
  page only. It does not test the current search's inflection rules (plural, mudhari swap, `checkSaraf`),
  which the prototype lacks. The "prototype" ranking is deliberately simple.
- The instrumented tests need a running emulator and are **not run by any automation** (no CI exists).
- The normalizer is still **not used by the app**.

## 10. Risks and unresolved questions

1. Whether a normalized-key search should be a **file (A)** or **in memory (B)** depends on first-run build time,
   disk and RAM on real phones. UNKNOWN; needs a benchmark on real devices.
2. FTS5 would need a bundled SQLite; whether that is acceptable (size, maintenance) is the owner's decision.
3. Inflected-input probes are needed before the current rules can be replaced.
4. Dictionary defects need decisions (which duplicate to keep, correct values for `#REF!` rows) and a
   source that is not in the repository.
5. Dictionary content provenance and licence remain UNKNOWN (from Sprint 0).
6. The backup rules must change before a user database ships (from Sprint 0).

## 11. Recommended next sprint (Sprint 2)

1. **Option E in the app:** normalize the Arabic query with `ArabicNormalizer.MINIMAL` before the existing SQL,
   with a golden test, since it measurably fixes vocalized input and changes nothing else.
2. Add **inflected and Malay/English probes** to the search lab; tune the prototype ranking.
3. **Benchmark options A and B on real devices** (the requirements are in `DATABASE_DESIGN.md` section 5);
   decide and implement behind a switch.
4. Decide on the duplicates and `#REF!` rows with the owner; design the overlay.
5. Continue with the Sprint 0 list: mapping tooling (after the licence review), the user database and
   migration (after the backup rules), CI that also runs the instrumented tests on an emulator.

## 12. Reproduce

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew :app:testDebugUnitTest --rerun
MYKAMUS_SEARCH_LAB=1 MYKAMUS_SEARCH_LAB_N=300 ./gradlew :app:testDebugUnitTest --tests "*SearchLabTest*"

# emulator running (API 24 and/or API 36):
./gradlew :app:connectedDebugAndroidTest
adb logcat -d -s SPRINT1-PROBE:I SPRINT1-TIMING:I

python3 tools/dictionary_quality_report.py > report.md
./gradlew :app:assembleDebug :app:assembleQa :app:assembleRelease
./gradlew :app:lintDebug
```

## 13. Work intentionally not performed

| Item | Why |
|---|---|
| Using the normalizer or a normalized key in the real search | A behavior change; the data to choose the design (device benchmark) does not exist yet |
| Bundling SQLite with FTS5 | A size and maintenance decision for the owner; not needed to take the first step |
| Fixing or hiding dictionary rows | The original is never modified (ADR-003); defects need the owner's decisions |
| A CI workflow | Cannot be verified without pushing; the token's `workflow` scope is unknown |
| Commit, push, merge | Not requested |

## 14. Task status

| Task | Status |
|---|---|
| S1-A Android binding on devices | **COMPLETED** |
| S1-B Search lab and platform measurements | **COMPLETED** (limits in section 9) |
| S1-C Data-quality report | **COMPLETED** |
| Documentation | **COMPLETED** |
| Integration into the app's search | **NOT STARTED** (by design) |
