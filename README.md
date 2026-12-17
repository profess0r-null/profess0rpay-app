<div align="center">

<img src="docs/logo.png" alt="Profess0rPay Companion" width="104" />

<h1>Profess0rPay Companion</h1>

<p>
  <strong>Official Android Companion App for Self-Hosted Profess0rPay Gateways</strong><br />
  Real-time MFS &amp; Bank SMS payment verification with zero middlemen and strict privacy filtering.
</p>

<p>
  <a href="https://github.com/profess0r-null/profess0rpay-app/releases/latest">
    <img src="https://img.shields.io/github/v/release/profess0r-null/profess0rpay-app?style=for-the-badge&logo=android&logoColor=white&color=0151F9&label=Release" alt="Latest Release" />
  </a>
  <a href="https://github.com/profess0r-null/profess0rpay-app/releases">
    <img src="https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/profess0r-null/profess0rpay-app/main/.github/badges/downloads.json&style=for-the-badge" alt="Downloads" />
  </a>
  <img src="https://img.shields.io/badge/Android-6.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=0F172A" alt="Android 6.0+" />
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-AGPL--3.0-7C3AED?style=for-the-badge" alt="AGPL-3.0 License" />
  </a>
  <a href="https://t.me/profess0rpay">
    <img src="https://img.shields.io/badge/Telegram-%40profess0rpay-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Official Telegram Channel" />
  </a>
  <a href="https://t.me/profess0rpay_bot">
    <img src="https://img.shields.io/badge/Support-%40profess0rpay__bot-0088CC?style=for-the-badge&logo=telegram&logoColor=white" alt="Telegram Support" />
  </a>
</p>

<p>
  <a href="#-app-demo">App Demo</a> &bull;
  <a href="#-key-features">Features</a> &bull;
  <a href="#-supported-mfs--bank-senders">Supported Senders</a> &bull;
  <a href="#-installation-android-13--16">Installation</a> &bull;
  <a href="#-building-from-source">Build from Source</a> &bull;
  <a href="PRIVACY_POLICY.md">Privacy Policy</a> &bull;
  <a href="SECURITY.md">Security</a>
</p>

</div>

---

## âœ¨ Overview

