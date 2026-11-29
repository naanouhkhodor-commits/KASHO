# Google Play — Data safety answers for KASHO

These answers describe the **Google Play build** (`play` flavor, `KASHO-x.y.z-play.aab`), which is the build uploaded
to Play Console. They are based on what the code actually does; re-check them whenever a dependency or permission
changes.

| Play Console question | Answer | Why |
|---|---|---|
| Does your app collect or share any of the required user data types? | **No** | All data stays in the app's private storage on the device. The Play build has no `INTERNET` permission, so it cannot transmit anything. |
| Is all of the user data collected by your app encrypted in transit? | Not applicable (nothing is transmitted) | — |
| Do you provide a way for users to request that their data is deleted? | **Yes** — in-app: Settings › Delete all data (or uninstall) | No server-side copy exists. |
| Data shared with third parties | **None** | No SDKs for ads, analytics, crash reporting or tracking. |

## Permissions in the Play build
Exact list from the release build (`aapt2 dump permissions`):

| Permission | Purpose |
|---|---|
| `POST_NOTIFICATIONS` | Local debt due-date reminders (on-device). |
| `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` (merged from WorkManager) | Keeps the on-device reminder schedule after a reboot. |
| `ACCESS_NETWORK_STATE` (merged from WorkManager) | Lets WorkManager read connectivity state for network-constrained jobs. The Play build schedules none, and this permission gives no internet access. |
| `com.kasho.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (added by AndroidX Core) | App-private signature permission protecting internal broadcast receivers. |

Removed from the Play build (present only in the GitHub APK): `INTERNET`, `REQUEST_INSTALL_PACKAGES`.
Removed from both builds: `FOREGROUND_SERVICE` (merged by WorkManager, never used).
Verify with: `aapt2 dump permissions app/build/outputs/apk/play/release/*.apk` (or inspect the merged manifest).

## Other Play Console declarations
- **Ads:** No ads.
- **Target audience:** 18+ / general audience (personal finance); not designed for children.
- **Financial features:** personal budgeting / expense tracking only. No banking, payments, loans or crypto services;
  debts are personal records the user types in.
- **Content rating:** no user-generated content shared with others, no communication features.
- **Privacy policy URL:** host `docs/PRIVACY_POLICY.md` publicly (e.g. GitHub Pages) and paste the URL.
