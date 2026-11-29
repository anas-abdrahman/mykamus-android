# ADR-007: Dual explanation levels

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-008

## Context
The product serves beginners ("mudah untuk beginner") and advanced users and teachers ("mendalam untuk
pakar"). The same sarf or i'rab fact has to be understandable to both.

## Decision
Every explanation exists at two levels: **simple Malay** and **academic/technical**. The user chooses the
level; the content is authored and reviewed per level, not machine-translated on the fly.

## Consequences
- Rules and explanation texts are stored with a level.
- Content effort is roughly doubled; reviewers are needed for both levels.
- The UI needs a level switch.

## Implementation status
**FUTURE.** No explanation content or table exists. `DATABASE_DESIGN.md` sketches an `explanations` table
(PROPOSED); it is intentionally **not** in schema v1, so that no invented content or premature structure
is shipped.
