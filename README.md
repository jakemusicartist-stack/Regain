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

- **Blocks Only During Study:** Shorts, Reels, YouTube Study Mode, and app blocks enforce during active Focus sessions or Scheduled Study Routines—your phone works freely off-duty (unless an app hits an optional daily limit such as `10m Fun Limit`).
- **YouTube Study Mode:** Allow only study channels; other playback and Shorts stay blocked during focus sessions, with `"Add as Study Channel"` gated by typing `"I am studying"`.
- **Universal Browser & Search Protection:** Dynamically inspects installed browsers (`PackageManager` `ACTION_VIEW` discovery) for blocked domains, adult sites, and search queries, plus an optional Focus-only Study Allowlist mode.
- **Pomodoro, Stopwatch & Ambient Sound:** Synthesized offline Brown Noise, Rain, and Soft Pulse with a draggable floating `REGAIN` timer chip (`SYSTEM_ALERT_WINDOW`).
- **Quiet Notification Batching:** Captures non-essential pings during active Focus into `Blocks -> Inbox` while sparing phone calls and alarms.
- **Strict Lock & Scheduled Routines:** Optional 10-second continuous hold-to-exit safeguard, custom study routines with exact `AlarmManager` scheduling, and 3 Glance home-screen widgets.
- **Local Backups & One UI Survival Guide:** Export/import your entire setup locally via JSON or SQLite, with a quick App Info launcher for Samsung One UI / Xiaomi MIUI / Oppo ColorOS background settings.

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
