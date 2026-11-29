# Sprint 0 report: MyKamus 2.0 foundation

Status labels for components are defined in [README.md](README.md). Task statuses in this report use:
**COMPLETED**, **PARTIALLY COMPLETED**, **NOT STARTED**, **BLOCKED**. A task is called completed only when
its code was built and its tests were executed (or, for a documentation task, when the document was
checked against the code).

## 1. Executive summary

Sprint 0 added the technical foundation for MyKamus 2.0 **without changing the existing application**: no
tracked file was modified, the original dictionary is byte-identical, and the release builds are identical
in size to before (R8 removes the new code because nothing uses it yet).

What now exists:

- A verified **repository baseline** and the **architecture documentation** with ten ADRs.
- A separate **linguistic database** (`mykamus_linguistic.db`): schema v1, versioning with transactional
  migrations, a repository and a writer, mapping to original dictionary ids, created **empty**. 44 tests
  on the real SQLite engine.
- A deterministic **Arabic normalizer** (two levels) with 25 tests, including a run over all 79,016
  dictionary rows. It is **not connected to the search yet**, so search behavior is unchanged.
- **Enforced package boundaries** for the new layers (4 architecture tests).

What does not exist, and is not claimed: any sarf, nahwu, i'rab, word-intelligence, text-analyzer or AI
code; any linguistic data; the user database (design only); FTS5 or any search change.

Result: **130 unit tests executed, 0 failures** (57 existing + 73 new); debug, `qa` (R8) and release builds
succeed; lint 0 errors and 120 warnings (unchanged).

## 2. Starting branch and commit

- Started on `refactor/phase6-saved-screens` at `4c46295`; the working tree was clean and there were no stashes.
- Created `feature/mykamus-2-foundation` from that commit (the branch did not exist).
- Start 2026-11-29 09:16; end 2026-11-29 09:33. At the end of the sprint nothing was committed: the changes were **uncommitted new files** on the sprint
  branch for review. They were committed afterwards, at the owner's request (see `git log`).

## 3. Git status before and after

Before (`git status --porcelain -uall`): empty. After (`git status --short`):

```
?? app/src/main/java/com/mynasmah/mykamus/core/
?? app/src/main/java/com/mynasmah/mykamus/data/linguistic/
?? app/src/main/java/com/mynasmah/mykamus/di/LinguisticModule.kt
?? app/src/main/java/com/mynasmah/mykamus/domain/
?? app/src/test/java/com/mynasmah/mykamus/architecture/
?? app/src/test/java/com/mynasmah/mykamus/core/
?? app/src/test/java/com/mynasmah/mykamus/data/linguistic/
?? app/src/test/java/com/mynasmah/mykamus/testing/JdbcSqlDatabase.kt
?? docs/
```

`git diff` and `git diff --cached` are empty: **no tracked file was modified or staged.**

## 4. Files created (31)

Main code (9):

| File | Purpose |
|---|---|
| `core/text/ArabicNormalizer.kt` | Deterministic Arabic search-key normalization, two levels |
| `domain/linguistic/LinguisticModels.kt` | Models and enums (verification status, mapping type, licence status) |
| `domain/linguistic/LinguisticRepository.kt` | `LinguisticRepository` (read) and `LinguisticWriter` (import/curation) interfaces |
| `data/linguistic/SqlDatabase.kt` | Minimal SQL abstraction (`SqlDatabase`, `SqlRow`) |
| `data/linguistic/AndroidSqlDatabase.kt` | Adapter over `SQLiteDatabase` (the local data source on Android) |
| `data/linguistic/LinguisticSchema.kt` | Schema v1, version, migrations, `create` / `upgrade` / `ensureCurrent` |
| `data/linguistic/LinguisticDatabaseHelper.kt` | `SQLiteOpenHelper` initializer and the `LinguisticDatabase` singleton |
| `data/linguistic/SqlLinguisticRepository.kt` | Implementation of the repository and writer |
| `di/LinguisticModule.kt` | Hilt wiring (nothing injects it yet) |

