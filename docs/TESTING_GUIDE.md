# Android testing and verification guide

This guide describes a repeatable local verification sequence. A successful unit-test run is evidence for the tested code paths; it is not proof of compatibility with every bank, payment app, Android version, or device.

## Prerequisites

- JDK 21, as specified by the project setup.
- Android SDK and the SDK components required by the Gradle project.
- A working network connection for the first dependency resolution.
- No production credentials are required for parser and local unit tests.

## Run checks

From the repository root on Windows PowerShell:

```powershell
cd android
.\gradlew.bat :core-domain:test --no-daemon
.\gradlew.bat :app:testDebugUnitTest --no-daemon
.\gradlew.bat :app:assembleDebug --no-daemon
```

On macOS or Linux:

```bash
cd android
./gradlew :core-domain:test --no-daemon
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleDebug --no-daemon
```

For a release build, follow [the release guide](../RELEASE_GUIDE.md). A release build may require local signing configuration; never add signing files or secrets to version control.

## What the checks establish

- `:core-domain:test` checks pure Kotlin domain behavior such as parsing and transaction classification.
- `:app:testDebugUnitTest` checks app-level JVM/Robolectric tests that are included in the current test suite.
- `:app:assembleDebug` checks whether the debug application can be assembled.

These commands do not validate actual notification delivery, SMS behavior on a carrier/device, battery-management behavior, widget rendering on every launcher, live Supabase policies, or real payment-provider wording.

## Manual device checks

Use a test device and synthetic or explicitly authorized test data. Do not use another person's financial messages. Record the device model, Android version, source app, test date, expected result, and observed result.

1. Install the debug build and complete onboarding.
2. Review each permission and special-access explanation before granting it.
3. Verify manual transaction entry and persistence after force-stop/relaunch.
4. Verify widget and Quick Settings actions where supported.
5. With authorized test messages, verify notification/SMS capture, credit/debit direction, amount, and duplicate handling.
6. Verify that hidden or redacted notification content is not treated as a valid transaction.
7. Verify local operation with network unavailable.
8. If cloud sync is configured, verify consent, sync, conflict behavior, and sign-out using a test account.
9. Check that logs and screenshots do not expose sensitive transaction content.

Record results in [the compatibility matrix](../COMPATIBILITY.md). Do not mark emulator or real-device coverage based only on unit tests.
