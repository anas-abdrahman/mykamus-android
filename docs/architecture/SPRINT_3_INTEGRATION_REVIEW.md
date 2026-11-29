# Sprint 3 integration review: git structure, the Enter key, UI test plan

Task status words: **COMPLETED**, **PARTIALLY COMPLETED**, **NOT STARTED**, **BLOCKED**. Component labels are defined in
[README.md](README.md). Review done on 2026-11-29 (about 13:20 to 13:55); the review itself changed no git history. The owner approved its result the same day, and after the final QA of
section 13 the fix and these documents were committed as two commits on top of `8719a35` (nothing merged, rebased, amended or force-pushed).

## 1. Executive summary

1. **The branches are in good order.** Sprint 0 to Sprint 3 form one straight line, each branch is the previous one plus exactly one commit,
   all four are on GitHub and identical to the local ones, the working tree was clean, and there are no stashes. There is no missing dependency
   and no duplicated change between the four pull requests, provided each one is opened against the previous sprint branch.
2. **Two statements in the review request did not match the repository** (details in section 2.4): Sprint 0 is committed (`b6e5f58`, 31 new files,
   3,430 lines), and Sprint 3 was already committed and pushed (`8719a35`) at the earlier request "commit dan buat PR sprint 3".
3. **The bigger structural fact is below Sprint 0:** `main` has received nothing of the 2026 work. Eleven branches are stacked on top of it
   (phases 1 to 6, sprints 0 to 3). That is where the integration risk is (section 2.5, section 9).
4. **The Enter key that sometimes did nothing was a bug introduced by Sprint 3 itself, now found and fixed.** Sprint 3 changed the search bar to
   search only on the key DOWN. When the keyboard swallows the DOWN (Gboard does so while it is still starting, right after the search bar is
   tapped), the search bar receives only the UP, and the search silently did not start. Reproduced at 10 of 80 presses on the API 36 emulator,
   0 of 80 after the fix. The retry in the UI test helper hid this and has been removed. The fix is not a retry: one press now searches once,
   on whichever of its DOWN and UP arrives first.
5. **Verification:** 175 unit tests, 36 instrumented tests (three full runs on API 36, two on API 24), all passing; debug, `qa` (R8), release and test
   builds succeed; lint 0 errors and 120 warnings (unchanged); the original dictionary is byte-identical in all commits; Sprints 0 to 3 added no secret.
6. **Final QA before the commit (section 13)** passed on API 24 and API 36: unit tests, 36 instrumented tests twice on each, all builds, lint, the dictionary hash (also
   inside each APK), and a smoke test of the installed R8 `qa` build (intro, home, autocomplete, keyboard search key, keyboard action button, Arabic input, and 60
   Enter presses with none lost on each emulator). The fix and the documentation were then committed as two separate commits on `feature/mykamus-2-sprint3` (section 9.3, section 10).

## 2. Git branch structure

### 2.1 Current state

| Item | Value |
|---|---|
| Current branch | `feature/mykamus-2-sprint3` |
| HEAD | `8719a35feef7e517942c44e23b7ce4c96d63cad9` (`feat: sprint 3: first UI tests, Android 7.0 launch fix, apostrophe-insensitive Malay/English search`) |
| Remote | `origin` = `git@github.com:anas-abdrahman/mykamus-android.git` |
| Working trees | one (`/Users/anas/Work/MyNasmah/mykamus-android`); the other branches have none |
| Stashes | none |
| Tree at the start of the review | clean (no modified, no untracked files) |

### 2.2 The line of branches

```
a0f5b56  main, origin/main            (README commits; nothing of the 2026 work)
  └ 4f9efe4  chore/upgrade-2026          phase 1: toolchain and dependencies
      └ 606b493  perf/phase2-data-layer      phase 2
          └ c9480c8  feat/phase3-ui              phase 3: Material 3, dark mode, splash screen
              └ 0470dad  chore/phase4-release-prep   phase 4: R8, ad consent, version 7.0
                  └ 1dc3539  (no branch tip)             phase 5, commit 1: Hilt and ViewModels
                      └ 4b00e7e  refactor/phase5-architecture   phase 5, commit 2
                          └ 4c46295  refactor/phase6-saved-screens  phase 6
                              └ b6e5f58  feature/mykamus-2-foundation   SPRINT 0
                                  └ 431a705  feature/mykamus-2-sprint1      SPRINT 1
                                      └ 34f957e  feature/mykamus-2-sprint2      SPRINT 2
                                          └ 8719a35  feature/mykamus-2-sprint3      SPRINT 3  <- HEAD
```

`git merge-base --is-ancestor` confirmed each sprint branch is an ancestor of the next. `git log previous..next` shows exactly one commit per
sprint branch, so a pull request against the previous branch contains that sprint only.

