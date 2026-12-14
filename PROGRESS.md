# Progress

Phases follow the implementation prompt; scope and estimates in `docs/PLAN.md` §12.

## Phase 0 — Scaffold
- [x] Gradle wrapper, version catalog, settings with SDK detection
- [x] Modules `:engine`, `:data`, `:platform`, `:app`
- [x] Hilt, Material 3 theme, navigation graph with one placeholder
- [x] ktlint + detekt, warnings as errors
- [x] Build, test, lint green on work PC (`:engine`)
- [ ] Android modules compile and run on the home PC

## Open items / TODOs
- none

## Phase 1 — Domain core
- [x] Models, interval math, gate expansion
- [x] Quota calculator, decision engine
- [x] Gate validator, strict-mode delay, extra time
- [x] Session parser, clock anomaly detector
- [x] Unit tests for every row of PLAN §11 (Q1–Q37)
- [x] Room entities, DAOs, schema v1
- [x] Injected clock (Hilt)

Moved to later phases:
- Focus / bedtime blocking in the decision engine (Phase 5, with those features).
- "Merge into …" suggestion for overlapping gates (Phase 5, gate editor).
- DAO and migration tests (need an Android SDK: home PC).
- Room schema export (`data/schemas/`) is produced by the first build at home: commit it.
- Database Hilt module: added in Phase 2 with the first repository.
