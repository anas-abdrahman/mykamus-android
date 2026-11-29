# ADR-009: AI is an optional supporting service

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-002, ADR-008

## Context
AI can help draft explanations, propose lemma mappings and suggest candidates, but it can be wrong,
needs a network (or a large on-device model) and can cost money.

## Decision
AI is an **optional supporting service**, never a mandatory dependency of core offline functionality, and
never a mandatory paid dependency. Its output is labelled as machine-generated, enters the data only as
`automatic` or `unverified`, and **never silently overwrites verified linguistic data**.

## Consequences
- Every feature works with the assistant switched off or absent.
- The assistant is behind an interface in a replaceable `service` layer.
- Review (promotion to `verified`) is a human action.

## Implementation status
- The **protection rule is IMPLEMENTED (tested)** at the data layer: `SqlLinguisticRepository.saveMapping`
  returns an existing `verified`/`rejected` mapping unchanged when the incoming data is not a human
  decision; only `setMappingVerification` (an explicit curation call) changes reviewed status.
- **No AI integration exists** (no client, no interface, no configuration). **FUTURE.**
