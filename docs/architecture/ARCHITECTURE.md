# Architecture

Status labels are defined in [README.md](README.md). Facts about the repository come from
[REPOSITORY_BASELINE.md](REPOSITORY_BASELINE.md).

## 1. Current architecture (EXISTING)

MyKamus is a single-module Android app (`:app`, application id `com.mynasmah.mykamus`, package root
`com.mynasmah.mykamus`) written in Kotlin with XML views, Hilt for dependency injection, and
ViewModel + StateFlow for screen state. The dictionary is a SQLite file bundled in the APK.

```
┌──────────────────────────── UI (XML + Fragment/Activity) ────────────────────────────┐
│ MainActivity ─► NavHostFragment (nav_kamus.xml) ─► FragmentHome                      │
│                    drawer · FloatingSearchView · TabLayout + ViewPager2              │
│                         └─► FragmentKamus ×3 (arab / melayu / english)               │
│ ActivityDetails · ActivityBookmarks · ActivityHistory · ActivitySetting · Intro      │
└──────────────┬────────────────────────────────────────────────────────────────────────┘
               │ observe StateFlow (repeatOnLifecycle STARTED)
┌──────────────▼──────────────── ViewModel (plain JVM, tested with fakes) ──────────────┐
│ KamusViewModel (one per language)  HomeViewModel  DetailsViewModel                    │
│ BookmarksViewModel                 HistoryViewModel                                   │
└──────────────┬────────────────────────────────────────────────────────────────────────┘
               │ depend on interfaces only
┌──────────────▼──────────────── Contracts ──────────────────────────────────────────────┐
│ Dictionary · SpellSuggestions · SearchRecorder · TextStorage                          │
│ BookmarkRepository · HistoryRepository (concrete, in-memory StateFlow)                │
└──────────────┬────────────────────────────────────────────────────────────────────────┘
               │ Hilt @Binds (di/AppModule.kt)
┌──────────────▼──────────────── Data ──────────────────────────────────────────────────┐
│ DataManager ─► DatabaseHelper ─► KamusSql + QueryUtils ─► SQLite (mykamus_6_0.db)      │
│ SuggestionIndex ─► Lucene SpellChecker ─► index in noBackupFilesDir                    │
│ AndroidSearchRecorder ─► HistoryRepository + Firebase Analytics                        │
│ PrefsTextStorage ─► SharedPreferences "KAMUS_APP" (Gson JSON)                         │
└────────────────────────────────────────────────────────────────────────────────────────┘
 Cross-cutting: AdBanner + AdConsent (AdMob, UMP) · ThemeMode · EdgeToEdge · LargeScreen
 External:      AdMob · UMP · Firebase Analytics/Crashlytics (the only network users)
```

Search flow, in short: a query goes from the search bar to `KamusViewModel.search`, which asks
`Dictionary.search` on the IO dispatcher; the result (or "no result" plus spell suggestions) is held as a
`SearchUi` state that the fragment only draws. See `REPOSITORY_BASELINE.md` for the details and the
known weaknesses (SQL built from text in `QueryUtils`, no indexes, incomplete Arabic normalization).

## 2. Target architecture: modular monolith (PROPOSED, ADR-001)

One deployable app. Features are separated by **package boundaries inside `:app`**, enforced by tests,
not by separate Gradle modules or services. Linguistic capabilities are added **beside** the dictionary
engine through interfaces; the existing dictionary and search code is not rewritten (ADR-010).

```
                        ┌───────────────────────── feature ─────────────────────────┐
                        │ dictionary · search · wordintelligence · sarf · nahwu ·    │
                        │ irab · textanalyzer · vocabulary · learning                │
                        └──────────────┬─────────────────────────────────────────────┘
                                       │ depend on interfaces and use cases only
        ┌──────────────────────────────▼───────────────────────────────┐
        │ domain: models, repository interfaces, engine interfaces      │   no Android, no SQL
        └───────▲─────────────────────────────────────────▲─────────────┘
                │ implements                              │ uses
   ┌────────────┴─────────────┐                  ┌────────┴────────┐
   │ data: databases, storage │                  │ core: pure      │
   │ (SQLite, prefs, assets)  │                  │ utilities       │
   └──────────────────────────┘                  └─────────────────┘
        service (optional, replaceable): ai-assistant   ·   app: UI shell, navigation, DI wiring
```

