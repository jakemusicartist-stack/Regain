<div align="center">

<img src="assets/regain-icon.png" alt="Regain App Icon" width="128" />

# Regain — Free Study Focus & Distraction Blocker for Android

**100% Free • Open Source • Zero Subscriptions • Zero Internet Permission**

Built natively in **Kotlin + Jetpack Compose + Room + DataStore + Glance** by **Shivam Kumar** (Grade 11 student, 2026).

[Live Website](https://jakemusicartist-stack.github.io/Regain/) · [Download Release APK](https://github.com/jakemusicartist-stack/Regain/releases/latest) · [Developer GitHub](https://github.com/jakemusicartist-stack/)

</div>

---

## Why Regain?

Regain keeps all core study protection free and strictly local on your device—no accounts, no cloud sync, no ads, and no `INTERNET` permission in `AndroidManifest.xml`.

- **Accurate Live Focus Tracking:** Drift-proof `SystemClock.elapsedRealtime()` timer with live progress on Home/Insights (including sub-minute feedback like `46s` and early-exit Strict Mode credit), auto-save recovery on OS kill, daily goal hit celebrations, and instant Glance widget updates.
- **Digital Wellbeing-Exact Screen Time:** Uses `UsageEvents` active-activity tracking strictly clipped to local midnight → now (no overlapping bucket inflation), refreshing automatically every time you return to the app.
- **Recurring Screen-Time Study Reminders:** Offline `WorkManager` nudges (`15m / 30m / 1h / 2h`) that show your real screen time wasted today and top distracting app, with a one-tap **Start Focus** action, quiet hours (`00:00–06:59`), and a **Send Test Reminder** button in Settings.
- **Blocks Only During Study:** Shorts, Reels, YouTube Study Mode, and app blocks enforce during active Focus sessions or Scheduled Study Routines—your phone works freely off-duty (unless an app hits an optional daily limit such as `10m Fun Limit • Social & Video`).
- **YouTube Study Mode:** Allow only study channels; other playback and Shorts stay blocked during focus sessions, with `"Add as Study Channel"` gated by typing `"I am studying"`.
- **Universal Browser & Search Protection:** Dynamically inspects installed browsers (`PackageManager` `ACTION_VIEW` discovery) for blocked domains, adult sites, and search queries, plus an optional Focus-only Study Allowlist mode.
- **Pomodoro, Stopwatch & Ambient Sound:** Synthesized offline Brown Noise, Rain, and Soft Pulse with a draggable floating `REGAIN` timer chip (`SYSTEM_ALERT_WINDOW`).
- **Quiet Notification Batching:** Captures non-essential pings during active Focus into `Blocks -> Inbox` while sparing phone calls and alarms.
- **Strict Lock & Scheduled Routines:** Optional 10-second continuous hold-to-exit safeguard, custom study routines with exact `AlarmManager` scheduling, and 3 Glance home-screen widgets.
- **Local Backups & Guided Onboarding:** Export/import your entire setup locally via JSON or SQLite, with a built-in 7-step setup checklist and Android 13+ Restricted Settings helper.

---

## Setup Guide (Any Android Phone)

Because Regain is distributed as a free, self-signed APK outside the Google Play Store, Android 13+ applies two extra security prompts (**Play Protect** and **Restricted Settings**) for apps that use Accessibility and Notification Listener permissions.

### Option 1 — Normal Phone Install (No PC Required)
1. Download the latest `app-release.apk` from [Releases](https://github.com/jakemusicartist-stack/Regain/releases/latest) and tap it to install.
2. **If Google Play Protect warns or blocks installation:**
   - Open **Play Store → Profile icon → Play Protect → ⚙ (Settings)**.
   - Temporarily toggle off **Scan apps with Play Protect**, install the APK, then turn it **back ON** right after setup.
3. Open **Regain** and follow the built-in **7-step Onboarding Checklist**:
   - **If Android says `"Restricted setting"` when enabling Accessibility or Notifications:**
     1. Tap **Accessibility → Installed apps → Regain** once (so Android registers the attempt).
     2. Tap **Open App Info** (or go to **Settings → Apps → Regain**).
     3. Tap **⋮** (top-right corner) → **Allow restricted settings** and confirm with your PIN/biometric.
     4. Return and switch **Accessibility** and **Notification access** **ON**.
4. Grant the remaining permissions in the checklist:
   - **Alerts & Reminders** (for timer & recurring screen-time nudges)
   - **Usage Stats** (for exact screen time & daily app limits)
   - **Display Over Apps** (for the floating `REGAIN` timer chip)
   - **Exact Alarms** (for scheduled study routines)
   - **Battery → Unrestricted** (prevents Samsung One UI / Xiaomi MIUI / Oppo ColorOS / Vivo from killing your timer or reminders)
5. Optional: Pick your **Recurring Study Reminders** interval (`15m`, `30m`, `1h`, or `2h`) and tap **Settings → Send Test Reminder** to verify immediately.

### Option 2 — Install via USB / ADB (Fastest — Skips Restricted Settings Lock)
```bash
adb install -r app-release.apk
adb shell appops set com.shivam.focus ACCESS_RESTRICTED_SETTINGS allow
adb shell dumpsys deviceidle whitelist +com.shivam.focus
```
Then open **Regain** and toggle on Accessibility, Notification access, Usage Stats, and Overlay directly.

### Uninstalling Later
If you enabled **Device Admin** (anti-uninstall protection), disable it first before uninstalling:
- Open **Regain → Settings → Permissions → Device Admin** (or **Phone Settings → Security & privacy → More security settings → Device admin apps → Regain → Deactivate**), then uninstall normally.

---

## Real Device Screenshots (`SM_M066B`, Android 17 / One UI 9.0)

| Home & Telemetry | Active Pomodoro Timer | YouTube Study Mode | Notification Batching | Post-Session Reflection |
| :---: | :---: | :---: | :---: | :---: |
| <img src="assets/screens/home.png" width="160" /> | <img src="assets/screens/timer.png" width="160" /> | <img src="assets/screens/yt-study.png" width="160" /> | <img src="assets/screens/inbox.png" width="160" /> | <img src="assets/screens/after-focus.png" width="160" /> |

---

## Rebuild on Your System

### Prerequisites
- **JDK 17 or JDK 21** (with `JAVA_HOME` configured)
- **Android SDK** (`compileSdk = 35`, `minSdk = 24`)

### Build & Run Tests
```bash
git clone https://github.com/jakemusicartist-stack/Regain.git
cd Regain/focus-android

# Run all unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build shrunk & R8-optimized release APK (configure your own signing keystore)
./gradlew assembleRelease

# Install onto a connected Android phone via USB debugging
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## About the Developer

**Shivam Kumar** — Grade 11 student (2026) building useful, fast, distraction-free apps and offline-first Android software.  
GitHub: [github.com/jakemusicartist-stack](https://github.com/jakemusicartist-stack/)
