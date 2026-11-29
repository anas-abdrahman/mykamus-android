# Database design

Status labels are defined in [README.md](README.md). This document covers three data stores. Only the
first exists as it was; the second is implemented in Sprint 0 (empty); the third is a design.

| Store | File | Status | Writable at runtime |
|---|---|---|---|
| Original dictionary | `mykamus_6_0.db` | **EXISTING**, preserved unchanged (ADR-003) | No (opened read-only) |
| Linguistic database | `mykamus_linguistic.db` | **IMPLEMENTED (tested)** schema, repository and versioning; created **empty** | Only by import/curation tools |
| User database | `mykamus_user.db` | **PROPOSED** (design only) | Yes |

Principles (ADR-003, 004, 005): the original dictionary is never modified and its `kamus.id` values never
change; the linguistic database does not copy the dictionary; the databases are linked by **values**, with
**no cross-database foreign keys**; relationships are managed through repository interfaces.

---

## 1. Original dictionary: `mykamus_6_0.db` (EXISTING)

Verified on 2026-11-29 (read-only) against the file in `app/src/main/assets/`:

```sql
CREATE TABLE `kamus` (`id` INTEGER, `arab_cari` TEXT, `arab_ori` TEXT, `arab_des` TEXT, `melayu` TEXT, `english` TEXT)
```

- One table, **79,016 rows**, `id` unique and contiguous (1 to 79,016) but **declared without a primary key**,
  **no indexes**, `user_version` 0, UTF-8, 4096-byte pages (9,916,416 bytes).
- Meaning of the columns, as read by `DatabaseHelper.queryKamus`: `arab_cari` is the Arabic search column
  (no harakat, but spelling variants are not normalized), `arab_ori` the vocalized headword (96.4% of rows
  carry harakat), `arab_des` a second Arabic term or synonym (empty in 52.0%), `melayu` and `english` the
  translations (English empty in 27.9%).
- The app copies the file out of the APK on first run (`DatabaseHelper.ensureDatabase`) and opens it
  read-only with one shared connection.
- Known data-quality issues (found by the audit; none are fixed, by design): 45 fully duplicated rows,
  two `#REF!` values in `arab_cari` (ids 31406 and 57800), one empty `arab_cari` (4789) and one empty
  `arab_ori` (6965), soft-hyphen characters in `melayu` ids 7751 and 7752, 5,843 headwords spread over
  more than one row.

**Constraints for MyKamus 2.0**

1. The file is never modified, replaced or deleted by the app or by any tool in this repository.
2. **`kamus.id` is a public identifier.** Users' bookmarks store it (`BookmarkRepository` identifies a word
   by `id`), and the linguistic mapping stores it. It must never be renumbered.
3. Improvements that need new columns or indexes (normalized Arabic keys, FTS) live in **other files**
   (see section 5), not in this one.
4. Provenance and copyright of the dictionary content are **UNKNOWN** and must be clarified by the owner
   before the content is redistributed in new forms.

---

## 2. Linguistic database: `mykamus_linguistic.db` (IMPLEMENTED, tested on the JVM)

### 2.1 What exists

| Piece | Where | Status |
|---|---|---|
| Schema, version, migrations | `data/linguistic/LinguisticSchema.kt` | IMPLEMENTED (tested) |
| SQL abstraction (`SqlDatabase`, `SqlRow`) | `data/linguistic/SqlDatabase.kt` | IMPLEMENTED (tested through the JDBC adapter) |
| Repository and writer | `data/linguistic/SqlLinguisticRepository.kt` over the interfaces in `domain/linguistic/` | IMPLEMENTED (tested) |
| Models | `domain/linguistic/LinguisticModels.kt` | IMPLEMENTED (tested) |
| Android binding | `AndroidSqlDatabase.kt`, `LinguisticDatabaseHelper.kt` (`SQLiteOpenHelper`), `LinguisticDatabase`, `di/LinguisticModule.kt` | IMPLEMENTED (not tested) |

