# Changelog

All notable changes to KASHO. The release workflow publishes the section that
matches the tag (e.g. `## [1.0.0]`) as the GitHub Release notes, which the app
shows in its update screen.

## [1.15.1]
- Clean-up: removed leftover code that nothing uses any more (old savings-goal and multi-wallet actions, unused helpers and UI pieces). The app is a little lighter.
- No visible change and no data removed: stored goals, wallets and old transfers are kept and still included in backups.

## [1.15.0]
- Recurring expenses (Settings › Recurring expenses): add rent, internet, generator or any fixed bill once with its day of the month (1–28), and KASHO records it as an ordinary expense every month. Months missed while the phone was off are caught up, and nothing is ever recorded twice. Each one can be paused, edited or deleted; past expenses stay.
- App lock: unlock KASHO with fingerprint, face or the phone's PIN/pattern. It locks again after 30 seconds in the background. It can only be turned on when the phone has a screen lock.
- Daily reminder (optional): around 9 PM, only on days with nothing logged.
- Automatic weekly backup (Backup & restore): choose a folder once (phone, SD card or a Google Drive folder) and a backup file is saved there every week. "Back up now" and "Turn off" are next to it. Backups now include recurring expenses.
- Database v6: one new table added by migration; no existing data is changed.

## [1.14.0]
- Lebanese pound in thousands: typing 100 in LBP now means 100,000 LBP, the way people say it in Lebanon. A line under the field shows the real amount (e.g. "= 100,000 LBP").
- Works everywhere you type an LBP amount: quick expense, full form, debts, products, payments and budgets. Editing shows the amount back in thousands.
- Can be turned off in Settings › "LBP in thousands". Saved amounts are exact and unchanged; other currencies are not affected.

## [1.13.1]
- Language list fixed: it now scrolls so all 13 languages are reachable, rows are compact, and the current choice is highlighted with a check mark.
- First-run screen: the English/العربية switch is replaced by a Language button that opens the full list.
- The same cleaner list is used for the other choices in Settings.

## [1.13.0]
- New languages: Français, Español, Deutsch, Türkçe, فارسی, اردو, Русский, Português, Bahasa Indonesia, हिन्दी, 简体中文 (plus English and العربية). Hebrew is not included.
- Settings › Language lists every language in its own name; "System default" follows the phone language. Persian and Urdu use right-to-left layout like Arabic.
- Translations are machine-assisted; corrections from native speakers are welcome.
- Removed unused text resources to keep the app smaller. No data or features changed.

## [1.12.0]
- Simpler and more focused on spending:
  - The "Plan" tab is now "Budget": monthly budget and category limits only (savings goals removed from the app; their stored data is kept).
  - Home without repetition: Spent this month (with budget left), Spent today, one 6-month chart with the top category and daily average, debts summary and recent activity.
  - The + button opens the quick expense directly. "More details" opens the full form (note, other currency) and "Add income" is right next to it. The Spent today card opens the same screen.
  - Removed hidden leftovers (wallet, transfer and payment-picker screens) to make the app lighter. Old records are kept.

## [1.11.0]
- Backups to Google Drive and more: "Save to…" opens Android's file picker, where Google Drive, OneDrive, Dropbox, your phone or SD card appear (when their app is installed). "Share…" sends the backup file to any app — Drive, WhatsApp, e-mail. Restore reads a backup from the same places.
- The backup screen shows when you made your last backup.
- Debts: new PDF statement (PDF button at the top of a debt). It lists the person, dates, every product with its date and price, the debt total / paid / remaining, and every payment with its method and note. Share it (WhatsApp, Drive, e-mail…) or save it. Works offline, in Arabic and English, and long debts continue on extra pages.

## [1.10.0]
- KASHO is now centred on managing your spending: wallets and balances are gone from the screens.
- Home opens with "Spent this month" (and the budget left) instead of the total balance.
- No wallet setup in onboarding, no wallet row in Settings, no wallet line or "add to wallet balance" switch on debts and payments, and wallet transfers are no longer listed in Activity.
- Debts, payments and all settings work exactly as before. Nothing is deleted: older wallet records and transfers stay safely in your data.

