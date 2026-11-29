# Repository baseline

Status labels are defined in [README.md](README.md). This is the state of the repository **at the start of
Sprint 0** (2026-11-29, 09:16), re-verified against the code and not copied from the earlier audit. Where
a number was measured, the way it was measured is given. Secret values are intentionally never reproduced.

## 1. Git state

| Item | Value |
|---|---|
| Branch at start | `refactor/phase6-saved-screens` |
| Commit at start | `4c46295` "refactor: repositories and ViewModels for bookmarks, history and details" |
| Working tree | **Clean** (`git status --porcelain -uall` empty), no stashes |
| Sprint 0 branch | `feature/mykamus-2-foundation`, created from that commit (it did not exist) |
| Remote | Nothing pushed, merged or deployed in Sprint 0 |
| CI / PR metadata in the repository | None (`.github/` does not exist). Whether the earlier PRs were merged is **UNKNOWN** from the repository. |

Branch stack (each based on the previous; opened as PRs manually):
`main` ← `chore/upgrade-2026` ← `perf/phase2-data-layer` ← `feat/phase3-ui` ← `chore/phase4-release-prep` ←
`refactor/phase5-architecture` ← `refactor/phase6-saved-screens` ← `feature/mykamus-2-foundation`.
`main` (`a0f5b56`) is still the original, pre-modernization application. The commit `4b00e7e` ("add IDE configuration
files") is on the phase 5/6 line.

Existing documentation: only `README.md`. It contains stale claims ("8 seconds" loading, "Time Complexity
O(1)", last release 5.9); it was not changed.

## 2. Application

| Aspect | Value (verified) |
|---|---|
| Application id | `com.mynasmah.mykamus` (root package `com.mynasmah.mykamus`) |
| Version | 7.0 (versionCode 70). The code comment says to check Play Console before uploading. |
| SDK | `minSdk` 24, `targetSdk` 36, `compileSdk` 37 |
| Toolchain | Gradle 9.8.1, AGP 9.5.3 (built-in Kotlin), Kotlin 2.4.21, KSP 2.3.14, Hilt 2.60.1, JDK from Android Studio |
| Languages | Kotlin 44 files / 4,226 lines; Java 13 files / 3,860 lines, of which 3,705 are the vendored `FloatingSearchView` library, so about 155 lines of Java are the app's own |
| UI | XML layouts (27), ViewBinding in some screens, Material 3 with day/night. **No Compose.** |
| Navigation | `MainActivity` hosts a `NavHostFragment` (`nav_kamus.xml`) whose start destination is `FragmentHome` (drawer, search bar, 3-tab `ViewPager2`). Other screens are Activities started by `Intent`; the graph's actions to Activities are unused. |
| DI | Hilt (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`); `di/AppModule.kt` binds `Dictionary`, `SpellSuggestions`, `SearchRecorder`, `TextStorage`, and provides `@IoDispatcher`. |
| State | ViewModel + StateFlow; fragments only render. |
| Third parties | AdMob 25.5.0, UMP 4.0.0, Firebase Analytics and Crashlytics (BOM 35.2.0), Gson 2.15.0, ShineButton, AppIntro 6.3.1, Lucene 5.3.0 (vendored jars) |
| Permissions | `INTERNET`, `ACCESS_NETWORK_STATE` (plus SDK-added ad permissions) |
| Entry points | `MainApplication`; `MainActivity` (the launcher is an `activity-alias` named `ActivtitySplashscreen`, kept for old shortcuts) |

## 3. Existing database implementation

- Dictionary: `app/src/main/assets/mykamus_6_0.db`, copied to the app's `databases/` directory on first run
  by `DatabaseHelper.ensureDatabase` (via a temporary file, then rename), and opened **read-only** with
  one shared `SQLiteDatabase` connection. `DatabaseHelper` does not extend `SQLiteOpenHelper`. No Room,
  no ORM.
- Schema, size and quality: see [DATABASE_DESIGN.md](DATABASE_DESIGN.md) section 1. Verified now: one table
  `kamus` (`id`, `arab_cari`, `arab_ori`, `arab_des`, `melayu`, `english`), 79,016 rows, **0 indexes**,
  `user_version` 0. The file is identical to `main`'s (same git blob).
- Suggestion word lists: `perkataan_arab.txt` (28,406 distinct words), `perkataan_melayu.txt` (14,815
  lines), `perkataan_english.txt` (16,532 lines), identical to `main`'s.
- Bookmarks and history: SharedPreferences file `KAMUS_APP`, keys `Kamus_Favorite` and `Kamus_History`,
  Gson JSON (`BookmarkRepository`, `HistoryRepository` over `TextStorage`). **Not SQLite.**
- Backup: `backup_rules.xml` / `data_extraction_rules.xml` exclude every database; SharedPreferences are
  backed up.

## 4. Existing search behavior (verified)

| Claim of the earlier audit | Verified now |
|---|---|
| Matching is SQL `LIKE` built by string concatenation | Yes: `KamusSql.search` escapes the text and `QueryUtils.arabQuery` (line 71), `melayuQuery` (289), `englishQuery` (330) concatenate it. `QueryUtils.kt` is 1,089 lines. |
| Full table scans | Yes: `EXPLAIN QUERY PLAN` for `arab_cari LIKE '%…%'` gives `SCAN kamus`; the ordering adds a temporary B-tree. |
| Arabic normalization is incomplete | Yes. No code removes diacritics from the user's input (the identifiers `hamzahHarakatQuery` in `QueryUtils` are about hamza variants, not harakat). `arab_cari` has no harakat but is **not** normalized: alef/hamza, ya/alef maqsura and ta marbuta spellings are mixed. |
| Typing harakat finds nothing | Yes: a vocalized query such as `اَرْسَلَ` matches **0** rows with the base `LIKE`. *(Changed in Sprint 2: the app now falls back to the plain spelling; see `SEARCH_BASELINE.md` section 6.)* |
| Variant handling is partial and on the query side | Yes: only when the "saraf_enable" setting is on (default), hamza variants for the **first** letter, `ة↔ه` and `ي↔ى` for the **last** letter, removal of the `ال` prefix, plural endings, `ي↔ت` first-letter swap and the `checkSaraf` position patterns. |
| Base `LIKE` is spelling-sensitive | Yes, measured on the real DB: `ارسل` → 2 rows, `أرسل` → 28; `مدرسة` → 51, `مدرسه` → 0; `مصطفى` → 4, `مصطفي` → 0. |
| Lucene is only for suggestions | Yes: `SuggestionIndex` (`SpellChecker`) over the three word lists, used only for "Did you mean" on the no-result screen. |
| Performance | Indicative desktop SQLite timing for `LIKE '%x%' LIMIT 30`: median 1.1 ms (`كتاب`) and 9.9 ms (`ارسل`). The app's real query adds `ORDER BY CASE …` (full scan plus sort). **Latency on devices is UNKNOWN.** |

New observation, not in the audit: whether **FTS5** is available in the platform SQLite was UNKNOWN at the start of
Sprint 0. **Sprint 1 measured it: FTS5 is not available** on the API 24 (SQLite 3.9.2) and API 36 (3.44.3)
emulators (`SEARCH_BASELINE.md`).

## 5. Existing functionality

Three language pages with search and autocomplete, "Did you mean" suggestions, details (copy, share,
font size, bookmark), bookmarks and history (with undo), settings (theme, "Search Suggestion" which is the
sarf-expansion switch, a font-size setting that **nothing reads**, privacy options), first-run intro and
database copy, dark mode, large-screen layout, ads with UMP consent. Not present: voice input, "Ask
Question", online dictionary, any linguistic analysis. (Verified: no `RecognizerIntent`/`SpeechRecognizer`,
no HTTP client, `nav_question.xml` was an empty graph on `main`.)

## 6. Technical debt

| Item | Evidence |
|---|---|
| SQL concatenation, 1,089-line `QueryUtils` | `data/QueryUtils.kt` |
| No indexes, no primary key on `kamus` | `PRAGMA index_list` empty |
| Incomplete Arabic normalization | Section 4 |
| Silent failure: a database error becomes an empty list, shown as "No result" | `DatabaseHelper.queryKamus` catches `Exception` |
| Vendored Java search view (2,046 lines), lint `RestrictedApi` disabled | `utils/searchView/`, `app/build.gradle.kts` |
| Dead code and settings: `Constants.voiddd()`, `QueryUtils.Provider`, `VISIBLE_*_ONLINE`, unused navigation actions, the Font Size setting | grep: defined, never used |
| No instrumented or UI tests, no CI | `app/src` has `test`, `debug`, `qa`, `main` only |
| Lint: 0 errors, **120 warnings** | `lintDebug` at `4c46295` (re-run after Sprint 0: unchanged) |
| Old keys and passwords remain in the git history of `main`; `google-services.json` is tracked | `git ls-files`, `git grep` on `main` (values not reproduced here) |

## 7. Build and test baseline (before any change)

Run on `feature/mykamus-2-foundation` at `4c46295`, before adding any file:

```sh
./gradlew testDebugUnitTest assembleDebug          # first run was served from Gradle's cache
./gradlew :app:testDebugUnitTest --rerun           # forces the tests to execute
```

| Result | Value |
|---|---|
| Build | BUILD SUCCESSFUL |
| Unit tests executed | **57**, 0 failures, 0 errors, 0 skipped |

Per suite: `BookmarkRepositoryTest` 9, `HistoryRepositoryTest` 9, `KamusSqlTest` 11,
`KamusPersistenceTest` 4, `SavedScreensViewModelTest` 10, `HomeViewModelTest` 6, `KamusViewModelTest` 8.

## 8. Risks

1. The licence and provenance of the dictionary content are undocumented (**UNKNOWN**).
2. `kamus.id` is baked into users' saved bookmarks and must never change.
3. The current backup rules would exclude a future user database (DATABASE_DESIGN.md section 3.5).
4. Search latency on real, low-end devices is **UNKNOWN** (emulator numbers exist in `SEARCH_BASELINE.md`); FTS5 is not available in the platform SQLite.
5. No automated UI tests: regressions in screens (for example the earlier star-button regression) are not
   caught by the test suite.
6. Secrets in the git history of `main` (rotation is a decision for the owner; nothing was rotated).

## 8.1 Differences from the previous audit

No audit finding was found to be wrong. Refinements and additions:

- The working tree is now clean (the audit noted untracked IDE files; they were committed as `4b00e7e`).
- `hamzahHarakatQuery` and similar identifiers in `QueryUtils` mention "Harakat" but implement hamza
  variants. The audit's conclusion (no diacritics handling) stands; the naming is a reading trap.
- Search latency was UNKNOWN in the audit; there are now **indicative desktop** timings only. Device
  latency is still UNKNOWN.
- New: FTS5 availability on Android is UNKNOWN; the backup-rules problem for a future user database.
- Counts that were re-verified and match the audit: 79,016 rows, no indexes, the DB and word lists
  identical to `main`, 57 unit tests, no CI, no instrumented tests, version 7.0 (70).
