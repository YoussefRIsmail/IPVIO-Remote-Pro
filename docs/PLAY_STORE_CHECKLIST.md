# Google Play Store Readiness Checklist — IPVIO Remote Pro (`v1.2.0`)

Package: `com.ipvio.remote.pro`  
Developer: **En. Youssef Reda** (`yousefzaky25@outlook.com` | `+201019584594`)

## 1. Automated Code & Build Readiness (Done in `v1.2.0`)
- [x] `gradle assembleRelease assembleDebug bundleRelease --no-daemon` via GitHub Actions.
- [x] Release signing credentials removed from git and moved to GitHub Secrets (`KEYSTORE_BASE64`, `IPVIO_STORE_PASSWORD`, `IPVIO_KEY_ALIAS`, `IPVIO_KEY_PASSWORD`).
- [x] `isMinifyEnabled = true`, `isShrinkResources = true`, and `mapping-v1.2.0.txt` uploaded as artifact.
- [x] `android.bundle.language.enableSplit = false` so in-app Arabic / English toggle always works on Play Store installs.
- [x] `backup_rules.xml` & `data_extraction_rules.xml` exclude pairing PIN DataStore from cloud backup and device transfer.
- [x] Pre-permission rationale displayed before `CAMERA` request (`QrScannerDialog`).
- [x] `POST_NOTIFICATIONS` requested after connecting (not blindly on cold start).
- [x] Zero restricted permissions (`USE_EXACT_ALARM`, `ACCESS_FINE_LOCATION`, `QUERY_ALL_PACKAGES`, `READ_EXTERNAL_STORAGE`).
- [x] Deep-link `/r` marked `android:autoVerify="false"`.
- [x] In-app **About & Disclaimer** states local Wi-Fi companion only (no hosted media/playlists).
- [x] Voluntary support tip (Vodafone Cash) clearly labeled as 100% voluntary (unlocks no paid features).

## 2. Privacy Policy URL (Required by Play Console)
Host a clean static HTML page (e.g., via GitHub Pages) stating:
- **Zero data collection, zero analytics, zero cloud servers.**
- All commands stay strictly on the user's local Wi-Fi network (`RFC-1918`).
- **Camera** is used ephemerally on-device solely to decode the TV pairing QR code (no photos recorded, stored, or transmitted).
- Contact: `yousefzaky25@outlook.com`.

## 3. Play Console Data Safety Form
- **Data collected:** None (100% local LAN).
- **Data shared with third parties:** None.
- **Camera:** Ephemeral on-device QR scan only (not collected/stored/transmitted).

## 4. Content Rating (IARC)
- Category: **Utility / Remote Control**.
- Note clearly that the app does not provide or host media; users control their own external TV device.

## 5. Store Listing Assets
- **App icon:** 512 × 512 PNG (matching adaptive launcher icon).
- **Feature graphic:** 1024 × 500 PNG.
- **Phone screenshots:** At least 4 (Connect/QR, Remote D-Pad, Search/Sports, Dark Themes).
- **Descriptions:** Short + Full descriptions in both **Arabic** and **English**.

## 6. Google Play App Signing & Closed Testing
- Enroll in **Google Play App Signing** and upload `IPVIO-Remote-Pro-v1.2.0.aab` (signed with the upload key from GitHub Secrets).
- Upload `mapping-v1.2.0.txt` under **App bundle explorer → ReTrace mapping file** for automatic crash deobfuscation.
- For personal Google Play developer accounts created after Nov 2023, plan for the mandatory **Closed Test** (minimum **12 testers** opted in for **14 continuous days**) before production rollout.
- Optional security recommendation: switch the GitHub repository to **Private** (free on GitHub Free, including Linux Actions minutes) and keep public APK downloads in a separate releases-only repo if desired.
