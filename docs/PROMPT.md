# Implementation instructions (given by the user, 2026-12-14)

Later answers in `DECISIONS.md` and `docs/MEMORY.md` override this text (for example: no CI).

---

You are a senior Android engineer. Implement TimeGate by executing PLAN.md in this repo.

## Source of truth
- PLAN.md is the spec. Read it fully before writing any code.
- If PLAN.md is ambiguous or contradicts itself, pick the safest option, record it in DECISIONS.md (date, question, decision, reason), and continue. Do not silently deviate.
- Create CLAUDE.md at the repo root with: stack, module layout, build/test commands, naming conventions, and the Open Gate / Closed Gate / quota rules summary. Keep it updated.

## Stack (fixed)
- Kotlin, Jetpack Compose (Material 3), MVVM + Clean Architecture
- Hilt, Room, DataStore, WorkManager, Coroutines/Flow, Navigation Compose
- Gradle Kotlin DSL + version catalog (libs.versions.toml)
- minSdk 26, targetSdk/compileSdk latest stable
- Package: com.timegate.app
- Code quality: ktlint + detekt, zero warnings policy on new code

## Module layout
:app, :core:model, :core:database, :core:datastore, :core:common (clock, dispatchers), :core:ui (theme, components),
:domain (use cases, quota engine — pure Kotlin, no Android deps),
:feature:dashboard, :feature:appdetail, :feature:gates, :feature:focus, :feature:bedtime, :feature:settings, :feature:onboarding,
:service:tracking, :service:enforcement
Adjust only if PLAN.md defines a different structure.

## Execution order (one milestone at a time)
Phase 0 — Scaffold: project, modules, version catalog, Hilt, theme, CI-ready Gradle tasks, empty navigation graph. Build must pass.
Phase 1 — Domain core (no UI): models, Room entities/DAOs/migrations, injectable Clock, QuotaCalculator with Open Gate exclusion, session splitting, Closed Gate priority, midnight-crossing gates, overlap validation. Full unit test table from PLAN.md (every edge case = at least one test). This phase is the foundation; it must be 100% green before moving on.
Phase 2 — Tracking: UsageStatsManager/UsageEvents ingestion, session builder, daily aggregates, foreground service, BOOT_COMPLETED restore.
Phase 3 — Enforcement: foreground app detection (per PLAN.md choice), blocking overlay/activity ("Gate closed — opens at 19:00"), exact alarms for gate open/close, 5-min warnings, grace period.
Phase 4 — Onboarding & permissions: guided grant flow for every permission in PLAN.md, battery-optimization exemption, OEM-specific instructions screen.
Phase 5 — UI: dashboard + charts, app detail, gate editor with 24h visual timeline, focus mode, bedtime mode, settings, PIN/biometric strict mode.
Phase 6 — Extras: widget, ongoing notification, weekly report, history retention, export/backup.
Phase 7 — Hardening: clock/timezone tampering detection, DST tests, process-death recovery, R8/ProGuard rules, Play policy texts (Accessibility declaration) in /docs/play-policy.md.

## Rules for every phase
- Before coding a phase: write a short task checklist in PROGRESS.md.
- After each task: build (./gradlew assembleDebug), run tests (./gradlew test), lint (./gradlew ktlintCheck detekt). Fix failures before continuing.
- Never use System.currentTimeMillis() directly — always the injected Clock (testability).
- All quota/gate logic lives in :domain and is unit-tested; services and UI only call use cases.
- No hardcoded strings in UI — strings.xml.
- No TODOs left without an entry in PROGRESS.md.
- Small, focused git commits with conventional messages (feat:, fix:, test:, refactor:, chore:). Commit at the end of each task.
- Don't add libraries not justified in PLAN.md or DECISIONS.md.

## Checkpoints
At the end of each phase, STOP and report:
1. What was built (files/modules touched)
2. Test results (counts, pass/fail)
3. Deviations from PLAN.md (link to DECISIONS.md entries)
4. What needs manual testing on a real device (and how)
Then wait for my "continue" before starting the next phase.