**Profess0rPay Companion** connects your Android device directly to your own self-hosted [Profess0rPay](https://github.com/profess0r-null/profess0rpay) portal. When a customer pays via **bKash, Nagad, Rocket, Upay, PathaoPay, BanglaQR, or Bangladeshi Banks**, the app detects the official confirmation SMS and syncs it straight to your server over HTTPS to auto-verify the order in real time.

> [!IMPORTANT]
> **100% Free, Self-Hosted & Privacy-First:** This app communicates **exclusively** with your own Profess0rPay server. Personal SMS, OTP codes, contacts, and outgoing messages are strictly ignored â€” never read, stored, or uploaded anywhere. **Never pay anyone for Profess0rPay** â€” official signed APKs are always **100% free** in [GitHub Releases](https://github.com/profess0r-null/profess0rpay-app/releases/latest).

> [!NOTE]
> **Open-Core Transparency &amp; Source Access:** All privacy-critical SMS filtering, parsing, and HTTPS sync core source code remains open-source in this repository for public auditing. Newer release source code (`v2.0.3+`) is maintained privately solely to prevent fraudulent actors from rebranding and selling modified copies of this free app. If you are a developer, merchant, or security researcher who would like to inspect the latest `v2.0.3+` source code for legitimate testing or auditing purposes, email **`profess0r.null.xyz@gmail.com`** â€” access will be provided after a quick verification.

---

## ðŸ“± App Demo

### Home Sync, AMOLED Dark Mode & 22 Senders
Instant SMS sync dashboard in both **Light** and **Pitch-Black AMOLED Dark Mode**, plus 24 built-in MFS & Bank senders with official logos.

<p align="center">
  <img src="docs/demo/setup-and-sync.png" alt="Home Light Mode, AMOLED Dark Mode, and 24 Built-In Senders" width="100%" />
</p>

### Live Payment Alerts, Pending Queue & 1-Tap Approve
Get instant lock-screen push &amp; Telegram alerts, inspect pending payments in the redesigned receipt-style **Payment Details** view (with inline gateway logos and 1-tap copy/call for Email, Phone, TrxID, Sender &amp; Reference), and approve or reject held payments in one tap.

<p align="center">
  <img src="docs/demo/payment-review.png" alt="Live Payment Alerts, Pending Review Queue, and 1-Tap Approve Payment Details" width="100%" />
</p>

### 7-Day Sync Analytics, Gateway Breakdown & Notification Settings
Track daily sync volume with a 7-day bar graph, inspect per-gateway breakdowns across MFS & banks, and control sync, notifications, SIM fallback, and test SMS tools.

<p align="center">
  <img src="docs/demo/analytics-and-settings.png" alt="7-Day Sync Analytics, Synced by Gateway Breakdown, and Notification Settings" width="100%" />
</p>

---

## ðŸš€ Key Features

| Feature | Description |
| :--- | :--- |
| **âš¡ Real-Time HTTPS Sync** | Instant SMS & app-notification capture with an offline outbox that retries automatically when data/Wi-Fi reconnects. |
| **ðŸŒ‘ Pitch-Black AMOLED Dark Mode** | Switch seamlessly between **Light**, **Dark (AMOLED `#000000`)**, and **Follow system** from Settings &rarr; Appearance. |
| **ðŸ“Š 7-Day Sync Graph & Breakdown** | Animated 7-day synced SMS bar chart, success-rate donut chart, and per-gateway volume breakdown. |
| **ðŸ§ª Test SMS Simulator** | Built-in simulator with 1-tap wallet presets, inline sender autocomplete, and live server delivery feedback. |
| **ðŸ›¡ï¸ Strict Privacy Whitelist** | Only whitelisted payment senders are processed; OTPs, passwords, personal texts, and outgoing SMS are blocked on-device. |
| **âœ… Pending Payment Review** | Receive instant alerts for manual/held payments with full customer info and approve or reject in one tap. |
| **ðŸ¦ 24 Built-In Senders** | Pre-configured with official icons for major Bangladeshi MFS wallets and commercial banks (including **Prime Bank**, **DGePay**, **TallyPay** &amp; **Janata Bank**), plus custom sender support. |
| **ðŸ”‹ 24/7 Android 14â€“16 Survival** | `SPECIAL_USE` foreground service, `AlarmManager` self-healing restart, Dual-SIM fallback, and OEM Autostart shortcuts. |
| **ðŸ”„ In-App Auto-Updater** | Checks GitHub Releases automatically and installs verified signed APK updates in one tap. |

---

## ðŸ¦ Supported MFS & Bank Senders

#### Mobile Financial Services (MFS)
<p>
  <img src="https://img.shields.io/badge/bKash-E2136E?style=flat-square&logoColor=white" alt="bKash" />
  <img src="https://img.shields.io/badge/Nagad-F26522?style=flat-square&logoColor=white" alt="Nagad" />
  <img src="https://img.shields.io/badge/Rocket_(16216)-8C3494?style=flat-square&logoColor=white" alt="Rocket" />
  <img src="https://img.shields.io/badge/Upay-00A651?style=flat-square&logoColor=white" alt="Upay" />
  <img src="https://img.shields.io/badge/Pathao_Pay-E83330?style=flat-square&logoColor=white" alt="Pathao Pay" />
  <img src="https://img.shields.io/badge/CellFin-006837?style=flat-square&logoColor=white" alt="CellFin" />
  <img src="https://img.shields.io/badge/Tap-0070BA?style=flat-square&logoColor=white" alt="Tap" />
  <img src="https://img.shields.io/badge/OK_Wallet-008C45?style=flat-square&logoColor=white" alt="OK Wallet" />
  <img src="https://img.shields.io/badge/mCash_(16259)-0B6E4F?style=flat-square&logoColor=white" alt="mCash" />
  <img src="https://img.shields.io/badge/TallyPay-0052CC?style=flat-square&logoColor=white" alt="TallyPay" />
  <img src="https://img.shields.io/badge/DGePay-DC2626?style=flat-square&logoColor=white" alt="DGePay" />
  <img src="https://img.shields.io/badge/iPay-0EA5E9?style=flat-square&logoColor=white" alt="iPay" />
</p>

#### Commercial Banks
<p>
  <img src="https://img.shields.io/badge/City_Bank-D9232E?style=flat-square&logoColor=white" alt="City Bank" />
  <img src="https://img.shields.io/badge/BRAC_Bank-0054A6?style=flat-square&logoColor=white" alt="BRAC Bank" />
  <img src="https://img.shields.io/badge/DBBL-006838?style=flat-square&logoColor=white" alt="DBBL" />
  <img src="https://img.shields.io/badge/Islami_Bank_(IBBL)-007A3D?style=flat-square&logoColor=white" alt="Islami Bank" />
  <img src="https://img.shields.io/badge/Eastern_Bank_(EBL)-1E3A8A?style=flat-square&logoColor=white" alt="Eastern Bank" />
  <img src="https://img.shields.io/badge/Dhaka_Bank-0F4C81?style=flat-square&logoColor=white" alt="Dhaka Bank" />
  <img src="https://img.shields.io/badge/Bank_Asia-1D4ED8?style=flat-square&logoColor=white" alt="Bank Asia" />
  <img src="https://img.shields.io/badge/AB_Bank-B91C1C?style=flat-square&logoColor=white" alt="AB Bank" />
  <img src="https://img.shields.io/badge/UCB_Bank-334155?style=flat-square&logoColor=white" alt="UCB Bank" />
  <img src="https://img.shields.io/badge/Janata_Bank-00A8CC?style=flat-square&logoColor=white" alt="Janata Bank" />
  <img src="https://img.shields.io/badge/Prime_Bank-007A3D?style=flat-square&logoColor=white" alt="Prime Bank" />
</p>

> [!TIP]
> Missing a bank or seeing a different SMS sender format? Share a sample settlement SMS (with personal details masked) in our **[@profess0rpay](https://t.me/profess0rpay)** Telegram community or send it to **[@profess0rpay_bot](https://t.me/profess0rpay_bot)** and we'll add support in the next update.

---

## ðŸ“² Installation (Android 13 â€“ 16)

1. Download the signed APK from **[GitHub Releases](https://github.com/profess0r-null/profess0rpay-app/releases/latest)** or your **Admin Panel &rarr; Devices &rarr; Download App**.
2. Install the APK. If **Google Play Protect** shows a sideload prompt, tap **More details &rarr; Install anyway**.
3. Open **Admin Panel &rarr; Devices &rarr; Connect Device** and scan the QR code to pair.

<details>
<summary><strong>ðŸ”§ Permissions greyed out on Android 13 â€“ 16? (Click to expand)</strong></summary>

<br />

Android 13+ restricts sensitive permissions for sideloaded apps until you unlock them once:

1. Open **Phone Settings &rarr; Apps &rarr; Profess0rPay**.
2. Tap the **&vellip; (3-dot menu)** in the top-right corner &rarr; **Allow restricted settings**.
3. Return to the app and grant **SMS**, **Battery Optimization (Unrestricted)**, and **Notification Access**.

</details>

---

## ðŸ› ï¸ Building From Source

### Requirements
- **Android Studio** (JDK 17 or 21) &amp; **Android SDK 34**

### Steps
```bash
git clone https://github.com/profess0r-null/profess0rpay-app.git
cd profess0rpay-app
cp app/google-services.json.example app/google-services.json
./gradlew assembleDebug
```

> [!NOTE]
> - Signing keys (`keystore.properties`, `*.jks`) and `app/google-services.json` are excluded via `.gitignore` and are never included in this repository.
> - Need the latest `v2.0.3+` source code for legitimate testing or security review? Contact **`profess0r.null.xyz@gmail.com`** for verified access (held privately to stop unauthorized paid rebrands).

---

## ðŸ” Privacy, Security, Support & License

- **Privacy Policy:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md)
- **Security &amp; Official APK Verification:** [SECURITY.md](SECURITY.md)
- **Source Access Requests (Testing / Audit):** `profess0r.null.xyz@gmail.com`
- **Main Gateway Portal:** [profess0r-null/profess0rpay](https://github.com/profess0r-null/profess0rpay)
- **Official Telegram Channel:** [@profess0rpay on Telegram](https://t.me/profess0rpay)
- **Direct Support:** [@profess0rpay_bot on Telegram](https://t.me/profess0rpay_bot)
- **Developer Portfolio:** [profess0r-null.xyz](https://profess0r-null.xyz)
- **License:** [GNU AGPL-3.0](LICENSE)

<div align="center">
  <br />
  <sub>Built with care by <a href="https://github.com/profess0r-null"><strong>profess0r-null</strong></a> &bull; <a href="https://profess0r-null.xyz">profess0r-null.xyz</a></sub>
</div>