Tests (6): `core/text/ArabicNormalizerTest.kt`, `core/text/ArabicNormalizerDictionaryTest.kt`,
`data/linguistic/LinguisticSchemaTest.kt`, `data/linguistic/SqlLinguisticRepositoryTest.kt`,
`architecture/ArchitectureBoundariesTest.kt`, and the test helper `testing/JdbcSqlDatabase.kt`.

Documentation (16, under `docs/architecture/`): `README.md`, `REPOSITORY_BASELINE.md`, `ARCHITECTURE.md`,
`DATABASE_DESIGN.md`, `MODULE_BOUNDARIES.md`, `SPRINT_0_REPORT.md`, and `ADR/ADR-001` to `ADR-010`.

## 5. Files modified

**None.** No existing source file, resource, Gradle file, asset, manifest or documentation was changed.

## 6. Database schema implemented

`mykamus_linguistic.db`, version 1: `schema_metadata`, `data_sources`, `roots`, `lemmas`, `word_forms`,
`dictionary_entry_mapping`, with 6 explicit indexes plus the automatic indexes of the UNIQUE constraints (including the one that serves lookups by dictionary entry). The exact
DDL is in `DATABASE_DESIGN.md` section 2.2 (extracted from the code). Highlights:

- Mapping rows have their own primary key, `dictionary_entry_id` (original `kamus.id`), `lemma_id`,
  `mapping_type`, `confidence` (0 to 1 or NULL), `verification_status`, `source_id` and timestamps. Many
  mappings per entry and per lemma; no cross-database foreign key; neither side is required.
- Verification status and licence status exist for provenance; **automatic data cannot overwrite verified or
  rejected data.**
- Created empty: no roots, lemmas, patterns, rules or mappings are included.
- Not implemented, only documented: grammar and sarf tables (`DATABASE_DESIGN.md` section 2.10) and the
  user database.

## 7. Search improvements implemented

**One isolated utility, not connected to the search:** `ArabicNormalizer` (`MINIMAL` and `SEARCH` levels).
It removes diacritics, tatweel and invisible characters, and at the `SEARCH` level folds alef/hamza
variants, alef maqsura, ta marbuta, hamza carriers and Persian kaf/yeh; it preserves Latin text, digits,
punctuation and the standalone hamza. The original text is never replaced by a key.

Measured with the real dictionary (test output): `arab_ori` normalized at `MINIMAL` equals the dictionary's
own `arab_cari` in 31,455 of 79,016 rows (the audit measured 31,316 for plain diacritic stripping); the
number of distinct `arab_ori` values falls from 63,442 (raw) to 53,403 (`MINIMAL`) and 52,812 (`SEARCH`).

**Not done, on purpose:** no change to `QueryUtils`/the existing search, no FTS5, no new column or index in
the dictionary. The audit findings about the search were re-verified (see `REPOSITORY_BASELINE.md`
section 4) and the recommended next step and the benchmark requirements are in `DATABASE_DESIGN.md`
section 5.

## 8. Tests added (73)

| Suite | Tests | Covers |
|---|---|---|
| `ArabicNormalizerTest` | 20 | vocalized and unvocalized input, alef/hamza, ya/alef maqsura, ta marbuta, mixed Arabic and Latin, empty and blank input, tatweel and diacritics, presentation forms, invisible characters, whitespace, idempotence, locale independence |
| `ArabicNormalizerDictionaryTest` | 5 | all 79,016 dictionary rows at both levels: no error, idempotent, no mark or unfolded letter survives; agreement with `arab_cari` |
| `LinguisticSchemaTest` | 21 | initialization, version and metadata, empty on creation, reopening, refusing a newer database, rollback on failure, migration chain/rollback/missing step, index use (query plans), constraints, multiple mappings, missing dictionary mapping, foreign keys, AUTOINCREMENT |
| `SqlLinguisticRepositoryTest` | 23 | sources, roots, lemmas, forms, normalized lookup and ranking, multiple/missing mappings, upsert, "automatic never overwrites verified or rejected", validation, real dictionary ids and an unchanged dictionary file |
| `ArchitectureBoundariesTest` | 4 | rules R2, R8, R9, R10 of `MODULE_BOUNDARIES.md` |

