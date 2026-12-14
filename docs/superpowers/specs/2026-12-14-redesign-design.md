# TimeGate redesign — design

Date: 2026-12-14. Status: draft, waiting for approval.
Mockups (approved page by page): `.superpowers/brainstorm/1735-1797280878/content/`
(`style-direction.html` option C, `pages-main.html`, `pages-more.html`, `pages-last.html`). Not in git.

## Intent

The owner finds the current look "so bad": every page is a plain column of text and buttons, colors come from the
wallpaper (different on every phone), the bottom bar has no icons, there is no top bar or back arrow. They want a
professional design for every page, inspired by Samsung One UI / Samsung Find, made "like a designer with 30 years of
experience", with the right component for each page, and no page broken.

Success: every screen in the mockups exists in the app, looks like the mockup in dark and light mode, and all
features work as before (plus the few new ones listed below). Zero warnings, all tests green.

## Goals

- One visual system for the whole app: style C "Night Violet".
- One UI layout: big title that shrinks on scroll, grey/dark background, rounded cards in groups, icon per row,
  icons in the bottom bar.
- Each page redesigned as in the mockups (list below).
- Small new features the owner approved (list below).

## Non-goals

- No new screens or flows beyond the mockups. No change to gate/quota rules.
- No Play Store work, no translations (English only).
- No tablet/landscape layouts beyond "does not break".

## Anti-goals (a failure even if it builds)

- A page that loses a feature it has today (for example the Focus break buttons or the app checklist).
- Hardcoded strings, new warnings, or logic moved out of `:engine`.
- Colors that change with the wallpaper.

## Visual system (style C)

Dark (default look in the mockups):
| Token | Value | Use |
|---|---|---|
| background | `#0E1117` | page background |
| surface / card | `#1A1F29` | cards |
| surface 2 | `#222837` | buttons on cards, keypad keys |
| on-surface | `#F1F3F7` | text |
| muted | `#8B93A3` | secondary text |
| primary | `#8B7CF6` | main buttons, rings, selected |
| primary light | `#B9AEFF` | selected text, links |
| primary container | `#262B48` | chips, selected tab pill |
| track | `#2A3140` | empty ring and bar parts |
| divider | `#252B36` | lines between rows |
| open (green) | `#34D399` on `#123329` | open gate, "Done", "Free now", less-than-last-week |
| closed (red) | `#FF7A7A` on `#3A1E24` | closed gate, blocked, strict |
| warn (amber) | `#FBBF24` on `#3A2F12` | backup, warnings |

Light (follows the phone setting): same layout and roles; background `#F2F3F7`, cards `#FFFFFF`, text `#14181F`,
muted `#6B7280`, primary `#6E5BEA`, primary container `#ECE9FE`, green `#0F9D6E` on `#E3F6EE`, red `#D93636` on
`#FDECEC`, amber `#B7791F` on `#FDF3DC`. Exact light values may be tuned for contrast (WCAG AA for text).

Shape: cards 22 dp radius, buttons fully round, icon squares 10–12 dp radius, app icon in detail 18 dp.
Type: system font (Roboto). Big page title 28–30 sp SemiBold, numbers 22–34 sp SemiBold, body 14 sp, secondary 12 sp.
Spacing: cards 12 dp from the screen edge, 14 dp inside, 8 dp between cards; section label 11 sp muted above a group.

Color meaning is the same on every page: violet = limit/time left, green = open/free/done, red = closed/blocked.

## Pages (as in the mockups)

1. Dashboard: date + "Today" big title; card with usage ring (used of limit), unlocks, blocked, streak;
   Today/Week switch; hourly chart; "Most used" card with app icon, name, time and bar, status pill.
2. Apps: big title, search field, filter chips All / Limited / Blocked now, one card list with status pill per app
   (green "Free now", red "Closed", violet "Xm left"), "Group and pause" card at the end.
3. App detail: back arrow, big app icon and name, rule summary, tiles Today / Left, week bar chart, today's gates as a
   colored strip with 00–24 ticks, "Edit rules" button.
4. Gate editor: close (X), title, Save; 24-hour dial showing all gates (red closed, green open) with the daily limit and
   − / + in the middle; gate list with color bar, times and day chips; buttons "+ Open gate", "+ Closed gate".
   Tapping a gate opens its time/day editor (bottom sheet). Overlap errors as today.
5. Focus: big title; card with countdown ring while focus is on (or a start button when off); quick-start tiles;
   break buttons 5/15/30 min (kept); schedules with switch; Bedtime card that opens Bedtime; "Apps paused by focus"
   checklist (kept).
6. Bedtime: night-sky card with start time, end, rest length and main switch; start/end and day chips; Do Not Disturb
   and Grayscale rows. Grayscale setup text (the adb command) moves behind "Needs one setup step ›" (a dialog).
7. Group and pause: big − / + for the shared limit, "N apps share this time", per app two toggles Group / Pause,
   explanation line for Pause.
8. Settings: health card on top ("TimeGate is protecting you" or what is missing) that opens Setup; groups
   Protection (Strict mode, PIN), Reports and data (Weekly report, Keep history as 3-part switch, Backup), Other.
