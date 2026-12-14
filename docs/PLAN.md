# TimeGate — Implementation Plan

> Android screen-time app where every monitored app has **gates**: time windows when it is open or closed, plus a daily quota.
> Status: plan only, no code yet. Date: 2026-12-14.

## 0. Assumptions & dev workflow

### Assumptions (change these if wrong — see §13 for open questions)

| # | Assumption |
|---|---|
| A1 | Package `com.timegate.app`, app name "TimeGate" everywhere (UI, notifications, module names). |
| A2 | minSdk 26, targetSdk = latest stable at project start (assume 36; verify when creating the project). `java.time` is native on API 26, so no core-library desugaring is needed. |
| A3 | Single user, single device, no account, no network permission in MVP/v1. |
| A4 | Distribution target is Google Play, so Play policy constrains design (§9). A sideload-only build would relax §9. |
| A5 | "Day" = local calendar day in the device's **current** timezone; quota resets at local 00:00. |
| A6 | Usage counts when the app has a **visible** window (full screen, split screen, PiP). Background audio does not count. |
| A7 | Priority: Closed Gate > Open Gate > quota (from the brief). |
| A8 | Solo developer; estimates in §12 are for one person, part time not assumed. |

### Two-machine workflow

| Machine | Has | Does |
|---|---|---|
| **Work PC** (this one) | JDK 17 (`JAVA_HOME`), IntelliJ IDEA, git, Claude Code. **No Android SDK**, none will be installed. | Writes all code. Builds and tests only the pure-Kotlin `:engine` module (`./gradlew :engine:test`). Commits + pushes. |
| **Home PC** | Android Studio + SDK + real device(s). | `git pull`, full build, instrumented tests, on-device checks, fixes, push. |
| **GitHub Actions** | Ubuntu runner with Android SDK preinstalled. | On every push: `./gradlew :engine:test assembleDebug testDebugUnitTest lint`; uploads debug APK as artifact. Gives the work PC compile feedback on Android code without an SDK. |

How this shapes the architecture:

- All gate/quota/decision logic and the UsageEvents → session parser live in **`:engine`, a plain Kotlin/JVM module** (no Android imports). That is the hardest, most edge-case-heavy code, and it is 100% developable and testable on the work PC.
- `settings.gradle.kts` includes Android modules only when an SDK is found, so Gradle does not fail on the work PC:

```kotlin
// settings.gradle.kts (sketch)
include(":engine")
val hasSdk = System.getenv("ANDROID_HOME") != null ||
    file("local.properties").takeIf { it.exists() }?.readText()?.contains("sdk.dir") == true
if (hasSdk) include(":app", ":data", ":platform")
```

- `local.properties` is git-ignored (different `sdk.dir` per machine).
- Work PC note: `PATH` resolves `java` to 1.8, but `JAVA_HOME` is 17.0.2. `gradlew` uses `JAVA_HOME`, so it works; IntelliJ must also be set to JDK 17 for the Gradle JVM.

### Claude Code tooling (same on both machines)

| Tool | What | Shared via repo? |
|---|---|---|
| caveman, ponytail, superpowers | Claude Code plugins | Yes: `.claude/settings.json` declares the marketplaces + `enabledPlugins`; Claude Code on the home PC prompts to install them when the repo is trusted. `ui-ux-pro-max` is explicitly **disabled** for this project. |
| `tester` subagent | Writes and runs **all tests** (unit, Room, instrumented, test tables) on **Haiku** | Yes: `.claude/agents/tester.md` (`model: haiku`). |
| rtk (rtk-ai/rtk) | Bash-output compression via a PreToolUse hook | No — machine-level binary + global hook; install on home PC per its README. |
| token-savior (Mibayy/token-savior) | MCP server for symbol-level code navigation | No — machine-level MCP config (path differs per machine); install per its README. |
| code-review-graph (tirth8205/code-review-graph) | Code graph for reviews | Not installed on work PC yet; install on both per its README. |

Setup checklist for the home PC is in [`CLAUDE.md`](../CLAUDE.md).

---

## 1. Architecture

### Layers

```
┌──────────────────────────────── :app (Android, Compose) ────────────────────────────────┐
│ UI screens + ViewModels (MVVM), navigation, widget (Glance), Hilt wiring, BlockActivity │
└───────────────┬─────────────────────────────────────────────────────────┬───────────────┘
                │ uses                                                    │ uses
┌───────────────▼──────────── :data (Android) ─────────┐   ┌──────────────▼──── :platform (Android) ─────────┐
│ Room DB + DAOs, DataStore settings, repositories     │   │ UsageEvents ingestion, AccessibilityService,    │
│ (implement :engine ports)                            │   │ notification listener, alarms, WorkManager,     │
└───────────────┬──────────────────────────────────────┘   │ boot/time receivers, enforcement, OEM helpers   │
                │                                          └──────────────┬──────────────────────────────────┘
                └──────────────────────┬──────────────────────────────────┘
                              ┌────────▼──────── :engine (pure Kotlin/JVM) ─────────┐
                              │ models, interval math, gate expansion, quota calc,  │
                              │ decision engine, event→session parser, validation,  │
                              │ clock-anomaly detector. No Android. No DI.          │
                              └─────────────────────────────────────────────────────┘
```

Dependency rule: `:app → :data, :platform, :engine`; `:data → :engine`; `:platform → :data, :engine`; `:engine → nothing` (kotlin stdlib + coroutines-core only).

Four modules, not a module per feature: a solo project does not need the build-time overhead of 10+ feature modules. Split `:app` into feature modules later if build times hurt.

"Use cases" are plain functions/classes in `:engine` (e.g. `evaluate(...)`) — no one-method interface per use case.

### Package structure

