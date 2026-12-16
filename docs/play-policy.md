# Google Play policy texts

TimeGate is sideloaded and not on Google Play. These texts are ready if that changes. Source: PLAN §9.

## Accessibility declaration

`isAccessibilityTool` is false (the default): TimeGate is a digital-wellbeing app, not an accessibility tool.

> TimeGate is a digital-wellbeing app that lets users limit their own app usage. The AccessibilityService
> is used solely to detect which app is currently in the foreground (window change events) so TimeGate can
> close an app when the user's own time limit or closed time window is reached. It does not read screen
> content, keystrokes, or personal data, and no data leaves the device.

Service configuration: window state, content and scroll events, `canRetrieveWindowContent="true"`. Content is
read only for Instagram with "Messages only" on (view ids, selected tab, reel position; never text). The texts
in this file written before that feature must be revised before any store release.

### Review video (to record)

1. First start, up to the permission list.
2. Tap "Allow" on Accessibility: the disclosure screen with Accept and Not now.
3. Accept, enable the service in system settings.
4. Set a short limit on an app, use it until the block screen appears.

## Prominent disclosure

Shown full screen before the accessibility settings (`disclosure_title`, `disclosure_body` in
`app/src/main/res/values/strings.xml`). Consent is the "Accept" button; "Not now" and Back decline.

## Permission justifications

| Permission | Why |
|---|---|
| `PACKAGE_USAGE_STATS` | Measure the time spent in each app. The core feature. |
| `POST_NOTIFICATIONS` | Limit and gate warnings, gate openings, weekly report, health warnings. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Only in fallback mode, see below. |
| `SYSTEM_ALERT_WINDOW` | Only in fallback mode: show the block screen without the accessibility service. |
| `SCHEDULE_EXACT_ALARM` | Optional. Gate openings and bedtime on the minute. The app works without it. |
| `RECEIVE_BOOT_COMPLETED` | Restore tracking and alarms after a restart. |
| `ACCESS_NOTIFICATION_POLICY` | Optional. Do Not Disturb during bedtime, chosen by the user. |
| `WRITE_SECURE_SETTINGS` | Optional grayscale at bedtime. Only grantable with adb, never by dialog. |
| `USE_BIOMETRIC` | Optional unlock of strict-mode screens with the phone's screen lock. |

Not used: `QUERY_ALL_PACKAGES` (a `<queries>` entry for launcher apps is enough), `USE_EXACT_ALARM`,
`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `INTERNET`.

### Foreground service declaration (`specialUse`)

> Monitors which app is in the foreground while the screen is on, so the user's self-set app time limits
> can be enforced when the accessibility service is not enabled.

### Notification listener

Opt-in. Counts notifications per app; content is never read or stored.

## Data safety form

No data collected, no data shared. Usage, notification counts (app and time only) and rules stay on the
device. Android's automatic backup is off (`allowBackup="false"`). The optional backup file is written
where the user chooses and is encrypted with their password.

## If Accessibility is rejected

Ship fallback mode (usage events plus overlay) as the default and keep Accessibility as opt-in. Both paths
exist already.

## Before a store release

- A release signing key (release builds now use the debug key for sideloading).
- A privacy policy page.
- Check the merged manifest for permissions added by libraries.