The database is created **lazily** (the first time something asks for it) and **empty**: no roots, lemmas,
forms, mappings or sources are bundled. Nothing in the app asks for it yet.

### 2.2 Schema, version 1

The statements below are extracted from `LinguisticSchema.CREATE_V1` (they are the executed DDL, not a
paraphrase).

```sql
CREATE TABLE schema_metadata (
    key   TEXT PRIMARY KEY NOT NULL,
    value TEXT NOT NULL
);

CREATE TABLE data_sources (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    code           TEXT    NOT NULL UNIQUE,
    name           TEXT    NOT NULL,
    version        TEXT,
    license        TEXT,
    license_status TEXT    NOT NULL DEFAULT 'unreviewed'
                   CHECK (license_status IN ('unreviewed','approved','rejected')),
    attribution    TEXT,
    url            TEXT,
    notes          TEXT,
    created_at     INTEGER NOT NULL
);

CREATE TABLE roots (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    letters             TEXT    NOT NULL UNIQUE CHECK (length(letters) >= 2),
    letters_normalized  TEXT    NOT NULL,
    source_id           INTEGER REFERENCES data_sources(id) ON DELETE SET NULL,
    verification_status TEXT    NOT NULL DEFAULT 'unverified' CHECK (verification_status IN ('unverified','automatic','verified','rejected')),
    created_at          INTEGER NOT NULL,
    updated_at          INTEGER NOT NULL
);

CREATE INDEX idx_roots_normalized ON roots (letters_normalized);

CREATE TABLE lemmas (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    root_id             INTEGER REFERENCES roots(id) ON DELETE SET NULL,
    text                TEXT    NOT NULL CHECK (length(text) > 0),
    text_normalized     TEXT    NOT NULL CHECK (length(text_normalized) > 0),
    part_of_speech      TEXT,
    pattern             TEXT,
    source_id           INTEGER REFERENCES data_sources(id) ON DELETE SET NULL,
    verification_status TEXT    NOT NULL DEFAULT 'unverified' CHECK (verification_status IN ('unverified','automatic','verified','rejected')),
    created_at          INTEGER NOT NULL,
    updated_at          INTEGER NOT NULL
);

CREATE INDEX idx_lemmas_normalized ON lemmas (text_normalized);

CREATE INDEX idx_lemmas_root ON lemmas (root_id);

CREATE TABLE word_forms (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    lemma_id            INTEGER NOT NULL REFERENCES lemmas(id) ON DELETE CASCADE,
    form                TEXT    NOT NULL CHECK (length(form) > 0),
    form_normalized     TEXT    NOT NULL CHECK (length(form_normalized) > 0),
    morphology          TEXT,
    source_id           INTEGER REFERENCES data_sources(id) ON DELETE SET NULL,
    verification_status TEXT    NOT NULL DEFAULT 'unverified' CHECK (verification_status IN ('unverified','automatic','verified','rejected')),
    created_at          INTEGER NOT NULL,
    updated_at          INTEGER NOT NULL
);

CREATE INDEX idx_word_forms_normalized ON word_forms (form_normalized);

CREATE INDEX idx_word_forms_lemma ON word_forms (lemma_id);

CREATE TABLE dictionary_entry_mapping (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    dictionary_entry_id INTEGER NOT NULL CHECK (dictionary_entry_id > 0),
    lemma_id            INTEGER NOT NULL REFERENCES lemmas(id) ON DELETE CASCADE,
    mapping_type        TEXT    NOT NULL CHECK (mapping_type IN ('exact','variant','related')),
    confidence          REAL    CHECK (confidence IS NULL OR (confidence >= 0.0 AND confidence <= 1.0)),
    verification_status TEXT    NOT NULL DEFAULT 'unverified' CHECK (verification_status IN ('unverified','automatic','verified','rejected')),
    source_id           INTEGER REFERENCES data_sources(id) ON DELETE SET NULL,
    created_at          INTEGER NOT NULL,
    updated_at          INTEGER NOT NULL,
    UNIQUE (dictionary_entry_id, lemma_id, mapping_type)
);

CREATE INDEX idx_mapping_lemma ON dictionary_entry_mapping (lemma_id);
```