```
engine/src/main/kotlin/com/timegate/engine/
  model/        AppRule, Gate, GateType, DaysOfWeek, UsageSession, Decision, BlockReason
  time/         Interval (+ union/intersect/subtract/measure), GateExpander, QuotaDay
  quota/        QuotaCalculator (counted vs gate usage, per-instance cap usage)
  decision/     DecisionEngine (evaluate pkg at instant → Decision + validUntil + warnAt)
  ingest/       SessionParser (raw usage events → sessions)
  validate/     GateValidator (overlap, zero-length, cap > gate length)
  anticheat/    ClockAnomalyDetector (wall vs elapsed drift)
engine/src/test/kotlin/...   all quota/gate/parser tests (run on work PC)

data/src/main/kotlin/com/timegate/data/
  db/           TimeGateDatabase, entities/, dao/, converters/, migrations/
  prefs/        SettingsStore (DataStore)
  repo/         RuleRepository, UsageRepository, DeviceEventRepository

platform/src/main/kotlin/com/timegate/platform/
  tracking/     UsageEventsSource, IngestionWorker, NotificationCounterService
  enforce/      GateAccessibilityService, Enforcer, BlockOverlay
  schedule/     TransitionScheduler (AlarmManager), Workers, BootReceiver, TimeChangeReceiver
  device/       PermissionStatus, OemHelper (autostart intents), BedtimeController (DND, grayscale)

app/src/main/kotlin/com/timegate/app/
  di/           Hilt modules (@Provides for :engine classes)
  ui/theme, ui/nav
  feature/      onboarding, dashboard, apps, appdetail, gateeditor, focus, bedtime, insights, settings, health
  block/        BlockActivity (fallback path)
  widget/       Glance widget
```

---

## 2. Data model (Room)

All instants are **epoch ms UTC** (`Long`). Gate times are **minutes of local day** (`0..1440`, where `1440` = end of day). Days of week = 7-bit mask (Mon = bit 0).

| Entity / table | Columns | Keys & indexes | Notes |
|---|---|---|---|
| `monitored_app` | `package_name` TEXT, `label` TEXT, `is_monitored` INT, `added_at` LONG | PK `package_name` | Label cached for history after uninstall. |
| `app_rule` | `id` LONG, `package_name` TEXT, `daily_limit_ms` LONG?, `open_gate_cap_ms` LONG?, `warn_before_ms` LONG (default 5 min), `grace_ms` LONG (default 60 s, 0 = off), `enabled` INT, `pending_json` TEXT?, `pending_effective_at` LONG?, `updated_at` LONG | PK `id`; UNIQUE `package_name`; FK → `monitored_app` CASCADE | One rule per app. `pending_*` = strict-mode loosening that applies later (§5). |
| `gate` | `id` LONG, `rule_id` LONG, `type` TEXT (`OPEN`/`CLOSED`), `start_min` INT, `end_min` INT, `days_mask` INT, `label` TEXT? | PK `id`; FK → `app_rule` CASCADE; INDEX (`rule_id`, `type`) | `end_min <= start_min` ⇒ crosses midnight. Days mask refers to the day the gate **starts**. |
| `usage_session` | `id` LONG, `package_name` TEXT, `start_at` LONG, `end_at` LONG? (NULL = open), `source` TEXT (`EVENTS`/`LIVE`), `end_reason` TEXT?, `zone_id` TEXT | PK `id`; INDEX (`package_name`, `start_at`); INDEX (`start_at`); INDEX (`end_at`) | Source of truth for accounting. One open row per package at most. |
| `daily_usage` | `date` TEXT (ISO local date), `package_name` TEXT, `total_ms`, `counted_ms`, `gate_ms`, `launches` INT, `notifications` INT | PK (`date`, `package_name`); INDEX (`date`) | Snapshot written at day close (rules may change later, so history is frozen). Today is computed live. |
| `device_event` | `id` LONG, `type` TEXT (`UNLOCK`, `SCREEN_ON`, `SCREEN_OFF`, `BOOT`, `SHUTDOWN`, `TIME_SET`, `TZ_CHANGED`, `CLOCK_ANOMALY`, `A11Y_LOST`), `at` LONG, `elapsed_at` LONG, `payload` TEXT? | PK `id`; INDEX (`type`, `at`) | Unlocks, anti-cheat audit trail, service health. |
| `notification_event` | `id` LONG, `package_name` TEXT, `posted_at` LONG | PK `id`; INDEX (`package_name`, `posted_at`) | From NotificationListenerService. Content is **never** stored. |
| `focus_schedule` | `id`, `name`, `days_mask`, `start_min`, `end_min`, `enabled` | PK `id` | Focus mode schedules. |
| `focus_app` | `schedule_id`, `package_name` | PK (`schedule_id`, `package_name`); INDEX `package_name` | `schedule_id = 0` reserved for manual focus. |
| `enforcement_log` | `id`, `package_name`, `at`, `action` (`BLOCK`/`WARN`/`GRACE`/`ALLOW_GATE`), `reason` | PK `id`; INDEX (`at`) | "Blocked attempts" insight + debugging. Pruned with retention. |
| `ingest_cursor` | `id` = 1, `last_event_at` LONG | PK `id` | Incremental UsageEvents ingestion. |

DataStore (`SettingsStore`): retention days (30/90/365), strict mode on/off, PIN hash + salt (or biometric flag), focus "manual on" + break-until instant, bedtime config (days, start, end, DND, grayscale, charging trigger), warning lead times, ongoing notification on/off, weekly report day/time, trusted-clock anchor (`wall`, `elapsed`) for anti-cheat.

Relations: `monitored_app 1—0..1 app_rule 1—N gate`; `focus_schedule 1—N focus_app`. Sessions, notifications and daily usage reference `package_name` only (no FK, so history survives un-monitoring).

Retention: daily `RetentionWorker` deletes `usage_session`, `notification_event`, `device_event`, `enforcement_log` older than N days; `daily_usage` kept for max(N, 365) days (tiny).

---

## 3. Tracking engine

### Which API for which job

| Job | API | Why |
|---|---|---|
| Usage **accounting** (sessions, durations, history) | `UsageStatsManager.queryEvents` (`ACTIVITY_RESUMED/PAUSED/STOPPED`, `SCREEN_(NON_)INTERACTIVE`, `KEYGUARD_SHOWN/HIDDEN`, `DEVICE_SHUTDOWN/STARTUP`) | System-recorded, survives our process death, ms timestamps, covers the time before install-day setup. Never use `queryUsageStats` aggregate buckets (known to be inaccurate across bucket boundaries). |
| **Real-time foreground** detection (enforcement trigger) | `AccessibilityService` `TYPE_WINDOWS_CHANGED` + `TYPE_WINDOW_STATE_CHANGED`, `getWindows()` | Event-driven, ~50–150 ms, sees split screen and PiP windows (`AccessibilityWindowInfo.isInPictureInPictureMode`), no polling. |
| Fallback foreground detection (Accessibility off/refused) | Poll `queryEvents(now-5s, now)` every 1 s while screen is on, inside a foreground service | Works without Accessibility; ~1 s latency; moderate battery cost; only active while screen on. |
| Unlock count | `KEYGUARD_HIDDEN` events (API 28+); `ACTION_USER_PRESENT` receiver (API 26–27, registered at runtime while service runs) | |
| Notification count | `NotificationListenerService.onNotificationPosted` | The UsageEvents notification type is hidden/system-only. Needs separate user grant. |
| Website tracking (v2) | Accessibility: read Chrome URL bar node | See §3.5. |

