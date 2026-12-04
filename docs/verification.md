# VitaSync 2.0 verification

## Android builds

`assembleDebug`, `assembleDebugAndroidTest` and `assembleRelease` passed on Windows with JDK 17, Gradle 8.13 and Android SDK 36. The debug APK is also available as `VitaSync-2.0-debug.apk` at the project root. Package `dev.vitasync` reports version 2.0, code 2, min SDK 26 and target SDK 36.

- The debug signature, 16 KiB ZIP alignment and 16 KiB ELF LOAD alignment of all four packaged 64-bit native libraries passed.
- Debug APK SHA-256 `799c843a5c78d64a8598a68ef5def5686f6387aa9b0d7bb6d86e08849ef807a9`.
- The packaged app has no Internet permission. The release APK is non-debuggable.
- The local release APK is unsigned. See [release signing](upgrading-to-2.md#personal-release-signing).
- The local SDK cache was populated from the normal public Maven repositories through a loopback download cache. The repository retains standard Gradle repository declarations.

## JVM tests

`testDebugUnitTest` passed 10 tests. Coverage includes nutrition and hydration totals, weight averages, streaks, challenge progress, portion conversions, recipe scaling, widget authorization, DST rollover, authenticated backup encryption, tampering and backup size limits.

## Android instrumentation

`connectedDebugAndroidTest` passed all 8 tests on Android 16 API 36. The existing Compose choice, production startup, Keystore tamper rejection, Room upserts and 1→2 migration tests passed. The new backup test verified wrong-password rejection, preservation of a target weight entry, restoration of a missing water entry and idempotence on replay.

The widget tests rendered all five registered picker previews and exercised hydration logging, duplicate habit completion and biometric gating through the repository used by widget callbacks. The device used synthetic data.

## Installed-app verification

On the API 36 test emulator, version 1.0 saved a synthetic 250 ml hydration log. VitaSync 2.0 installed over it with the same signer, logged another 250 ml and relaunched with a 500 ml total. The dashboard customization dialog opened. The nutrition library found idli, opened portion entry and saved it.

Android reported all five app widget providers registered in the emulator. The launcher on this test image cannot place them. Physical launcher interactions, natural midnight rollover, real Health Connect provider data, Android biometric enrollment and reminder scheduling still require a phone check. The [physical-device checklist](upgrading-to-2.md#physical-android-checklist) covers these.

## Screenshots

The Android app rendered the actual Today, nutrition, hydration, progress and wellness views using its built-in synthetic data. The rendered [screenshots](screenshots) are checked in. The test image disables hardware rendering, so the captures used Androidâ€™s software Canvas on the running app views.

## Android lint

`lintDebug` passed with 0 errors and 29 warnings. The warnings cover newer dependency versions, hardcoded labels, preview layout attributes and overdraw, and similar non-blocking checks. A combined first run exposed a lint crash while Kapt was refreshing a test source stub. The sequential compile-then-lint workflow passed without suppressing checks.

## Dependency advisory check

The first resolved Maven graph included `com.google.guava:guava:31.1-android` from Health Connect. [OSV](https://google.github.io/osv.dev/post-v1-querybatch/) returned three advisories for that version. A Gradle constraint now resolves Guava to `33.7.2-android`. The repeat check returned no advisory matches across 153 resolved Android runtime coordinates. This is a point-in-time package advisory check.
