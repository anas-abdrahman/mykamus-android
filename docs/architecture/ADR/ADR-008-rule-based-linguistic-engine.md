# ADR-008: Rule-based linguistic engine

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-006, ADR-009, ADR-004

## Context
Sarf, nahwu and i'rab need correct, explainable, testable results. Most freely available linguistic
datasets are GPL, non-commercial or restricted (found by the audit; to be re-verified), so data cannot be
adopted without a licence review.

## Decision
Linguistic analysis uses **deterministic rules and structured linguistic datasets**. Rules are explicit
and testable (golden test sets reviewed by an Arabic-language reviewer). Data enters the linguistic
database only with a recorded source and a reviewed licence (`data_sources.license_status`) and with
`verification_status`. AI is not part of the core path (ADR-009).

## Consequences
- Results are reproducible and can be explained.
- Coverage grows with reviewed data and rules, not automatically.
- A reviewer and golden test sets are prerequisites for each engine.
- Licence due diligence gates every dataset.

## Implementation status
**Foundation only.** Implemented (tested): the tables for sources, roots, lemmas, word forms and
mappings with verification and licence-status fields; the Arabic normalization used for lookups. **No
engine, rule or dataset exists**: no sarf, nahwu, i'rab or word-intelligence code, and no linguistic
content in the database.
