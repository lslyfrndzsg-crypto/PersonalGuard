# PersonalGuard — 24x7 Private DNS Lock for Android

**PersonalGuard** (`com.personalguard.dns`) is a lightweight, non-root Android app that locks down Android's built-in **Private DNS (DNS-over-TLS)** setting 24x7 to protect against unwanted sites, ads, and malware.

## Key Features
- **Zero-Root Private DNS Enforcement**: Enforces `Settings.Global` (`private_dns_mode` & `private_dns_specifier`) using a one-time ADB `WRITE_SECURE_SETTINGS` permission grant.
- **No Persistent Background Service**: Uses `AlarmManager` (`setExactAndAllowWhileIdle` on monotonic `ELAPSED_REALTIME_WAKEUP`) to wake a lightweight `BroadcastReceiver` every **10–60 seconds**. Continues working even if swiped away from Recents or killed by Android.
- **Permanent Anti-Temptation Lock**: Once verified (live Port 853 TLS check) and confirmed by typing `LOCK`, the hostname, interval, and shield switch are permanently locked in the UI.
- **Temporary Pause (1–10 mins)**: Need to access a captive portal or incompatible app? Tap **Pause** for 1–10 minutes — PersonalGuard switches Private DNS to **Off** and automatically restores your locked hostname at `00:00` (or when you tap **Resume Shield Now**).
- **24x7 Self-Healing Watchdog & Alerts**: Survives reboots (including Direct Boot) and app updates, backed by a 15-minute `WorkManager` watchdog that auto-heals dropped alarms and sends a high-priority notification with a one-tap **Reactivate Shield** button if protection is ever down.
- **GitHub Actions CI/CD & One-Tap Incremental Updates**: Signed releases published to GitHub Releases install cleanly **in-place** from inside the app without losing your ADB permission or locked DNS configuration.

---

## One-Time Phone Setup (No Root Required)

1. Download and install the latest signed `PersonalGuard-vX.Y.Z.apk` from **GitHub Releases**.
2. Connect your phone to a PC with USB Debugging enabled and run:
   ```bash
   adb shell pm grant com.personalguard.dns android.permission.WRITE_SECURE_SETTINGS
   ```
   *(On Xiaomi/HyperOS, also enable **USB debugging (Security settings)** in Developer Options.)*
3. Open **PersonalGuard**, allow Notifications & Unrestricted Battery, pick or test your Private DNS hostname (Port 853), choose your 10–60s check interval, and type `LOCK`.

---

## Setting Up Persistent Release Signing (One-Time, for Incremental Updates)

To allow incremental updates to install **on top of** your existing installation without uninstalling, every GitHub Actions release must be signed with the same persistent keystore.

1. Generate a PKCS12 keystore once (keep a backup copy safely offline, never commit it):
   ```bash
   openssl req -x509 -newkey rsa:4096 -keyout pg.key -out pg.crt -days 10000 -nodes -subj "/CN=PersonalGuard"
   openssl pkcs12 -export -out personalguard-release.p12 -inkey pg.key -in pg.crt -name personalguard
   ```
2. Base64-encode `personalguard-release.p12` (single line) and add these 4 secrets under **GitHub Repo → Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64` — Base64 contents of `personalguard-release.p12`
   - `KEYSTORE_PASSWORD` — Password you chose for the `.p12` file
   - `KEY_ALIAS` — `personalguard`
   - `KEY_PASSWORD` — Same password you chose for the `.p12` file

---

## Publishing Incremental Updates

1. Go to **Actions → Build & Publish Signed Release → Run workflow** (or push a Git tag like `git tag v1.0.1 && git push origin v1.0.1`).
2. Enter the new version (e.g., `1.0.0`, `1.0.1`, `1.1.0`) and optional release notes.
3. GitHub Actions runs unit tests, compiles and signs `PersonalGuard-vX.Y.Z.apk` with a strictly increasing `versionCode`, and publishes it to **GitHub Releases**.
4. Open **PersonalGuard** on your phone and tap the **Update** icon to download and install the update in-place.
