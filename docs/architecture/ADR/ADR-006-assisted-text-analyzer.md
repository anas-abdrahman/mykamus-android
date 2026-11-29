# ADR-006: Assisted text analyzer

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-008, ADR-009

## Context
Classical Arabic is usually unvocalized, and an unvocalized form is ambiguous. In the dictionary itself,
15.5% of the unvocalized headword forms correspond to more than one vocalized headword (measured in the
audit). Fully automatic analysis of arbitrary classical sentences is not reliable.

## Decision
The text analyzer is **assisted**: it presents candidate analyses for each word (with the dictionary
meaning, and the confidence or source where known) and lets the user choose. It does not present one
automatic answer as fact.

## Consequences
- The result of an analysis is a set of candidates plus the user's selection, not a single parse.
- The UI must support choosing and showing why a candidate was offered.
- Reviewed, pre-analyzed texts can still be shown with fixed analyses, labelled as such.
- Quality depends on the linguistic data (ADR-008), which does not exist yet.

## Implementation status
**FUTURE.** No analyzer, tokenizer, clitic segmenter or candidate model exists. Sprint 0 added only
the building blocks it will need: search-key normalization and the lemma/word-form/mapping tables
(empty). Assisted analysis does not work today.
