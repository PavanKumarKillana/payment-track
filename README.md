# PaisaPulse Android

PaisaPulse is an offline-first personal spending tracker for Android. It records transactions from readable UPI/payment notifications and incoming bank SMS, supports manual/widget entries, distinguishes credits from debits, and keeps transaction history in a local Room database.

## Current release

- Public app repository: [PaisaPulse](https://github.com/PavanKumarKillana/PaisaPulse)
- Latest release: [v1.0.5](https://github.com/PavanKumarKillana/PaisaPulse/releases/tag/v1.0.5)
- Signed APK and updater metadata: `app-release.apk` and `update.json` on the release page
- The public repository `main` branch is separate from this private source repository. See [`docs/PUBLIC_README.md`](docs/PUBLIC_README.md) for a review-ready README proposal for the public repository.

## Project structure

- `android/app`: Android app, Compose screens, Room persistence, notification/SMS integration, optional Supabase sync, and GitHub update flow.
- `android/core-domain`: Kotlin transaction parsing, type classification, deduplication, spending rules, deterministic Ask PaisaPulse answers, and update policy.
- `android/app/schemas`: exported Room schemas used to review database migrations.
- [`COMPATIBILITY.md`](COMPATIBILITY.md): tested parser examples and explicitly unverified device/provider coverage.
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md): transaction flow, database, detection, sync, permissions, and release process.
- [`docs/SECURITY_REVIEW.md`](docs/SECURITY_REVIEW.md): source-based permissions, network, dependencies, and component audit.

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

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the release checklist and [`docs/SECURITY_REVIEW.md`](docs/SECURITY_REVIEW.md) for permission and network behavior.

## Testing and compatibility

The current unit-test suite covers parser fixtures, deduplication, transaction type migration, insights, and update metadata validation. On 2026-12-21 UTC, `:core-domain:test` passed 48 tests and `:app:testDebugUnitTest` passed 32 tests. These tests do not establish compatibility with every bank, payment app, Android version, or OEM. No emulator or device matrix is claimed in this repository; see [`COMPATIBILITY.md`](COMPATIBILITY.md).

## Feedback

Report issues in the [public PaisaPulse issue tracker](https://github.com/PavanKumarKillana/PaisaPulse/issues). Include Android version, device model, detection source, and a redacted example of the notification/SMS wording. Do not post account numbers, phone numbers, UTRs, raw personal messages, signing files, or credentials.
