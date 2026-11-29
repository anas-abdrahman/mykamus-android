# ADR-005: Dictionary ID mapping

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-003, ADR-004

## Context
The linguistic data must refer to dictionary entries without modifying the dictionary, and SQLite cannot
enforce foreign keys between database files.

## Decision
The linguistic database contains `dictionary_entry_mapping` with its own primary key, the original
`dictionary_entry_id` (= `kamus.id`), a `lemma_id`, a `mapping_type`, an optional `confidence`, a
`verification_status`, a `source_id` and timestamps. The link is **by value**, managed by the application
through repository interfaces; there is **no cross-database foreign key**. The mapping is many-to-many:
one entry may map to several lemmas (or to one lemma in several ways), and neither side requires the other.

## Consequences
- Orphaned values are possible and must be tolerated (an empty lookup, not a crash).
- `kamus.id` must never change; a dictionary revision must keep ids or ship a remap.
- Import tooling validates entry ids against the dictionary.

## Implementation status
**IMPLEMENTED (tested).** Table, indexes and CHECK/UNIQUE constraints in `LinguisticSchema`; reading and
writing in `SqlLinguisticRepository`. Tests cover multiple mappings for one entry, one lemma from several
entries, an entry with no mapping, a lemma with no entry, constraint violations, real dictionary ids, and
the rule that automatic data does not overwrite verified data. The mapping table is **empty**: no mapping
has been produced.