### Design: event-driven, no per-second polling

1. Accessibility event says foreground set changed → `Enforcer` runs.
2. `Enforcer` triggers incremental ingestion (`queryEvents(cursor, now)`, typically a few ms for a small window) so the DB is current, then calls `DecisionEngine.evaluate(pkg, now)`.
3. Result contains `validUntil` (next instant the decision can change: quota runs out, gate opens/closes, cap reached, midnight) and `warnAt`. `Enforcer` sets **one** coroutine timer (`delay(validUntil - now)`) in the accessibility service process. Nothing ticks per second.
4. Screen off / foreground change cancels the timer.
5. `IngestionWorker` (WorkManager, 15 min) + on-screen-off ingestion keep history current even when nothing is monitored.

Accessibility is a **trigger + identity** source only; UsageEvents is the single accounting source. That avoids double counting two trackers.

### Event → session parser (pure, in `:engine`)

```
state: resumed: Map<pkg, Set<activityClass>>, openSince: Map<pkg, ts>, lastTs
for e in events (sorted by ts, stable):
  when e.type
    ACTIVITY_RESUMED:     resumed[pkg] += cls; if pkg !in openSince: openSince[pkg] = e.ts
    ACTIVITY_PAUSED,
    ACTIVITY_STOPPED:     resumed[pkg] -= cls; if resumed[pkg].isEmpty(): close(pkg, e.ts)
    SCREEN_NON_INTERACTIVE, KEYGUARD_SHOWN, DEVICE_SHUTDOWN: closeAll(e.ts)
    DEVICE_STARTUP:       closeAll(lastTs)          // orphans from an unclean shutdown
  lastTs = e.ts
merge: consecutive sessions of same pkg with gap <= 2s → one session   // activity-to-activity hops
emit open sessions with end = null (persisted as open rows)
```

PiP: the PiP activity is paused but visible. Parser cannot see visibility, so PiP time comes from the **live** Accessibility window list: while a monitored package has a PiP window, the service writes a `LIVE` session for it (start/end on window add/remove). Split screen on Android 10+ = multi-resume, handled by the per-package map above (both apps count, each against its own quota).

### Accuracy & battery

| Aspect | Expectation |
|---|---|
| Duration accuracy | ±1 s per session from UsageEvents; rounding only at display. |
| Enforcement latency | Accessibility path p50 < 200 ms, p95 < 500 ms. Fallback poll path ≤ 1.5 s. |
| Battery | Accessibility service idle cost ≈ 0 (event callbacks only; set `notificationTimeout` 100 ms, filter `eventTypes` to window events, no `canRetrieveWindowContent` except v2 web tracking). Ingestion: few queries per hour. Fallback polling: noticeable; only while screen on. Target < 1%/day in Accessibility mode. |
| Event retention | System keeps UsageEvents only for days. First launch imports what exists; after that the 15-min ingestion makes loss impossible unless the app is dead for days. |

### 3.5 Website tracking (Chrome) — feasibility

- Digital Wellbeing gets this through a private Chrome integration; not available to third parties.
- Feasible approach: Accessibility with `canRetrieveWindowContent`, read the URL bar node (`com.android.chrome:id/url_bar`, per-browser id map for Brave/Edge/Samsung Internet), keep **domain only**, track time per domain like an app.
- Limits: view ids change between browser versions (brittle, needs a remote-less fallback list shipped per release); incognito still visible (privacy concern — exclude by detecting the incognito toolbar); Custom Tabs inside other apps are attributed to Chrome; in-app WebViews invisible; adds Play policy scrutiny (reading screen content). **Decision: v2, opt-in, domain-only, Chrome first.**

---

## 4. Quota calculation algorithm

All interval math uses half-open `[start, end)` in epoch ms. "Split by second" is satisfied because splitting is exact to the millisecond; seconds appear only in display.

### Building blocks

```
fun quotaDay(date, zone) = [date.atStartOfDay(zone), date.plusDays(1).atStartOfDay(zone))
    // DST: this interval is 23h or 25h long, which is correct

fun expandGates(gates, window, zone): List<GateInstance>
  for d in (localDate(window.start, zone) - 1 day) .. localDate(window.end, zone):
    for g in gates where g.days.contains(d.dayOfWeek):     // mask = day the gate STARTS
      s = ZonedDateTime.of(d, minutesToTime(g.startMin), zone).toInstant()
          // DST gap (02:30 on spring-forward) → java.time shifts forward (03:30)
          // DST overlap (01:30 on fall-back)  → java.time picks earlier offset
      endDate = if (g.endMin <= g.startMin) d + 1 else d   // crosses midnight
      e = if (g.endMin == 1440) (endDate + 1).atStartOfDay(zone)
          else ZonedDateTime.of(endDate, minutesToTime(g.endMin), zone).toInstant()
      inst = GateInstance(g.id, g.type, s, e, key = "${g.id}@$s")
      if inst.interval overlaps window: emit inst

fun effectiveOpen(instances) =
  union(instances.filter OPEN) − union(instances.filter CLOSED)   // Closed > Open
```

### Counted usage today

```
fun usageToday(sessions, rule, date, zone, now): Usage
  day   = quotaDay(date, zone)
  insts = expandGates(rule.gates, day, zone)
  open  = effectiveOpen(insts)                        // list of disjoint intervals
  counted = 0; inGate = 0
  for s in sessions overlapping day:
    iv = clip([s.start, s.end ?: now), day)           // open session counts up to now
    if iv.isEmpty: continue
    g  = measure(intersect(iv, open))                 // part inside open gates
    inGate  += g
    counted += length(iv) − g                         // the rest, incl. time inside closed gates
  return Usage(counted, inGate, total = counted + inGate)
```

