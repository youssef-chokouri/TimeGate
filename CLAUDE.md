# TimeGate

Android screen-time app (Kotlin, Compose, Room, Hilt). Full plan: `docs/PLAN.md`.

## Two machines
- **Work PC**: no Android SDK. Write code anywhere, but build/test only `:engine` (`./gradlew :engine:test`). Push; CI compiles the Android modules.
- **Home PC**: Android Studio + device. `git pull`, full build, device tests, push.
- Keep gate/quota/decision logic in `:engine` (pure Kotlin, no Android imports) so it is testable on both.

## Tests
- All test work (writing, running, test tables) goes to the `tester` subagent (`.claude/agents/tester.md`, runs on Haiku).

## Tooling (install on each machine)
- Plugins caveman, ponytail, superpowers: declared in `.claude/settings.json`; accept the install prompt when trusting the repo. `ui-ux-pro-max` is disabled here.
- rtk (github.com/rtk-ai/rtk): install binary + Claude hook per its README.
- token-savior (github.com/Mibayy/token-savior): MCP server, install per README.
- code-review-graph (github.com/tirth8205/code-review-graph): install per README.
