# PersonalGuard — 24x7 Private DNS Lock for Android

**PersonalGuard** (`com.personalguard.dns`) is a lightweight, non-root Android app that locks down Android's built-in **Private DNS (DNS-over-TLS)** setting 24x7 to protect against unwanted sites, ads, and malware.

## Key Features
- **Zero-Root Private DNS Enforcement**: Enforces `Settings.Global` (`private_dns_mode` & `private_dns_specifier`) using a one-time `WRITE_SECURE_SETTINGS` permission grant — via **one-tap Shizuku** (no PC required!) or PC USB ADB.
- **Popular DNS Providers Built-In**: Categorized one-tap presets including **AdGuard Family/Standard**, **Cloudflare Family/Malware/1.1.1.1**, **CleanBrowsing Family/Adult**, **NextDNS** (with Profile ID builder), **Quad9**, **Control D**, **Mullvad**, **DNS0.eu Kids**, and **Google Public DNS** — plus any custom DoT hostname.
- **No Persistent Background Service**: Uses `AlarmManager` (`setExactAndAllowWhileIdle` on monotonic `ELAPSED_REALTIME_WAKEUP`) to wake a lightweight `BroadcastReceiver` every **10–60 seconds**. Continues working even if swiped away from Recents or killed by Android.
- **Permanent Lock or Numeric Password (PIN) Unlock**: Once verified (live Port 853 TLS check) and confirmed by typing `LOCK`, the hostname, interval, and shield switch are locked. Optionally set a **4–12 digit numeric password** (stored as a salted PBKDF2-HMAC-SHA256 hash with 60s lockout after 5 wrong attempts) if you want the ability to disable/reconfigure the shield.
- **Temporary Pause (1–10 mins)**: Need to access a captive portal or incompatible app? Tap **Pause** for 1–10 minutes — PersonalGuard switches Private DNS to **Off** and automatically restores your locked hostname at `00:00` (or when you tap **Resume Shield Now**).
- **24x7 Self-Healing Watchdog, Instant Content Trigger & MagicOS/OEM Hardening**: Survives reboots (including Direct Boot) and app updates, backed by a 15-minute `WorkManager` watchdog, an OS-managed `ContentUriTrigger` watcher on `private_dns_mode`/`private_dns_specifier`, an **Unused App Hibernation** detector, an optional **Ultra-Strict `AlarmClock` Mode** (recommended for Honor MagicOS / Huawei / Xiaomi / Samsung), and direct OEM App Launch shortcuts.
- **GitHub Actions CI/CD & One-Tap Incremental Updates**: Signed releases published to GitHub Releases install cleanly **in-place** from inside the app without losing your ADB/Shizuku permission or locked DNS configuration.

---

## Honor (MagicOS) Recommended Device Checklist

On Honor devices (e.g. Honor 90), MagicOS aggressively stops background apps unless configured once:
1. Tap **Open Honor App Launch** inside PersonalGuard (or **Settings → Battery → App launch**) → turn **OFF** *Manage automatically* for PersonalGuard → enable **Auto-launch**, **Secondary launch**, and **Run in background**.
2. Tap **Allow** for **Unrestricted Battery Mode** and **Disable** for **Unused App Hibernation** inside PersonalGuard Setup.
3. Keep **Ultra-Strict AlarmClock Mode** enabled in Setup to prevent MagicOS PowerGenie from throttling alarms.
4. *(Optional)* Lock PersonalGuard in Recents by swiping down slightly on its preview card until the padlock appears.

---

## One-Time Phone Setup (No Root Required)

1. Download and install the latest signed `PersonalGuard-vX.Y.Z.apk` from **GitHub Releases**.
2. Grant `WRITE_SECURE_SETTINGS` once using **either** method:
   - **Option A — On-Device via Shizuku (No PC needed)**: Install & start [Shizuku](https://shizuku.rikka.app/) via Wireless Debugging, open PersonalGuard, and tap **Grant Instantly via Shizuku**.
   - **Option B — From PC via USB ADB**: Connect your phone with USB Debugging enabled and run:
     ```bash
     adb shell pm grant com.personalguard.dns android.permission.WRITE_SECURE_SETTINGS
     ```
     *(On Xiaomi/HyperOS, also enable **USB debugging (Security settings)** in Developer Options.)*
3. Allow Notifications & Unrestricted Battery, pick a popular DNS provider (or enter a custom hostname / NextDNS Profile ID), test Port 853, choose your 10–60s check interval, optionally set a numeric unlock password, and type `LOCK`.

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
