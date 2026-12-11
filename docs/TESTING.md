# VEZORA Testing & Verification Guide

## 1. Local JVM Unit Tests
Run the pure JVM unit suite verifying centavo-safe `MoneyUtils` math, receipt OCR parsing, calendar calculations, `VezoraBackupPayload` serialization, and offline AI ledger analysis:

```bash
./gradlew :app:testDebugUnitTest --tests "com.example.VezoraUnitTests" --tests "com.example.ExampleUnitTest"
```

## 2. Room & Crypto Robolectric Tests (Connected Maven Environment)
`app/src/test/java/com/example/VezoraFinanceTest.kt` verifies:
- `VezoraDatabase` atomic wallet updates on income, expense, edit, and delete
- Wallet `TRANSFER` and `SavingsGoal` deposit/withdrawal isolation from monthly income & expense totals
- AES-256-GCM encrypted backup export/restore + SHA-256 tamper detection
- PBKDF2 PIN hashing & verification

Run in Android Studio or CI with Maven access:
```bash
./gradlew :app:testDebugUnitTest
```

## 3. Firestore Security Rules Verification
Verified against the local Firestore Emulator (`127.0.0.1:8085`):
```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
