# Kampus Kaki for iPhone

The same app as on Android, made from the same Kotlin code.

| Folder | What is in it |
| --- | --- |
| `shared/src/commonMain` | Everything both phones could share: the screens (`ui`), the rules (`logic`), saving (`data`) and sync (`sync`) |
| `shared/src/iosMain` | What only an iPhone has: its notifications, files, Keychain and sign-in sheet |
| `iosApp` | A little Swift that opens the window, the icon, and a test that uses the app |
| `shared/src/commonTest`, `jvmTest` | The tests |

## What is different from Android

- An iPhone app cannot wake up for each reminder. It gives the iPhone up to 60 finished reminders in advance
  (`reminders/ReminderPlan.kt`), and plans the next ones each time the app opens.
- Online sync talks to Firebase through its web addresses (`sync/Account.kt`, `sync/OnlineCopy.kt`).
  It needs `iosApp/Resources/GoogleService-Info.plist`. Without it, the app works but does not sync.

## Test and build

- On any computer: `./gradlew :shared:jvmTest`. Pictures of the screens go to `shared/build/pictures`.
- The iPhone app needs a Mac. On GitHub, open **Actions**, choose **Build iPhone app** and press **Run workflow**.
  The branch `downloads` then has `KampusKaki.ipa` (for a real iPhone, with Sideloadly) and `KampusKaki-simulator.zip` (for Appetize).