Notes:
- Time leaked inside a Closed Gate (enforcement latency) is counted toward the quota: it is "outside an Open Gate". It will be milliseconds in practice.
- A session that crosses a gate boundary needs no special case: intersection with the gate intervals does the split.
- A session crossing midnight is clipped per quota day, so each day gets its own part.

### Open Gate cap usage (per gate **instance**, not per day)

```
fun capUsed(inst, sessions, openIntervals, now) =
  Σ over sessions: measure(intersect([s.start, s.end ?: now), inst.interval ∩ openIntervals))
```

Keyed by instance (`gateId@startInstant`), so a 23:00–01:00 gate with a 45-min cap is one budget spanning midnight, while the daily quota still resets at 00:00.

### Decision engine

```
fun evaluate(pkg, now, zone, rule, sessions, focus, bedtime, breakUntil): Decision
  if focus.blocks(pkg, now) or bedtime.blocks(pkg, now):
      return Block(FOCUS/BEDTIME, until = focus/bedtime end)
  window = [now − 1 day, now + 2 days]                // enough to find next transitions
  insts  = expandGates(rule.gates, window, zone)
  closedNow = union(closed).find { now in it }
  if closedNow != null:
      return Block(CLOSED_GATE, until = closedNow.end, nextOpen = nextOpenStart(insts, closedNow.end))
  openNow = effectiveOpen(insts).find { now in it }
  if openNow != null:
      if rule.capMs != null:
          used = capUsed(instanceAt(now), sessions, ...)
          if used >= rule.capMs: return Block(GATE_CAP_REACHED, until = openNow.end)
          capLeft = rule.capMs − used
      else capLeft = ∞
      return Allow(reason = IN_OPEN_GATE,
                   validUntil = min(openNow.end, now + capLeft, nextClosedStart),
                   warnAt = validUntil − rule.warnBefore)
  if rule.limitMs == null:
      return Allow(validUntil = min(nextClosedStart, nextOpenStart))
  counted = usageToday(sessions, rule, localDate(now, zone), zone, now).counted
  if counted >= rule.limitMs + graceUsedToday:
      return Block(QUOTA_REACHED, until = min(nextOpenStart, nextMidnight(now, zone)))
  left = rule.limitMs − counted
  return Allow(validUntil = min(now + left, nextClosedStart, nextOpenStart, nextMidnight),
               warnAt = now + left − rule.warnBefore)
```

`validUntil` always includes the next midnight and next gate edge, so the single timer in §3 re-evaluates exactly at every boundary. `Decision` also carries the data the block screen needs (`nextOpen`, `until`).

### Validation (`GateValidator`, editor-time)

| Case | Result |
|---|---|
| `start == end` | Reject ("Gate must be at least 1 minute"). Full day = 00:00–24:00 (`end = 1440`). |
| Two gates of the **same type** overlap (on any shared day, incl. midnight-crossing expansion) | Reject with a "Merge into 18:00–20:30?" action. Engine still unions defensively. |
| Open overlaps Closed | Allowed with warning "Closed wins between 19:30–20:00". |
| Cap ≥ gate length | Warning, cap ignored. |
| No days selected | Reject. |

---

## 5. Enforcement engine

### Blocking

1. Accessibility event → foreground set = packages with visible app windows (incl. split + PiP).
2. For each monitored visible package → `evaluate`. Any `Block` →
   - Draw a full-screen `TYPE_ACCESSIBILITY_OVERLAY` window (no `SYSTEM_ALERT_WINDOW` needed, appears within one frame), and
   - `performGlobalAction(GLOBAL_ACTION_HOME)` to move the app away; overlay stays ~1 s with the message, then fades, or stays if the user returns.
   - PiP: cannot be dismissed programmatically; overlay covers the PiP window bounds (`getBoundsInScreen`) until it closes.
3. Fallback mode (no Accessibility): FGS polling detects foreground ≤ 1 s → start `BlockActivity` (`NEW_TASK | CLEAR_TASK`, `excludeFromRecents`, own `taskAffinity`). Background activity launch is allowed because the app holds `SYSTEM_ALERT_WINDOW` (required in this mode).
4. Mid-session expiry: the `validUntil` timer fires → re-evaluate → block. Warning at `warnAt`: heads-up notification "Instagram: 5 min left" / "Gate closes in 5 min".

### Block screen copy

| Reason | Title | Body | Actions |
|---|---|---|---|
| `QUOTA_REACHED`, open gate later today | Daily limit reached | "You've used your 1 h for Facebook. Gate opens at 19:00." | Close · One more minute (if grace) |
| `QUOTA_REACHED`, no gate | Daily limit reached | "Facebook unlocks tomorrow at 00:00." | Close · One more minute |
| `CLOSED_GATE` | Gate closed | "Facebook is closed until 21:00." | Close |
| `GATE_CAP_REACHED` | Gate time used up | "You've used 45 min of this gate. Opens again tomorrow at 19:00." | Close |
| `FOCUS` / `BEDTIME` | Focus mode is on / Bedtime | "Paused until 17:00." | Close · Take a 5-min break (focus only, not in strict) |

Grace: "One more minute" once per app per day, adds 60 s to the allowance, logged; disabled in strict mode.

### Latency targets

| Path | Target |
|---|---|
| Foreground change → overlay visible (Accessibility) | p95 < 500 ms |
| Gate close / quota end while in app → block | < 1 s after the boundary |
| Fallback polling path | p95 < 1.5 s |

### Bypass prevention

| Bypass | Counter |
|---|---|
| Edit/delete rules | PIN or biometric (`BiometricPrompt`, `DEVICE_CREDENTIAL` fallback) on rule screens + settings when strict mode is on. |
| Loosen rules on impulse | Strict mode: loosening (higher limit, removing closed gate, adding open gate) goes to `pending_json`, applies next local day. Tightening applies immediately. |
| Disable Accessibility / force-stop / uninstall | Strict mode (opt-in): while a blocked state is active, overlay TimeGate's own Settings/App-info pages detected via Accessibility. Service-lost detection → `A11Y_LOST` event + persistent notification. No device-admin (Play-hostile, weak). |
| Manual clock change | §6.1 anti-cheat. |
| Split screen / PiP | Covered by window-list based detection. |
| Recents / notification shade launch | Overlay re-applies on every window change. |
| Web version in browser | Out of scope until v2 web tracking. |
| Second user profile / Work profile | Out of scope; documented. |