### 2.3 Per sprint

| Sprint | Branch | Commit | On GitHub | Files in its own commit | Working tree |
|---|---|---|---|---|---|
| 0 | `feature/mykamus-2-foundation` | `b6e5f58` | yes, same hash | 31 added, 3,430 lines, 0 modified | committed; no separate tree |
| 1 | `feature/mykamus-2-sprint1` | `431a705` | yes, same hash | 15 (8 added, 7 modified) | committed |
| 2 | `feature/mykamus-2-sprint2` | `34f957e` | yes, same hash | 12 (4 added, 8 modified) | committed |
| 3 | `feature/mykamus-2-sprint3` | `8719a35` | yes, same hash | 24 (4 added, 20 modified) | committed; **the follow-up of this review is two further commits on top (sections 9.3 and 10)** |

### 2.4 Where the review request and the repository differ

| Statement | What the repository shows |
|---|---|
| "Sprint 0 has 31 new files that are not committed" | The 31 files **are** committed: `git show --stat b6e5f58` lists "31 files changed, 3430 insertions(+)", all added. The figure probably comes from the first Sprint 0 report, written before the commit. |
| "before committing Sprint 3" | Sprint 3 was committed as `8719a35` and pushed after the request "commit dan buat PR sprint 3". Its pull request had to be opened by hand (no `gh` here), so whether it exists on GitHub is not something this review could check. |

### 2.5 Dependencies between the sprints (evidence by file references)

| Dependency | Evidence | Consequence |
|---|---|---|
| Sprint 1 needs Sprint 0 | Its device test uses `LinguisticDatabaseHelper`, `SqlLinguisticRepository`, `LinguisticSchema`, `AndroidSqlDatabase` (Sprint 0 classes); `SearchLabTest`, `NormalizedSearchPrototype`, `PlatformSqliteInstrumentedTest` use `ArabicNormalizer` (Sprint 0). It also edits five documents that exist only since Sprint 0. None of these classes exists at `4c46295` (phase 6). | A Sprint 1 pull request against `refactor/phase6-saved-screens` or `main` would not compile. Base it on `feature/mykamus-2-foundation`. |
| Sprint 2 needs Sprint 0 and 1 | `KamusSql` calls `ArabicNormalizer` (Sprint 0); `SearchLabTest` (Sprint 1) is edited. | Base it on `feature/mykamus-2-sprint1`. |
| Sprint 3 needs Sprint 2 | `DatabaseHelper.getKamusData` loops `KamusSql.searchAttempts`, which extends Sprint 2's `queryVariants`; `ArabicQueryVariantsTest` (Sprint 2) is edited. | Base it on `feature/mykamus-2-sprint2`. |
| Sprint 0 needs phase 6 | It is built on `4c46295`; it adds no file that phase 6 also touches. | Base it on `refactor/phase6-saved-screens`. |
| All of them need phases 1 to 6 | Hilt, the ViewModels, the theme and the splash screen come from those phases. | `main` cannot take any sprint before phases 1 to 6. |

No duplicated change: each sprint's files differ from the previous sprint's tree by that sprint's work only (checked with `git diff --name-status`
between consecutive tips). The documents `ARCHITECTURE.md`, `README.md`, `SEARCH_BASELINE.md` are edited by several sprints, which is expected and
conflict-free as long as the order is kept.

## 3. Status of each sprint

| Sprint | What it delivered | Status | Open items |
|---|---|---|---|
| 0 | Linguistic database (library only), `ArabicNormalizer`, repository, architecture docs | **COMPLETED** | The linguistic database is provided by Hilt but **nothing in the running app uses it** (no class outside `data/linguistic`, `di` and `domain` references it), so it creates no file and has no runtime effect yet. |
| 1 | Device tests, search lab, data-quality report | **COMPLETED** | Owner decisions on duplicates and `#REF!` rows. |
| 2 | Arabic fallback (typed, plain, folded) | **COMPLETED** | A miss costs up to three lookups. |
| 3 | UI tests, API 24 launch fix, apostrophe search, double-search and late-list fixes | **COMPLETED** with the follow-up commits of section 9.3 (commit `8719a35` alone contains the lost-search bug) | Its key-down-only change introduced the lost-search bug (section 4). |

## 4. The Enter key that sometimes did nothing

### 4.1 What was known

Sprint 3's report said the search key press did not start a search in about 2 of 48 UI searches, "cause unknown", and the UI test helper pressed
the key again (up to three times). That retry was a workaround and it hid the cause.

### 4.2 Method

1. Read the whole path (section 4.4).
2. Added temporary logging (tag `ENTERDIAG`) to `SearchInputView` (`dispatchKeyEvent`, `onKeyPreIme`, `onKey`), `FloatingSearchView` (search-key lambda,
   `setSearchFocusedInternal` with its callers), `FragmentHome.sendData` and `MainActivity.dispatchKeyEvent` (who has focus).
