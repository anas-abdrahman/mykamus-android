# MyKamus architecture documentation

Written during **Sprint 0 (foundation)** of MyKamus 2.0, on branch `feature/mykamus-2-foundation`
(based on `refactor/phase6-saved-screens`, commit `4c46295`). These documents describe the code as it is,
the decisions that were approved, and the design of what is still to come. They are kept deliberately
honest about the difference.

## Status labels

Every component, table and rule in these documents carries one of these labels.

| Label | Meaning |
|---|---|
| **EXISTING** | Was in the repository before Sprint 0 and has been verified against the current code. |
| **IMPLEMENTED (tested)** | Added in Sprint 0; covered by unit tests that were run (see `SPRINT_0_REPORT.md`). |
| **IMPLEMENTED (not tested)** | Added in Sprint 0 and compiled in every build type, but not exercised by any test (it needs the Android framework, and the project has no instrumented tests yet). |
| **PROPOSED** | Designed and recorded here (often in an ADR); no code exists. |
| **FUTURE** | Out of scope for Sprint 0; not designed beyond a mention. |

No document claims that a linguistic engine (sarf, nahwu, i'rab, word intelligence, text analyzer, AI
assistant) exists. None does. Sprint 0 delivers the foundation they will be built on.

## Documents

| Document | What it is |
|---|---|
| [REPOSITORY_BASELINE.md](REPOSITORY_BASELINE.md) | Verified state of the repository at the start of Sprint 0, build/test baseline, differences from the earlier audit. |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Current architecture, target architecture (modular monolith) and the status of every component. |
| [DATABASE_DESIGN.md](DATABASE_DESIGN.md) | The three databases: the original dictionary, the new linguistic database (implemented) and the future user database (design only). |
| [MODULE_BOUNDARIES.md](MODULE_BOUNDARIES.md) | Packages, the dependency rules and which of them are enforced by tests. |
| [ADR/](ADR) | The ten approved architecture decisions (ADR-001 to ADR-010). |
| [SPRINT_0_REPORT.md](SPRINT_0_REPORT.md) | What Sprint 0 did, what it did not, the results and the next sprint. |
| [SEARCH_BASELINE.md](SEARCH_BASELINE.md) | Sprint 1: platform SQLite capabilities (no FTS5), on-device search timings, current search versus a normalized key. |
| [DICTIONARY_DATA_QUALITY.md](DICTIONARY_DATA_QUALITY.md) | Sprint 1: read-only data-quality report of the dictionary, with ids. |
| [SPRINT_1_REPORT.md](SPRINT_1_REPORT.md) | What Sprint 1 did, what it did not, the results and the next sprint. |
| [SPRINT_2_REPORT.md](SPRINT_2_REPORT.md) | What Sprint 2 did (the first change to the app's search), the results and the next sprint. |
| [SPRINT_3_REPORT.md](SPRINT_3_REPORT.md) | What Sprint 3 did (the first UI tests, an API 24 launch crash, apostrophe search), the results and the next sprint. |
| [SPRINT_3_INTEGRATION_REVIEW.md](SPRINT_3_INTEGRATION_REVIEW.md) | Git branch audit of sprints 0 to 3, the cause and fix of the Enter key that sometimes did nothing, the UI test plan, regression risks and the order for the pull requests. |

## Reading order

1. `REPOSITORY_BASELINE.md`, to know what exists.
2. `ARCHITECTURE.md` and the ADRs, to know where it is going.
3. `DATABASE_DESIGN.md`, before touching any data.
4. `MODULE_BOUNDARIES.md`, before adding a package.

## Build and test

Use the Android Studio JDK. From the repository root:

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew :app:testDebugUnitTest          # all JVM unit tests
./gradlew :app:testDebugUnitTest --rerun  # force the tests to execute even if Gradle thinks nothing changed
./gradlew :app:assembleDebug :app:assembleQa :app:assembleRelease
./gradlew :app:lintDebug                  # run on its own, not in the same invocation as assembleQa

# Instrumented tests, including the UI tests (need a running emulator or device)
./gradlew :app:connectedDebugAndroidTest

# Lighter on memory: build once, stop Gradle, then run the tests with adb
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest && ./gradlew --stop
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.mynasmah.mykamus.test/androidx.test.runner.AndroidJUnitRunner
```

On a Mac with 16 GB, an emulator and a running Gradle daemon together can starve the machine; the emulator may then be
killed or the UI tests may time out.