---

## 6. Scheduling

| What | Mechanism | Why |
|---|---|---|
| Block at quota end / gate edge while app is open | Coroutine timer in Accessibility service (`validUntil`) | Process is bound by the system while the service is on; exact, no permission. |
| Gate/focus/bedtime transitions with **user-visible side effects** (bedtime DND/grayscale on/off, focus start notification, "gate open now" notification, widget refresh) | `AlarmManager.setExactAndAllowWhileIdle`, **one alarm for the next transition** across all rules, recomputed after each fire | Needs exactness in Doze. One alarm, not one per gate. |
| Exact alarm permission denied | `setWindow(..., 1 min)` | Enforcement never depends on alarms, only side effects get less precise. |
| Ingestion (15 min), day close + `daily_usage` snapshot + retention (daily ~00:05), weekly report, health check | WorkManager | Deferrable, survives reboot. |
| `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED` | Receiver → reconcile sessions, recompute next alarm, enqueue ingestion | `LOCKED_BOOT_COMPLETED` not needed: no apps usable before first unlock. |
| `TIME_SET`, `TIMEZONE_CHANGED` | Receiver → anti-cheat check, recompute alarm, re-evaluate foreground | |

### 6.1 Time edge cases

| Case | Handling |
|---|---|
| **Midnight reset** | Quota day boundary comes from `quotaDay()`. Timer `validUntil` always ≤ next midnight, so the app unblocks at 00:00 without any job. `DayCloseWorker` snapshots yesterday into `daily_usage`. |
| **Gate crossing midnight** (23:00–01:00) | Expanded from the start day (day mask = start day). Quota resets at 00:00; time 00:00–01:00 belongs to the new day but is inside the gate, so not counted. Cap budget is per instance and spans midnight. |
| **Timezone change** | Sessions are UTC; "today" is recomputed in the new zone on `TIMEZONE_CHANGED`. Flying west makes the local day longer — accepted (same as Digital Wellbeing). Logged as `TZ_CHANGED`. Strict mode option: lock quota day to a "home zone". |
| **DST** | `ZonedDateTime` rules: gate start in a gap shifts forward; in an overlap uses the earlier offset; quota day 23 h / 25 h. Documented in tests. |
| **Manual clock change (anti-cheat)** | Keep anchor `(wall0, elapsed0)` in DataStore, refreshed every ingestion. On `TIME_SET` or any evaluation: `drift = (wallNow − wall0) − (elapsedNow − elapsed0)`. If `abs(drift) > 2 min` and `Settings.Global.AUTO_TIME == 0` → `CLOCK_ANOMALY`: enforcement uses **trusted time** = `wall0 + (elapsedNow − elapsed0)` until auto time is re-enabled or reboot (reboot resets elapsed; then trust wall clock but keep strict-mode warning). Strict mode: show persistent "Turn on automatic time" notification; jumping forward cannot reset the quota because the quota day is computed from trusted time. |
| **Reboot / app killed mid-session** | Session state lives in UsageEvents (system), not our memory. On restart, ingestion closes orphans at `DEVICE_SHUTDOWN` or last event before `DEVICE_STARTUP`. `LIVE` (PiP) rows are closed at the last heartbeat (service writes `end_at` heartbeat every 60 s while a LIVE row is open). |
| **Split screen / PiP / background audio** | Split + PiP count (visible). Background audio does not count (no visible window). Configurable per app in v2 if users ask. |

---

## 7. Permissions & onboarding

Onboarding = Welcome → "How TimeGate works" (gates explained in 3 cards) → **Setup checklist** screen. The checklist is reused later as **Setup health** (Settings), rechecked in `onResume`. Each row: status, one-sentence why, "Grant" button deep-linking to the exact settings page, then an illustrated 2-step hint for that page.

| # | Permission | Required? | Check | Grant intent | Copy (why) |
|---|---|---|---|---|---|
| 1 | Usage access (`PACKAGE_USAGE_STATS`) | **Required** | `AppOpsManager.unsafeCheckOpNoThrow(OPSTR_GET_USAGE_STATS)` | `Settings.ACTION_USAGE_ACCESS_SETTINGS` | "To measure how long you use each app." |
| 2 | Accessibility service | **Strongly recommended** (instant blocking) | `AccessibilityManager.getEnabledAccessibilityServiceList` contains ours | `ACTION_ACCESSIBILITY_SETTINGS` — preceded by the **prominent disclosure** screen (Play requirement) with explicit Accept | "To detect which app is on screen and close it when its gate is closed. TimeGate does not read what you type or see." |
| 3 | Notifications (`POST_NOTIFICATIONS`, 33+) | Recommended | runtime check | runtime request | "For 5-minute warnings and your weekly report." |
| 4 | Notification access (listener) | Optional | `NotificationManagerCompat.getEnabledListenerPackages` | `ACTION_NOTIFICATION_LISTENER_SETTINGS` | "To count notifications per app. Content is never stored." |
| 5 | Display over other apps (`SYSTEM_ALERT_WINDOW`) | Only if #2 refused (fallback mode) | `Settings.canDrawOverlays` | `ACTION_MANAGE_OVERLAY_PERMISSION` | "To show the block screen without Accessibility." |
| 6 | Exact alarms (`SCHEDULE_EXACT_ALARM`) | Optional | `AlarmManager.canScheduleExactAlarms` (31+) | `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` | "So Bedtime and gate notifications fire on the minute." |
| 7 | Battery optimization exemption | Recommended | `PowerManager.isIgnoringBatteryOptimizations` | `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` (list page; **not** `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` — Play restricts that permission) | "So Android doesn't stop TimeGate in the background." |
| 8 | OEM autostart | Recommended on Xiaomi/Huawei/Oppo/Vivo | not checkable | §8 | |
| 9 | DND access (`ACCESS_NOTIFICATION_POLICY`) | Only for Bedtime DND | `isNotificationPolicyAccessGranted` | `ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS` | "To turn on Do Not Disturb at bedtime." |
| 10 | Grayscale (`WRITE_SECURE_SETTINGS`) | Optional, Bedtime | `checkSelfPermission` | **Only via ADB**: `adb shell pm grant com.timegate.app android.permission.WRITE_SECURE_SETTINGS`; screen shows the command | "Advanced: needed for grayscale." No public API exists; without it, Bedtime shows a dim overlay instead. |

