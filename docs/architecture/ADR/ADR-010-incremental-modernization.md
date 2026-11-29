# ADR-010: Incremental modernization

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-001, ADR-003

## Context
The app works and has users. Phases 1 to 6 modernized the toolchain, data layer, UI, release setup,
architecture and saved-data screens. MyKamus 2.0 builds on that.

## Decision
Modernize incrementally; do **not** rewrite the whole app. Changes are additive where possible, isolated
on branches, reviewable, reversible and covered by tests. Existing behavior and saved data are preserved.
No major dependency is upgraded just for the sake of it.

## Consequences
- Old and new styles coexist for a while (for example `QueryUtils` and the new normalizer).
- New capabilities are added beside existing code behind interfaces, then adopted.
- Every step is verified by the existing test suite plus new tests.

## Implementation status
**Followed in Sprint 0.** Only new files were added (code, tests, documentation). No existing source,
resource, Gradle file, asset or database was modified; the existing search, bookmarks, history, ads and
dependencies are untouched. The new code is not referenced by any screen, and release builds shrink it away.
