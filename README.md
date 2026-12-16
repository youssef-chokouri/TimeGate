# TimeGate

A screen-time app for Android. Each app can have **gates** (time windows when it is open or closed)
and a **daily limit**. Everything stays on the phone: no account, no internet permission.

Made for personal use and installed by hand (sideload). It is not on Google Play.

## What it does

| Feature | Meaning |
|---|---|
| Daily limit | Example: 1 hour of one app per day. Then it is blocked until tomorrow. |
| Open Gate | A time window that does not use the limit. Example: 19:00–20:00 is free. |
| Closed Gate | A time window when the app is blocked, even with time left. |
| Extra time | 1, 5 or 10 minutes, once per app per day. |
| Group limit | Several apps share one daily limit. |
| Messages only | Instagram: only direct messages. Feed, Reels and Explore send you back. |
| Pause screen | Wait 10 seconds before an app opens. |
| Focus | Pause chosen apps now or on a schedule, with breaks. |
| Bedtime | Pause apps at night, with optional Do Not Disturb and grayscale. |
| Strict mode | Looser rules wait until 07:00 the next day. No extra time, no breaks. |
| PIN | Asked before changes. The phone screen lock can be used instead. |
| Reports | Today, last 7 days, weekly report, streak of days under the limits. |
| Widgets | A big and a small home screen widget. |
| Backup | Save to a file, locked with a password. |

### Which rule wins

Bedtime > Focus > Closed Gate > Open Gate > daily limit.

- Time in an Open Gate does not count, and the app works even if the limit is used up.
- A gate can cross midnight (22:00–07:00). The chosen day is the day it **starts**.
- Two gates of the same kind cannot overlap.
- Only apps you can see count. Background audio does not.

## Install on a phone

Needs Android 8.0 or newer.

1. Build the APK (see [Build](#build)). The file is `app/build/outputs/apk/release/app-release.apk`.
2. On the phone, turn on **Developer options** and **USB debugging** (or **Wireless debugging**).
   On Samsung, turn **Auto Blocker** off for the install.
3. Install it:

```
adb install -r app/build/outputs/apk/release/app-release.apk
```

4. Turn debugging off again, and Auto Blocker back on.

## First setup

The app shows a checklist.

| Permission | Why | Needed? |
|---|---|---|
| Usage access | Measure time per app | Required |
| Accessibility service | Block an app at once | Recommended |
| Notifications | Warn 5 minutes before a block | Recommended |
| Display over other apps | Block without the accessibility service (about 1 second slower) | Fallback |
| Exact alarms | Gate notifications on the minute | Recommended |
| Battery optimisation off | Android does not stop the app | Recommended |

- **Accessibility switch is greyed out:** App info → ⋮ → **Allow restricted settings**.
- **Samsung:** Settings → Battery → Background usage limits → **Never sleeping apps** → add TimeGate.
- **Grayscale at bedtime** needs one command from a computer:

```
adb shell pm grant com.timegate.app android.permission.WRITE_SECURE_SETTINGS
```

Try your rules for a few days before you turn on strict mode.

## Build

Needs JDK 17. The Android modules also need the Android SDK (API 37.1) and `local.properties`
with the SDK path (Android Studio creates it). Without an SDK, only `:engine` and `:data-jvm-test` build.

On Windows use `.\gradlew.bat` instead of `./gradlew`.

```
./gradlew assembleDebug test ktlintCheck detekt   # build, unit tests, code checks
./gradlew lintDebug                               # Android lint (SDK needed)
./gradlew assembleRelease                         # release APK
./gradlew ktlintFormat                            # fix code style
```

All warnings are errors. There is no CI; checks run on your computer.

The release APK is minified and signed with the **debug key**. That is fine for sideloading.
An update must be signed with the same key, so an APK built on another computer will not install
over the old one. Uninstalling deletes all data: make a backup first.

## Code

Kotlin, Jetpack Compose (Material 3), MVVM + Clean Architecture, Hilt, Room, DataStore, WorkManager,
Coroutines/Flow. Package `com.timegate.app`.

| Module | Holds |
|---|---|
| `:engine` | Pure Kotlin. All gate, quota and decision logic, with unit tests. |
| `:data` | Room database, settings, repositories. |
| `:platform` | Usage tracking, blocking, alarms, widgets, notifications, permissions. |
| `:app` | Screens, ViewModels, navigation, wiring. |
| `:data-jvm-test` | Database tests that run without Android. |

Rules for contributors are in [CLAUDE.md](CLAUDE.md).

## Known limits

- Picture-in-picture windows are not counted or blocked.
- The block screen covers one app at a time (split screen with two blocked apps).
- A wrong clock set before a restart is trusted after it.
- Strict mode does not cover TimeGate's own App info page, and focus can still be ended by hand.
- No "start when charging" for bedtime.
- The PIN being typed is cleared when the screen rotates.
- English only.
- "Messages only" is for Instagram, needs the accessibility service, and can stop working when Instagram
  changes its screens. It is not saved in backups.

## Documents

| File | What is in it |
|---|---|
| [PROGRESS.md](PROGRESS.md) | What is done and what is left |
| [DECISIONS.md](DECISIONS.md) | Changes from the plan, and why |
| [docs/PLAN.md](docs/PLAN.md) | Full specification |
| [docs/MEMORY.md](docs/MEMORY.md) | Working notes for Claude Code |
| [docs/play-policy.md](docs/play-policy.md) | Texts needed if the app ever goes to Google Play |
