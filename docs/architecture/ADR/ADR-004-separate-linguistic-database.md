# ADR-004: Separate linguistic database (and a separate user database)

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-003, ADR-005, [DATABASE_DESIGN.md](../DATABASE_DESIGN.md)

## Context
The dictionary is a translation table; it has no roots, lemmas, forms, morphology or grammar. Adding those
inside it would change a file the app must preserve (ADR-003) and mix curated linguistic data with
user data.

## Decision
Three stores: the original dictionary; **`mykamus_linguistic.db`** for roots, lemmas, word forms,
morphology, verb patterns, sarf conjugations, nahwu and i'rab rules, examples, dictionary-entry mappings
and dataset source metadata; **`mykamus_user.db`** for bookmarks, history, vocabulary, folders, notes,
flashcards, quiz progress and preferences. The dictionary is **not copied** into the linguistic database.

## Consequences
- Linguistic data can be versioned, replaced and shipped independently of the dictionary and of user data.
- The user database must be backed up; the content databases need not be (see the backup warning in
  DATABASE_DESIGN.md).
- Cross-store relationships need application-level handling (ADR-005).

## Implementation status
- `mykamus_linguistic.db`: **IMPLEMENTED (tested)**: schema v1, versioning with migrations, repository,
  writer; created **empty** (no unverified content). Only grammar and sarf tables are **PROPOSED**
  (documented, not created). Its Android binding is **IMPLEMENTED (not tested)**.
- `mykamus_user.db`: **PROPOSED** (design and migration strategy in DATABASE_DESIGN.md).
