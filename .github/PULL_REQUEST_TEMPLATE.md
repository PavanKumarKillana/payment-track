## What changed?

Describe the problem and the change in a few sentences.

## Why is this needed?

Explain the user, reliability, privacy, or maintenance benefit.

## Verification

Run commands from the `android/` directory unless the change is documentation-only.

- [ ] `:core-domain:test`
- [ ] `:app:testDebugUnitTest`
- [ ] `:app:assembleDebug` (for Android/app changes)
- [ ] Relevant manual checks completed, or listed below.
- [ ] If tests were not run, explain why.

**Commands and results:**

Record the exact commands, pass/fail result, and relevant test count. For manual checks, include device/emulator model and Android version.

## Privacy and compatibility

- [ ] No credentials, personal financial data, or real message contents added.
- [ ] Permission or data-collection changes are explicitly described.
- [ ] Room schema changes include a migration, exported schema snapshot, and migration test.
- [ ] Parser claims distinguish unit-test evidence from emulator/real-device verification.

## Notes

List known limitations, screenshots with sensitive data removed, or follow-up work.
