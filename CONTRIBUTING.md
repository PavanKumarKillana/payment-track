# Contributing to PaisaPulse

Thanks for helping improve PaisaPulse. The project is an offline-first Android spending tracker; changes should preserve local-first behavior and avoid collecting more financial data than a feature needs.

## Before opening a change

Use the [development verification checklist](docs/DEVELOPMENT_CHECKLIST.md) to choose relevant tests and record verification evidence.

1. Read the [architecture guide](docs/ARCHITECTURE.md), [security review](docs/SECURITY_REVIEW.md), and [transaction data lifecycle](docs/DATA_LIFECYCLE.md).
2. Keep changes focused and explain the user-visible or maintenance benefit.
3. Do not commit `local.properties`, signing keys, keystores, service credentials, real bank messages, or personal transaction data.
4. Prefer pure Kotlin changes in `android/core-domain` when Android APIs are not required.
5. For security-sensitive findings, follow [SECURITY.md](SECURITY.md) rather than opening a public issue with exploit details.

## Build and test

Run commands from the `android` directory:

```bash
./gradlew :core-domain:test --no-daemon
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleDebug --no-daemon
```

Use JDK 21. On Windows, use `gradlew.bat` instead of `./gradlew`. See the [testing guide](docs/TESTING_GUIDE.md) for PowerShell commands and the limits of automated evidence.

The app module may need local configuration for optional Supabase and Google sign-in features. Unit tests should not require production credentials.

## Database changes

Room schema changes must include:
- An explicit migration from the previous schema.
- The newly exported schema snapshot.
- A migration test that checks existing data is preserved.

Do not edit historical schema snapshots to hide a migration problem.

## Transaction parsing and privacy

- Keep credit and debit classification separate.
- Reject ambiguous, failed, promotional, and non-positive transaction messages.
- Avoid retaining raw notification or SMS bodies.
- Do not add `READ_SMS`, Accessibility Service, or screen-capture access without a documented product and privacy review.
- Add representative synthetic fixtures for parser behavior; never use real customer messages.
- Review [the data lifecycle](docs/DATA_LIFECYCLE.md) whenever capture, local persistence, or cloud payloads change.

## Pull requests

Describe the problem, the approach, tests run, and any manual verification still needed. Call out behavior changes and permission changes explicitly. Use the repository pull request template and keep screenshots/logs free of personal or financial information.
