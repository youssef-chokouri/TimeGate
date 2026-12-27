# Decisions

| Date | Question | Decision | Reason |
|---|---|---|---|
| 2026-12-14 | Prompt lists `:core:*`, `:domain`, `:feature:*`, `:service:*`; PLAN.md §1 lists four modules. Which? | PLAN.md: `:app`, `:engine`, `:data`, `:platform`. The prompt's `:domain` is `:engine`; core/feature/service splits are packages. | Prompt says to adjust when PLAN.md defines a different structure. Solo project, lower build overhead. Splitting later is mechanical. |
| 2026-12-14 | compileSdk / targetSdk? (PLAN A2 assumed 36) | 37 | Latest stable platform in the Android SDK repository. |
| 2026-12-14 | Kotlin 2.5.0 or 2.4.x? detekt 1.x or 2.0 alpha? | Kotlin 2.4.21, detekt 1.23.8 | Previous Kotlin line is better supported by Hilt/KSP/detekt; no alpha tooling. |
| 2026-12-14 | PLAN §0 includes Android modules when `ANDROID_HOME` is set; on the work PC it is set to a missing folder. | Include them only when `<sdk>/platforms` exists. | Otherwise the work PC build fails. |
| 2026-12-14 | How is "build must pass" checked without an Android SDK? | Work PC: `:engine` only (`assembleDebug` aliases `assemble` there). Android modules: at home. CI removed at the user's request. | No SDK on the work PC, by user choice. |
| 2026-12-14 | Phase 2 asks for a foreground service; PLAN §9 says none in Accessibility mode. | Foreground service only in the fallback (polling) mode. | Lower Play policy risk and battery use. |
| 2026-12-14 | Phase 6 has export/backup; PLAN §12 puts it in v2. | Follow the prompt's phase order (Phase 6). | Explicit instruction. |
| 2026-12-14 | Distribution and language? | Personal use (sideload), English only. No Play policy work unless that changes. | User's answers to PLAN §13 Q1, Q9. |
| 2026-12-14 | Does time leaked inside a Closed Gate use quota? (Q3) | No. Tracked separately, shown in total screen time. | User's answer. |
| 2026-12-14 | Open Gate cap reached? (Q4; user's answer was about gates without a cap) | Block until the gate ends. | Safest option; otherwise the cap limits nothing. |
| 2026-12-14 | Extra time button? (Q7) | 1, 5 or 10 min, once per app per day, not in strict mode. | User's answer; strict-mode exclusion from PLAN §5. |
| 2026-12-14 | When does a loosened rule apply? (Q8) | 07:00 on the next calendar day. | User's answer; "next calendar day" is the stricter reading for edits after midnight. |
| 2026-12-14 | Remaining PLAN §13 questions (Q2, Q5, Q6, Q11, Q12) | As listed in PLAN §13. | User's answers. |
| 2026-12-14 | Overlapping rows of one app (live PiP + events)? PLAN §4 summed them. | Union them before measuring. | No double counting. |
| 2026-12-14 | Quota used up and a Closed Gate covers midnight: when does the block lift? | When the Closed Gate ends. | The block screen must not promise an earlier time. |
| 2026-12-14 | Open Gate that never closes (00:00-24:00 every day)? | No "gate closes" warning. | It would be a false warning. |
| 2026-12-14 | Strict-mode change at 02:00? (Q37) | Applies at 07:00 the next calendar day, about 29 h later. | Stricter reading of "tomorrow at 7:00". |
| 2026-12-14 | Phase 2 foreground service has nothing to do until enforcement exists. | Build it in Phase 3 (fallback mode). | Avoids a permanent notification with no function. |
| 2026-12-14 | How to test Room without an Android SDK? | Test-only module `:data-jvm-test` compiles `:data` sources for the JVM (Room + `androidx.sqlite:sqlite-bundled`). | Real database tests on both machines. `:data` main code must stay free of Android imports. |
| 2026-12-14 | How does the worker get its dependencies? | The Application implements a small `IngestionHost` interface. | No need for the `hilt-work` library. |
| 2026-12-14 | PLAN §5 reads the window list for split screen; that needs `canRetrieveWindowContent`, which PLAN §9 keeps off. | Visible apps = the app named by the accessibility event plus apps with a running session (from usage events). Window content stays off. | Lower privacy and policy risk. Cost: picture-in-picture is not detected (A6 not met yet). |
| 2026-12-14 | Exact alarms for gate open and close? | Alarm only for openings (notification). Closing is enforced by the service timer. | An alarm at close would do nothing the timer does not. |
| 2026-12-14 | Block screen behaviour (PLAN §5: fade after 1 s)? | Go home, keep the block screen until the user taps a button. | Simpler, and the message stays readable. |
| 2026-12-14 | PLAN §7 lists notification access, Do Not Disturb and grayscale in the setup checklist. | Not listed yet. Added in Phase 5 with the features that use them. | No permission is asked before something uses it. |
| 2026-12-14 | PLAN §7: illustrated 2-step hint per permission row? | No pictures yet; one sentence of "why", and written steps for phone makers. | Settings pages differ per phone and OS version. |
| 2026-12-14 | New libraries for onboarding. | `datastore-preferences`, `hilt-lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`. | DataStore is in the stack; the other two give `hiltViewModel()` and lifecycle-aware state in Compose. |
| 2026-12-14 | PLAN §8: pick the OEM screen with `resolveActivity`? | Try to start each candidate, else open App info. | Resolving would need every OEM package declared in `<queries>`. |
| 2026-12-14 | PLAN §10: drag handles on the gate timeline? | Time pickers for start and end; the 24 h bar is a preview. | Overnight gates and 5-minute steps are easy with pickers, hard with handles. |
| 2026-12-14 | PLAN §10: separate Insights screen (unlock trend, notifications per app)? | Unlocks, notifications and blocked attempts are on the dashboard; per-app notifications on app detail. No unlock trend. | One screen less for the same numbers. |
| 2026-12-14 | Focus apps: per schedule or one list? | One list, used by the manual switch and all schedules. | Simpler to set up. |
| 2026-12-14 | Which apps does bedtime block? | Apps that have a rule, plus the focus apps. It beats gates and quota, and has no break. | Never blocks the phone or alarm apps unless the user chose them. |
| 2026-12-14 | Bedtime "start when charging" and dim-screen fallback for grayscale? | Not built. Grayscale needs the adb command shown on screen. | Both need a running service or overlay of their own. |
| 2026-12-14 | Strict mode: an edit that both tightens and loosens? | The whole edit waits until 07:00. | Merging half an edit would surprise the user. |
| 2026-12-14 | Strict mode: switching it off? | Takes effect at 07:00 the next day. | Otherwise it can be bypassed in two taps. |
| 2026-12-14 | Strict mode: focus and bedtime changes? | Behind the PIN, applied at once. | Only rules have a delayed version. |
| 2026-12-14 | PLAN §5: cover TimeGate's Settings and App info pages in strict mode? | Not built. | The page cannot be told apart without reading window content (PLAN §9 keeps that off). |
| 2026-12-14 | Biometric unlock? | Android's own prompt on Android 11+, as an option beside the required PIN. | No extra library. |
| 2026-12-14 | Where are notification access and Do Not Disturb access asked? | On the dashboard and bedtime screens, not in the setup checklist. | Asked where they are used. |
| 2026-12-14 | Settings for retention, ongoing notification, widget? | Phase 6, with those features. Warning time is set per app. | They belong to Phase 6. |
| 2026-12-14 | New library. | `androidx.annotation` in `:platform`. | Marks the Android 11 biometric call for the compiler and lint. |
| 2026-12-14 | PLAN §10: widget with Glance? | Plain Android `RemoteViews` widget. | Three lines of text need no new library. |
| 2026-12-14 | PLAN §6: separate day-close, retention and weekly report workers? | The 15-minute ingestion job also does clean-up (once a day) and the weekly report. Daily totals were already saved by ingestion. | One job instead of four. The report can arrive up to 15 minutes after 09:00. |
| 2026-12-14 | Weekly report day and time, and "gates honored"? | Monday 09:00, not configurable. Shows how many times apps were blocked. Not sent in the first week. | A setting nobody changes is not worth a screen; blocks are what is recorded. |
| 2026-12-14 | PLAN §12: export as AES-GCM JSON? | AES-GCM, but the content is tab-separated lines. It holds rules, focus, bedtime, preferences and daily totals, not single sessions, PIN or strict mode. | No JSON library needed. Restoring must not change protection. |
| 2026-12-14 | Restore in strict mode? | Not possible. | A restored file could loosen rules at once. |
| 2026-12-14 | How fresh are the widget and ongoing notification? | Updated every 15 minutes, at gate openings, bedtime edges and after changes. The widget shows the next gate opening. | Live updates would need a running service. |
| 2026-12-14 | PLAN §6.1: where is trusted time used? | One `TrustedClock` is the app's `java.time.Clock`. It also shifts system usage events and alarm times by the rejected offset. A change is rejected only with automatic time off, more than 2 minutes, within one boot. | Everything agrees on one time. A reboot with a wrong clock cannot be detected. |
| 2026-12-14 | Timezone change to restart the day? | In strict mode with automatic time zone off, days and gates stay in the zone that was current when strict mode was switched on. Statistics screens show the phone's zone. | Real travel keeps working with automatic time zone on. |
| 2026-12-14 | PLAN §8: heartbeat watchdog for a stopped service? | The 15-minute job notifies when accessibility is enabled but Android has not bound the service (checked twice, 10 s apart). | No heartbeat to store, no false alarm while the phone sleeps. |
| 2026-12-14 | Process death: warnings and block log are remembered in memory. | Not persisted. After a restart one warning or one blocked count can repeat. | Harmless. All rules, usage and settings are on disk; the alarm is set again when the process starts. |
| 2026-12-14 | Picture-in-picture (A6)? | Still not detected or blocked. | It needs window content access, which PLAN §9 and the disclosure rule out. |
| 2026-12-14 | Signing of release builds? | Debug key, so a shrunk build can be installed by hand. | A store release needs its own key. |
| 2026-12-14 | Extra features after Phase 7 (user picked from a list). | App icons, a pause screen, one group limit and a streak. Website blocking stays out. | Website blocking needs reading screen content. |
| 2026-12-14 | Group limit: how many groups? | One group. Each member keeps its own rule too; whichever runs out first blocks. Open Gate time of a member stays free. No extra time against the group. | Covers the example (social apps, 1 h) without new database tables. More groups later if wanted. |
| 2026-12-14 | Group and pause in strict mode? | Changes that loosen are refused while strict mode is on (no delayed change). | Simplest safe choice; delayed changes exist only for app rules. |
| 2026-12-14 | Pause screen: when is it shown again? | After the app was off screen for more than 1 minute, or after TimeGate's process restarts. 10 seconds, not configurable. | A quick switch to copy a message should not cost 10 seconds. |
| 2026-12-14 | What breaks the streak? | An app or the group reaching its limit on a day. Judged with today's rules, over at most 90 days; today is not counted. | Old rules are not stored. |
| 2026-12-14 | Two group apps in split screen? | Both count. The next check is planned as if one ran, so the block can come late. | Rare. |
| 2026-12-14 | compileSdk 37 fails on the first home build: Compose 1.13.1 needs API 37.1. | `:app` compiles against 37.1 (`compileSdk { version = release(37) { minorApiLevel = 1 } }`). targetSdk, `:data` and `:platform` stay on 37. | The AAR metadata check refuses 37.0. Platform 37.1 is installed in the shared SDK. |
| 2026-12-14 | Deprecated `PasswordVisualTransformation` (warnings are errors). | `@Suppress("DEPRECATION")` on `PinField` and `BackupSection`, with a `shortcut:` comment. | `SecureTextField` is a state-based rewrite; not worth it now. Move to it later. |
| 2026-12-14 | Lint `ObsoleteSdkInt` on `mipmap-anydpi-v26` (minSdk is 26). | Check disabled for `:app`; folder kept. | In `mipmap-anydpi` the `<monochrome>` tag (API 33) makes AAPT drop the whole icon. |
| 2026-12-14 | Detekt limits on DAOs, backup parsing and `notification()`. | `@Suppress` on those declarations (TooManyFunctions, DestructuringDeclarationWithTooManyEntries, LongParameterList). | Splitting them would add code for no gain. |
| 2026-12-14 | Cloud backup and device transfer of app data. | Excluded everything (`data_extraction_rules.xml`, `fullBackupContent="false"`). | TimeGate has its own encrypted backup; rules must not leak through Google backup. |
| 2026-12-15 | Redesign: dynamic colour or fixed palette? | Fixed Night Violet palette, dark and light. | One brand look on every phone; chosen by the user (style C). |
| 2026-12-15 | Icons: font, library or drawables? | Vector drawables in `res/drawable` (no icon library). | No new dependency; small set. |
| 2026-12-15 | Block, pause and lock overlay screens: Compose or Views? | Plain Views built in code, always dark. | They run from the accessibility service and the block activity; Views start fast and need no Compose host. |
| 2026-12-15 | Block screen text per reason. | One fixed "kind line" per reason (6 strings), shown in a card. | The numbers (when it opens) stay in the body; no per-case logic in the view. |
| 2026-12-15 | Focus timer inputs. | Quick start tiles (25 min and 1 h) next to the manual start. | Matches the new One UI layout. Manual focus ends at the next local midnight (stored as its end time, so the block screen shows the real time); a timed focus ends at its own time, also past midnight. |
| 2026-12-15 | "Best day" on the report. | The day with the least time in the 7 full days before today; earlier day on a tie; none when every day is zero. | Simple, testable rule in `:engine` (`bestDay`). |
| 2026-12-15 | Detekt `LongParameterList` on Composables. | Suppressed on Composable functions only. | Compose functions take many small parameters by design. |
| 2026-12-15 | Editing files with PowerShell `Get-Content`/`Set-Content`. | Never. Use the Edit tool, sed or perl. | It added a BOM and broke encoding in project files. |
| 2026-12-15 | Widget ring drawable. | Rotate drawable with equal from and to degrees (270). | A rotate drawable also follows the progress level, so the arc started at the bottom. |
| 2026-12-16 | Second redesign: which palette? | Navy and teal (dark), warm off-white, slate and teal (light). Replaces Night Violet. Red only for blocked, orange for warnings, a warm sand accent only for the streak. | Chosen by the user. Every text/background pair is at least 4.5:1. |
| 2026-12-16 | Page headers. | One compact top bar on every page (no large collapsing title). | The large title left about 100 dp of empty space above the content. |
| 2026-12-16 | Cards. | 16 dp corners and a 1 dp border instead of shadows; spacing from `Space` (4/8/12/16/24). | Calm, flat look; cards stay visible on both backgrounds. |
| 2026-12-16 | Block, pause and widget colors. | Follow the phone's light or dark mode (`values` / `values-night` in `:platform`), no gradients. | One identity with the app. Before, they were always dark. |
| 2026-12-16 | "Close to the limit". | 80 % of a daily limit used and some time left (`isNearLimit` in `:engine`). Orange pill in Apps, own list on Home. | Simple rule, tested in the engine. |
| 2026-12-16 | Home "Right now" and app status. | App status now also checks focus and bedtime (`pauseFor`), so a paused app no longer shows "Free now". | Uses the existing engine rule; no new logic. |
| 2026-12-16 | App names. | The installed app's name wins over the name saved with the rule. | A rule saved without a name showed the package name. |
| 2026-12-16 | Help page language. | English and Arabic on the help page only (switch at the top); the rest of the UI stays English. | Asked by the user. Arabic strings use an `_ar` suffix in `values/strings.xml`, not a locale folder, so the switch works without changing the phone language. |
| 2026-12-16 | Several named groups. | `Settings.groups` (name, apps, optional limit), stored as one DataStore string set; the old single group is read as one unnamed group and its keys are removed on the next write. An app is in at most one group: picking it in another group moves it. Groups without a limit only show time. | Asked by the user. Strict mode still refuses (does not delay) a looser group change, as before: the engine compares the old and new group lists (`isLoosening`). |
| 2026-12-16 | Groups in backups. | One `group` row per group; the settings row keeps two empty fields where the old group was. Backups from the single-group version restore it as one unnamed group. | Old backups stay readable. |
| 2026-12-16 | Day start for limits (changes PLAN A5). | The quota day runs 07:00 to 07:00 local (`DAY_START`, `quotaDate`). Daily limits, group limits, extra time, totals, streak, report and the today chart follow it. Gates, bedtime and focus by hand still use the clock (focus by hand ends at midnight). | Asked by the user: late night use belongs to the same day, and blocks lift at 07:00, the same time loosened strict-mode changes apply. Daily rows saved before the change keep midnight days. |

## Instagram "Messages only" (2026-12-16)
- Asked by the user. Feed, Reels and Explore jump to the messages tab; a reel opened from a chat stays, swiping goes back.
- A used-up limit or Closed Gate keeps messages usable. Focus and bedtime block the whole app.
- The accessibility service now reads window content (view ids only, Instagram only). PLAN had it off.
- Rejected: block screen on Reels/feed (the user chose the jump).
- Strict mode allows turning it on (the owner wants chats to stay usable, 2026-12-27) and refuses turning it off (that opens the feed again).

## YouTube "Count only Shorts" (2026-12-27)
- Asked by the user. With the switch on, only time on the Shorts screen counts toward YouTube's own limit and its group's limit.
- The accessibility service sees the Shorts player by its view id (`reel_watch_player`, read on the S25) and writes `SHORTS` rows to `usage_session`. Ingestion never replaces them.
- `shortsView` (engine) counts Shorts rows only while a YouTube session from the system log overlaps them, so a row left open after a crash cannot count time with YouTube closed.
- A used-up limit, group limit or Closed Gate keeps YouTube usable and sends Shorts back (user's choice: block Shorts only). Bedtime and focus block all of YouTube. Same path as Instagram's Messages only.
- Strict mode allows turning it on and off (the owner's choice, 2026-12-27), like turning Messages only on.
- While on, YouTube's time on every screen (today, week, report, widget) is its Shorts time.

## Battery (2026-12-27)
- Asked by the user. The accessibility service asks for content and scroll events only while Messages only or Count only Shorts is on; otherwise only window changes.
- YouTube events are looked at once a second at most (a playing video sends many).
- Window events of the same app within 2 s make one enforcement check; the runner's own timer always checks.
- Not measured on the phone.