**Do the tests bite?** A mutation check broke six behaviors on purpose (alef-hamza-below folding; the
verified-data guard; one index; the confidence range check; the newer-database refusal; an Android import
in `domain`). The suite failed in **9 tests**, covering all six; the sources were then restored and
confirmed identical to the backups, and the suite is green again.

## 9. Build results

| Step | Result |
|---|---|
| Baseline before any change: `:app:testDebugUnitTest --rerun` | 57 tests, 0 failures |
| After: `:app:testDebugUnitTest --rerun` | **130 tests, 0 failures, 0 errors, 0 skipped** |
| `:app:assembleDebug`, `:app:assembleQa` (R8), `:app:assembleRelease` | all successful |
| `:app:lintDebug` | 0 errors, 120 warnings (identical to before; none in new files) |
| APK sizes | debug 24,554,693 B (was 24,554,634); `qa` 10,916,317 B and release (unsigned) 10,904,161 B, **identical to before** |
| New classes in the APK | present in debug; **absent in `qa` and release**: R8 shrinks them because nothing references them |
| Original dictionary and word lists (SHA-256) | **identical before and after** (`e3f2b38b…` for `mykamus_6_0.db`) |

One tooling note: the verification runs showed that a literal Unicode escape in a tool argument was
converted to the character itself, which put invisible characters into two source files. They were found,
converted back to `\u` escapes, and the sources and docs were scanned: no invisible characters remain.

## 10. Known limitations

- *(Update: tested on device in Sprint 1.)* `AndroidSqlDatabase` and `LinguisticDatabaseHelper` (the Android binding) were compiled but **not tested** at the end of Sprint 0
  (no instrumented tests exist in the project). The repository logic above them is tested through the
  same interface on sqlite-jdbc, so the remaining risk is in the thin adapter: binding, cursor access,
  open/upgrade behavior on a device.
- The normalizer is not used by the app. Its rules are justified in the code and tests, but their effect
  on real search quality has not been measured.
- The linguistic database is empty; no mapping exists, so nothing can be looked up yet.
- The repository interfaces are blocking calls; no coroutine wrapper exists yet.
- The package root stays `com.mynasmah.mykamus` (the brief suggested `com.mykamus`); see
  `MODULE_BOUNDARIES.md`.
- `SqlLinguisticRepository` does not check that a `dictionary_entry_id` exists in the dictionary (by design
  there is no cross-database check); import tooling must do it.

## 11. Risks and unresolved questions

1. **Dictionary content provenance and licence are UNKNOWN.** Needed before the content is reused or
   redistributed in new forms.
2. **Linguistic data licences** (audit): most freely available datasets are GPL, non-commercial or
   restricted; each dataset needs a review before use. `data_sources.license_status` exists for this.
3. **Backup rules** exclude all databases; they must change before `mykamus_user.db` ships, or users lose
   data on a device change (`DATABASE_DESIGN.md` section 3.5).
4. **FTS5 availability** and **search latency on real devices** were UNKNOWN at the end of Sprint 0. *Update (Sprint 1): FTS5 is not available in the platform SQLite on the API 24 and API 36 emulators; real-device latency is still unknown. See `SEARCH_BASELINE.md`.*
5. **How the linguistic database is delivered** (empty on first run versus a shipped read-only pack) is an
   open decision; the recommendation is a shipped pack.
6. Where **app settings** live once a user database exists (recommendation: stay in SharedPreferences).
7. A **language reviewer** and golden test sets are needed before any engine; none is identified.
8. Whether the earlier **PRs 1 to 6 were merged** is unknown from the repository; this branch is stacked on
   phase 6.
9. The sprint itself left the changes uncommitted; the owner later asked for a commit and a pull request (done outside the sprint, by explicit request).

## 12. Recommended next sprint

1. **Instrumented test for the Android binding** (`AndroidSqlDatabase`, the helper, upgrade and refusal of a
   newer version) on an emulator, with the minimum new test setup that requires.