9. Weekly report: date range, big total, green/red badge vs last week, week chart, tiles Blocked and Best day, numbered
   top apps.
10. Welcome / Gates intro / Setup (onboarding): glowing logo and one sentence; three colored cards; setup with
    progress bar and Done chips; page dots and a big bottom button.
11. Autostart (phone-maker steps): same card style, numbered steps.
12. PIN: lock icon, title, dots, number pad, fingerprint/screen-lock key, wrong PIN shake + message.
13. Block screen (accessibility overlay and fallback activity): red glow and lock, "<App> is closed", reason and when it
    opens, a kind line, "+ N minutes (once today)" when allowed, Take a break when allowed, big Close.
14. Pause screen: breathing circle with countdown, "Do you really want to open <App>?", greyed "Open <App> in N s"
    that turns on at 0, big "No, go back".
15. Widget: big widget with ring, left time, streak and blocked; new small widget with total, bar and streak.
16. Notifications: TimeGate icon instead of the system alarm icon; accent color.

## New behaviour (approved by the owner)

- Setup list refreshes when the user returns from a system settings page (today it needs an app restart).
- PIN entry uses a number pad.
- Block screen kind line: built from today's data (see "left to the builder").
- Small widget (second widget size).
- "N h of rest" on Bedtime = length of the bedtime window.
- "Best day" on the report = the day of the week with the least total use.
- "N apps share this time" on Group = number of group apps.
- Apps filter chips All / Limited / Blocked now.
- Focus quick-start tiles (25 min, 1 hour) with a countdown: focus that ends by itself.

## Constraints

- Rules in `CLAUDE.md`: no hardcoded UI strings, zero warnings (compiler, lint, ktlint, detekt), logic in `:engine` with
  unit tests, injected clock, no new library without a `DECISIONS.md` entry, small commits.
- `:platform` has no Compose: block/pause overlays and the widget are Android Views / RemoteViews.
- minSdk 26, so no dynamic color; fixed palette on all versions.
- The work PC has no SDK: Android code is built and checked at home.

## Approaches

1. **Material 3 with a custom theme and a small set of shared components (chosen).** Keep Material 3 components
   (accessibility, ripple, dark mode, sheets) and override color scheme, shapes and type. Add shared composables:
   collapsing big-title scaffold, group card, list row with icon, status pill, ring, bar chart, day strip, 24 h dial,
   number pad. Icons: Material Symbols copied as vector drawables into `res/drawable` (no dependency).
2. Material icons extended library + stock components. Rejected: the library is large and no longer updated, and
   stock components alone do not reach the One UI look.
3. A fully custom design system without Material 3. Rejected: much more code, and loses built-in accessibility and
   behaviour for no visible gain.

Block/pause screens: restyle the existing Views with drawables (chosen) instead of putting Compose into a
WindowManager overlay, which needs a hand-made lifecycle owner in the accessibility service.
Widget: RemoteViews layouts (chosen) instead of Glance, which would be a new library.

## Builder's calls (from the builder check; the owner can change any of them)

- PIN pad: PINs stay 4–8 digits. The key left of 0 becomes a check (OK) key once 4 digits are typed; the PIN is
  checked only then. Setting or changing the PIN in Settings uses the same pad in a sheet: enter, then confirm.
- Focus card: "End focus" ends focus started by hand or by a quick tile. Inside a schedule the card shows
  "Scheduled until HH:MM" and only the break buttons can pause it (as today). No new "skip" state.
- Focus schedules keep today's model: no names, no on/off switch; add and delete only. Bedtime is a card that opens
  the Bedtime page (not a switch row).
- Gate dial shows one day at a time; day chips under it pick the day (default today). This replaces the 7 per-day
  timelines without losing what they showed.
- Big widget keeps today's total, streak, top 3 apps and next gate; it adds a ring (counted time / sum of app limits,
  as on the Dashboard) only when a limit exists. Small widget: total, the same bar and streak. Dashboard keeps the
  total.
- Setup refresh: the code already refreshes on resume; it is checked on the emulator and fixed only if a row stays
  wrong.
- Block screen kind line: one fixed friendly line per block reason (no computed numbers). Extra time keeps 1, 5 and
  10 minutes.

## Build order (one phase at a time; the owner asked to build all phases without stopping)

1. Foundation: theme (dark + light), icons, shared components, bottom bar with icons, collapsing title; Dashboard.
2. Apps, App detail, Gate editor (dial).
3. Focus (with timed focus), Bedtime, Group and pause, Settings, Weekly report.
4. Onboarding (Welcome, Gates intro, Setup with refresh, Autostart), PIN pad.
5. Block screen, pause screen, widgets (big + small), notification icon.

Each phase: Haiku gate run (`assembleDebug test ktlintCheck detekt lintDebug`), emulator screenshots of the changed
pages in dark and light mode compared with the mockups, then commit and push.

## Left to the builder

- Exact light palette values and contrast tuning.
- Animations (keep light: ring fill, dial, page transitions).
- Sizes in dp beyond the system above.
- Which Material Symbols icon fits each row.
