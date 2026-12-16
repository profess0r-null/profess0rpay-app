# Security Policy — Profess0rPay Companion

## Supported Versions

Only the latest official release receives active security updates, parser fixes, and compatibility patches.

| Version | Status |
| --- | --- |
| `v2.0.3+` | :white_check_mark: Actively supported |
| `v2.0.2` | :warning: Public audit core — upgrade to `v2.0.3+` |
| `< v2.0.2` | :x: Unsupported |

---

## Verifying Official APKs (Beware of Rebranded/Paid Copies)

**Profess0rPay Companion is 100% free.** Never pay anyone for this app or install APKs distributed through unofficial Telegram channels, resellers, or third-party websites.

Before installing, verify that the APK comes from [GitHub Releases](https://github.com/profess0r-null/profess0rpay-app/releases/latest) and matches the official package and release signing certificate:

- **Official Package ID:** `com.profess0rpay.app`
- **Official Release Signing Certificate (SHA-256):**
  ```text
  D5:ED:49:62:3A:AC:85:85:96:53:38:1B:66:ED:28:A7:4E:7C:BB:06:33:FD:03:07:0A:3D:A4:D5:70:B5:F2:7A
  ```

Official `v2.0.3+` builds also include built-in package and signature integrity verification to prevent unauthorized tampering and rebranding.

---

## Source Code Access for Security Auditing & Testing

The privacy-critical core (sender whitelist, SMS filtering, and direct HTTPS sync) remains open in this repository for public transparency.

Because third-party fraudsters have previously modified and sold rebranded copies of this free project, the latest `v2.0.3+` release source code is maintained in a private repository.

If you are a **security researcher, developer, or merchant** who would like to inspect the latest source code for legitimate **testing or security auditing purposes**, please email:

- **Email:** `profess0r.null.xyz@gmail.com`

Include a brief note explaining your purpose (e.g., security audit, local testing, or integration review). After a quick verification, source access will be granted.

---

## Reporting a Vulnerability

Please **do not** disclose security vulnerabilities in public GitHub issues or public chat groups.

Send a private report directly to:
- **Email:** `profess0r.null.xyz@gmail.com`

Please include:
1. Affected app version and Android OS version.
2. Clear steps to reproduce the issue on a local/test setup.
3. Expected vs. actual security impact.

We aim to acknowledge reports within **48 hours** and coordinate fixes promptly.