Foreign keys inside the database are enforced (`PRAGMA foreign_keys = ON`: the Android helper does this in
`onConfigure`, the tests do it on the connection). Timestamps are epoch milliseconds (UTC), supplied by
the application (injectable clock), never by the database.

### 2.3 Tables

| Table | Purpose | Notes |
|---|---|---|
| `schema_metadata` | Key/value facts about the file | `schema_version`, `arabic_normalizer_version`, `created_at`. |
| `data_sources` | Provenance of every imported row | `code` unique. `license_status` (`unreviewed`, `approved`, `rejected`) records whether the licence was reviewed: it is the gate before a dataset's data is shipped. |
| `roots` | Root letters (جذر) | `letters` has no diacritics or spaces and keeps hamza spellings (`أكل`); `letters_normalized` is the search key. At least two letters. |
| `lemmas` | Dictionary forms | `text` is the display form (vocalized when known), `text_normalized` the search key. `root_id` is optional (particles and loanwords have none). `part_of_speech` and `pattern` are free text, **not populated**. |
| `word_forms` | Inflected forms of a lemma | `form`, `form_normalized`, `morphology` (compact notation defined per data source). Deleted with their lemma. |
| `dictionary_entry_mapping` | Links original dictionary entries to lemmas | Section 2.4. |

### 2.4 Dictionary mapping (ADR-005)

`dictionary_entry_mapping` has its own primary key and these columns: `dictionary_entry_id` (the original
`kamus.id`), `lemma_id`, `mapping_type` (`exact`: the entry's headword is the lemma; `variant`: an
inflected, derived or spelling variant; `related`: related but not the same word), `confidence`
(0.0 to 1.0 or NULL), `verification_status`, `source_id`, `created_at`, `updated_at`.

- **No foreign key to the dictionary.** SQLite cannot enforce one across files. The link is by value, and
  the application is responsible for it (section 5). A test proves that an id which does not exist in any
  table is accepted, and another that real ids (1, 40001, 79016) are accepted and that the dictionary file
  is byte-for-byte unchanged afterwards.
- **Many-to-many.** One entry may map to several lemmas, and to the same lemma with different types; one
  lemma may be mapped from several entries. The uniqueness rule is `(dictionary_entry_id, lemma_id,
  mapping_type)`.
- **Both directions are optional.** An entry needs no mapping, a lemma needs no entry. Reading an entry
  without mappings returns an empty list; it is not an error.
- **Ordering of results.** Verified before automatic before unverified, then higher confidence first.
  Rejected mappings are hidden unless explicitly requested.

### 2.5 Trust model

