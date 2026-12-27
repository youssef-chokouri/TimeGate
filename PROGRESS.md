# Progress

Phases follow the implementation prompt; scope and estimates in `docs/PLAN.md` §12.

## Phase 0 — Scaffold
- [x] Gradle wrapper, version catalog, settings with SDK detection
- [x] Modules `:engine`, `:data`, `:platform`, `:app`
- [x] Hilt, Material 3 theme, navigation graph with one placeholder
- [x] ktlint + detekt, warnings as errors
- [x] Build, test, lint green on work PC (`:engine`)
- [x] Android modules compile on the home PC (2026-12-14). Not yet run on a device or emulator.

## Open items / TODOs
- Move the backup password field in `BackupSheet` from `PasswordVisualTransformation` (deprecated, suppressed) to `SecureTextField`. (The PIN now uses its own pad.)
- Test on the emulator beyond the first screens (2026-12-14: launches, onboarding shows, no crash): permissions, gates, block screen.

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

## Phase 2 — Tracking
- [x] Ingestion use case (cursor, replace range, unlock events), daily totals
- [x] Unit tests, plus Room tests on the JVM (`:data-jvm-test`)
- [x] Room store (`:data`)
- [x] UsageEvents source, WorkManager job, boot receiver (`:platform`), DI (`:app`) — written, not yet compiled (no SDK)

Moved to later phases:
- Foreground service and screen-off ingestion: Phase 3, with the enforcement that needs them.
- Notification counting (listener service): Phase 5, with insights.
- Unlock count on Android 8.0/8.1 (no keyguard events there): Phase 5.
- Manual test on a device: needs the usage-access permission (`adb shell appops set com.timegate.app GET_USAGE_STATS allow`
  until onboarding exists in Phase 4).

## Phase 3 — Enforcement
- [x] Enforcer (check, warnings, extra time) and next gate opening, with tests
- [x] Room enforcement store
- [x] Accessibility service, block screen, warning notifications
- [x] Fallback foreground service and BlockActivity
- [x] Exact alarm for gate openings; reschedule on boot and time change
- [x] Debug-only command to create a test rule

Android code (service, block screen, alarms, debug command) is linted but not yet compiled (no SDK).

Known gaps:
- The block screen covers one app at a time (split screen with two blocked apps).
- Fallback mode needs "display over other apps"; onboarding asks for it in Phase 4.
- Picture-in-picture windows are not counted or blocked (needs window content access). Phase 7.
- Blocking "TimeGate settings" in strict mode: Phase 5.

## Phase 4 — Onboarding and permissions
- [x] Setup checklist logic and "onboarding done" setting, with tests
- [x] Permission status and grant screens (usage, accessibility with disclosure, notifications, overlay, exact alarm, battery)
- [x] Phone-maker (OEM) instructions screen

Screens and permission checks are linted but not yet compiled (no SDK). OEM screen names are unverified on devices.

Moved to later phases:
- Notification access (listener): Phase 5, with the listener itself.
- Do Not Disturb access and grayscale: Phase 5, with bedtime.
- "Service was stopped" watchdog (PLAN §8): Phase 7, with process-death recovery.

## Phase 5 — UI, focus, bedtime, strict mode
- [x] Engine: focus and bedtime blocks, hourly and timeline data, PIN hashing, with tests
- [x] Data: rule repository with delayed changes, focus, settings, statistics, with tests
- [x] Screens: dashboard, apps, app detail, gate editor, focus, bedtime, settings, PIN
- [x] Android: notification counting, Do Not Disturb, grayscale, bedtime alarms

Screens and Android features are linted but not yet compiled (no SDK).

Known gaps:
- No ViewModel or Compose UI tests yet (they need the home PC).
- No "start when charging" for bedtime, no dim-screen fallback for grayscale.
- Strict mode does not cover TimeGate's own App info page.
- App lists have no icons.

## Phase 6 — Extras
- [x] Weekly report, retention and backup logic, with tests
- [x] History clean-up and encrypted backup in the database layer, with tests
- [x] Widget, ongoing notification, weekly report notification
- [x] Report screen and the new settings

Widget, notifications, report screen and backup buttons are linted but not yet compiled (no SDK).

## Phase 7 — Hardening
- [x] Trusted clock, shifted usage events, home zone in strict mode, with tests
- [x] Android: use the trusted clock everywhere, clock warning, service watchdog
- [x] R8 rules for release builds
- [x] Play policy texts in docs/play-policy.md

All phases are written. Home build done 2026-12-14: `assembleDebug test ktlintCheck detekt lintDebug assembleRelease`
all pass with zero warnings. The debug app launches on the emulator and shows onboarding.

Known gaps:
- Picture-in-picture windows are not counted or blocked.
- A wrong clock set before a reboot is trusted after it.

## Phase 8 — Extra features
- [x] Group limit, pause screen rule and streak in the engine and data layer, with tests
- [x] App icons, group and pause screen, pause overlay, streak on dashboard and widget

The Android part compiles and passes the gate at home. Still not run on a device.