2. **Search integration behind a switch:** use `ArabicNormalizer` on the query side, with a golden
   comparison against the current search results; then decide on a normalized key or FTS5 using the
   benchmark requirements in `DATABASE_DESIGN.md`. Verify FTS5 on devices first.
3. **Clean-up of the dictionary as an overlay** (for example the 45 duplicate rows, the `#REF!` values):
   a report first, no in-place edits.
4. **Dictionary-to-lemma mapping tooling** using `LinguisticWriter`, with a dataset and its licence
   reviewed first.
5. **`mykamus_user.db` and the bookmark/history migration** following `DATABASE_DESIGN.md` section 3, after
   the backup rules are fixed.
6. CI (build, unit tests, lint) and UI smoke tests, so regressions in screens are caught.
7. Decide the licence review owner and identify the Arabic-language reviewer.

## 13. Exact commands to reproduce

From the repository root, on branch `feature/mykamus-2-foundation`:

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew :app:testDebugUnitTest --rerun                     # 130 tests
./gradlew :app:assembleDebug :app:assembleQa :app:assembleRelease
./gradlew :app:lintDebug                                     # run separately

shasum -a 256 app/src/main/assets/mykamus_6_0.db             # e3f2b38b8b8a29ef8c8ebf6b1b29b40079a389374164e9452985d7d347001f23
git status --short                                           # only new, untracked files
git diff --stat                                              # empty
```

The statistics quoted in section 7 are printed by `ArabicNormalizerDictionaryTest` as lines starting with
`SPRINT0-STAT` in the test report (`app/build/test-results/testDebugUnitTest/`).

## 14. Work intentionally not performed

| Item | Why |
|---|---|
| Changing the search (`QueryUtils`) or using the normalizer in it | Behavior change without a benchmark or a golden comparison; out of scope for a foundation sprint |
| FTS5, new columns or indexes | Would need a migration or a new file, a benchmark and an FTS5 availability check |
| Populating roots, lemmas, patterns, rules or mappings | No verified dataset; the brief forbids inventing linguistic content |
| `mykamus_user.db` and any bookmark/history migration | Existing user data must not be touched without a fully tested, reversible migration; design only |
| Sarf, nahwu, i'rab, word-intelligence, text-analyzer, AI | Out of scope (brief section 11) |
| Instrumented tests | Would need new test dependencies and build configuration |
| Creating empty feature packages or Gradle modules | Brief: no empty modules for appearance |
| Changing the package root, ads, dependencies, signing, backup rules | Not authorized or not needed (backup rules: documented as a risk, not changed) |
| Commit, push, merge, deploy | Not part of the autonomous sprint (push, merge and deploy were forbidden). The owner later asked for a commit and a pull request, which were done separately; nothing was merged or deployed |
| Rotating or touching credentials | Forbidden; the old keys in the history of `main` are only noted as a risk |

## 15. Task status

| Task | Status | Note |
|---|---|---|
| A. Repository baseline audit | **COMPLETED** | Verified against current code; build/test baseline run; differences from the audit listed. |
| B. Architecture documentation and ADRs | **COMPLETED** | Statuses are explicit; no engine is claimed to exist. |
| C. Linguistic database foundation | **COMPLETED** for schema, versioning, repository, writer and JVM tests. **PARTIALLY COMPLETED** for the Android binding (compiled, not tested). | |
| D. User database design | **COMPLETED** as design. Implementation **NOT STARTED** by design. | No data migrated. |
| E. Arabic search foundation | **COMPLETED** for the normalizer and its tests. Integration into the search and FTS: **NOT STARTED** by design. | |
| F. Module boundaries | **COMPLETED** | Rules documented; R2, R8, R9, R10 enforced by tests; feature packages intentionally not created. |
| G. Quality and testing | **COMPLETED** | Builds and tests executed before and after; Android adapter not covered (see limitations). |

Definition of done: existing application intact (yes); baseline documented (yes); ADRs documented (yes);
linguistic database foundation implemented (yes); mapping strategy clear (yes); user-data migration risks
documented (yes); normalization tested (yes); build/test status known (yes); changes isolated and
reviewable (yes: new files only); report available (this document).