`verification_status` (`unverified`, `automatic`, `verified`, `rejected`) exists on every content table.
**Automatic data never overwrites a person's decision**: if a mapping is `verified` or `rejected`, a later
import with `unverified` or `automatic` status is ignored and the stored row is returned unchanged
(`SqlLinguisticRepository.saveMapping`, tested). Only an explicit curation call
(`setMappingVerification`) changes a reviewed status. This is how ADR-009 ("AI must not silently overwrite
verified data") is enforced at the data layer.

### 2.5.1 Search keys and the normalizer version

`*_normalized` columns hold `ArabicNormalizer` output at the `SEARCH` level
(see `core/text/ArabicNormalizer.kt`); the display text is stored separately and never replaced. Lookups
(`findLemmasByText`, `findWordFormsByText`) normalize the query the same way and then rank lemmas whose
`MINIMAL` spelling equals the query's first, so an exact spelling beats a folded one. The normalizer's
`VERSION` is stored in `schema_metadata`: **when the normalization rules change, the version must be bumped
and every `*_normalized` column recomputed** by a migration (there is no such migration yet, because the
tables are empty).

### 2.6 Indexes

| Index | Serves | Proved by |
|---|---|---|
| `idx_lemmas_normalized` | lemma lookup by search key | query-plan test |
| `idx_lemmas_root` | lemmas of a root | query-plan test |
| `idx_word_forms_normalized` | form lookup by search key | query-plan test |
| `idx_word_forms_lemma` | forms of a lemma | query-plan test |
| `idx_roots_normalized` | root lookup by search key | query-plan test |
| `idx_mapping_lemma` | entries of a lemma | query-plan test |
| `sqlite_autoindex_dictionary_entry_mapping_1` (from the UNIQUE constraint) | mappings of an entry (leftmost column) | query-plan test |

### 2.7 Versioning and migrations

- The version lives in `PRAGMA user_version` (maintained by `SQLiteOpenHelper` on Android) and, for tools,
  in `schema_metadata.schema_version`. Current version: **1**.
- `LinguisticSchema.create` builds the current schema in one transaction. `upgrade(from, to)` runs the
  registered steps (`MIGRATIONS[v]` takes v to v+1) in **one transaction**: a failing step rolls back all
  of them. A missing step is an error. The machinery is tested with injected migrations; there is no real
  migration yet.
- **A database newer than the app is refused** (`onDowngrade` throws; `ensureCurrent` throws) and left
  untouched; the app never downgrades.
- Rules for adding version 2: additive and non-destructive only; add the migration; **add a test that a
  migrated v1 database equals a freshly created v2 one**; bump `VERSION` and the metadata.
- Changing a `CHECK` list (for example a new `mapping_type`) requires SQLite's table-rebuild procedure in a
  migration, because SQLite cannot alter a constraint in place.

### 2.8 How the file reaches the device (open decision)

Today the file is created empty on the device by the helper. For real content, the recommended approach
(**PROPOSED**, not decided) is the one the dictionary uses: ship a verified, read-only database as an
asset or a versioned data pack, with `schema_metadata` and `user_version` checked on open. Building that
pack is a tooling task that uses `LinguisticWriter` against a development copy. Only data whose
`data_sources.license_status` is `approved` may go into a shipped pack.

### 2.9 Backup

`res/xml/backup_rules.xml` and `data_extraction_rules.xml` exclude `domain="database"` entirely, so this
file is not backed up. That is correct for rebuildable, shippable content. See section 3.5 for why it is
**not** correct for the user database.

### 2.10 Grammar and sarf tables (PROPOSED, not created)

Sketches only; they must not be created, and must not be filled, before their datasets are reviewed.

| Table | Would hold |
|---|---|
| `verb_patterns` | Verb forms/patterns (وزن), their weak/strong classification and transitivity, per lemma |
| `conjugation_templates` | Deterministic sarf templates per pattern class (the rules ADR-008 relies on) |
| `conjugations` (optional) | Precomputed paradigms for verified lemmas, with `verification_status` |
| `nahwu_rules`, `irab_rules` | Structured rule definitions, each with a stable id, a plain-Malay and an academic explanation (ADR-007) |
| `examples` | Linguistic examples with provenance |
| `explanations` | Two-level explanations (`simple_ms`, `academic`) linked to lemmas, rules or forms |

---

## 3. User database: `mykamus_user.db` (PROPOSED)

### 3.1 Current storage (EXISTING, verified)

Bookmarks and search history are **not in SQLite**. They are JSON arrays written by Gson into one
SharedPreferences file, `KAMUS_APP`:

| Key | Content | Written by |
|---|---|---|
| `Kamus_Favorite` | `[{"id":42,"arab_0":"…","arab_1":"…","arab_2":"…","melayu":"…","english":"…"}, …]`, oldest first | `BookmarkRepository` |
| `Kamus_History` | `[{"id":5,"text":"water","type":"Offline","bahasa":"english"}, …]`, oldest first | `HistoryRepository` |

Both go through `PrefsTextStorage` → `JsonList` (Gson). The field names are the saved-data format and are
protected from R8 by `@Keep` (`KamusPersistenceTest`). A bookmark stores a **snapshot copy** of the
dictionary row, identified by `Kamus.id`. App settings (theme, "Search Suggestion", font size) are in the
default SharedPreferences, a different file.

### 3.2 Target tables (sketch)

```sql
-- Imported once from SharedPreferences, then authoritative.
bookmarks            (id PK, dictionary_entry_id INTEGER NOT NULL UNIQUE, position INTEGER NOT NULL,
                      snapshot_json TEXT, created_at INTEGER NOT NULL)
search_history       (id PK, text TEXT NOT NULL, language TEXT NOT NULL, type TEXT NOT NULL,
                      searched_at INTEGER NOT NULL, UNIQUE (text, language))

-- New in 2.0
vocabulary_entries   (id PK, dictionary_entry_id INTEGER, lemma_id INTEGER, custom_text TEXT,
                      added_at INTEGER NOT NULL, source TEXT)           -- at least one of the three is set
vocabulary_folders   (id PK, name TEXT NOT NULL, parent_id INTEGER REFERENCES vocabulary_folders(id),
                      sort_order INTEGER NOT NULL)
vocabulary_folder_items (folder_id, vocabulary_id, PRIMARY KEY (folder_id, vocabulary_id))
notes                (id PK, vocabulary_id INTEGER REFERENCES vocabulary_entries(id) ON DELETE CASCADE,
                      body TEXT NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)
flashcards           (id PK, vocabulary_id INTEGER UNIQUE REFERENCES vocabulary_entries(id) ON DELETE CASCADE,
                      due_at INTEGER, interval_days REAL, ease REAL, repetitions INTEGER, lapses INTEGER,
                      last_reviewed_at INTEGER)                            -- spaced-repetition state
quiz_sessions        (id PK, started_at INTEGER NOT NULL, mode TEXT NOT NULL, source TEXT)
quiz_answers         (id PK, session_id INTEGER REFERENCES quiz_sessions(id) ON DELETE CASCADE,
                      vocabulary_id INTEGER, correct INTEGER NOT NULL, answered_at INTEGER NOT NULL,
                      response_ms INTEGER)
user_meta            (key PK, value NOT NULL)                              -- schema version, import marker
```

`dictionary_entry_id` and `lemma_id` are values pointing to other databases (no foreign keys). Whether app
**settings** move into this database is an open question; the recommendation is to keep them in
SharedPreferences (`androidx.preference` needs it) and move only content-related options.

### 3.3 Bookmark and history migration strategy (PROPOSED; nothing is migrated in Sprint 0)

1. Add `UserDatabase` with the schema above **empty**, behind a switch that is off by default.
2. A one-time, **idempotent** importer reads the two JSON keys with the same decoding as today's
   repositories and writes them in **one transaction**. Uniqueness (`bookmarks.dictionary_entry_id`,
   `search_history(text, language)`) makes a re-run harmless; `user_meta` records the import. History gets
   synthesized, strictly increasing timestamps that preserve the saved order.
3. **Verify** before trusting the result: same number of bookmarks, same set of ids, same history order.
   On any mismatch, abort and leave SharedPreferences authoritative.
4. Swap the implementation behind `BookmarkRepository`/`HistoryRepository` (their `StateFlow` API stays),
   with **dual-write** to SharedPreferences for at least one release.
5. **Never delete** the SharedPreferences data in the same release. Removal is a separate, later release
   after the migration has been observed to be safe. Rollback = turn the switch off; the old data is
   intact.
6. Required tests: the legacy JSON fixtures already pinned by `KamusPersistenceTest`; empty, corrupt and
   duplicated lists; very large lists; a process killed mid-import; restore from Auto Backup on a new
   device.

Do not create a second bookmark or history implementation next to the existing one: the migration swaps
the storage behind the existing repositories.

### 3.4 Domain models

The vocabulary, folder, note, flashcard and quiz models above are the intended shape; they are
**FUTURE** and have no code. Flashcards use the standard spaced-repetition fields (`due_at`,
`interval_days`, `ease`, `repetitions`, `lapses`); the exact scheduling algorithm is a later decision.

### 3.5 Backup warning (must be fixed before the user database ships)

The existing backup rules exclude **all** databases (`<exclude domain="database" path="." />`). That is right for the
dictionary and the linguistic database, but it would silently exclude `mykamus_user.db`, which holds the
user's own data, from Auto Backup and device transfer. Users would lose their data on a new phone, while
today their bookmarks (in SharedPreferences) are backed up. Before the user database ships, the rules must
exclude only the two content databases by name and include `mykamus_user.db`.

---

## 4. Cross-database integrity (application level)

- No `ATTACH`, no cross-database foreign keys. The repositories are the only place that knows both sides.
- `kamus.id` is immutable (section 1). If the dictionary is ever revised, ids must be preserved, or a
  remap table must ship with the revision. **PROPOSED:** record an identifier of the dictionary revision
  (for example its SHA-256) in the linguistic metadata so a mismatch can be detected. Not implemented.
- Orphans are tolerated by design: a mapping whose entry no longer exists is an empty lookup, not a crash.
  An import tool should validate entry ids against the dictionary before writing mappings.

## 5. Search keys beyond Sprint 2 (PROPOSED)

`ArabicNormalizer` produces search keys. Since Sprint 2 it feeds a query-side fallback (`KamusSql.queryVariants`) in the
existing search (**IMPLEMENTED (tested)**). It is **not** used to build stored keys, and the `QueryUtils`/`LIKE` rules are
unchanged.

A stored key would have to live in a **separate** file (for example `mykamus_search.db` with a normalized key per
dictionary `id`), so that the original database stays untouched. **FTS5 is not an option**: it is not available in the
platform SQLite on the API 24 emulator (SQLite 3.9.2) nor on the API 36 emulator (3.44.3); FTS3/FTS4 are
(Sprint 1, `SEARCH_BASELINE.md`). Sprint 2 measured a key file on both emulators: one-time build 0.45 to 0.82 s,
2.5 MB, about 14.5 ms per query against about 28 ms for the current search; in-memory keys were rejected
(`SEARCH_BASELINE.md` section 6). A key file would have to run **after** the current rules, not instead of them,
because the rules (definite article, plural endings, first-letter swap) find 79% to 99% of the inflected probes
and a normalized key finds almost none.

**Benchmark requirements before any further search-engine change** (PROPOSED). Sprint 1 and 2 ran an emulator-only first pass; real devices have not been measured:

- *Devices:* at least one low-end device on API 24 to 26, one mid-range and one recent device, plus the emulator
  for repeatability. Measure on the release (R8) build, not on debug.
- *Data:* the real 79,016-row dictionary; the same file for every candidate.
- *Queries:* plain and vocalized Arabic, alef/hamza and ya/ta-marbuta variants, one-, two- and many-character
  inputs, multi-word input, Malay with apostrophes, English; both exact and non-matching terms.
- *Metrics:* median and 95th-percentile latency (cold and warm), index build time, index size on disk,
  APK size delta, peak memory.
- *Correctness gate:* for a fixed query set, the new engine must return a superset of what the current
  engine returns in the same or better order, or each difference must be reviewed and accepted. The current
  engine's results are the golden reference.
- *Platform check:* verify that the SQLite on API 24 and above supports the chosen feature, or bundle a SQLite
  build; record the SQLite version seen on each device. (FTS5 is known to be unavailable, see above.)