3. A temporary UI test pressed Enter 80 times after `click` + `replaceText` and 60 times after `click` + `typeText`, **with no retry**, and on a miss
   logged the focus, the keyboard state and took a screenshot.
4. Compared the event trace of the failures with the successes, then reverted all temporary logging and deleted the temporary test.

### 4.3 Findings (API 36 emulator, Google Play image, Gboard)

| Run | Presses | Search did not start |
|---|---|---|
| `click` + `replaceText` + Enter, Sprint 3 code | 80 | **10 (12.5%)** |
| `click` + `typeText` + Enter, Sprint 3 code | 60 | 0 |
| `click` + `replaceText` + Enter, **after the fix** | 80 | **0** |
| Same on API 24 emulator (AOSP keyboard), Sprint 3 code | 80 | 0 |
| Same on API 24 emulator, after the fix | 80 | 0 |

In **all 10** failures the trace was the same:

```
SearchInputView.onKeyPreIme  code=66 action=0 (DOWN)     <- the app's pre-IME hook sees the DOWN
SearchInputView.onKeyPreIme  code=66 action=1 (UP)
MainActivity.dispatchKeyEvent code=66 action=1 (UP)      <- only the UP is dispatched to the activity and the view
SearchInputView.onKey         code=66 action=1           <- Sprint 3 code ignores UP: nothing happens
```

In every success the DOWN is dispatched (`onKey ... action=0`), the search-key lambda runs, `FragmentHome.sendData` runs and focus moves away.
The search bar had focus, window focus and the keyboard in every failure, so this is not a focus problem. The system log at the same moment shows
Gboard activating (`LatinIme.onActivate()`) and `InputBundle.consumeEvent(): Skip consuming an event as keyboard status is 0`: the key DOWN
reached Gboard while it was still starting after the tap on the search bar, and Gboard consumed it.

**Root cause:** a key event that goes through the input method (a hardware keyboard, a Bluetooth or Chromebook keyboard, an injected key) is offered to
the keyboard app first, and the keyboard may consume the DOWN. Sprint 3 had changed `SearchInputView` to search **only on the DOWN** (to stop the
double search of the 2018 code). With the DOWN gone, the lone UP did nothing. The old code, which searched on both, would have searched in this
case. **So this was a regression created by Sprint 3**, and the retry in the UI helper concealed it.

Not reproduced on API 24 (AOSP `LatinIME`): the effect depends on the keyboard app. Real phones mostly run Gboard or Samsung Keyboard; the real-device
rate is unknown.

### 4.4 The keyboard action path, debounce, lifecycle and cancellation (what was checked)

| Question | Answer | Evidence |
|---|---|---|
| Keyboard action handling | The layout sets `imeOptions="actionSearch"`; no `OnEditorActionListener` is set, so the framework turns the keyboard's search button into an Enter DOWN and UP delivered inside the app (`TextView.onEditorAction`, AOSP behavior, not re-read in this session). That path does not pass through the keyboard app's key handling and is not affected. | New UI test `theSearchButtonOfTheSoftKeyboardStartsASearch` calls `performEditorAction` through Espresso's `pressImeActionButton()`: passes. |
| Debounce and pending autocomplete | Not involved in the failure: in all 10 failures `FloatingSearchView`'s search-key lambda never ran, so `sendData` and `HomeViewModel.onSearchSubmitted` were never reached. They matter for the *other* Sprint 3 bug (late list), which has its own tests. | Traces; `HomeViewModelTest` (2 tests); UI test `aLateAutocompleteListDoesNotCoverTheResults`. |
| Lifecycle and coroutine cancellation | The key handler is synchronous on the main thread and uses no coroutine. The autocomplete uses `transformLatest` (typing cancels the pending or running lookup, the lookup result of a cancelled one is dropped) collected under `repeatOnLifecycle(STARTED)`; `onSearchSubmitted` emits an empty query, which clears the list. Reviewed, no defect found. | `HomeViewModel.kt`, `FragmentHome.setupSuggestions`, unit tests. |

### 4.5 The fix

New class `SearchKeyPresses` (`utils/searchView/util/view/`), used by `SearchInputView`'s key listener:

- A press is a DOWN and an UP with the same `downTime`.
- The first event of a press that arrives starts the search; the other event of the same press does not.
- A DOWN repeat (holding the key) does not search again.
- Both events are still consumed.

This covers all the shapes seen: DOWN and UP (keyboard search button, once, not twice), UP only (DOWN swallowed), DOWN only. It is not a retry: nothing is pressed
or searched again. The temporary instrument was a loop of real key presses; the result after the fix is the 0 of 80 above.

### 4.6 Regression tests

