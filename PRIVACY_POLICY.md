# Privacy Policy — Profess0rPay Companion

**Effective Date:** December 5, 2026  
**App Package:** `com.profess0rpay.app`

Profess0rPay Companion is an open-source, self-hosted Android companion app designed to forward official payment confirmation alerts to your own Profess0rPay server. We take your privacy seriously and collect **zero** personal data on any third-party servers.

---

## 1. What Data the App Accesses

To verify customer payments automatically, the app requests the following Android permissions:

- **SMS (`RECEIVE_SMS`, `READ_SMS`):** Used strictly to detect incoming payment confirmation SMS messages from **21 whitelisted official MFS and Bank senders** (e.g., bKash, Nagad, Rocket, Upay, PathaoPay, City Bank, BRAC Bank, DBBL).
- **Camera (`CAMERA`):** Used solely to scan the pairing QR code from your Profess0rPay Admin Panel.
- **Notifications &amp; Background Service (`POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`):** Used to keep real-time payment syncing active when the screen is locked and alert you to pending payment reviews.

## 2. Strict Privacy Filter (What Is NEVER Read or Sent)

The app enforces a local sender whitelist on your device before parsing any message:

- **Personal conversations and chats** are never read, stored, or transmitted.
- **OTP / verification codes** are always ignored.
- **Outgoing SMS messages** and **phone contacts** are never accessed or uploaded.
- **No analytics, no ads, and no third-party telemetry** exist in the app.

## 3. Where Your Data Goes

All matched payment alerts (sender key, amount, transaction ID, masked sender number, timestamp, and payment SMS body) are transmitted **exclusively over encrypted HTTPS directly to the self-hosted Profess0rPay portal URL that you configure** during pairing.

The developers of Profess0rPay do **not** operate a central relay server and never have access to your SMS messages, API keys, or transaction records.

## 4. Local Storage &amp; Data Deletion

- The app stores a local sync history queue on your device so failed syncs can retry when connectivity returns.
- You can clear local SMS history anytime from **Settings &rarr; Delete SMS Data**.
- Logging out (**Settings &rarr; Logout**) immediately stops the background sync service, revokes the local session, and clears saved credentials from the device.
- You may also revoke SMS or Notification permissions at any time from your Android system settings.

## 5. Open-Source Transparency

Profess0rPay Companion is open source so any user or security researcher can inspect every line of code to verify how permissions and data are handled.

## 6. Contact

For privacy or security questions, contact:
- **Email:** `profess0r.null.xyz@gmail.com`
- **Telegram Support:** [@profess0rpay_bot](https://t.me/profess0rpay_bot)
