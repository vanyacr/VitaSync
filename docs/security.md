# Security and privacy

VitaSync requests notification permission only when reminders are enabled. Activity can also request selected Android Health Connect read permissions when the user chooses to connect. It has no Internet permission. Profile, target and wellness payloads are sealed with AES-256-GCM using an Android Keystore key. Each encryption uses a fresh provider-generated IV. Room record IDs, kinds, local epoch days and creation timestamps are authenticated as associated data. The encrypted DataStore record uses a separate associated-data identifier.

| Threat | Design control | Residual exposure |
|---|---|---|
| Other ordinary apps reading private storage | Android sandbox, disabled backup and encrypted payloads | Room metadata, including record kinds, dates and counts, is visible to a filesystem adversary |
| Shoulder surfing and recent-app snapshots | Biometric app gate and optional secure-window flag | Camera photos and a compromised OS are outside this control |
| Home-screen disclosure | Measurements are hidden by default. Biometric lock hides measurements and disables quick logging | Previously rendered launcher content may persist briefly until refresh |
| Data export | Android document picker, explicit export confirmation | Export is readable JSON. A destination provider may sync it and VitaSync cannot revoke copies |
| Portable backup theft or modification | Passphrase-derived authenticated encryption with a new salt and nonce for each file | The passphrase must withstand offline guessing. VitaSync cannot recover it |
| Health Connect disclosure | Foreground read-only access after Android permission grant. Summaries remain separate from the stored diary | The Android provider may contain data synchronized by other apps. VitaSync does not control those apps |
| Local deletion | Deletes Room records and DataStore preferences, then removes the encryption key | Flash storage and exported files cannot be reliably overwritten |
| Keystore loss or an unenrolled biometric | Fail-closed startup and biometric gate | Data recovery requires the original key. Clearing app storage resets the app and discards records |

Biometrics gate the UI. The payload key is available to the app process so authorized background widget and reminder operations can work. Hardware-backed key storage varies by device. An attacker controlling the app process or OS, rollback of old valid records, memory extraction and denial of service are outside the protection model.

The delivered APK uses Android debug signing and allows debugging. An authorized ADB host can inspect its app sandbox with run-as. A private release signing key is needed for a separate, non-debuggable distribution.

## Portable backup contract

Settings can create a `.vitasync` archive using the Android document picker. Each file uses PBKDF2-HMAC-SHA-256 with 600,000 iterations, a 16-byte salt, and a 256-bit AES key. AES-GCM uses a fresh 12-byte nonce and a 128-bit tag. The magic, version, salt, and nonce are authenticated as associated data. Versions and lengths are checked before key derivation. This uses standard JCA primitives and follows the published [OWASP PBKDF2 work factor](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html#pbkdf2).

Restore verifies authentication and validates bounded record structure before writing. It merges missing records in a Room transaction and retains existing records on key collisions. Orphaned habit completions are skipped. The limit is 8 MiB or 15,000 records. Backup files do not carry settings, app lock credentials or the device encryption key. Saving to a cloud document provider can copy the encrypted archive outside the device.

The on-device Keystore and backup keys are separate. A readable JSON export remains available as an explicit action for interoperability. Treat those files as plaintext sensitive data.

## Health Connect

VitaSync requests read access only to supported steps, distance, exercise, sleep and weight categories. It queries Android for the selected calendar date while Activity is in the foreground. Data is displayed in a separate summary and is not written to Room, widgets, backups or any network service. Android permission denial, revocation and provider availability are handled separately from manual logging.

Verify biometric enrollment changes, launcher behavior, screenshot handling, backup settings and wipe on a physical device before relying on those controls for sensitive records.
