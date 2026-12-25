# Source-based security and privacy review

Reviewed against the v1.0.5 source tree and release manifest. This is a source audit, not a penetration test, Play Protect verdict, backend audit, or claim that every device behaves identically. No permissions, code, or release assets were changed for this review.

## Permission findings

| Permission/access | Finding | Remove safely? |
| --- | --- | --- |
| `INTERNET` | Used by GitHub update metadata/APK requests and configured Supabase/auth flows. | No, not without removing network update and optional cloud/account features. |
| `POST_NOTIFICATIONS` | Supports spend alerts and user-facing notification feedback on Android versions that gate notifications. | No, not without changing alert behavior. It is runtime-granted where required. |
| `RECEIVE_SMS` | Used by `BankSmsBroadcastReceiver` for new `SMS_RECEIVED` broadcasts. The app does not declare `READ_SMS` or query SMS history. | No, not while preserving bank SMS detection. Users can decline it/leave that source disabled. |
| `REQUEST_INSTALL_PACKAGES` | `ApkInstaller` calls `canRequestPackageInstalls()`, opens per-app unknown-source settings when needed, then launches Android’s package installer for an in-app update. | Necessary for the current update/install flow on API 26+. Removal requires redesigning/removing in-app APK installation. Android documents the permission requirement for `canRequestPackageInstalls()` ([API reference](https://developer.android.com/reference/android/content/pm/PackageManager.html#canRequestPackageInstalls())). |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` | Merged from AndroidX WorkManager 2.10.0 for work scheduling, network constraints, and worker lifecycle. | Do not remove without checking WorkManager behavior and its manifest merger report. |
| App-specific dynamic receiver permission | Merged from AndroidX Core to protect non-exported dynamic receivers. Not a user-granted permission. | Keep unless the dependency/receiver design changes. |
| Notification access | Implemented through `NotificationListenerService` protected by `BIND_NOTIFICATION_LISTENER_SERVICE`; the user enables this special access in Android Settings. | Needed for notification-based UPI detection. It is distinct from SMS permission. |

The runtime manifest does not request `READ_SMS`, contacts, call logs, location, camera, microphone, or accessibility service access. The full permission list should be rechecked after dependency upgrades because Android library manifests can contribute permissions.

## Components and exported state

- `MainActivity` is exported as the launcher entry point.
- `QuickAddActivity` is not exported.
- `SpendPulseWidgetReceiver` is exported for launcher widget broadcasts.
- `QuickAddTileService` is exported and protected by `BIND_QUICK_SETTINGS_TILE`.
- `UpiNotificationListenerService` is not exported and requires Android’s `BIND_NOTIFICATION_LISTENER_SERVICE` to bind.
- `BankSmsBroadcastReceiver` is exported for the telephony broadcast and requires the system `BROADCAST_SMS` sender permission.
- `FileProvider` is not exported; it grants URI read access for the APK passed to Android’s installer.

No component or permission change is proposed by this documentation review.

## Data handling and network

Notification listener code receives posted notification title, text, and big-text values and passes them to the parser. SMS receiver code consumes incoming broadcast message bodies. The raw bodies are not transaction columns. Parsed transaction data (including local `merchantRaw` and optional UTR) is stored in Room.

When cloud sync is configured and used, `CloudTransactionDto` and the RPC JSON contain client transaction ID, amount in paise, category, label, time bucket, source, transaction status, spent timestamp, client update timestamp, and deleted state. They do not contain raw notification/SMS text, `merchantRaw`, or UTR. The `label` is still potentially identifying merchant or user-entered text. Consent audit rows include user ID, consent decision, policy version, and timestamp. Account linking/sign-in uses Google ID-token authentication with Supabase.

The update service contacts GitHub’s latest-release API, downloads `update.json`, validates the release asset URL and SHA-256 format, and downloads the APK when the user starts an update. The downloader checks file length and SHA-256 before opening Android’s package installer. Do not describe the full app as never using network: update checks and configured cloud/account functions do.

Direct dependencies include AndroidX/Compose/Room/DataStore/Glance/WorkManager, Kotlin coroutines/serialization, Supabase Auth/PostgREST, Ktor Android, Android Credentials/Google ID, and test libraries. No direct ads or app analytics SDK is declared in `android/app/build.gradle.kts` or the version catalog. This does not make claims about Android platform, Google Play services, GitHub, or Supabase processing.

## Play Protect comparison note

The inspected v1.0.4 and v1.0.5 APKs have the same package ID, signing certificate, permission set, and 962 ZIP entry names. Their DEX differences are limited to release version/code literals plus DEX integrity header values; the generated baseline profile differs. No new permission or functional DEX change was found. This cannot determine why Google Play Protect showed a warning for v1.0.5. The public README must not call it definitely a false positive or advise users to disable Play Protect.
