# ADR-003: Preserve the original dictionary database

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-004, ADR-005, [DATABASE_DESIGN.md](../DATABASE_DESIGN.md)

## Context
`mykamus_6_0.db` holds 79,016 entries (table `kamus`) compiled over years. Users' bookmarks identify words
by `kamus.id`. Its provenance and licence are not documented. It has data-quality issues but works.

## Decision
The original dictionary is preserved: the file is not modified, replaced or deleted; the `kamus` table and
its columns stay; every `kamus.id` stays. The app opens it read-only. Improvements (normalized keys,
FTS, linguistic data) go into other files.

## Consequences
- Existing behavior and saved user data keep working.
- Data cleaning is done on copies or as overlays, never in place.
- Some improvements cost extra storage (a separate search index).

## Implementation status
**EXISTING and verified.** The file is byte-identical to `main`'s (git blob `58018518…`; SHA-256
`e3f2b38b…` recorded in the sprint report). `DatabaseHelper` opens it `OPEN_READONLY`. A Sprint 0 test
(`SqlLinguisticRepositoryTest.mappingsUseTheRealDictionaryIdsByValueAndNeverTouchTheDictionaryFile`)
asserts that linguistic operations leave the file unchanged.
