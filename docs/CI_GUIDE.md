# Continuous integration guide

The Android CI workflow is defined in [`.github/workflows/android-ci.yml`](../.github/workflows/android-ci.yml).

## Current workflow

The workflow is configured for pushes to `main`, pull requests targeting `main`, and manual dispatch. It checks out the repository, configures a Temurin JDK, configures Gradle, and runs:

- `:core-domain:test`
- `:app:testDebugUnitTest`

The workflow grants read-only repository contents permission and uses a concurrency group to cancel superseded runs for the same ref.

## Local reproduction

From the `android` directory, run:

```bash
./gradlew :core-domain:test --no-daemon
./gradlew :app:testDebugUnitTest --no-daemon
```

On Windows PowerShell, use `.\gradlew.bat` in place of `./gradlew`.

## Interpreting results

A green workflow means the configured jobs completed successfully for that revision. It does not mean a release APK was signed, that physical-device checks passed, or that all payment providers and Android OEMs are compatible.

Before relying on a workflow result, check the run's commit SHA and confirm it corresponds to the branch or pull request under review. A workflow file being present in the repository is not evidence that a run has completed successfully.

## Maintainer follow-up

Consider adding lint, dependency review, release-build validation, and emulator/device tests as separate jobs only after their SDK, signing, runtime, and maintenance requirements are understood. Do not expose signing secrets to untrusted pull-request workflows.