## Phase 9 — Redesign (Night Violet, One UI layout)
Design: `docs/superpowers/specs/` (redesign design doc). Plan: `docs/superpowers/plans/2026-12-14-redesign.md`.
- [x] Theme: fixed Night Violet palette (dark and light), shared UI parts (TgPage, TgCard, GroupCard, ListRow, pills, IconBadge, Ring, BarChart).
- [x] Home, Apps, Gate editor, Focus, Bedtime, Settings, Report (best day, change pill), Group and pause.
- [x] Welcome, gates intro, setup, autostart steps (numbered, progress, bottom button).
- [x] PIN pad (own keypad, 4 to 8 digits, set and confirm in a bottom sheet) and lock page.
- [x] Block screen (lock in red ring, reason line, extra time pills) and pause screen (breathing circle, 10 s countdown).
- [x] Big widget (ring, left, streak, top apps, next gate), small widget (bar), notification icon.
- [x] Review follow-ups: timed focus ends at its own end time, also past midnight (manual focus now stores its midnight end); best day skips zero days; widget "left" uses the tighter of own limits and group limit; no breaks on the Focus page in strict mode; PIN sheet scrolls in landscape and the Settings sheets survive a rotation; overlay buttons grow with big fonts; screen reader text for PIN dots, the gate dial and the pause "ready" moment.
- Known gaps: the PIN being typed is lost on rotation (kept out of saved state on purpose). Digits typed while a PIN check runs are ignored. Ending focus by hand is still allowed in strict mode. Widgets have no preview image in the picker (it shows the app icon). Light-mode screenshots were not taken for the block, pause and widgets (they are always dark). The backup password field still uses the deprecated transformation.

## Phase 10 — Instagram "Messages only"
- [x] Switch on Instagram's app page, engine rule, screen watcher in the accessibility service.
- Known gaps: without the accessibility service it does nothing and limits block all of Instagram;
  profile pages are reachable when no limit is used up; depends on Instagram 457 view ids.

## Phase 11 — Gap clean-up (2026-12-16)
- [x] Messages only is in backups. Strict mode: running focus cannot be ended or shortened, focus apps and
  schedules cannot be removed. Widget picker previews (Android 12+). Backup password uses `SecureTextField`.
  These replace the matching "Known gaps" lines above.
- Not done: picture-in-picture (needs its own design: counting needs live sessions, the window cannot be closed),
  bedtime "start when charging", dim-screen fallback, strict mode on the App info page.

## Real-device tests, Galaxy S25 Ultra (2026-12-16)
- Pass: daily limit block, extra time once, Open Gate, Closed Gate, group limit, pause screen, focus with break,
  bedtime, backup and restore, Instagram messages only (tabs and used-up limit).
- Found and fixed: a late launcher window event cancelled the timer, so a limit did not fire while the app
  stayed open. Block screen text "at tomorrow at" fixed.
- Also pass: restart (gate still blocks), clock set back one hour (still blocks, warning shown), PIN,
  strict mode (no End or break during focus, removing a rule waits until 07:00 the next day).
- Not tested yet: split screen, locked for hours, widgets, clock set forward,
  Instagram chats and shared reels, Do Not Disturb.
- To check: the PIN pad needs the check key after the digits; the owner missed it twice.

## Phase 12 — Redesign 2: navy and teal (2026-12-16)
- [x] New palette (dark navy, light warm off-white, teal), border tokens, `Space` scale, compact top bars.
- [x] Home: screen time hero with time left in limits, "Right now" (focus, bedtime, blocked apps), "Close to the
  limit" list, empty state. Charts: tap a bar to read it, average line on week charts.
- [x] Apps: empty state, orange pill near the limit. App page: status pill, value rows, loading spinner.
- [x] Confirm dialogs for "Remove all rules" and deleting a focus schedule. No gradients left.
- [x] Block, pause and widgets follow light and dark mode.
- Checked on the emulator (light and dark): Home, week, Apps, app page, rules editor, remove dialog, Focus,
  Bedtime, Settings. Not checked: block and pause screens, widgets, onboarding, PIN sheet, group page, report.
- [x] Help page (Settings, Help): one card per feature with an example, English or Arabic switch (Arabic
  right to left). Blocked status shows its end time ("Blocked until 7:00 AM").
- Installed on the S25 (update, data kept). The owner checks the screens there.

## Phase 13 — Named groups (2026-12-16)
- [x] Engine: several groups (`Modes.groups`, `groupOf`), loosening across group lists, streak checks every group.
- [x] Data: named groups in settings, migration of the old single group, groups in backups.
- [x] UI: Apps, Groups and pause lists the groups (name, app count, time today of the limit) and a New group row;
  a group page has name, shared limit, today's counted time, its apps with their time, an app picker with
  search, and delete with a confirm dialog. Pause list moved to switches on the same page. Widget uses the
  tightest group.
- Checked by the owner on the S25: works.

## Phase 14 — Day starts at 07:00 (2026-12-16)
- [x] Engine: `quotaDay` is 07:00 to 07:00, `quotaDate` names the day; every caller and the old midnight tests moved to it.
- [x] App: today chart starts at 07:00; help text says blocks lift at 07:00.
- Not checked on the phone yet.

## Phase 15 — YouTube count only Shorts (2026-12-27)
- [x] Engine: `shortsView`, tests.
- [x] Data: `ytShortsOnly` setting and backup field, `SHORTS` rows, sessions and stats read through `shortsView`.
- [x] Platform: `YoutubeScreens` records Shorts time and goes back from Shorts while YouTube is locked.
- [x] App: switch on YouTube's page, help topic in English and Arabic.
- Not checked yet on the phone.
- [x] Strict mode allows switching Count only Shorts on and off (owner's choice).
- [x] Battery: fewer accessibility events, one Shorts check a second, one check per app opening.
- [x] Instagram: after closing and opening it again, the feed showed with no tab selected, so Messages only let it through. Feed posts with the tab bar now count as the feed (`shownTab`). Owner to confirm on the S25.