The rules that go with this picture are in [MODULE_BOUNDARIES.md](MODULE_BOUNDARIES.md).

## 3. Component status

| Component | Status | Evidence / note |
|---|---|---|
| Dictionary engine (`mykamus_6_0.db`, `DatabaseHelper`, `KamusSql`, `QueryUtils`) | **EXISTING** | Unchanged by Sprint 0. Original DB is byte-identical (SHA-256 recorded in the sprint report). |
| Search (SQL `LIKE`, ranking by `CASE`, Lucene spell suggestions) | **EXISTING**, extended in Sprints 2 and 3 | The SQL and its rules are unchanged. A search that finds nothing is retried (`KamusSql.searchAttempts`): Arabic on its plain and folded spellings, Malay and English with apostrophes ignored. Queries that find rows are unaffected. |
| Bookmarks, history | **EXISTING** | `BookmarkRepository`, `HistoryRepository` over SharedPreferences. Not duplicated or migrated. |
| Arabic normalization (`core.text.ArabicNormalizer`) | **IMPLEMENTED (tested)** | 20 unit tests plus 5 tests that run it over all 79,016 dictionary rows. Used by the Arabic query fallback since Sprint 2; **not** used to build keys or indexes. |
| Linguistic database foundation (schema, versioning, repository, writer) | **IMPLEMENTED (tested)** | `data.linguistic.*`, `domain.linguistic.*`. 44 tests on the real SQLite engine (JVM). The database is created **empty**. |
| Android binding of the linguistic database (`AndroidSqlDatabase`, `LinguisticDatabaseHelper`, `LinguisticDatabase`, `di/LinguisticModule`) | **IMPLEMENTED (tested on device)** | 11 instrumented tests pass on API 24 and API 36 emulators (Sprint 1). In release/R8 builds it is shrunk away because nothing uses it yet. |
| Dependency rules for `core` and `domain` | **IMPLEMENTED (tested)** | `ArchitectureBoundariesTest` (4 tests). |
| Word intelligence (ism / fi'l / harf, roots, morphology) | **FUTURE** | No engine. The schema has tables for roots, lemmas and word forms, all empty. |
| Sarf engine | **FUTURE** | No engine, no data. Tables are only sketched in DATABASE_DESIGN.md. |
| Nahwu engine, I'rab engine | **FUTURE** | No engine, no data, no tables. |
| Text analyzer (assisted) | **FUTURE** | ADR-006 records the approach. Nothing exists. |
| Vocabulary, flashcards, quiz | **FUTURE** | Only bookmarks exist. Design of `mykamus_user.db` is **PROPOSED**. |
| AI assistant | **FUTURE** | ADR-009. No integration. |
| `mykamus_user.db` | **PROPOSED** | Design only. |
| Search keys in a separate file or in memory (normalized key per row) | **PROPOSED** | Not done; needs a device benchmark. **FTS5 is not available** in the platform SQLite (`SEARCH_BASELINE.md`). |
| Data packs (versioned, downloadable linguistic data) | **FUTURE** | |

## 4. Cross-cutting decisions

- **Offline-first (ADR-002).** Everything in the table above that is not marked FUTURE works without a
  network. The only network users today are ads, consent, analytics and crash reporting.
- **Three data stores (ADR-003/004).** The original dictionary (read-only asset, never modified), the
  linguistic database (new, separate), the user database (future, separate). They are linked by values
  (`kamus.id`), never by cross-database foreign keys. See [DATABASE_DESIGN.md](DATABASE_DESIGN.md).
- **Threading.** Blocking data calls run on the injected `@IoDispatcher`. The linguistic repository
  interfaces are blocking and documented as such.
- **Testing.** Logic that can be pure is kept pure so it runs on the JVM. Where Android classes are
  unavoidable (SQLite), the code goes through a small interface (`SqlDatabase`) so the same logic is
  tested against the real SQLite engine through sqlite-jdbc.
- **Build size.** The new code has no effect on release APK size today (R8 removes unused code).

## 5. What Sprint 0 changed

Only **new** files were added (code, tests, documentation). No existing source, resource, Gradle file,
asset or database was modified. The advertising and monetization code was not touched. See
[SPRINT_0_REPORT.md](SPRINT_0_REPORT.md).
