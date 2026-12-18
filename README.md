# Field Visits

A two-screen Android app for logging shop visits with intermittent connectivity. Built with Kotlin, Compose, SQLite and WorkManager. No account, server, API key or sample data required.

## Demo

[Watch the short Android screen recording (MP4)](https://raw.githubusercontent.com/AmitTheGeek/FieldVisits/main/docs/FieldVisits-demo.mp4)

<img src="docs/log-visit.png" width="30%" alt="Lakeview Mart order and delivery note"> <img src="docs/pending.png" width="30%" alt="The offline visit is pending"> <img src="docs/synced.png" width="30%" alt="One visit synced after reconnection">

The recording combines Android 9 emulator footage and stills, with waits shortened. I saved an order offline, force-stopped the app and reopened it. The order was still pending. For the final step I simulated a validated connection on the emulator. WorkManager ran the local stub automatically. I also tested airplane mode and the debug retry switch on Android 13 using Appetize.

## Run

Use JDK 17, Android SDK Platform 35, Build Tools 35.0.0 and platform-tools. Set `ANDROID_HOME` to the SDK location. Start one Android 8.0+ device or emulator and enable USB debugging if using a phone. The first build needs internet access.

From the project root on macOS or Linux, run

```sh
./run.sh
```

This installs the debug APK and opens the app. Alternatively, open the project in Android Studio and run **app**.

## Try the failure path

1. Disable Wi-Fi and mobile data. Tap **Log visit**, enter a shop, pick an outcome, add a note and save. The row should say **Pending**.
2. Close the app and reopen it offline. The visit should still be there.
3. Add another visit with **Demo · Fail first sync attempt** checked. This switch is debug-only.
4. Reconnect. The first visit should become **Synced**. The second should show **Retry scheduled**, then **Synced** after WorkManager retries. The first backoff is 10 seconds and Android may defer execution longer.

**Synced** means the local stub acknowledged the visit. Nothing leaves the phone. Clearing app data or uninstalling removes all visits.

## Tests

```sh
./gradlew testDebugUnitTest
```

The JVM tests cover a timeout, duplicate delivery, missing rows and a daylight-saving boundary. A Robolectric test closes and reopens the SQLite database, checks the date filter and verifies that retry state survives. A Compose test launches the activity under Robolectric, completes the form and checks the resulting list. These tests do not exercise Android’s real network scheduler.

## How it works

- **VisitModel** waits for a local write before closing the form. **VisitStore** stores the payload and pending status together in one row. A failed insert keeps the form open.
- **Today** displays rows from local midnight up to, but excluding, the next midnight. Yesterday’s pending visits stay in the sync queue.
- **VisitWorker** runs one unique job per UUID with a connected-network constraint. **Sync.kt** marks a visit synced only after acknowledgement. I/O failures keep the original ID and request exponential backoff.
- SQLite and WorkManager have separate transactions. If the process dies between them, **FieldApp** re-enqueues unsynced IDs at startup. Existing jobs are kept.

## What I’d change next

Replace the stub with an authenticated PUT keyed by visit UUID and enforce uniqueness on the server. If the server accepts a visit but its response gets lost, a retry must return the same receipt without creating a second visit. I’d also distinguish permanent validation errors from timeouts and let agents correct rejected entries.

I used Codex to implement the two screens, persistence, retry flow and tests. Photo capture is outside this version.
