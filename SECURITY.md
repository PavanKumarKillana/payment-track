# Security Policy

## Supported versions

Security fixes are prioritized for the latest maintained version of PaisaPulse. Older releases may not receive fixes. Check the repository's releases and changelog before reporting a version as current.

## Reporting a vulnerability

Please do not publish exploitable details, personal financial data, notification contents, SMS bodies, access tokens, signing keys, or backend credentials in a public issue.

If GitHub private vulnerability reporting is enabled for this repository, use the repository's **Security** tab to submit a private report. Otherwise, contact the repository maintainers privately through a trusted channel and ask for a secure disclosure route before sharing technical details.

Include, where safe:
- A concise description and the affected version or commit.
- The Android version and device model, if relevant.
- The smallest reproducible set of steps.
- The expected and observed behavior.
- A suggested mitigation, if known.

Allow maintainers reasonable time to investigate and prepare a fix before public disclosure. Do not access, modify, or retain another person's financial or account data while validating a report.

## Sensitive-data handling

Use synthetic transaction examples in issues, pull requests, logs, and screenshots. Redact account numbers, phone numbers, UTRs, names, notification text, SMS content, tokens, and URLs containing credentials. Never commit keystores, signing passwords, local configuration, or production secrets.