## [1.9.0]
- New: Settings › Customize appearance — full control over how KASHO looks, with a live preview. Nothing changes until you tap Apply; Cancel throws the changes away.
- Text size: slider (85 %–135 %) plus Small / Medium / Large / Extra large. Applies to every text in the app; buttons grow with the text instead of cutting it.
- Interface size: whole-interface size, cards, buttons and icons, and Compact / Comfortable / Spacious spacing.
- Colors: primary, secondary, background, cards, buttons, borders, icons, text, titles, selection and glow — with a color picker (hue, saturation, brightness), HEX input and quick swatches. Colors are kept separately for light and dark mode.
- Section colors: debts (total, remaining, names, cards), dates (text, calendar icon), products (names, prices), income and charts, expenses and charts, alerts, settings icons.
- Ready-made themes: Burgundy, Gray Titanium, Midnight Black, Ocean Blue, Emerald, Purple Glass, Silver Titanium — and save your own themes by name.
- Readability guard: colors that make text hard to read (below 4.5:1 contrast) can't be applied; "Fix automatically" adjusts them while keeping their hue.
- Reset buttons for colors, text size, sizes, or everything. All choices are saved and kept after restarts and updates. Your financial data is not touched.

## [1.8.0]
- Quick add (+) is simpler: quick expense, add expense and add income only. Debts and their payments stay in the Debts tab.
- One wallet: KASHO is a spending manager, so the wallet pickers are gone and new records use your main wallet. Settings › Wallet edits its name and starting balance. Existing records and wallets are kept unchanged.
- Paying with Whish Money or OMT Pay: the person's number is copied first, then the app opens — paste it in the transfer screen. (These apps don't offer a way for other apps to open their transfer screen with a number filled in.)

## [1.7.0]
- New debt screen is shorter: the Dates box and the "Record in wallet" switch are gone. A new debt is dated today automatically; existing debts keep their dates, due dates and wallet.
- Every part of the debt screen is its own section: person, products, note.
- Payment methods have colored icons (cash, Whish Money, OMT Pay, bank transfer, other), also shown next to each payment in the history.
- KASHO logo on the home screen.
- Prettier light mode: warm pearl background, cleaner white glass, softer shadows and a richer burgundy. Dark-mode burgundy slightly refined. All text keeps readable contrast.

