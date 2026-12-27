# Kampus Kaki for iPhone

A student planner for deadlines, classes, campus buses and marks, over a 14-week semester.
It has the same screens as the Android app and syncs with it through your Google account.

<img src="docs/screenshots/2-home.png" width="200"> <img src="docs/screenshots/3-add-deadline.png" width="200"> <img src="docs/screenshots/4-bus.png" width="200"> <img src="docs/screenshots/7-reminder.png" width="200">

## Install

Open **https://kampus-kaki.vercel.app** in Safari, tap **Share**, then **Add to Home Screen**. Needs iOS or iPadOS 18.2 or later.

There is also a native app: download `KampusKaki-1.6.6-google-login.ipa` from the [downloads branch](../../tree/downloads). Needs iOS 17 or later and a computer. On iPad it runs as an iPhone app.

Steps for both are in [INSTALL.md](INSTALL.md).

## Project layout

Kotlin and Compose Multiplatform, with a small Swift app around it.

| Folder | Contents |
| --- | --- |
| `shared/src/commonMain` | Screens (`ui`), rules (`logic`), storage (`data`), reminders and sync |
| `shared/src/iosMain` | Notifications, files, Keychain and the sign-in sheet |
| `shared/src/wasmJsMain` | The web app: browser storage, sign-in and notifications |
| `webServer` | Vercel functions that send the web reminders |
| `iosApp` | Swift entry point, app icon and UI test |
| `shared/src/commonTest`, `jvmTest` | Tests |

## Differences from Android

- iOS keeps at most 64 scheduled notifications. The app schedules the next 60 and refreshes them when it opens (`ReminderPlan.kt`).
- Sync uses the Firebase REST API instead of the SDK (`Account.kt`, `OnlineCopy.kt`).
- A website cannot schedule notifications. The web app saves its next 60 reminders on the server, which checks every 15 minutes and sends them with web push. Class and bus reminders go out early, the others up to 30 minutes late.

## Build

- Tests, on any computer: `./gradlew :shared:jvmTest`
- App: run **Build iPhone app** under Actions. The unsigned `.ipa` and the simulator build go to the `build-output` branch.
- Web app: `./gradlew :shared:wasmJsBrowserDistribution`. The `web` branch holds the built files in `public` with the contents of `webServer`, and Vercel publishes it.
- Server tests: `npm test` in `webServer`. Some need the Firestore emulator.
- Web settings: `firebase-config.json` in `public`, and `FIREBASE_SERVICE_ACCOUNT` in Vercel.
- Google sign-in in the native app needs `GoogleService-Info.plist` from Firebase in `iosApp/Resources`. It is not in this repository. Without it the app works, but does not sync.

See [CHANGELOG.md](CHANGELOG.md) for changes.
