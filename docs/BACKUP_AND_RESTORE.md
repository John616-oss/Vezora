# VEZORA Backup & Restore Guide

## 1. Local Encrypted Backup (`.vezora`) — 100% Free & Offline
- Open **More -> Settings -> Local Encrypted Backup & Restore**.
- Tap **Export Encrypted Backup (.vezora)** and enter a passphrase (min 4 characters).
- VEZORA serializes all Room ledger tables to JSON, computes a SHA-256 integrity digest, and encrypts the payload using **AES-256-GCM** with a **PBKDF2-HMAC-SHA256** (65,536 iterations) derived key.
- To restore, tap **Restore File**, select the `.vezora` or `.json` file via Android Storage Access Framework, and enter your passphrase.

## 2. Optional Cloud Backup & Sync (Free Google Sign-In)
- All users can optionally sign in with Google (`CredentialManager` + `GetSignInWithGoogleOption`).
- Backups are encrypted client-side with AES-256-GCM before upload to Firestore under `/users/{uid}/backups/{backupId}`.
- Security rules strictly restrict `get`, `list`, `create`, `update`, and `delete` access to `request.auth.uid == userId`.
- External cloud hosting relies on network availability and Firebase service limits; local encrypted backup and restore always work offline without payment.
