# Kampus Kaki for iPhone

A student planner for deadlines, classes, campus buses and marks, over a 14-week semester.
It has the same screens as the Android app and syncs with it through your Google account.

<img src="docs/screenshots/2-home.png" width="200"> <img src="docs/screenshots/3-add-deadline.png" width="200"> <img src="docs/screenshots/4-bus.png" width="200"> <img src="docs/screenshots/7-reminder.png" width="200">

## Install

Download `KampusKaki-1.6.6-google-login.ipa` from the [downloads branch](../../tree/downloads) and follow [INSTALL.md](INSTALL.md).
Needs iOS 17 or later. On iPad it runs as an iPhone app.

## Project layout

Kotlin and Compose Multiplatform, with a small Swift app around it.

| Folder | Contents |
| --- | --- |
| `shared/src/commonMain` | Screens (`ui`), rules (`logic`), storage (`data`), reminders and sync |
| `shared/src/iosMain` | Notifications, files, Keychain and the sign-in sheet |
| `iosApp` | Swift entry point, app icon and UI test |
| `shared/src/commonTest`, `jvmTest` | Tests |

## Differences from Android

- iOS keeps at most 64 scheduled notifications. The app schedules the next 60 and refreshes them when it opens (`ReminderPlan.kt`).
- Sync uses the Firebase REST API instead of the SDK (`Account.kt`, `OnlineCopy.kt`).

## Build

- Tests, on any computer: `./gradlew :shared:jvmTest`
- App: run **Build iPhone app** under Actions. The unsigned `.ipa` and the simulator build go to the `build-output` branch.
- Google sign-in needs `GoogleService-Info.plist` from Firebase in `iosApp/Resources`. It is not in this repository. Without it the app works, but does not sync.

See [CHANGELOG.md](CHANGELOG.md) for changes.
