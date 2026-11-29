# ADR-001: Modular monolith

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-010, [MODULE_BOUNDARIES.md](../MODULE_BOUNDARIES.md)

## Context
MyKamus is a single Android module of about 8,000 lines (4,226 Kotlin, 3,860 Java of which 3,705 are a
vendored search view). MyKamus 2.0 adds many capabilities (word intelligence, sarf, nahwu, i'rab, a text
analyzer, vocabulary and learning, an optional assistant). They must stay separable, but the team and the
codebase are small and the app must remain one offline application.

## Decision
MyKamus 2.0 is a **modular monolith**: one deployable app and one Gradle module (`:app`). Capabilities are
separated by package boundaries and explicit interfaces, and the boundaries are enforced by tests.
Splitting into Gradle modules is deferred until a concrete need (build time, ownership, dynamic delivery)
justifies it.

## Consequences
- Simple build, one DI graph, no inter-process or network boundaries.
- Boundaries depend on discipline and tests, not on the compiler. `ArchitectureBoundariesTest` covers the
  rules that can be checked from imports.
- A later split into Gradle modules is possible because dependencies already point one way.

## Alternatives considered
- Multiple Gradle modules now: rejected as premature (extra Hilt/KSP wiring and build configuration for
  no present benefit).
- Services or a backend: rejected; the product is offline-first (ADR-002).

## Implementation status
**PARTIALLY IMPLEMENTED.** Packages `core/text`, `domain/linguistic` and `data/linguistic` exist and four
architecture tests enforce rules R2, R8, R9, R10. The feature packages are **not created**. See
`MODULE_BOUNDARIES.md`.
