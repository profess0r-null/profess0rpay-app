<p align="center">
  <img src="docs/logo.png" alt="Profess0rPay Companion" width="96">
</p>

<h1 align="center">Profess0rPay Companion</h1>

<p align="center">
  <strong>Official Android Companion App for Self-Hosted Profess0rPay Gateways</strong><br>
  Real-time MFS &amp; Bank SMS payment verification with zero middlemen and strict privacy filtering.
</p>

<p align="center">
  <a href="https://github.com/profess0r-null/profess0rpay-app/releases">
    <img src="https://img.shields.io/badge/Version-v2.0.1-2563EB?style=for-the-badge" alt="Version v2.0.1">
  </a>
  <img src="https://img.shields.io/badge/Android-6.0%2B-16A34A?style=for-the-badge&logo=android&logoColor=white" alt="Android 6.0+">
  <a href="PRIVACY_POLICY.md">
    <img src="https://img.shields.io/badge/Privacy-Zero%20Tracking-0F172A?style=for-the-badge" alt="Privacy Policy">
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-AGPL--3.0-2563EB?style=for-the-badge" alt="AGPL-3.0">
  </a>
</p>

---

## Overview

**Profess0rPay Companion** connects your Android device directly to your own self-hosted [Profess0rPay](https://github.com/profess0r-null/profess0rpay) portal. When a customer pays via bKash, Nagad, Rocket, Upay, PathaoPay, or Bangladeshi Banks, the app detects the official confirmation SMS and syncs it straight to your server over HTTPS to auto-verify the order in real time.

## Key Features

- **21 Official MFS &amp; Bank Senders:** Built-in support for bKash, Nagad, Rocket, Upay, PathaoPay, CellFin, Tap, OK Wallet, mCash, TallyPay, iPay, City Bank, BRAC Bank, DBBL, Islami Bank, EBL, Dhaka Bank, Bank Asia, AB Bank, and UCB.
- **Privacy-First Whitelist:** Personal SMS, OTP codes, contacts, and outgoing messages are strictly ignored — never read, stored, or sent.
- **Real-Time HTTPS Sync + Offline Outbox:** Automatically retries failed syncs when mobile data or Wi-Fi reconnects.
- **10-Second QR Pairing:** Scan the QR code from **Admin Panel &rarr; Devices &rarr; Connect Device** (with instant audio beep &amp; haptic feedback).
- **Pending Payment Review:** Approve or reject held/manual payments directly from the app.
- **Zero Ads &amp; Zero Third-Party Cloud:** Communicates exclusively with your own Profess0rPay server.

---

## App Demo

### Payment Alert &amp; Review
A real-time MFS/Bank payment notification flows straight into the Payments list, where you can inspect details and approve or reject held payments in one tap.

<p align="center">
  <img src="docs/demo/payment-review.png" alt="Payment Alert, Payments List, and Payment Details" width="100%">
</p>

### Onboarding, Sync &amp; Settings
Quick onboarding, live SMS sync dashboard, and granular toggles for permissions, notifications, and battery optimization.

<p align="center">
  <img src="docs/demo/setup-and-sync.png" alt="Onboarding, Home Sync Dashboard, and Settings" width="100%">
</p>

---

## Installation (Android 13 – 16)

1. Download the signed `Profess0rPay.apk` from your **Admin Panel &rarr; Devices &rarr; Download App** or [GitHub Releases](https://github.com/profess0r-null/profess0rpay-app/releases).
2. Install the APK. If **Google Play Protect** prompts for sideloaded apps, tap **More details &rarr; Install anyway**.
3. On **Android 13–16**, if SMS or Notification permissions appear greyed out:
   - Open **Phone Settings &rarr; Apps &rarr; Profess0rPay**
   - Tap the **&vellip; (3-dot menu)** in the top-right corner &rarr; **Allow restricted settings**
   - Return to the app and grant **SMS**, **Battery Optimization (Unrestricted)**, and **Notifications**.
4. Open **Admin Panel &rarr; Devices &rarr; Connect Device** and scan the QR code to pair.

---

## Building From Source

### Requirements
- Android Studio (JDK 17 or 21) &amp; Android SDK 34

### Steps
```bash
git clone https://github.com/profess0r-null/profess0rpay-app.git
cd profess0rpay-app
cp app/google-services.json.example app/google-services.json
./gradlew assembleDebug
```

> **Note:** Signing keys (`keystore.properties`, `*.jks`) and `app/google-services.json` are excluded via `.gitignore` and must never be committed.

---

## Privacy, Support &amp; License

- **Privacy Policy:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md)
- **Main Gateway Portal:** [profess0r-null/profess0rpay](https://github.com/profess0r-null/profess0rpay)
- **Direct Support:** [@profess0rpay_bot on Telegram](https://t.me/profess0rpay_bot)
- **License:** [AGPL-3.0](LICENSE)
