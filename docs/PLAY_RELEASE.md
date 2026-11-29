# Publishing KASHO on Google Play

## What to upload
Every GitHub release (from 1.4.0) carries two signed files:

| File | For | Contents |
|---|---|---|
| `KASHO-x.y.z.apk` | Direct install from GitHub, with the in-app updater | `direct` flavor |
| `KASHO-x.y.z-play.aab` | **Google Play Console** (App bundles › Upload) | `play` flavor: no self-updater, no `INTERNET`, no `REQUEST_INSTALL_PACKAGES` |

Both use the same package name (`com.kasho.app`), the same version code and the same signing key.
Build locally with `./gradlew bundlePlayRelease` (output: `app/build/outputs/bundle/playRelease/`).

## Signing: keep ONE identity (important)
Google Play uses **Play App Signing**. When creating the app in Play Console choose
**"Use existing app signing key"** and upload the current KASHO release key (Play Console guides you through the
PEPK tool). Then:
- the APK on GitHub and the app from Google Play have the same signature (SHA-256 `bff50d42…d8ed`);
- users can move between the two without uninstalling and without losing data.

If you let Google generate a new signing key instead, the Play version and the GitHub version can no longer update
each other (Android refuses a different signature), so a user switching would have to back up, uninstall and
restore.

Never commit the keystore or its passwords. They live only in GitHub Actions secrets
(`KASHO_KEYSTORE_BASE64`, `KASHO_KEYSTORE_PASSWORD`, `KASHO_KEY_ALIAS`, `KASHO_KEY_PASSWORD`) and in your own
offline backup. Losing the key means no more updates under the same identity.

## Store listing checklist
- Privacy policy URL → publish `docs/PRIVACY_POLICY.md` (e.g. GitHub Pages) and paste the link.
- Data safety → answers in `docs/DATA_SAFETY.md`.
- App category: Finance. Ads: none. Target audience: adults.
- Screenshots: `docs/img/` (generated from the real app).
- Keep `mapping.txt` for each release (`app/build/outputs/mapping/playRelease/`) to decode crash stack traces;
  Play Console can store it for you (App bundle explorer › Downloads › ReTrace mapping file).