## [1.6.0]
- Debts: adding a product is now one simple line — name · price · date · + — at the bottom of the products box, always ready. Editing a product uses the same line in place.
- Products show just their date (and the quantity only when it isn't 1).
- Payment methods: every payment records how it was paid — Cash, Whish Money, OMT Pay, Bank transfer or Other — and the method is shown in the payment history.
- "Open Whish Money" / "Open OMT Pay" button in the payment form (opens the app if installed, otherwise its Google Play page).
- "Settle in full" opens the payment form with the full remaining amount already filled in, so you can choose the payment method; a "Full amount" button is also in the form.
- WhatsApp button on every debt with a phone number: opens a chat with a ready reminder of the remaining amount (you press send).
- Cleaner colors in dark mode: less haze, clearer glass and calmer text fields.
- Safe database upgrade (v4 → v5): one column added for the payment method; nothing deleted.

## [1.5.0]
- Debts: all of a debt's products now sit together in one box, one line each, separated by thin dividers.
- Every product has its own date ("Date taken"), shown next to its quantity and price. New products default to today (or to the debt's date while creating a debt) and the date can be changed when adding or editing a product.
- Existing products get their debt's date automatically. Safe database upgrade (v3 → v4): one column added, nothing deleted. Old backups restore the same way.
- More compact design across the app: slightly smaller buttons, chips, switches, tabs, cards, icons and navigation bar.

## [1.4.0]
- Daily expenses: a "Spent today" card on Home with an Add expense button. Record an expense with just the amount and a category tap — the date is today automatically, and the name is optional. Today's total and today's expenses appear on the same screen; tap one to edit it, or delete it after a confirmation. A double tap can never record the same expense twice.
- Smooth Experience (Settings): faster, lighter screens — simpler glass, no blurred shadows, shorter animations without bounce. Nothing is turned off. Older and low-memory phones get it automatically, and KASHO follows Android's "Remove animations" setting.
- Clearer colors: green, warning and burgundy text now meet readability contrast in light and dark mode.
- New Screen privacy option: blocks screenshots and hides KASHO in recent apps.
- About page with developer and copyright (© 2026 KOPTAN & YOUSSEF, All Rights Reserved) and a full in-app privacy policy.
- Ready for Google Play: a separate Play build (App Bundle) with no self-updater, no internet permission and no install permission. Security review, Data safety answers and privacy policy are in the repository's docs.
- Smaller permission footprint (unused foreground-service permission removed), HTTPS-only networking, stronger release obfuscation.
- No database change: all your data stays exactly as it is.

## [1.3.0]
- Dual currency: pick a primary and an optional second currency (Settings → Currencies) with its exchange rate and display decimals. Amounts on Home, Activity, Debts, Wallets and Reports show in both currencies.
- Every expense, income, debt and payment now keeps the exchange rate it was saved with. Editing today's rate never changes old records; reports convert each record with its own saved rate and can be shown in either currency.
- Entry and payment forms preview the converted amount and the rate that will be saved. CSV export adds the converted amount and the rate used.
- Exact math with BigDecimal and banker's rounding; a missing rate is reported, never guessed. Works fully offline.
- Liquid Glass fixes: no more thin lines, double borders, edge fringes or flicker on cards, chips, switches, fields and the navigation bar, including during screen transitions. Inner panels use a calm inset style.
- Safe database upgrade (v2 → v3): new columns only, all existing data is kept and old records get the rate in effect at upgrade time.

## [1.2.0]
- New Liquid Glass design system applied to every screen: layered frosted cards with specular sheen, rim light and depth shadows over a lit titanium and burgundy backdrop whose light drifts between screens.
- Real blur where content passes behind glass: the floating navigation bar blurs the content scrolling under it, and dialogs and sheets blur the screen behind them (Android 12+).
- Glass buttons, chips, tabs (sliding indicator), switches, text fields, dialogs, bottom sheet, menus, date pickers and chart containers, with press animations and haptics.
- Smooth screen transitions; a debt's avatar flows from the list into its details.
- New setting "Reduce glass effects" for slower phones and battery; low-RAM devices get the light version automatically.
- No changes to calculations or stored data.

## [1.1.0]
- Debts redesigned with liquid-glass cards: clearer list, details page and editor, one-hand friendly.
- Debts are now made of products: name, quantity and unit price, with automatic line and debt totals.
- Edit or delete any product (with confirmation); totals, paid and remaining update instantly.
- Payments can be edited and deleted; overpayments are refused with a clear message.
- Debt list: search by name, sort by date or amount, and status (open, partly paid, settled, overdue).
- Subtle haptic feedback, with an on/off switch in Settings.
- Existing debts are kept: each one becomes a single "Original amount" product (database migration v1 → v2).

## [1.0.0]
- First release of KASHO — Your Money. Your Control.
- Dashboard: total balance, monthly income / expenses / net flow, 6‑month chart, month summary, debts summary, recent activity.
- Quick add (+): expense, income, debt, debt payment, transfer between wallets.
- Expenses and income with categories (custom categories supported), search and filters.
- Debts owed to me / I owe, partial payments, settle in full, payment history, due‑date reminders.
- Monthly budget, per‑category limits and savings goals.
- 15 currencies with manual exchange rates (works offline, never assumes 1:1).
- Reports: monthly / yearly, comparison with the previous period, expense distribution, CSV export.
- Encrypted backups (AES‑256‑GCM, password protected) and restore.
- Arabic (RTL) and English, light and dark themes.
- Secure in‑app updates from GitHub Releases (SHA‑256 + signature verification).
