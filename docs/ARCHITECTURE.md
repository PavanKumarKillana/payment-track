# PaisaPulse architecture and release notes

This document describes the implementation in this repository. It is not a compatibility guarantee for every bank, payment app, Android version, or device.

## Modules and data ownership

- `android/app` contains Android lifecycle integration, Compose UI, Room, DataStore, WorkManager, widget/tile code, Supabase gateway, and update installer.
- `android/core-domain` contains pure Kotlin transaction parsing/adapters, credit/debit classification, deduplication, spending eligibility rules, deterministic insights, and update policy.
- Room is the on-device transaction source of truth. Repository and UI calculations read recorded transaction rows; cloud connectivity is optional to local tracking.
- Room schema snapshots live under `android/app/schemas`. Schema changes require an explicit migration and migration tests; do not edit schema/history files to conceal an incompatible change.

## Transaction capture and persistence

1. **UPI/payment notifications:** Android invokes `UpiNotificationListenerService` after notification access is enabled. The listener reads the exposed title, text, and big-text fields, then passes them to `UpiNotificationAdapter` and `NotificationParser`.
2. **Bank SMS:** Android sends a new `SMS_RECEIVED` broadcast to `BankSmsBroadcastReceiver`. It parses only the broadcast message; the app does not request `READ_SMS` or query message history.
3. Both paths produce a parsed transaction with amount, merchant/local label, optional UTR, timestamp, source, status, and type. Notification text and SMS body are not retained as transaction columns.
4. `SpendRepository` applies business rules and the `DeduplicationEngine` before writing through `RoomTransactionStore`/DAOs. UTR matching is preferred; fallback matching uses transaction details and a time window. Deduplication is best-effort when sources disagree.
5. Credits and debits follow separate paths. `UNKNOWN` is not eligible for spending totals. Invalid and non-positive values, deleted rows, and non-DEBIT entries are excluded from spending analytics.
6. Manual, widget preset, and quick-add transactions use their own source values. Daily/timing charts and deterministic Ask PaisaPulse use transaction records, not sample/demo rows.

## Database

`AppDatabase` (Room, schema version 2) stores transactions, mappings, and roast history. Transaction rows include an opaque client transaction ID, owner/session ID, amount in paise, merchant/local display fields, category, source, status, time bucket, optional UTR, timestamps, sync marker, deletion state, and transaction type. UTR and `merchantRaw` are local database fields; neither is included in the transaction DTO sent to Supabase. Cloud sync sends `label`, which can contain merchant or user-entered text.

When adding a database field or changing type semantics:

1. Update entities and DAOs.
2. Define an explicit Room migration and export the next schema snapshot.
3. Add migration tests proving existing transaction data and classification survive.
4. Run `:app:testDebugUnitTest` and the requested build tasks.

## Detection and component boundary

| Component | Exported | Protection / purpose |
| --- | --- | --- |
| `MainActivity` | Yes | Launcher activity. |
| `QuickAddActivity` | No | Internal dialog activity for widget quick-add. |
| `SpendPulseWidgetReceiver` | Yes | Android home-screen widget update receiver. |
| `QuickAddTileService` | Yes | Quick Settings tile; requires Android `BIND_QUICK_SETTINGS_TILE`. |
| `UpiNotificationListenerService` | No | Bound by Android with `BIND_NOTIFICATION_LISTENER_SERVICE`; requires user-enabled Notification access. |
| `BankSmsBroadcastReceiver` | Yes | Receives `SMS_RECEIVED`; protected by sender permission `BROADCAST_SMS`. |
| AndroidX `FileProvider` | No | Grants URI read access only when the app opens its downloaded APK in the system installer. |

The app does not restrict parsing to a UPI package list. It relies on notification text being available and on parser rules identifying a transaction. `COMPATIBILITY.md` tracks fixture evidence separately from emulator and physical-device evidence.

## Permissions and special access

Declared by the app manifest:

