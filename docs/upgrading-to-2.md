# Upgrading to VitaSync 2.0

Package ID remains `dev.vitasync`. Version code increases from 1 to 2. Android 8.0 (API 26) remains the minimum. Install the new APK over the existing installation using the same signing certificate to retain the app sandbox and Android Keystore key.

## Room and preferences

Room remains at schema version 2. The shipped 1→2 migration still adds the index on `day, kind` and retains legacy rows. There is no destructive migration or change to existing authenticated metadata.

Recipe templates are records with kind `RECIPE`. Their encrypted payload snapshots weighed ingredients and the number of servings. A logged serving is a normal `FOOD` record with its own nutrient values. Editing a recipe leaves previously logged portions intact.

Existing encrypted preferences decode with defaults for the dashboard layout, widget amount, favourite foods, selected habits and sleep target. The existing encryption key alias and record format remain compatible.

## Personal release signing

`assembleRelease` prepares a non-debuggable release. With no signing environment variables, the output is unsigned. Create and retain your own keystore outside Git, then set these variables in the local build environment before running `assembleRelease`.

| Variable | Value |
|---|---|
| `VITASYNC_KEYSTORE` | Path to your private keystore |
| `VITASYNC_STORE_PASSWORD` | Keystore password |
| `VITASYNC_KEY_ALIAS` | Alias of the release key |
| `VITASYNC_KEY_PASSWORD` | Password for the release key |

Verify a locally signed APK with Android Build Tools `apksigner verify --verbose`. Android requires the original signing certificate for in-place updates. When moving from the debug certificate to a personal release certificate, create an encrypted backup and keep the passphrase before changing the installation. The application lock and goals can be configured separately after restoring records.

## Physical Android checklist

- Install over an existing build signed with the same certificate. Confirm historical food, water and weight entries are visible after reboot.
- Set or edit a hydration amount and verify the Today card, history and overview widget converge on the same daily total.
- Pin the five widgets on your launcher, check compact and expanded sizes, light and dark appearance, and a midnight rollover.
- Star a food and log a household portion. Check grams, calories and protein in the diary.
- Select up to three habits in Wellness. Mark one from the widget and confirm repeated taps keep one completion. Verify privacy hiding and biometric lock block the habit action.
- Enable biometric lock and screenshot blocking. Check unlock, background/relaunch, enrollment changes, and screenshots on your device.
- On a phone with Health Connect and shared records, grant selected read access and compare the Activity summary with the provider. Revoke access and confirm manual totals remain available.
- Confirm reminders arrive with notification permission and acceptable battery scheduling.
- Save an encrypted backup and restore it on a second test installation. Verify wrong passwords fail and restoring twice leaves counts unchanged.