Android 13+ **restricted settings**: an APK sideloaded from a file manager/browser cannot get Accessibility or notification-listener access until the user taps App info → ⋮ → "Allow restricted settings". Installs from Android Studio/`adb install` and Play are not affected. Onboarding detects the greyed-out case (service not enable-able) and shows that instruction — relevant for home testing with CI-built APKs.

App works in degraded mode at every step: only #1 → stats + warnings, no blocking; #1+#5 → fallback blocking.

---

## 8. OEM background killing

| OEM | Problem | Mitigation |
|---|---|---|
| Xiaomi / MIUI / HyperOS | Kills services, even Accessibility, on "clean"; Autostart off by default | Deep link `com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity`; battery saver "No restrictions" via app details; instruct "lock TimeGate in Recents". |
| Samsung One UI | "Sleeping apps" / "Deep sleeping apps" | Guide to Battery → Background usage limits → **Never sleeping apps** (no direct intent; open app battery page). |
| Huawei / Honor EMUI | Aggressive launch manager | `com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity` (version-specific, try a list); set "Manage manually" all on. |
| Oppo / Realme / ColorOS | Startup manager, background freeze | `com.coloros.safecenter/.startupapp.StartupAppListActivity` + variants. |
| Vivo / OnePlus | Similar | Known intents list; fallback to app details. |

Implementation (`OemHelper`):
- `Build.MANUFACTURER` → ordered list of candidate `ComponentName`s; first that resolves via `packageManager.resolveActivity` is shown; `try/catch` → fall back to `ACTION_APPLICATION_DETAILS_SETTINGS`. Ship text guides per OEM (sourced from dontkillmyapp.com, re-verified on real devices).
- **Watchdog**: `HealthWorker` (WorkManager, 15 min) checks "Accessibility enabled in settings but our service hasn't heartbeated in > 20 min" → `A11Y_LOST` event + notification "TimeGate was stopped by the system — tap to fix" → Setup health screen.
- Accessibility services run in a process the system binds, which survives better than plain FGS; do not add an FGS in Accessibility mode.
- Test matrix: at least one Xiaomi and one Samsung device for v1 (§11).

---

## 9. Google Play policy

| Risk | Plan | Justification / declaration text |
|---|---|---|
| **AccessibilityService** used for non-accessibility purpose | `isAccessibilityTool="false"`; prominent disclosure + consent screen **before** sending users to settings; Play Console Accessibility declaration + video showing disclosure and the blocking feature; minimal config: window events only, `canRetrieveWindowContent=false` until v2 web tracking; no data leaves device. | "TimeGate is a digital-wellbeing app that lets users limit their own app usage. The AccessibilityService is used solely to detect which app is currently in the foreground (window change events) so TimeGate can close an app when the user's own time limit or closed time window is reached. It does not read screen content, keystrokes, or personal data, and no data leaves the device." |
| **QUERY_ALL_PACKAGES** | **Not used.** `<queries>` with `<intent><action MAIN/><category LAUNCHER/></intent>` returns every launchable app, which is all the app picker needs. | — |
| **Foreground service type** (Android 14+) | No FGS in Accessibility mode. Fallback polling mode FGS uses `specialUse` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`. | "Monitors which app is in the foreground while the screen is on, so the user's self-set app time limits can be enforced when the accessibility service is not enabled." |
| `SYSTEM_ALERT_WINDOW` | Only requested in fallback mode, explained in UI. | — |
| `SCHEDULE_EXACT_ALARM` | Requested, optional; app degrades gracefully. **Not** `USE_EXACT_ALARM` (reserved for alarm/calendar apps). | — |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Not declared; send to the list settings page instead. | — |
| Notification listener | Declared, opt-in, counts only. | Data safety: "Notification metadata (app, time) processed on device, not collected." |
| Data safety form | "No data collected or shared"; all on device. | |
| Web tracking (v2) | Separate opt-in disclosure, domain-only. Re-submit Accessibility declaration. | |

Fallback strategy if Play rejects the Accessibility use: ship fallback mode (UsageEvents polling + overlay) as the default and keep Accessibility as opt-in — the architecture already supports both paths.

---

## 10. UI / UX

### Screens

| Screen | Description |
|---|---|
| Onboarding: Welcome / How gates work / Setup checklist | 3 short cards, then checklist (§7). |
| Accessibility disclosure | Required full-screen disclosure with Accept / Not now. |
| **Dashboard** | Today total ring (vs sum of limits), unlocks, notifications, top apps list with progress bars + gate chips ("Gate open until 20:00"), per-hour bar chart; Day/Week toggle; week = 7 bars + averages. |
| Apps | All launchable apps sorted by usage; search; chip shows limit / gates / "Blocked". |
| **App detail** | Usage today (counted vs in-gate split), 7-day chart, hourly chart, notifications, launches, rule summary, 24h gate timeline preview, Edit rules. |
| **Gate editor** | Daily limit picker; **visual 24h timeline** (horizontal bar 00–24, green = Open, red = Closed, drag handles in 5-min steps, overnight gates wrap visually); day-of-week chips per gate; "Open Gate cap" toggle + picker; warning lead time; inline validation errors / merge suggestion; preview text: "Mon–Fri: 1 h limit outside 19:00–20:00". |
| Focus | Manual toggle with app selection, schedules list (days + time range), "Take a break" 5/15/30 min while active. |
| Bedtime | Schedule, DND toggle, grayscale toggle (with ADB help if missing), "start when charging" toggle. |
| Insights | Notifications per app, unlock trend, blocked attempts. |
| Weekly report | Opened from notification: week vs previous week, top apps, gates honored. |
| Settings | Strict mode, PIN/biometric, retention 30/90/365, warnings, grace, ongoing notification, widget, export (v2), Setup health, About. |
| Setup health | Same component as checklist + OEM guide. |
| Block overlay | §5 copy; big time, single primary action "Close". |
| PIN prompt | Modal sheet guarding protected routes. |
| Widget (Glance) | Today total + top 3 apps + next gate change. |

### Navigation map

```
Onboarding ─► Disclosure ─► Setup checklist ─► Dashboard
                                                  │
   Bottom nav: [Dashboard] [Apps] [Focus] [Settings]
                                                  │
