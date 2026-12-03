# Security and privacy

VitaSync requests notification permission only when reminders are enabled. It has no Internet permission. Profile, target and wellness payloads are sealed with AES-256-GCM using an Android Keystore key. Each encryption uses a fresh provider-generated IV. Room record IDs, kinds, local epoch days and creation timestamps are authenticated as associated data. The encrypted DataStore record uses a separate associated-data identifier.

| Threat | Design control | Residual exposure |
|---|---|---|
| Other ordinary apps reading private storage | Android sandbox, disabled backup and encrypted payloads | Room metadata, including record kinds, dates and counts, is visible to a filesystem adversary |
| Shoulder surfing and recent-app snapshots | Biometric app gate and optional secure-window flag | Camera photos and a compromised OS are outside this control |
| Home-screen disclosure | Measurements are hidden by default. Biometric lock hides measurements and disables quick logging | Previously rendered launcher content may persist briefly until refresh |
| Data export | Android document picker, explicit export confirmation | Export is readable JSON. A destination provider may sync it and VitaSync cannot revoke copies |
| Local deletion | Deletes Room records and DataStore preferences, then removes the encryption key | Flash storage and exported files cannot be reliably overwritten |
| Keystore loss or an unenrolled biometric | Fail-closed startup and biometric gate | Data recovery requires the original key. Clearing app storage resets the app and discards records |

Biometrics gate the UI. The payload key is available to the app process so authorized background widget and reminder operations can work. Hardware-backed key storage varies by device. An attacker controlling the app process or OS, rollback of old valid records, memory extraction and denial of service are outside the protection model.

The delivered APK uses Android debug signing and allows debugging. An authorized ADB host can inspect its app sandbox with run-as. A private release signing key is needed for a separate, non-debuggable distribution.

Verify biometric enrollment changes, launcher behavior, screenshot handling, backup settings and wipe on a physical device before relying on those controls for sensitive records.