- `INTERNET`: GitHub update checks/downloads and optional configured Supabase/auth traffic.
- `POST_NOTIFICATIONS`: Android notifications for app alerts and feedback.
- `RECEIVE_SMS`: new incoming bank SMS broadcast capture; no SMS-history read permission is declared.
- `REQUEST_INSTALL_PACKAGES`: the in-app updater calls `PackageManager.canRequestPackageInstalls()`, can direct the user to this app’s unknown-app-source settings, and launches the Android package installer. Android documents this API as requiring the permission on API 26+ ([PackageManager reference](https://developer.android.com/reference/android/content/pm/PackageManager.html#canRequestPackageInstalls())). Removing it would break the current in-app installation path and needs a separate updater redesign/review.

The merged release manifest also contains `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, and `FOREGROUND_SERVICE` from AndroidX WorkManager 2.10.0, plus AndroidX Core’s app-specific dynamic receiver permission. These are dependency-manifest contributions; inspect the manifest merger report before considering any removal. Notification access is user-controlled special access, not a runtime `READ_NOTIFICATIONS` permission.

## Network and privacy flow

- The update service calls `api.github.com/repos/PavanKumarKillana/PaisaPulse/releases/latest`, fetches the release’s `update.json`, validates trusted GitHub asset URLs and metadata, and downloads an APK only from the approved GitHub host. The downloader verifies declared size and SHA-256 before handing a content URI to Android’s installer.
- Supabase traffic is available only when app configuration supplies the project URL and anonymous key and the cloud/account flow is used. `SyncOrchestrator` uploads `client_tx_id`, `amount_paise`, `category`, `label`, `time_bucket`, `source`, `transaction_status`, `spent_at`, `client_updated_at`, and `deleted`. It does not upload raw notification/SMS text, `merchantRaw`, or UTR. The label itself may identify a merchant or contain user-entered text.
- Google identity linking/sign-in sends authentication information through Google Credential Manager and the configured Supabase auth flow. Consent audit metadata is also sent when changed and sync is available.
- No app-specific ad or analytics SDK is present in the direct dependencies. Do not describe the complete Android/Google/GitHub/Supabase data flow as offline: optional account, sync, and update functions use network access.

## Main dependencies

Declared Android dependencies include AndroidX Core, Activity Compose, Compose Material 3, Room, DataStore, Glance, WorkManager, Credentials and its Play Services adapter; Kotlin coroutines and serialization; Supabase Auth/PostgREST with Ktor Android; Google ID; and JUnit/Robolectric/Room testing. Versions are pinned through `android/gradle/libs.versions.toml`. No dependency changes are needed for the v1.0.5 documentation work.

## Build and tests

Use JDK 21 and the Gradle wrapper. From `android/`:

```powershell
./gradlew.bat :core-domain:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

The debug package is `com.roastspend.app.debug`; the release package is `com.roastspend.app`. Release signing and optional Supabase/Google configuration are read from untracked `android/local.properties`. Never add local properties, keystores, passwords, `.env` files, or generated build output to a source commit.

On 2026-12-21 UTC, the domain suite passed 48 tests and app unit tests passed 32 tests. Release assembly completed; the build emitted the existing R8 Kotlin metadata parsing warning. This is a build warning, not evidence of device compatibility.

## Release process

1. Confirm the reviewed source change and the intended release repository. Private source is `PavanKumarKillana/payment-track`; public app releases are in `PavanKumarKillana/PaisaPulse`.
2. Set a strictly increasing `versionCode` and intended `versionName`; keep app ID and signing setup unchanged.
3. Run tests and debug/release assembly. Inspect the release APK with `aapt dump badging` and `apksigner verify --print-certs`; compare its signer to the previous release.
4. Calculate SHA-256 and byte size from the newly built APK. Update `update.json` with those values and the exact future release asset URL; validate JSON and metadata.
5. Push the reviewed private source commit to its existing `main`. Create the public repository tag at the intended source commit, publish the release, and attach `app-release.apk` plus `update.json`.
6. Download the public assets again and verify HTTP access, APK checksum/size, release metadata, and package/version/signature. Do not alter previous release tags or assets.

Do not commit or push documentation proposals until their contents have been reviewed by the project owner.