Dashboard ──► App detail ──► (PIN?) ──► Gate editor
Dashboard ──► Insights ──► App detail
Apps ──────► App detail
Focus ─────► Schedule editor
Focus ─────► Bedtime
Settings ──► (PIN?) ──► Strict mode / Retention / Warnings
Settings ──► Setup health ──► OEM guide
Notification (weekly) ─► Weekly report
Notification (warning) ─► App detail
Widget ─► Dashboard
Block overlay ─► (optional) App detail of TimeGate
```

---

## 11. Testing strategy

All test writing and running is delegated to the **`tester` subagent (Haiku)** — see `.claude/agents/tester.md`.

### Layers

| Layer | Where it runs | Tools | Covers |
|---|---|---|---|
| `:engine` unit tests | **Work PC**, home PC, CI | JUnit 5 + kotlin.test (JVM) | Interval math, gate expansion, quota, cap, decision, parser, validator, anti-cheat. Table-driven. |
| Property tests | Same | Kotest property (or hand-rolled random loop) | Invariants: `counted + inGate == total`; counted never > total; result independent of session split points. |
| `:data` tests | Home PC / CI (Robolectric) or device | Room in-memory DB | DAOs, migrations (`MigrationTestHelper`). |
| ViewModel tests | CI | coroutines-test, Turbine | State mapping. |
| Instrumented | Home PC device/emulator | AndroidX Test, UiAutomator, Compose UI test | Onboarding flows, block overlay appears when launching a blocked app, reboot recovery (`adb reboot`), time change (`adb shell cmd alarm set-time`/settings). |
| Manual OEM matrix | Home | Checklist | Xiaomi + Samsung minimum: survive 24 h, overnight gate, reboot. |

### Fake clock

`:engine` functions are pure: they take `now: Instant` and `zone: ZoneId` as parameters, so tests just pass values — no clock injection inside the engine. At the platform edge, inject `java.time.Clock` plus a tiny `ElapsedClock { fun elapsedMs(): Long }` (for anti-cheat) via Hilt; tests use `Clock.fixed` / a mutable fake.

### Quota test cases (`:engine`)

Rule for most rows: limit 60 min, Open Gate 19:00–20:00 every day, zone `Europe/Paris` unless noted. Times local.

| # | Case | Sessions | Expected |
|---|---|---|---|
| Q1 | Fully outside gate | 10:00–10:30 | counted 30m, gate 0 |
| Q2 | Fully inside gate | 19:10–19:40 | counted 0, gate 30m |
| Q3 | Crosses gate start | 18:50:00–19:10:00 | counted 10m, gate 10m |
| Q4 | Crosses gate end, second precision | 19:59:30–20:00:45 | counted 45 s, gate 30 s |
| Q5 | Spans whole gate | 18:30–20:30 | counted 60m, gate 60m |
| Q6 | Quota exhausted, inside gate | 60m counted earlier; now 19:15 | Allow (IN_OPEN_GATE), validUntil 20:00 |
| Q7 | Quota exhausted, gate closes | same, now 20:00:00 | Block QUOTA_REACHED, until next midnight; copy "unlocks tomorrow" |
| Q8 | Quota exhausted before gate | 60m counted by 15:00; now 15:00 | Block, nextOpen 19:00 → "Gate opens at 19:00" |
| Q9 | Open session (no end) | 18:30–(now 18:45) | counted 15m; validUntil = min(18:45+45m, 19:00) = 19:00 |
| Q10 | Midnight session split | 23:30–00:30 | day D: 30m; day D+1: 30m |
| Q11 | Overnight gate 23:00–01:00 | 00:10–00:40 on D+1 | counted 0, gate 30m (instance started D) |
| Q12 | Overnight gate, day mask | gate only Fri; session Sat 00:30 | inside gate (started Fri) → not counted |
| Q13 | Overnight gate, day mask negative | gate only Fri; session Fri 00:30 | counted (Thu not in mask) |
| Q14 | Midnight reset with overnight gate | quota exhausted D; now D+1 00:05 | Allow (in gate and new day); after gate end, quota day D+1 fresh |
| Q15 | Overnight cap spans midnight | cap 45m; 23:00–23:40 + 00:00–00:10 | 2nd session blocked at 00:05 (cap), GATE_CAP_REACHED |
| Q16 | Cap normal | cap 45m; 19:00–19:45 | Block at 19:45 until 20:00 |
| Q17 | Closed gate | Closed 21:00–23:00; now 21:30 | Block CLOSED_GATE until 23:00, even with quota left |
| Q18 | Closed overlaps Open | Open 19–21, Closed 20–22; session 19:30–20:30 | gate 30m, counted 30m (20:00–20:30); now 20:10 → Block |
| Q19 | Two same-type overlapping gates | Open 18–19:30 + 19–20 | Validator rejects; engine union = 18–20 |
| Q20 | DST spring forward | gate 02:00–03:00 on spring day | gate instance 03:00–03:00 → zero length → no gate that day; documented |
| Q21 | DST spring, gate 01:30–03:30 | session 01:30–03:30 wall | real duration 1h, all in gate |
| Q22 | DST fall back | gate 02:00–03:00 on fall day (02:00 repeats) | start = first 02:00, end 03:00 → 2 h real; quota day 25 h |
| Q23 | DST quota day length | session 00:00–24:00 local on fall day | total = 25 h |
| Q24 | Timezone change | Paris → New York mid-day | "today" recomputed in NY; sessions UTC unchanged; no double count of a single session |
| Q25 | Clock forward jump (manual) | auto time off, wall +1 day, elapsed +1 min | CLOCK_ANOMALY; trusted time used; quota not reset |
| Q26 | Clock back jump | wall −2 h | anomaly; trusted time; sessions with end < start dropped/fixed |
| Q27 | Reboot mid session | RESUMED 10:00, DEVICE_SHUTDOWN 10:20, STARTUP 10:25 | session 10:00–10:20 |
| Q28 | Killed mid session, no shutdown event | RESUMED 10:00, STARTUP 11:00, last event 10:40 | session 10:00–10:40 |
| Q29 | Split screen | A resumed 10:00–10:30, B resumed 10:10–10:20 (both) | A 30m, B 10m |
| Q30 | Activity hop in same app | A/Main paused 10:05:00.000, A/Detail resumed 10:05:00.300 | one session |
| Q31 | Screen off ends session | A resumed 10:00, SCREEN_NON_INTERACTIVE 10:10 | 10m |
| Q32 | Warning time | 55m counted, warn 5m; now | warnAt = now (immediately), validUntil = now+5m |
| Q33 | No limit, only gates | limit null, Closed 22–07 | Allow outside, Block inside; overnight closed spans midnight |
| Q34 | Grace | limit reached, grace 60 s used | Allow 60 s, then Block; second grace refused |
| Q35 | Full-day gate | Open 00:00–24:00 | everything uncounted; end_min 1440 handled |
| Q36 | Zero-length gate | 10:00–10:00 | Validator rejects |
| Q37 | Rule edited mid-day (strict) | loosen limit 60→120 at 14:00 | pending; effective next day 00:00 |

---

## 12. Milestones

Estimates in focused developer-days (one person). Work PC = W, home PC = H.

### M0 — Project setup (2–3 d)

| Task | Where | Est |
|---|---|---|
| Gradle version catalog, 4 modules, conditional `include` (§0) | W (engine) + H (Android modules) | 1 d |
| GitHub Actions: engine tests, `assembleDebug`, unit tests, lint, APK artifact | W | 0.5 d |
| Hilt, Room, DataStore, Compose skeleton, theme, nav | H | 1 d |
| `.gitignore`, CLAUDE.md, tester agent | W | done |

### MVP (~5–6 weeks) — "gates work on my phone"

| Task | Where | Est |
|---|---|---|
| `:engine`: Interval math, gate expansion, quota, cap, decision, validator + test table Q1–Q24, Q27–Q37 | **W** | 6 d |
| `:engine`: SessionParser + tests | **W** | 2 d |
| Room schema v1, DAOs, repositories | W write / H verify | 2 d |
| UsageEvents ingestion + cursor + IngestionWorker | W write / H verify | 2 d |
| Accessibility service + Enforcer + overlay block + timers + warnings | H | 5 d |
| Onboarding + disclosure + Setup checklist (usage, a11y, notifications) | H | 3 d |
| Dashboard (today, top apps, hourly), Apps list, App detail | H | 4 d |
| Gate editor with 24h timeline + validation | H | 4 d |
| Boot/time receivers, DayCloseWorker, retention | W/H | 1.5 d |
| On-device test pass (Q-cases end to end, reboot, overnight) | H | 2 d |

### v1 (~5–6 weeks) — Digital Wellbeing parity + Play release

| Task | Est |
|---|---|
| Focus mode (manual, schedules, take a break) | 3 d |
| Bedtime (schedule, DND, grayscale via ADB grant / dim fallback, charging trigger) | 3 d |
| Notification listener + insights; unlock count | 2 d |
| Week view charts, weekly report notification | 2 d |
| Glance widget + ongoing usage notification | 2 d |
| Strict mode: PIN/biometric, delayed loosening, grace, settings guard | 3 d |
| Anti-cheat (clock anomaly, TZ log) + Q25–Q26 | 2 d |
| Fallback mode (no Accessibility: FGS polling + `BlockActivity` + overlay permission) | 3 d |
| OEM helper + health watchdog + guides | 2 d |
| Play: disclosure video, declarations, data safety, store listing, internal testing track | 3 d |
| OEM device matrix test + bug fixing buffer | 5 d |

### v2 (~4–6 weeks)

| Task | Est |
|---|---|
| Chrome (then other browsers) domain tracking + domain limits/gates | 6 d |
| Encrypted export/import (AES-GCM with user passphrase, JSON) | 3 d |
| Per-app setting "background audio counts" / "PiP counts" | 1 d |
| Rule templates / app groups ("Social: 1 h shared") | 4 d |
| Tablet/foldable layout, accessibility pass (TalkBack, font scale) | 3 d |
| Home-zone lock for TZ changes | 1 d |

---

## 13. Risks & open questions

### Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Play rejects Accessibility use | No instant blocking on Play build | Fallback mode built in v1; strong disclosure; precedent: other wellbeing apps approved with declaration. |
| OEM kills service | Blocking silently stops | Watchdog + notification + guides; device matrix. |
| UsageEvents timestamps are wall-clock | Clock tampering skews accounting | Trusted-time anchor (§6.1); strict mode requires auto time. |
| Grayscale has no public API | Bedtime parity incomplete | ADB grant path + dim overlay fallback; documented. |
| Android 13+ restricted settings for sideloaded APK | Testers can't enable Accessibility | In-app instruction; prefer `adb install`/Play internal track. |
| Work PC can't build Android modules | Android code written blind | CI compile on every push; keep logic in `:engine`; small Android commits. |
| Browser URL view ids change | Web tracking breaks | v2 only, per-version id list, graceful "unsupported browser". |
| Future Android restrictions on overlays / a11y | Enforcement breaks | Monitor platform betas each year; both enforcement paths maintained. |

### Open questions (answer before/during MVP)

1. **Distribution**: Play Store, or sideload/F-Droid only? (Drives §9 effort and whether strict-mode Settings guarding is acceptable.)
2. **Split screen**: should both visible apps count (assumed) or only the focused one?
3. **Usage inside a Closed Gate leak** (latency ms): count toward quota (assumed) or ignore?
4. **Open Gate cap reached**: block until gate end (assumed), or fall back to counting against the daily quota for the rest of the gate?
5. **Gate on DST gap day** (02:00–03:00 vanishes): skip that day (assumed) or shift?
6. **Timezone travel**: accept longer/shorter day (assumed) or offer home-zone lock in MVP?
7. **Grace minute**: keep in MVP? Count it toward quota (assumed yes)?
8. **Strict mode loosening delay**: next day (assumed) or a fixed cooldown (e.g. 1 h)?
9. **Languages**: English only for MVP? Arabic/French needed (RTL layout for the 24h timeline)?
10. **Home devices** available for testing (brands, Android versions)?
11. **Background audio** (YouTube in background via Premium): really not counted?
12. **Minimum Open Gate granularity**: 5-minute steps in editor OK?
