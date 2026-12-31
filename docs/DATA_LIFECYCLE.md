# Transaction data lifecycle

This document summarizes the transaction data flow described by the current source architecture. It is a maintainer aid, not a legal privacy policy or a guarantee about third-party platform processing.

## Capture

PaisaPulse has two automatic capture paths:

- The notification listener receives the title and text fields that Android exposes for a posted notification after the user enables notification access.
- The SMS receiver handles new incoming `SMS_RECEIVED` broadcasts when the SMS permission is granted. The app does not request `READ_SMS` or query SMS history.

The app cannot recover details that a source app or Android has hidden or redacted.

## Parse and classify

The capture adapters pass available text to domain parsing logic. The parser extracts transaction details when the wording and required fields are recognized. Credit and debit classification are separate; unknown or incomplete messages should not be treated as confirmed spending.

Raw notification and SMS bodies are not stored as transaction columns. Parsed transaction fields can include amount, display label, category, source, status, timestamp, transaction type, and optional local reference fields.

## Local persistence

Room is the on-device source of truth for recorded transactions. The repository applies eligibility and deduplication rules before persistence. Deduplication is best-effort: sources may expose different references or timestamps, so it must not be presented as infallible.

Users should protect device access and backups. Local storage does not remove the sensitivity of merchant labels, amounts, or transaction history.

## Optional cloud sync

Cloud sync is optional and requires the configured account/cloud flow. The documented sync payload includes transaction identifiers, amount, category, label, time bucket, source, status, timestamps, and deletion state. It excludes raw notification/SMS text, the local `merchantRaw` field, and UTR.

A transaction label may still reveal a merchant or user-entered information. Do not describe cloud sync as anonymous or claim that no financial information leaves the device.

## Updates

The in-app updater checks GitHub release metadata and downloads a release APK when the user initiates an update. The documented update flow validates the asset URL, declared size, and SHA-256 before handing the APK to Android's package installer.

## Change-review checklist

When changing capture, storage, or sync code, reviewers should ask:

- Is the new field necessary, and is its sensitivity understood?
- Does it remain local, or is it added to a cloud DTO/RPC payload?
- Are consent, retention, deletion, and account-removal behavior affected?
- Are logs, crash reports, screenshots, and test fixtures free of real financial data?
- Are schema migrations and migration tests included for database changes?
- Are architecture and security documents updated to match the implementation?
