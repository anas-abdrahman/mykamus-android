# ADR-002: Offline-first architecture

- **Status:** Accepted (approved by the product owner in the Sprint 0 brief, 2026-11-29)
- **Related:** ADR-004, ADR-009

## Context
The app is a dictionary and learning tool used by students and teachers, often with poor connectivity.
It is free, supported by ads. Today the only network users are ads, ad consent, analytics and crash
reporting.

## Decision
All core functionality works with no network: dictionary lookup, search, bookmarks and history, and, as
they are built, linguistic analysis, vocabulary and learning. Data ships inside the APK or as versioned,
downloadable data packs that are stored on the device. The network may add optional things (ads,
analytics, an optional AI assistant, pack updates) but is never required to use a feature.

## Consequences
- No feature may need a server round-trip to produce its result.
- Data size matters: APK size, packs and on-device performance must be measured.
- Content updates need a versioning and delivery mechanism (data packs).
- Behavior without a network must be tested; ad consent and ads in airplane mode are **UNKNOWN** today.

## Implementation status
**EXISTING for the dictionary.** The dictionary and the spell-suggestion word lists are bundled; the
suggestion index is built on the device. The linguistic database is local and empty. Data packs and an
offline-behavior test (airplane mode) are **not implemented**.
