# Module boundaries

Status labels are defined in [README.md](README.md). The approach is a modular monolith (ADR-001): one
Gradle module (`:app`), boundaries drawn by **packages**, enforced by tests where possible.

## 1. Packages: actual versus suggested

The Sprint 0 brief suggested the structure `com.mykamus.{app, core, data, domain, feature, service}`. The
**actual root package is `com.mynasmah.mykamus`** and stays so: the application id is fixed, and a mass
rename would touch every file for no functional gain (ADR-010). The layers are therefore created **under
the existing root**:

| Suggested | Actual package (under `com.mynasmah.mykamus`) | Status |
|---|---|---|
| `app` | `ui/`, `di/`, `MainApplication` in `ui/view/home/` | **EXISTING** (UI shell, DI wiring) |
| `core` | `core/text/` (`ArabicNormalizer`) | **IMPLEMENTED (tested)**; the only content so far |
| `data` | `data/` (dictionary, repositories, storage), `data/linguistic/` | `data/` **EXISTING**; `data/linguistic/` **IMPLEMENTED** |
| `domain` | `domain/linguistic/` (models and repository interfaces) | **IMPLEMENTED (tested)** |
| `feature` | none yet (see section 3) | **PROPOSED** |
| `service` | none yet | **FUTURE** |

Existing code does not yet follow the target layering everywhere. For example, the UI imports models from
`data.model` (`Kamus`, `History`, `Suggestion`), and `utils/` is a catch-all. These are known deviations
that are **not** fixed in Sprint 0; they are moved incrementally when the code around them is touched.

## 2. Dependency rules

| # | Rule | Enforcement |
|---|---|---|
| R1 | `feature` depends on `domain` interfaces and use cases, never on `data` implementations or on SQL. | **PROPOSED**; no feature packages exist, so nothing to check yet. |
| R2 | `domain` contains no Android, no UI, no DI annotations and does not depend on `data`, `di`, `ui` or `utils`. | **Enforced:** `ArchitectureBoundariesTest.domainHasNoAndroidNoDiAndDependsOnlyOnCore`. |
| R3 | Repository interfaces live in `domain`. | Followed by `domain/linguistic/LinguisticRepository.kt`. Convention. |
| R4 | Database implementations live in `data`. | Convention; R9 enforces part of it. |
| R5 | Linguistic engines (sarf, nahwu, i'rab, word intelligence) never access SQL databases directly; they use repository interfaces. | **PROPOSED**; there are no engines. A test should be added with the first engine package. |
| R6 | The text analyzer coordinates engines **through interfaces**, never through their implementations. | **PROPOSED** (ADR-006). |
| R7 | AI never silently overwrites verified linguistic data. | **Enforced at the data layer:** `SqlLinguisticRepository.saveMapping` ignores non-human data against `verified`/`rejected` rows (tested). Applies to every future writer of AI-produced data. |
| R8 | `core` depends on nothing in the app: no Android, no other layer. | **Enforced:** `ArchitectureBoundariesTest.coreIsPureKotlinAndDependsOnNoOtherLayer`. |
| R9 | Only `data` and `di` may reference `data.linguistic`. | **Enforced:** `ArchitectureBoundariesTest.onlyTheDataLayerAndDiTouchTheLinguisticDatabaseImplementation`. |
| R10 | `data.linguistic` does not depend on `ui` or `di`. | **Enforced:** `ArchitectureBoundariesTest.theLinguisticDataLayerDoesNotDependOnTheUiOrDi`. |

The checks read the `import` lines of the source files (`src/test/.../architecture/ArchitectureBoundariesTest.kt`).
They catch imports, not fully qualified names written inline; reviews still matter.

## 3. Planned feature areas (PROPOSED: no directories exist)

Directories are **not** created for these, because an empty package documents nothing. Each is created
together with its first real interface or class.

| Area | Purpose | Would depend on |
|---|---|---|
| `dictionary` | Today's dictionary lookups, behind `Dictionary` (**EXISTING** in `data/`) | `domain` |
| `search` | Query normalization, ranking, suggestions; will use `core.text.ArabicNormalizer` | `core`, `domain` |
| `wordintelligence` | Classify a word (ism, fi'l, harf), roots, morphology | `domain.linguistic` |
| `sarf` | Verb conjugation from rules and verified lexicon data (ADR-008) | `domain.linguistic` |
| `nahwu`, `irab` | Syntactic rules and i'rab explanations in two levels (ADR-007, 008) | `domain.linguistic` |
| `textanalyzer` | Assisted analysis: candidates the user chooses from (ADR-006) | engine interfaces only |
| `vocabulary`, `learning` | My Vocabulary, folders, notes, flashcards, quiz | user-data repository interfaces |
| `linguisticdata` | Import/curation tooling for `mykamus_linguistic.db` (`LinguisticWriter`) | `domain.linguistic` |
| `aiassistant` (`service`) | Optional assistant; replaceable; never required (ADR-009) | `domain` |

## 4. Adding code: checklist

1. Pure logic with no Android type goes to `core` (generic) or `domain` (about the app's concepts).
2. A new data source gets an **interface in `domain`** and an implementation in `data`, wired in `di/`.
3. If the implementation needs Android SQLite, put the logic on `SqlDatabase` so it can be tested with
   sqlite-jdbc, as `SqlLinguisticRepository` does.
4. Anything that writes AI- or heuristic-produced data goes through `LinguisticWriter` with
   `automatic` or `unverified` status.
5. Add the rule to `ArchitectureBoundariesTest` if you create a package that the existing checks do not
   cover.
