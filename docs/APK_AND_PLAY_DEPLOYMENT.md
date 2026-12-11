# VEZORA APK Build & Installation Guide

## 1. Debug APK
Build and install the debug APK (`app/build/outputs/apk/debug/app-debug.apk`):
```bash
./gradlew :app:assembleDebug
```

## 2. Release APK / AAB Signing
Release builds use environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) configured in `app/build.gradle.kts` (`signingConfigs.release`). Generate a signed release APK or AAB via AI Studio export or locally with your upload keystore:
```bash
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

## 3. Free Edition Policy
VEZORA Ultimate Free Edition ships with **zero Google Play Billing, zero subscriptions, zero ads, and zero locked features**. All modules—including CameraX/ML Kit Receipt Scanner, Offline AI Money Assistant, 52-Week Savings Challenge, Royal Obsidian theme, and PDF/CSV exports—are available immediately to every user.
