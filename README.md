# VitaSync 2.0

[![Android build on main](https://github.com/vanyacr/VitaSync/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/vanyacr/VitaSync/actions/workflows/android.yml)

VitaSync is a privacy-first Android wellness journal. It brings nutrition, hydration, activity, weight and personal check-ins together without an account. The browser companion works independently and stores its own entries in the browser.

## Features

- **Today** shows calories logged and remaining, macros and fibre, hydration, movement, weight, sleep, habits and challenge progress. Reorder or hide summary cards and jump directly to water and weight logging.
- **Nutrition** includes offline Indian starter foods, recent items, favourites, custom foods, estimated household portions, recipes, saved meals, past-meal copying and a selectable weekly calorie chart.
- **Hydration and progress** include configurable water portions, 7- and 30-day hydration charts, weight moving averages, body measurements and goal milestones.
- **Activity and wellness** support manual steps, walks, workouts, sleep, mood, energy, hunger, journals, habits, optional cycle tracking and a 90-day challenge. Opt in to view separate daily Health Connect summaries.
- **Five native widgets** cover daily overview, hydration, weight, protein and selected habits.
- **Privacy controls** include encrypted records, optional biometrics and screenshot blocking, widget visibility and portable passphrase-protected record backups.

## Screenshots

These screens were rendered from the Android app with synthetic data.

| Today | Nutrition | Progress |
| --- | --- | --- |
| <img src="docs/screenshots/today.png" width="225" alt="Today dashboard with sample nutrition, water and movement"> | <img src="docs/screenshots/nutrition.png" width="225" alt="Nutrition totals and food library"> | <img src="docs/screenshots/progress.png" width="225" alt="Progress screen with a sample weight trend"> |

Android widget picker previews captured from all five registered providers:

| Overview | Hydration | Weight | Protein | Habits |
|---|---|---|---|---|
| ![Overview](docs/screenshots/widget-overview.png) | ![Hydration](docs/screenshots/widget-hydration.png) | ![Weight](docs/screenshots/widget-weight.png) | ![Protein](docs/screenshots/widget-protein.png) | ![Habits](docs/screenshots/widget-habits.png) |

See [Hydration](docs/screenshots/hydration.png) and [Wellness](docs/screenshots/wellness.png) for more.

## Build and install

Use JDK 17, Android SDK 36 and Android Build Tools 35.0.0. The app supports Android 8.0 (API 26) and newer.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest
```

Use `./gradlew` on macOS or Linux. The debug APK is in `app/build/outputs/apk/debug/app-debug.apk`. With a phone authorized for USB debugging, run `adb install -r app/build/outputs/apk/debug/app-debug.apk`. You can also open the APK on the phone to install it.

See [upgrade, release signing and physical-device checks](docs/upgrading-to-2.md) before changing signing certificates. See [verification results](docs/verification.md) for the build and tests run during this upgrade.

The 2.0 verification suite includes 10 passing JVM tests and 8 passing device tests on Android 16. The device suite exercises startup, storage migration, tamper detection and encrypted restore.

## Add Android widgets

1. Open VitaSync and finish setup.
2. Touch and hold an empty area on the Android home screen, open **Widgets**, and look for **VitaSync**.
3. Choose **Daily overview**, **Hydration**, **Weight progress**, **Protein tracker**, or **Daily habits**. The launcher controls placement and resizing.
4. Under **Settings → Privacy**, turn off **Hide widget measurements** to display personal metrics. To select habits, open **Wellness** and use **Show on habit widget** under each habit.
5. Set the hydration quick-add amount in Settings. The launcher’s Hydration button uses the same amount. Biometric app lock blocks widget quick logging and hides sensitive metrics.

Android uses the launcher preview layouts for [overview](app/src/main/res/layout/widget_overview.xml), [hydration](app/src/main/res/layout/widget_hydration.xml), [weight](app/src/main/res/layout/widget_weight.xml), [protein](app/src/main/res/layout/widget_protein.xml), and [habits](app/src/main/res/layout/widget_habits.xml). Android may delay background refresh and reminder delivery depending on battery settings.

## Architecture

Kotlin, Jetpack Compose and Material 3 power the Android UI. Hilt connects the ViewModel and shared repository to Room, DataStore and Android Keystore. Glance widgets and WorkManager use the same repository. Health Connect reads stay outside the manual record pipeline.

```mermaid
flowchart LR
    Compose --> ViewModel
    ViewModel --> Repository
    Glance --> Repository
    WorkManager --> Repository
    Repository --> Room[(Room v2)]
    Repository --> DataStore[(Encrypted preferences)]
    Repository --> Keystore[Android Keystore]
    Compose --> HealthConnect[Local Health Connect summaries]
```

See [architecture](docs/architecture.md), [SQL schema](docs/schema.sql), [upgrade compatibility](docs/upgrading-to-2.md), and the [security threat model](docs/security.md).

## Web companion

The browser version needs no framework build. From the repository root, run the server and open the address it prints.

```text
python -m http.server 8000 --bind 127.0.0.1 --directory web
```

Web entries and goals stay in the browser you use. Android keeps a separate history. To enable the local APK download, build Android and copy `app/build/outputs/apk/debug/app-debug.apk` to `web/VitaSync-debug.apk`.

## Limitations and roadmap

- User-configurable household and millilitre conversions currently apply to selected starter foods. Recipe and homemade nutrition values are estimates.
- Health Connect provides an on-device, read-only daily summary. The app keeps manual totals, backups and widgets independent.
- Portable backups contain records. Goals, theme and privacy preferences remain on the target device.
- Barcode lookup, micronutrients, workout templates, imperial units, arbitrary analytics ranges and cross-device synchronization are future work.
- Physical launcher behavior, Health Connect provider data, real biometrics and reminder timing require device-specific verification.

FairTrack informed the food diary and widget review. See [reference comparison and source acknowledgements](docs/fairtrack-comparison.md).

## Portfolio description

Built a privacy-first Kotlin wellness app with Jetpack Compose, Room and five native Glance widgets. Implemented offline nutrition and recipe logging, configurable dashboards, Android Keystore-backed storage, authenticated portable backups and opt-in Health Connect summaries. Added JUnit and emulator coverage for calculations, encryption, migrations and non-destructive restore.
