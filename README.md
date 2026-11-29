<div align="center">

# KASHO

**Your Money. Your Control. — أموالك. تحت سيطرتك.**

Premium, private, offline‑first personal finance manager for Android.
مدير مالي شخصي فاخر، خاص، ويعمل دون إنترنت.

<img src="docs/img/en_light_01_home.jpg" width="200"/> <img src="docs/img/en_light_09_reports.jpg" width="200"/> <img src="docs/img/ar_dark_01_home.jpg" width="200"/> <img src="docs/img/ar_light_02_debt_detail.jpg" width="200"/>

</div>

---

## العربية

### ما هو KASHO؟
تطبيق Android لإدارة الأموال الشخصية: المصاريف، الدخل، الديون، الميزانية، الادخار، العملات والتقارير — بواجهة بسيطة وتصميم Black Titanium / Gray Titanium / Burgundy مع لمسة Liquid Glass خفيفة.

- **خاص بالكامل:** جميع البيانات على الهاتف فقط (Room/SQLite). لا حساب، لا سحابة، لا تحليلات. النسخ الاحتياطي السحابي لنظام Android معطّل عمداً.
- **يعمل دون إنترنت:** الإنترنت يُستخدم فقط للتحقق الاختياري من التحديثات على GitHub (دون إرسال أي بيانات).
- **دقيق:** كل المبالغ تُخزن كأعداد صحيحة بالوحدة الصغرى (Long) وتُحوّل بـ BigDecimal. لا أرقام عشرية عائمة.
- **عربي (RTL) وإنجليزي (LTR)**، وضع فاتح وداكن.

### الميزات
| القسم | ما يقدمه |
|---|---|
| الرئيسية | إجمالي الرصيد، دخل ومصاريف وصافي الشهر، رسم بياني لآخر 6 أشهر، ملخص الشهر (الميزانية، أكثر تصنيف، المعدل اليومي)، ملخص الديون، آخر العمليات، زر (+) للإضافة السريعة |
| الإضافة السريعة | مصروف، دخل، دين، تسجيل دفعة، تحويل بين المحافظ |
| المصروف اليومي | بطاقة «مصروف اليوم» في الرئيسية، تسجيل مصروف بالمبلغ والتصنيف في ثوانٍ (التاريخ اليوم تلقائياً)، قائمة مصاريف اليوم مع التعديل والحذف، ومنع التسجيل المزدوج |
| تجربة سلسة | وضع أخف وأسرع: زجاج مبسّط وحركات أقصر، ويحترم إعداد Android لإيقاف الحركة |
| المصاريف والدخل | الاسم، المبلغ، العملة، التصنيف، التاريخ، ملاحظة — إضافة وتعديل وحذف، تصنيفات مخصصة |
| السجل | سجل موحد لكل العمليات مع البحث والتصفية حسب النوع والفترة والتصنيف |
| الديون | «ديون لي» و«ديون علي»، المبلغ الأصلي والمدفوع والمتبقي، دفعات جزئية، تسديد كامل، سجل الدفعات، اتصال سريع، تذكير بالاستحقاق |
| التخطيط | ميزانية شهرية وحدود لكل تصنيف ونسبة الاستهلاك، وأهداف ادخار مع نسبة الإنجاز |
| العملات | 15 عملة، عملة أساسية، أسعار صرف يدوية، كل عملية تحتفظ بعملتها الأصلية |
| التقارير | شهري/سنوي، مقارنة بالفترة السابقة، توزيع المصاريف، أكثر التصنيفات إنفاقاً، تصدير CSV |
| البيانات | نسخة احتياطية مشفّرة بكلمة مرور (AES‑256‑GCM)، استعادة، تصدير CSV، حذف كل البيانات مع تأكيد مزدوج |
| الخصوصية | حماية الشاشة (منع لقطات الشاشة وإخفاء التطبيق في التطبيقات الأخيرة)، سياسة خصوصية داخل التطبيق |
| التحديثات | فحص GitHub Releases، إشعار، سجل التغييرات، «تحديث الآن» أو «لاحقاً»، تشغيل/إيقاف الفحص التلقائي |

### القواعد المحاسبية
- التحويلات بين المحافظ **ليست** دخلاً ولا مصروفاً.
- الديون ودفعاتها **ليست** دخلاً ولا مصروفاً؛ تحرك رصيد المحفظة فقط إذا اخترت ذلك.
- كل دفعة تُحتسب **مرة واحدة**، ولا يمكن أن تتجاوز المبلغ المتبقي.
- لا تُعتبر العملات متساوية أبداً: إذا لم يوجد سعر صرف يظهر تنبيه واضح بدل التخمين.
- الرصيد والتقارير تُحسب من مصدر واحد (`FinanceCalculator`) لذا تبقى متناسقة دائماً.

### التثبيت
1. نزّل أحدث ملف `KASHO-x.y.z.apk` من صفحة [Releases](../../releases).
2. افتحه على الهاتف واسمح بالتثبيت من هذا المصدر عند الطلب.
3. التحديثات اللاحقة تظهر داخل التطبيق: الإعدادات › التحديثات.

