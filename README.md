# VitaSync

VitaSync is a local-first Android wellness journal with five Compose destinations and three native home-screen widgets. It supports nutrition, hydration, activity, weight, body measurements, mood, sleep, habits, journals, optional cycle logging and a 90-day challenge.

## Build and test

Use JDK 17, the Android 36 SDK platform, Android Build Tools 35.0.0, and an API 26 or newer device. In Android Studio, open this directory as a Gradle project and select JDK 17 for Gradle. For a command-line build, set JAVA_HOME to your JDK 17 directory and ANDROID_HOME to your Android SDK directory. Run the following from the project directory on Windows.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
```

On macOS or Linux, substitute `./gradlew`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Gradle needs public dependency repositories on the first build. VitaSync does not need network access at runtime.

For device tests, use a test emulator or a dedicated Android device with USB debugging enabled. Run `./gradlew connectedDebugAndroidTest` or the Windows equivalent. The device tests cover a Compose interaction, AES-GCM authentication, Room repository behavior, and the Room migration. See [verification results](docs/verification.md) for the results from the development session.

## Install on a phone

1. Turn on Developer options and USB debugging, connect the phone, and accept the on-device computer authorization prompt.
2. Use the SDK’s `adb devices` to check that the phone is listed.
3. Run `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
4. Open VitaSync, set daily targets, and enter a water log. Reopen VitaSync and verify it appears in Today → View water → Water history.
5. Under Settings → Data management, an empty installation can load one week of synthetic records for evaluation.

Alternatively, copy the APK to your phone and open it with the file manager. Android may ask for permission to install apps from that source.

## Add home-screen widgets

1. Launch VitaSync once and complete setup.
2. Touch and hold an empty area on your launcher, open **Widgets**, and find **VitaSync**.
3. Add **Daily overview** (about 4 × 2), **Hydration** (about 2 × 2), and **Weight progress** (about 2 × 2). Touch and hold a placed widget to resize it if your launcher supports resizing.
4. Widget measurements are hidden by default. Use Settings → Privacy → Hide widget measurements to show them. Biometric lock keeps measurements hidden.
5. On the Hydration widget, tap **+250 ml**, then open Today → View water to verify the entry. Quick logging is available after setup when the biometric app lock is off.
6. Tap individual metrics in Daily overview to open Nutrition, Hydration, or Activity. Tap Weight progress to open Progress.

Widget refresh after a change is requested immediately. Date rollover and background refresh follow Android scheduling and may be delayed by battery restrictions. Widget previews and dimensions vary by launcher.

## Web companion

The browser version lives in `web/` and needs no dependency installation or build step. From the repository root, run the local server and open the address it prints.

```text
python -m http.server 8000 --bind 127.0.0.1 --directory web
```

Web entries and goals are stored in the current browser. The Android app keeps a separate history. To enable the local **Download debug APK** button, build the Android app and copy `app/build/outputs/apk/debug/app-debug.apk` to `web/VitaSync-debug.apk`.

## Data and limitations

- Food values are approximate starter estimates. The app supports manual entries and custom serving sizes.
- Scheduled reminders are approximate. Steps and activity are recorded manually.
- Exports are readable JSON files created through the Android document picker. There is no restore/import flow in this version.
- Biometric lock requires a strong biometric recognized by Android. Choose the privacy settings before entering real data.
- Health Connect, cloud synchronization, AI logging and weekly reports are outside this version.

See the [architecture](docs/architecture.md), [database schema](docs/schema.sql) and [threat model](docs/security.md).
