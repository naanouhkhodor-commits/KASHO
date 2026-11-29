# KASHO — Security review (version 1.4.0)

Reviewed on 29 November 2026 before the 1.4.0 release. Covers both builds: `direct` (GitHub APK) and `play`
(Google Play AAB).

## Results
| Area | Status |
|---|---|
| Android Lint (both flavors, incl. security checks) | 0 errors. Remaining warnings are dependency-version notices and cosmetic items. |
| Secrets in the repository | None. No passwords, API keys or tokens in code or resources. The signing keystore and its passwords exist only in GitHub Actions secrets and the owner's offline backup (`*.jks`, `*.keystore`, `*.p12`, `keystore.properties` are git-ignored). |
| Network | Play build: no `INTERNET` permission. GitHub build: HTTPS only (`usesCleartextTraffic="false"`); talks only to GitHub for the optional update check, sends no user data. |
| Tracking / ads / analytics | None. All shipped libraries are AndroidX/Jetpack Compose (Google), Kotlin/kotlinx (JetBrains), Haze (Chris Banes) and their open-source dependencies (Okio, Stately, cache4k, Poko, Guava ListenableFuture). |
| Exported components | Only the launcher activity. Library components that are exported are guarded by system permissions (`BIND_JOB_SERVICE`, `DUMP`). |
| Permissions | Minimal; see `docs/DATA_SAFETY.md`. `FOREGROUND_SERVICE` (merged by WorkManager, unused) was removed. |
| Updater (GitHub build) | Accepts an update only if the SHA-256 matches the published checksum, the package name matches, the version code is higher, and the signing certificate is identical to the installed app's. Android still asks the user to confirm the install. |
| Release build | R8 shrinking and obfuscation enabled, resource shrinking enabled, source file names hidden in stack traces, debug/verbose logging stripped. |
| Signing | APK signature schemes v1+v2+v3; same key for every release (SHA-256 `bff50d42…d8ed`). The release workflow verifies the APK signature (`apksigner`) and the AAB signature (`jarsigner`) and publishes SHA-256 checksums. |

## How data is protected on the device
- **Database and settings** live in KASHO's private app storage (`/data/data/com.kasho.app`), which no other app
  can read. Android encrypts this storage with file-based encryption tied to the device lock screen.
- **Android cloud backup is off** (`allowBackup="false"` and data-extraction rules that exclude every domain from
  cloud backup). A direct phone-to-phone transfer can still move your data to your new phone.
- **Backup files** the user exports can be password-protected: AES-256-GCM with a key derived from the password
  (PBKDF2-HMAC-SHA256, 120,000 iterations, random salt and IV). Tampering or a wrong password is detected. The
  password is never stored.
- **Screen privacy** (optional setting): `FLAG_SECURE` blocks screenshots and screen recording, and hides KASHO's
  content in the Recent apps view.
- **FileProvider** only exposes the downloaded update file (cache `updates/` folder) to the system installer.

### Why no extra database encryption (SQLCipher) and no Android Keystore key
- KASHO stores no secret keys, tokens or passwords, so there is nothing that needs the Android Keystore today.
  The backup key is derived from the user's password at the moment of use and then discarded. If a future feature
  needs a device-bound key (for example an app lock), it will be created in the Android Keystore.
- Encrypting the existing database with SQLCipher would require copying all data into a new encrypted database
  file. That conflicts with the rule of never recreating the database, and adds a ~4 MB native library. Its key
  would also have to live on the same device, so the gain over Android's own storage encryption is small.

## Honest limits
- Obfuscation makes reverse engineering **harder, not impossible**. Anyone with the APK can still decompile it.
  The legal protection is the copyright and the All Rights Reserved license (`LICENSE`).
- On a rooted or compromised phone, any app's private data can be read. KASHO cannot prevent that.
- Google Play Protect decides on its own. KASHO avoids the things it flags (hidden behavior, unneeded
  permissions, unsigned or tampered files). The Play build also has no self-updater and no install permission.