---

## English

### Build & run
Requirements: JDK 17+, Android SDK (platform 35, build‑tools 35). Android Studio Ladybug or newer works out of the box.

```bash
./gradlew testDirectDebugUnitTest   # unit, database, backup, updater and UI flow tests
./gradlew assembleDirectDebug       # app/build/outputs/apk/direct/debug/KASHO-<version>-debug.apk
./gradlew assembleDirectRelease     # GitHub APK, signed when a release key is configured (see below)
./gradlew bundlePlayRelease         # Google Play App Bundle (.aab)
```

Two flavors share one codebase, package name and signing key:
- `direct` — the GitHub Releases APK, with the in-app updater.
- `play` — the Google Play build: no self-updater, no `INTERNET`, no `REQUEST_INSTALL_PACKAGES`
  (see `docs/PLAY_RELEASE.md`, `docs/DATA_SAFETY.md`, `docs/PRIVACY_POLICY.md`, `docs/SECURITY.md`).

Optional: `KASHO_SCREENSHOTS=1 ./gradlew testDirectDebugUnitTest` renders every main screen
(English/Arabic, light/dark, small phone) into `docs/screenshots/` using Robolectric.

### Architecture
- **Kotlin, Jetpack Compose, Material 3, MVVM**, Repository pattern, Coroutines/Flow, DataStore.
- `core/money` — `CurrencyCode`, exact `Money` parsing/formatting, `ExchangeRates` (BigDecimal).
- `data/db` — Room entities, DAOs, schema export (`app/schemas`), explicit migrations only.
- `data/repository` — validated writes (no negative/over‑payments, wallet integrity, missing rates).
- `domain/FinanceCalculator` — the single source of every balance, summary, budget and debt total.
- `data/backup` — JSON backup with optional AES‑256‑GCM (PBKDF2‑SHA256) encryption.
- `data/update` — GitHub Releases updater with checksum, package, version and signature checks.
- `ui/` — screens per feature (`home`, `activity`, `entry`, `debts`, `plan`, `reports`, `settings`, `onboarding`).

### Data safety across updates
- `applicationId` is fixed: `com.kasho.app`.
- `versionCode = MAJOR*10000 + MINOR*100 + PATCH`, derived from the tag, so it always increases.
- Room never uses destructive migration. Any schema change must bump `KashoDatabase.VERSION`, add a
  `Migration` to `KashoDatabase.MIGRATIONS` and a test in `PersistenceAndBackupTest` (the exported
  schema JSON is used by `MigrationTestHelper`).
- Every release must be signed with the same key (the workflow refuses to build without it).

### Release signing (one time)
```bash
./scripts/generate-keystore.sh kasho-release.jks
```
Add the printed values as repository secrets (**Settings › Secrets and variables › Actions**):
`KASHO_KEYSTORE_BASE64`, `KASHO_KEYSTORE_PASSWORD`, `KASHO_KEY_ALIAS`, `KASHO_KEY_PASSWORD`.
Back up the `.jks` file and passwords somewhere safe — if they are lost, existing installs
cannot be updated. For local release builds create an untracked `keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).

### Publishing a version
1. Add a `## [x.y.z]` section to `CHANGELOG.md`.
2. Push a tag: `git tag v1.1.0 && git push origin v1.1.0` (or run the **Release** workflow manually).
3. GitHub Actions runs the tests and lint, builds and signs the APK and the Google Play App Bundle,
   verifies both signatures, writes SHA-256 checksums, and publishes them to GitHub Releases with the changelog.
4. Installed apps find the release (daily check or Settings › Updates), download it from GitHub only,
   verify SHA‑256, package name, higher versionCode and identical signing certificate, then open the
   Android installer — the user always confirms the installation.

The repository must stay **public** (or at least its releases) so the app can read them without credentials.

### CI
- `.github/workflows/ci.yml` — tests + debug APK on every push / pull request.
- `.github/workflows/release.yml` — signed release on `v*.*.*` tags.

### License
**© 2026 KOPTAN & YOUSSEF. All Rights Reserved.** KASHO is proprietary software: copying, modifying or
redistributing the code or the app without written permission is not allowed (see `LICENSE`).
Third-party components keep their own licenses (see `NOTICE`): IBM Plex Sans Arabic — SIL Open Font License 1.1
(`licenses/`); AndroidX, Jetpack Compose, Kotlin, kotlinx, Haze — Apache 2.0.

<div align="center">
<img src="docs/img/en_light_00_onboarding.jpg" width="180"/> <img src="docs/img/en_light_02_quick_add.jpg" width="180"/> <img src="docs/img/en_light_03_add_expense.jpg" width="180"/> <img src="docs/img/en_light_05_debts.jpg" width="180"/>
<img src="docs/img/en_light_07_budget.jpg" width="180"/> <img src="docs/img/en_light_04_activity.jpg" width="180"/> <img src="docs/img/en_dark_01_home.jpg" width="180"/> <img src="docs/img/ar_dark_06_add_expense.jpg" width="180"/>
</div>
