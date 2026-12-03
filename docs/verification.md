# Verification

## Build

`assembleDebug` succeeded on Windows using JDK 17, Gradle 8.13, Android SDK 36, and Build Tools 35.0.0. The installable debug APK is `app/build/outputs/apk/debug/app-debug.apk`. It targets API 36 and supports API 26 or newer.

- `apksigner verify` passed. The APK also passed the 16 KB ZIP alignment check.
- SHA-256 `5babaf2b65727df0358ad3bf44a30ed4f4e550f5150861aed4378048293a60f1`.
- The packaged app manifest has no Internet permission.
- Direct Gradle dependency resolution failed in the local environment. The build used a loopback cache populated from the public repositories. The repository and CI retain the normal public Maven configuration.

## JVM unit tests

`testDebugUnitTest` passed all 4 tests for nutrition and activity totals, the weight moving average, habit streaks, and challenge milestones.

## Android lint

`lintDebug` completed with 0 errors and 36 warnings. Warnings include dependency update notices, widget XML strings and attributes, and preview layout overdraw. The local report is `app/build/reports/lint-results-debug.html`.

## Device tests

`connectedDebugAndroidTest` passed all 5 tests on an Android 16 API 36 x86-64 emulator. The suite exercised a Compose selection, production repository startup, authenticated Keystore encryption, Room write behavior, and migration of a version 1 database.

A separate install-and-launch check completed onboarding, opened Hydration, logged 250 ml, force-stopped the process, relaunched to Hydration, and confirmed the log remained.

Android registered all three widget providers. The test image has an empty launcher, so physical launcher placement, resizing, and taps still need device verification. Physical biometric enrollment, reminder delivery, reboot persistence, and screenshot blocking were outside the checks run here. The README includes installation and widget test steps.
