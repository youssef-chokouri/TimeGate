# TimeGate

Android screen-time app: per-app gates (time windows open or closed) plus a daily quota.
Spec: `docs/PLAN.md`. Deviations: `DECISIONS.md`. Status and TODOs: `PROGRESS.md`.

@docs/MEMORY.md

## Stack
Kotlin, Jetpack Compose (Material 3), MVVM + Clean Architecture, Hilt, Room, DataStore, WorkManager,
Coroutines/Flow, Navigation Compose. Gradle Kotlin DSL + `gradle/libs.versions.toml`.
minSdk 26, compile/targetSdk 37, JDK 17. Package `com.timegate.app`.

## Modules
| Module | Kind | Holds | Depends on |
|---|---|---|---|
| `:engine` | pure Kotlin/JVM (the "domain" layer) | models, interval math, gates, quota, decisions, parser | nothing |
| `:data` | Android library | Room, DataStore, repositories | `:engine` |
| `:platform` | Android library | tracking, enforcement, scheduling, permissions | `:data`, `:engine` |
| `:app` | Android app | Compose UI, ViewModels, Hilt wiring, widget | all |
| `:data-jvm-test` | test only, pure JVM | database tests; compiles `:data` sources (keep `:data` free of Android imports) | `:engine` |

Android modules are included only when an SDK with `platforms/` exists.

## Commands
```
./gradlew assembleDebug test ktlintCheck detekt   # both machines
./gradlew lintDebug                               # SDK machines only
./gradlew ktlintFormat
```
Work PC has no Android SDK: only `:engine` and `:data-jvm-test` build there. Android modules are compiled at home. No CI.
Home PC: Android Studio + device, `connectedDebugAndroidTest` there.

## Rules
- All quota/gate logic lives in `:engine` and is unit-tested. Services and UI only call it.
- Never `System.currentTimeMillis()`; use the injected clock. `:engine` takes `now` and `zone` as parameters.
- No hardcoded UI strings (`strings.xml`). Zero warnings (compiler, lint, ktlint, detekt).
- New library only if justified in PLAN.md or DECISIONS.md.
- No TODO without an entry in PROGRESS.md.
- Small commits: `feat:`, `fix:`, `test:`, `refactor:`, `chore:`, `docs:`.
- Test work goes to the `tester` subagent (`.claude/agents/tester.md`, Haiku).

## Naming
Packages `com.timegate.<module>.<area>`; app features under `com.timegate.app.feature.<name>`.
`XxxScreen` + `XxxViewModel` + `XxxUiState`; `XxxRepository`; Room `XxxEntity` / `XxxDao`.

## Gate and quota rules (PLAN §4)
- Priority: bedtime > focus > Closed Gate > Open Gate > quota.
- Open Gate time is not counted toward the daily limit and stays usable when the quota is gone.
- Optional Open Gate cap is per gate instance (an overnight gate has one budget).
- Closed Gate blocks regardless of quota.
- Intervals are half-open `[start, end)`. `end <= start` in gate minutes means it crosses midnight; `1440` = end of day.
  Days mask = day the gate starts.
- Quota day = 07:00 to 07:00 local time in the current zone (23 h / 25 h on DST); `quotaDate(now, zone)` names it.
- Same-type gates must not overlap (rejected by validator).
- Time inside a Closed Gate never uses quota.
- Cap reached = blocked until the gate ends.
- Extra time: 1/5/10 min, once per app per day, not in strict mode.
- Strict mode: loosened rules apply next day 07:00.
- Only visible apps count (split screen yes, background audio no).
- Group limit: one shared daily limit on top of each member's own rule; no extra time against it.
- Strict mode refuses any change that loosens the group or the pause list.

## Tooling per machine
Plugins caveman, ponytail, superpowers come from `.claude/settings.json` (`ui-ux-pro-max` disabled).
Install by hand: rtk (github.com/rtk-ai/rtk), token-savior (github.com/Mibayy/token-savior),
code-review-graph (github.com/tirth8205/code-review-graph).

## New machine
1. `git pull`, open the folder in Claude Code, trust it, accept the plugin install prompt.
2. Install rtk, token-savior and code-review-graph (links above).
3. Open the folder once in Android Studio: it creates `local.properties` (SDK path).
4. JDK 17. Then `./gradlew assembleDebug test ktlintCheck detekt lintDebug`.
5. Say "continue" to resume from `PROGRESS.md`.
