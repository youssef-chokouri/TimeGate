# Project memory

Shared memory for Claude Code on both machines. Keep it current: add a line when the user states a
preference or a fact that the code and git history do not show. No personal data or secrets here.

## The user
- TimeGate is for their own use only (sideload, no Play Store). English UI only for now.
- English is not their first language: use short, simple sentences and examples. Explain terms (e.g. "MVP").
- Develops on a work PC (no Android SDK, none will be installed) and at home (Android Studio,
  real device and emulator). Code moves between them with git.

## How to work
- All test work goes to the `tester` subagent on Haiku.
- No CI. Tests run locally.
- Do not use the `ui-ux-pro-max` plugin.
- Follow `docs/PROMPT.md`: one phase at a time, stop after each, wait for "continue".
- On the work PC, Claude cannot push (SSH key denied); the user pushes.
- On the work PC, ktlint and detekt skip the Android modules. Before committing Android code, run them from a
  throwaway Gradle project whose source folders point at `app/` and `platform/` (lint needs no SDK).

## Where the state is
- `PROGRESS.md`: what is done, what is next. Read it first.
- `DECISIONS.md`: every deviation and answered question.
- `docs/PLAN.md`: the spec (answers to open questions are in §13).
- `docs/PROMPT.md`: the implementation instructions.

## Lessons
- Never edit project files with PowerShell `Get-Content`/`Set-Content` (BOM and encoding damage). Use the Edit tool, sed or perl.
- After an engine or data change, a build can fail with "snapshots differs": run `:data:clean :platform:clean :app:clean`.