| Test | Level | What it proves |
|---|---|---|
| `SearchKeyPressesTest` (8 tests) | JVM | the rule: normal press once, lost DOWN once, lost UP once, two presses twice, a lone press after a normal one, key held once, same-time injectors, other actions never |
| `SearchInputViewKeyInstrumentedTest` (5 tests) | device | the real `SearchInputView` with synthetic key events in each shape; events consumed |
| `SearchScreenSmokeTest.anEnterWhoseKeyDownWasSwallowedByTheKeyboardStillSearches` | device, whole screen | replays the failure's event stream (UP only) at the activity |
| `SearchScreenSmokeTest.theSearchButtonOfTheSoftKeyboardStartsASearch` | device, whole screen | the keyboard-button path |
| `SearchScreenSmokeTest.search()` helper | | the retry was removed: Enter is pressed once |

**Mutation check:** with `SearchInputView` put back to the committed Sprint 3 code (APKs built from it), exactly three of the new tests failed
(`anUpWhoseDownWasLostStillSearches`, `twoPressesSearchTwice`, `anEnterWhoseKeyDownWasSwallowed...`), and all seven passed on the fixed build.
The source was restored and compared byte-identical (`cmp`).

### 4.7 What is still not known

- Whether a physical keyboard on a real phone loses the DOWN at the same rate. The emulator proves the mechanism, not the real-world frequency.
- Samsung Keyboard, SwiftKey and other keyboard apps were not tried.
- If a keyboard swallowed **both** events, no key event would reach the app; nothing can be done in the app for that.

## 5. UI testing: what exists, the gaps, and a proposal

### 5.1 What exists (9 UI tests, all on API 24 and 36)

Search of English and vocalized Arabic text, the no-result page, the late autocomplete list, the star (bookmark and unbookmark), opening a result
and going back, the search bar text after returning, the keyboard's search button, and the Enter key arriving as an UP only.

### 5.2 Proposal, by area (nothing below is implemented unless marked)

| Area | Proposed tests | Priority | Notes |
|---|---|---|---|
| **Search** | Search on each of the three tabs; a very short query (1 and 2 letters use `LIMIT 10`); an apostrophe query (`gentlemen's agreement`, `bidah`) end to end; a query with leading and trailing spaces; clearing the search with the clear button; rotation during a search keeps text and results | High | Mostly cheap: same helpers as today. Rotation is the first test of the Phase 5 "state survives rotation" claim on a device. |
| **Autocomplete** | A list appears after the pause (400 ms) for typed text; tapping a suggestion searches it and closes the list; typing again replaces the list; Back closes the list without leaving the app; no list after a submitted search (exists) | High | Use `typeText` for English and `InputConnection.setComposingText` for Arabic. |
| **History** | A search appears in History (Drawer > History); tapping a history word searches it on the home screen (the `historyLauncher` result path); clearing history | High | Needs its own cleanup: history is stored in `KAMUS_APP` / `Kamus_History`; a test must restore it like the bookmark test does. |
| **Bookmark** | The Bookmarks screen lists a starred word; unstar from that screen; tap opens details; an empty screen text | High | The star flow on the results already exists; this adds the screen. |
| **Settings** | Theme change (light, dark, system) applies and survives recreation; font size changes the result text; "saraf" switch changes whether `سألت` style queries find results; the privacy options entry | Medium | Preference keys: `theme`, `saraf_enable`, `font_size`, `privacy_options`. Tests must restore the preferences. |
| **Navigation** | Drawer opens, each entry opens its screen, Back returns; tab swipe and tap; Back on the home screen shows the "Really Exit?" dialog; Back with the drawer open closes the drawer first; the first-run intro appears only once | Medium | The intro needs a clean install (use a fresh test package or clear data in `@Before`). |
| **Arabic keyboard input** | See 5.3 | High | The only area where the test method itself needs a decision. |
| **Details** | Details of a result open from search, bookmarks and history; copy/share if present | Medium | Exists once, from search. |
| **Release build** | A smoke subset (launch, search, details) on the R8 `qa` build | Medium | Catches keep-rule gaps in screens, which unit tests cannot. Today `qa` is only built, and smoke-tested by hand on one emulator. |

### 5.3 Arabic keyboard input: options

Espresso's `typeText` cannot type Arabic (it needs key events and Arabic letters have none on the standard key map), and `adb shell input text` has the same limit.
Ranked:

1. **`replaceText`** (exists): proves the data path. Does not exercise the keyboard.
2. **`InputConnection` calls** (`commitText`, `setComposingText`, `finishComposingText`) on the search input's own connection: this is what an Arabic keyboard does, including
   composing text with harakat and committing it. Deterministic, no extra apps. **Recommended next.**
