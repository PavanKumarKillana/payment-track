# PaisaPulse Android

PaisaPulse is an offline-first personal spending tracker for Android. It records transactions from readable UPI/payment notifications and incoming bank SMS, supports manual/widget entries, distinguishes credits from debits, and keeps transaction history in a local Room database.

## Current release

- Public app repository: [PaisaPulse](https://github.com/PavanKumarKillana/PaisaPulse)
- Latest release: [v1.0.5](https://github.com/PavanKumarKillana/PaisaPulse/releases/tag/v1.0.5)
- Signed APK and updater metadata: `app-release.apk` and `update.json` on the release page
- The public repository `main` branch is separate from this private source repository. See [`docs/PUBLIC_README.md`](docs/PUBLIC_README.md) for a review-ready README proposal for the public repository.

## Project structure

- **UPI Notifications & Bank SMS:** Uses Android's `NotificationListenerService` for payment notifications with readable transaction details, and Android's `SMS_RECEIVED` broadcast for new bank transaction SMS independent of the SMS display app. UTR and time-window matching reduce duplicates when the same transaction arrives through both channels; provider and device coverage is still being verified.
- **Contextual Roast Engine & Voice Personalities:** Choose between **Dramatic Telugu**, **Sarcastic Buddy**, and **Strict Coach** personalities, plus **Frustrated** (default) or **Normal** voice modes powered by 18 bundled real-voice Telugu/Tenglish clips (with silent/DND & quiet-hours banner fallbacks).
- **Home-Screen Mood Widget (Jetpack Glance):** `4x2` and `4x1` responsive widget showing remaining daily budget, mood state (`CHILL`, `WATCH OUT`, `DANGER`, `BUSTED`), live roast line, 1-tap preset chips, and `+` Quick Add.
- **Spending Insights & 7-Day Trend:** 30-day budget progress, 7-day daily bar chart, top 3 categories, recurring 14-day habit detection, and actionable cut-down tips.
- **Offline-First + Optional Cloud Backup:** Works offline with Room SQLite; syncs idempotently to Supabase (Anonymous Auth + optional Google account linking) when configured, with in-app + Edge Function account deletion.
- **System / Light / Dark Theme:** User-selectable appearance in Settings.

## Main features

- **Automatic detection:** Notification listener for readable payment notifications and `SMS_RECEIVED` for new bank transaction messages. Detection depends on Android exposing recognizable text; no fixed UPI-app allowlist is required for parsing.
- **Credit and debit handling:** Incoming credits and outgoing debits are classified separately. Ambiguous or unsupported messages remain unrecorded rather than becoming spending.
- **Duplicate reduction:** Notification/SMS transactions are matched by UTR when available and by transaction type, amount, and time window otherwise. This reduces duplicates but cannot guarantee a match when sources expose different details.
- **Spending analytics:** Daily periods and historical dates, hourly/weekly timing analysis, category and merchant breakdowns, and suggested reductions based on recorded spending.
- **Ask PaisaPulse:** Deterministic answers generated from local transaction records; it does not call a paid generative AI service.
- **Home and settings:** Home-screen widget, quick-add tile, alerts, detection setup, appearance, optional account/cloud features, and in-app update checks.

## Local development

Use JDK 21 and the Gradle wrapper in `android/`.

```powershell
cd android
./gradlew.bat :core-domain:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

The debug build uses package ID `com.roastspend.app.debug`; the release package ID is `com.roastspend.app`.

Release signing and optional Supabase/Google configuration are read from local `android/local.properties`. Keep that file, signing credentials, and keystores private and out of Git. Never paste their values into issue reports or documentation.

## Project documentation

- [Architecture and component boundaries](docs/ARCHITECTURE.md)
- [Security and privacy source review](docs/SECURITY_REVIEW.md)
- [Transaction data lifecycle](docs/DATA_LIFECYCLE.md)
- [Android testing guide](docs/TESTING_GUIDE.md)
- [CI workflow guide](docs/CI_GUIDE.md)
- [Compatibility evidence matrix](COMPATIBILITY.md)
- [Development checklist](docs/DEVELOPMENT_CHECKLIST.md)
- [Release and in-app update guide](RELEASE_GUIDE.md)
- [Security vulnerability reporting](SECURITY.md)

## Testing and compatibility

Automated tests cover domain parsing, transaction classification, deduplication, and app-level behavior. Passing unit tests do not prove that every payment app exposes readable notification text or that every Android device handles background detection identically. Before submitting a change, run the relevant Gradle test task from the `android/` directory. For database changes, include migration tests and update the exported Room schema snapshot.

## Installation

1. Download the signed release APK (`app-release.apk`) from the **GitHub Releases** page.
2. Open the APK on your Android phone (Android 8.0+ / API 26+) and allow installation from your browser/files app.
3. **Android 13+ Sideload Note (Notification Access):** If Android marks Notification access as a restricted setting, open PaisaPulse's app details, use Android's **Allow restricted settings** action if offered, then enable Notification access. Menu names and availability vary by Android version.
4. *(Optional)* Add the **PaisaPulse** widget from your launcher's Widgets menu, and add the **Quick Add Spend** tile to your Quick Settings shade.

## Permissions & Privacy

- **Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`):** Inspects notification text locally and saves only messages with recognized transaction evidence. An app may hide notification content.
- **Notifications (`POST_NOTIFICATIONS`, Android 13+):** Displays heads-up spend alerts and fallback banners when voice is muted or during quiet hours.
- **Internet (`INTERNET`):** Used for GitHub release/update checks and downloads, and for optional configured Supabase cloud backup and Google account linking.
- **Permission minimization:** PaisaPulse does **not** use `READ_SMS`, `AccessibilityService`, `MediaProjection`, screenshots, ads, or an app analytics SDK.
- **Data minimization:** Raw notification text and SMS bodies, `merchantRaw`, and UTR are not included in the documented cloud transaction payload. Transaction labels may still contain merchant or user-entered text.

## Known Limitations

- **Hidden Notifications:** If an app or Android hides transaction details, PaisaPulse cannot infer the amount or direction. Use manual entry when details are unavailable.
- **Background restrictions:** Android and some device configurations can restrict background work. Check Notification access and SMS permission first; if detection stops, review Android's Battery/Background activity setting for PaisaPulse and run the in-app detection test again.
- **Compatibility status:** See [Android compatibility matrix](COMPATIBILITY.md). Unit-tested wording is not the same as emulator or real-device verification.
- **Voice Language:** V1 bundled voice clips are in Telugu/Tenglish.
- **Feedback & Issues:** Report reproducible bugs or request improvements through [GitHub Issues](https://github.com/PavanKumarKillana/payment-track/issues). Include your Android version, device model, app version, and steps to reproduce; do not include private payment messages, phone numbers, account details, UTRs, or credentials.
