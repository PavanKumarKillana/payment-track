# Development verification checklist

Use this checklist when changing transaction capture, persistence, analytics, cloud sync, or the Android UI. It is intended to make review evidence repeatable; it is not a substitute for testing on supported devices.

## Before editing

- Identify the layer that owns the behavior: Android integration in `android/app` or reusable business rules in `android/core-domain`.
- Check whether the change affects transaction direction, amount parsing, duplicate handling, data retention, permissions, or cloud payloads.
- Use synthetic test data. Never copy real bank SMS or payment notification content into tests or documentation.

## Verification by change type

| Change area | Minimum verification |
| --- | --- |
| Parser or transaction classification | Add focused positive and negative fixtures; run `:core-domain:test`. |
| Deduplication | Cover same-source and cross-source cases, missing UTR, and time-window boundaries; run `:core-domain:test`. |
| Room entity, DAO, or schema | Add an explicit migration, export the new schema, and test preservation of existing rows; run `:app:testDebugUnitTest`. |
| UI or Android lifecycle | Run `:app:testDebugUnitTest` and `:app:assembleDebug`; describe any manual device checks. |
| Cloud sync or authentication | Test serialization and failure paths without production credentials; review the fields sent to the backend. |
| Permissions or exported components | Inspect the merged manifest and explain why each changed permission/component is required. |
| Release/update behavior | Run release assembly and verify package ID, version, signing certificate, asset size, and SHA-256. |

## Suggested local commands

Run from the `android/` directory:

```bash
./gradlew :core-domain:test
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

For a release candidate, also run:

```bash
./gradlew :app:assembleRelease
```

On Windows, use `gradlew.bat` in place of `./gradlew`.

## Evidence to include in a change

- Exact command(s) run and whether they passed.
- Relevant test count or failure summary, when available.
- Android version and device/emulator model for manual checks.
- Any scenarios not tested and why.
- Whether the change affects permissions, local data, or network requests.

A passing unit test demonstrates the tested code path only. Do not label a payment provider or device as supported solely because a parser fixture passes.