3. **Clipboard paste** of text with harakat, tatweel (U+0640) and bidi marks (U+200E/U+200F): cheap, covers input the normalizer must handle.
4. **A real Arabic keyboard layout on the emulator** (Gboard Arabic) driven by taps: closest to a user, but slow and fragile; only as a manual or nightly check.
5. **RTL checks**: hint text, result alignment, cursor movement in mixed Arabic and Latin text.

### 5.4 Android versions

Keep API 24 and 36. The API 24 launch crash (percentage `<inset>`) came from a resource-compatibility boundary, so the versions to add are
chosen at such boundaries:

| Add | Why |
|---|---|
| **API 26** (Android 8.0) | The boundary of `drawable-v26/`, adaptive icons, background execution limits. Next to the API 24 crash, the first place a resource split can go wrong. |
| **API 28** (Android 9) | Older SQLite (3.22), no FTS5; closest to the lowest phones still common. Optional if API 26 and 31 pass. |
| **API 31** (Android 12) | The system splash screen API, app-open behaviors changed; the app uses `core-splashscreen`. |
| **API 34** (Android 14) | Mid-range current phones; `targetSdk 36` behaviors begin to differ (predictive back, edge-to-edge handling). |
| **API 35** (Android 15) | Edge-to-edge is enforced; the app calls `setupEdgeToEdge()`, so a layout overlap bug would appear here and on 36. |
| **A tablet or foldable, API 36** | Phase 3 added a large-screen layout (`limitContentWidth()`); nothing tests it. |
| **One real phone** with Samsung Keyboard | The one thing emulators cannot say: real keyboard apps and real timing (also for the apostrophe fallback's cost). |

Priority: **26, 31, 35** first (three more emulators), then 28 or 34, then the tablet and the real phone. On a 16 GB Mac one emulator at a time
(build first, stop Gradle, then run `adb shell am instrument`, see [README.md](README.md)). Gradle Managed Devices or Firebase Test Lab would remove that limit; both
are for a later decision.

## 6. Code quality and risk checks

### 6.1 The original dictionary and user data

| Check | Result |
|---|---|
| `app/src/main/assets/mykamus_6_0.db` SHA-256 | `e3f2b38b8b8a29ef...`, unchanged |
| The dictionary blob in `4c46295`, `b6e5f58`, `431a705`, `34f957e`, `8719a35` | the same object id `5801851835e2` in all five; `git diff --stat 4c46295 8719a35 -- app/src/main/assets` is empty |
| User data (bookmarks, history, preferences) | `git diff 4c46295 HEAD` of production code contains **no added or removed line** mentioning `SharedPreferences`, `PREF_`, `putString`, `.edit()`, bookmark, history, favorite, backup, `deleteDatabase` or `getDatabasePath`; `backup_rules.xml` and `data_extraction_rules.xml` are untouched |
| The Sprint 0 linguistic database | provided by Hilt, referenced by no running code, so no file is created on a user's phone yet |
| UI tests touching user data | they run on emulators; the bookmark test restores the saved bookmarks; the app is uninstalled by the instrument runner at the end |

### 6.2 Secrets and credentials

- Lines **added** by Sprints 0 to 3 matching a secret pattern: **0**.
- The tree at HEAD still contains identifiers shipped inside every APK and committed since earlier work (values not reproduced here): AdMob
  app and ad-unit ids (`AndroidManifest.xml`, `strings.xml`), the Google test ad ids of the debug and `qa` builds (Google's public sample publisher), and the Firebase
  client key inside `app/google-services.json` (tracked since the first commit). These are client identifiers, not server secrets, but the Firebase key should be restricted to the
  app's package name and signing certificate in the Google Cloud console.
- The keys removed earlier from the source (see the phase notes) remain in the **history of `main`**; if they are live they should be rotated.
- `.idea/` has five tracked files (committed earlier, by the project, not by these sprints); `.kotlin/` and `local.properties` are not tracked.

### 6.3 Regression against the old behavior

| Evidence | Result |
|---|---|
| `queriesThatAlreadyFindRowsAreUnchangedInContentAndOrder` (device, real data layer) and the unit tests on the real dictionary | pass; queries that find rows return the same ids in the same order |
| `ArabicQueryVariantsTest`, `ApostropheSearchTest`, `KamusSqlTest` and the older suites | 175 unit tests pass |
| Whole-screen tests on API 24 and API 36 | pass |
| The `qa` (R8) build **after this review's fix** | built, and **run on API 24 and API 36** in the final QA (section 13): smoke test and 60 Enter presses each, none lost |

### 6.4 Build variants and test results

| Step | Result |
|---|---|
| `:app:testDebugUnitTest --rerun` | **175 tests, 0 failures, 0 errors, 2 skipped** (the opt-in lab and rank diagnosis). 167 at Sprint 3, +8 `SearchKeyPressesTest` |
| `:app:assembleDebug`, `:app:assembleDebugAndroidTest` | succeeded |
| `:app:assembleQa`, `:app:assembleRelease` (R8) | succeeded; sizes `qa` 10,918,249 B, release (unsigned) 10,906,097 B, debug 24,688,431 B. These equal Sprint 3's figures to the byte although the build was redone and the dex differs; APK size is not a precise measure of a change this small. |
| `:app:lintDebug` | 0 errors, 120 warnings (unchanged) |
| Instrumented, API 36 (Google Play image, Gboard) | **36 tests, OK, three runs in a row** |
| Instrumented, API 24 (AOSP keyboard) | **36 tests, OK, two runs in a row** |
| Enter stress, API 36 | before 10/80 lost, after 0/80 |
| Enter stress, API 24 | before 0/80, after 0/80 |
| Mutation check | three new tests fail on the old code, all pass on the fix |
| Source restored after mutation | `cmp` identical |

Two things that went wrong and were handled, for the record:
- Running `testDebugUnitTest`, `assembleQa`, `assembleRelease` and `lintDebug` in **one** Gradle invocation made `lintAnalyzeDebugUnitTest` fail with a missing
  generated KSP file (`.../ksp/qa/.../AndroidSearchRecorder_Factory.java`). It is a task-ordering problem of that combined command, not a code problem: run separately,
  the builds and lint succeed. The `qa` and release APKs dated before that command were then rebuilt separately and their new timestamps checked.
- The emulator needs the Gradle daemon stopped (16 GB Mac), as already documented in the README.

### 6.5 Actions taken by this review that touched the repository

All inside the working tree, none in git history:
- Temporary logging in four production files and a temporary test file: **reverted** (`git checkout -- <the four files>` restored only these edits, the tree had been clean; the test file deleted); `grep ENTERDIAG` finds nothing in the sources.
- For the mutation check, `SearchInputView.java` was temporarily replaced with the committed version and then restored from a copy (`cmp` identical).
- No `git reset`, `rebase`, `merge`, `cherry-pick`, `commit`, `push`, `stash` or branch deletion was run.

## 7. Regression risks

| # | Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| 1 | The Sprint 3 pull request, merged as it is, would ship the lost-search bug | Certain if merged without the fix | The Enter key on a hardware or injected keyboard sometimes does nothing | Commit the fix on that branch before the merge (section 10) |
| 2 | Eleven stacked branches, none merged into `main`; merging out of order or squash-merging the bottom ones leaves the upper ones with duplicate commits | Medium | Conflicts, "missing dependency" at merge time | Section 9 |
| 3 | Apostrophe fallback makes an English or Malay miss about four times slower (70 to 95 ms on an emulator) | Low | Slower empty searches on weak phones; real devices not measured | Measure on a real phone before Sprint 4 decisions |
| 4 | `SearchKeyPresses` identifies a press by `downTime`; an injector that sends events with a different `downTime` for DOWN and UP of one press would search twice | Low | A double search, as in 2018 | Covered by tests for the normal case; real keyboards share the time |
| 5 | Another keyboard app swallowing both events | Unknown | The app cannot see the key at all | None possible in the app; the keyboard's search button path is unaffected |
| 6 | Splash drawable split: API 25 untested (assumed the same as 24); API 26 to 31 never run | Low | Launch crash class | Add API 26 and 31 to the matrix |
| 7 | `qa` not run on a device after the key change | Low (closed) | R8 keep-rule gap | Done in the final QA (section 13) on API 24 and API 36; repeat before each release |
| 8 | Tracked `google-services.json` and old keys in `main` history | Known | Abuse of an unrestricted key | Restrict and rotate (section 6.2) |
| 9 | Versions: `versionCode 70` / `versionName 7.0` set in phase 4, never uploaded | Low | Play upload rejected if a higher code exists | Check on Play Console before an upload |
| 10 | The linguistic database (Sprint 0) will start writing user-specific data later | Future | Backup rules do not cover it | Review `backup_rules.xml` before the first runtime use |

## 8. Known limits of this review

- GitHub could not be queried (no `gh`; no stored token is used), so whether the four pull requests exist, what base each has and whether any was merged is **unverified**.
  Section 9 lists the bases to check.
- The Enter mechanism was proven on emulators only.
- The 36 tests ran on two emulator images; no real device.
- The `qa` smoke test is by adb taps and a black-box probe (section 13), not a scripted UI test of the R8 build: a debug-built test APK cannot instrument an R8 build.

## 9. Recommended order of commits and pull requests

### 9.1 Pull request bases (stacked; each one against the one below)

| Order | Branch | Base | Content |
|---|---|---|---|
| 1 | `chore/upgrade-2026` | `main` | phase 1 |
| 2 | `perf/phase2-data-layer` | `chore/upgrade-2026` | phase 2 |
| 3 | `feat/phase3-ui` | `perf/phase2-data-layer` | phase 3 |
| 4 | `chore/phase4-release-prep` | `feat/phase3-ui` | phase 4 |
| 5 | `refactor/phase5-architecture` | `chore/phase4-release-prep` | phase 5 (2 commits) |
| 6 | `refactor/phase6-saved-screens` | `refactor/phase5-architecture` | phase 6 |
| 7 | `feature/mykamus-2-foundation` | `refactor/phase6-saved-screens` | Sprint 0 |
| 8 | `feature/mykamus-2-sprint1` | `feature/mykamus-2-foundation` | Sprint 1 |
| 9 | `feature/mykamus-2-sprint2` | `feature/mykamus-2-sprint1` | Sprint 2 |
| 10 | `feature/mykamus-2-sprint3` | `feature/mykamus-2-sprint2` | Sprint 3 **and its follow-up commit** |

For 7 to 10 these bases are certain: they are what makes each pull request contain only its own work and compile.

### 9.2 How to merge a stack safely

1. Merge from the bottom up. After a merge, GitHub moves the next pull request's base to `main` only if the merged branch is deleted; retarget by hand otherwise.
2. Use **"Create a merge commit"** (not squash, not rebase) for the stacked pull requests. A squash of the bottom one gives the next branch commits that are no longer
   in `main`'s history, and its pull request then shows duplicate changes and conflicts.
3. Alternative if the review burden is the concern: one pull request from `feature/mykamus-2-sprint3` to `main`, read commit by commit. The branch already contains everything, in the right order.

### 9.3 The follow-up commits (made after the owner's approval and the final QA)

The follow-up is **two new commits on top of `feature/mykamus-2-sprint3`** (the branch was already pushed; no amend, no force-push, no rebase, no squash):

1. `fix(search): handle keyboard enter key consistently`
   - `SearchKeyPresses.kt`, `SearchInputView.java`, `SearchKeyPressesTest.kt`, `SearchInputViewKeyInstrumentedTest.kt`, `SearchScreenSmokeTest.kt` (two new tests, retry removed)
2. `docs: update sprint 3 search stability findings`
   - `SPRINT_3_INTEGRATION_REVIEW.md`, `README.md` (index), `SPRINT_3_REPORT.md`, `SEARCH_BASELINE.md`

The pull request of `feature/mykamus-2-sprint3` keeps the base `feature/mykamus-2-sprint2`; the two commits appear in it as they are pushed. The commit hashes are in the git log
(a document cannot contain the hash of its own commit).

## 10. Files of the follow-up (two commits)

| File | Status |
|---|---|
| `app/src/main/java/com/mynasmah/mykamus/utils/searchView/util/view/SearchKeyPresses.kt` | new |
| `app/src/main/java/com/mynasmah/mykamus/utils/searchView/util/view/SearchInputView.java` | modified |
| `app/src/test/java/com/mynasmah/mykamus/utils/searchView/util/view/SearchKeyPressesTest.kt` | new |
| `app/src/androidTest/java/com/mynasmah/mykamus/utils/searchView/SearchInputViewKeyInstrumentedTest.kt` | new |
| `app/src/androidTest/java/com/mynasmah/mykamus/ui/SearchScreenSmokeTest.kt` | modified |
| `docs/architecture/SPRINT_3_INTEGRATION_REVIEW.md` | new (commit 2) |
| `docs/architecture/README.md`, `SPRINT_3_REPORT.md`, `SEARCH_BASELINE.md` | modified (index entry and corrections: the Enter cause, "unknown" removed) |

## 11. Reproduce

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

# git structure (read-only)
git log --graph --oneline --decorate --all
git merge-base --is-ancestor feature/mykamus-2-sprint1 feature/mykamus-2-sprint2 && echo ok
git log --oneline feature/mykamus-2-sprint1..feature/mykamus-2-sprint2

# builds, one invocation each (see 6.4)
./gradlew :app:testDebugUnitTest --rerun
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:assembleQa :app:assembleRelease
./gradlew :app:lintDebug

# device tests: build first, stop Gradle, boot ONE emulator, then
./gradlew --stop
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.mynasmah.mykamus.test/androidx.test.runner.AndroidJUnitRunner   # 36 tests
```

## 12. Task status

| Task | Status |
|---|---|
| 1. Git branch structure audit | **COMPLETED** (GitHub pull request state **not verifiable** from here) |
| 2. Enter key: cause, fix, regression tests | **COMPLETED** (mechanism proven on emulators; real-device frequency unknown) |
| 3. UI testing proposal | **COMPLETED** as a proposal; the two Enter-related tests were implemented |
| 4. Code quality and risk checks | **COMPLETED** (the `qa` build after the fix was run on API 24 and API 36, section 13) |
| 5. Report | **COMPLETED** |
| Final QA before the commit (section 13) | **COMPLETED**, no failure |
| Commit and push | **DONE** after the owner's approval: two commits on top of `8719a35`, no amend, no force-push, no squash |
| Merge, rebase, deploy | **NOT DONE**, as instructed |

## 13. Final QA verification before the commit

Run on 2026-11-29 between 14:05 and 14:25, from the working tree that was then committed. Any failure would have been reported and investigated; there was none.
No retry and no skipped test was used to obtain these results.

### 13.1 Build and static checks (no emulator running, one Gradle invocation per group)

| Step | Result |
|---|---|
| `:app:testDebugUnitTest --rerun` | **175 tests, 0 failures, 0 errors, 2 skipped** (the two opt-in lab runs, as in every sprint) |
| `:app:assembleDebug`, `:app:assembleDebugAndroidTest` | succeeded |
| `:app:assembleQa`, `:app:assembleRelease` (R8) | succeeded; the `qa` mapping contains `SearchKeyPresses` (renamed by R8) |
| `:app:lintDebug`, run alone (see 6.4 for why) | succeeded, **0 errors, 120 warnings** (unchanged) |
| Dictionary SHA-256, source file | `e3f2b38b8b8a29ef8c8ebf6b1b29b40079a389374164e9452985d7d347001f23`, unchanged |
| Dictionary inside the debug, `qa` and release APKs | the same hash in all three (checked on the packaged files) |
| `git diff HEAD -- app/src/main/assets` | empty |

### 13.2 Instrumented tests, clean install each time (`adb uninstall`, then install)

| Device | Result |
|---|---|
| API 36 emulator (Google Play image, Gboard) | **36 tests, OK; run twice in a row** |
| API 24 emulator (AOSP keyboard) | **36 tests, OK; run twice in a row** |

### 13.3 Smoke test of the installed R8 `qa` build (fresh install on each emulator)

`qa` is the release's R8 and resource shrinking, signed with the debug key, with test ads. Each step was checked on screenshots, and the crash log buffer was empty after each run.

| Step | API 36 | API 24 |
|---|---|---|
| Launch (the build that crashed on Android 7.0 before Sprint 3) | OK | OK, no crash |
| Intro (four slides, next to DONE) | OK | OK |
| Home (tabs, search bar, History, Bookmarks, test ad) | OK | OK |
| Autocomplete: "wat" shows water, watch, waterfall, waterweed ... | OK | OK |
| Search with the keyboard's action button (the search key on the keyboard, tapped on screen): "water" | OK, 30 results, keyboard closed, no list over the results | same |
| Search with the Enter key event (`adb shell input keyevent 66`, through the input method): "book" | OK, 30 results | same |
| Arabic input, vocalized "اَرْسَلَ" (found through the Sprint 2 fallback) and plain "كتاب" | both OK, 30 results each; the first shows "اَرْسَلَ، بَعَثَ" | same |
| Enter never dropped: 60 searches, text set then Enter injected at once (the worst timing), no retry | **0 of 60 lost** | **0 of 60 lost** |

How the last two rows were done, and their limits:
- Letters were typed with `adb shell input text` (key events, as a hardware keyboard), and the action button was tapped on the screen. The keys of the on-screen keyboard were not tapped one by one.
- A debug-built test APK **cannot instrument the R8 build**: the first attempt failed with `NoClassDefFoundError: kotlin.jvm.internal.Intrinsics`, because R8 removes or renames library classes the test APK expects from the app. So
  the Arabic and Enter-loop checks used a small **self-contained black-box probe** (an `Instrumentation` with UiAutomation, no library, built by hand outside the repository from `javac`, `d8`, `aapt2` and
  `apksigner`). It finds the search field through accessibility, sets the text (`ACTION_SET_TEXT`, which is how Arabic got in without an Arabic keyboard), and injects Enter down and up key events through the
  input method path. It is not part of the repository.
- **The probe was checked against the bug:** run against the old Sprint 3 code (the debug mutant of 4.6) on the API 36 emulator it lost **at least 12 of 60** Enter presses (the log was cut at 12 lines).
  It loses none on the fixed build, so the 0 of 60 is not an empty result.
- Not covered: an Arabic keyboard layout, a real phone, Samsung Keyboard or other keyboard apps, Android versions between 24 and 36, and the unsigned release APK (built and size-checked only, it cannot be installed as it is).

### 13.4 Housekeeping

- The temporary diagnostic code and tests of section 4 and the probe sources are not in the repository. The probe APK and the screenshots stayed in the session's scratch directory.
- A macOS `docs/.DS_Store` appeared in the working tree during the review. It is not part of the commits; the repository has no ignore rule for it, which is worth adding separately.
