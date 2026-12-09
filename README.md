<div align="center">

# 🌙 Emi Widgets 
   
</div>


<div align="center">

# Android Home Screen Widget Suite
   
</div>


  
<div align="center">

![Android](https://img.shields.io/badge/Platform-Android_8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![SDK](https://img.shields.io/badge/Compile_SDK-35-0F1724?style=for-the-badge)
![Version](https://img.shields.io/badge/Version-1.0.0_Final-1677FF?style=for-the-badge)
![Build](https://img.shields.io/badge/CI-GitHub_Actions-2088FF?style=for-the-badge&logo=github-actions&logoColor=white)

**A sleek, battery-efficient, Bento-inspired Dark Minimal widget collection for Android.**

</div>

---
<div align="center">
  
  <img src="https://github.com/White-Wolf-dv/Emi-Widget/blob/main/Emi.png" alt="Emi" width="500" />
  
</div>

## 📖 Overview

**Emi** is a lightweight, native Android widget application designed around a modern **Dark Minimal / Bento UI** aesthetic. Built exclusively with native Android `AppWidgetProvider` and `RemoteViews` APIs, Emi delivers smooth, hardware-accelerated rendering, real-time system state monitoring, and one-tap quick controls without draining battery life.

---

## ✨ Key Features & Widgets

Emi includes **4 bespoke home screen widgets**, each engineered for clarity, responsiveness, and zero-bloat performance:

### 1. 🎛️ Emi Dashboard (`4×2`)
* **Zero-Overhead Digital Clock:** Powered by native `TextClock` for instant, battery-free minute updates. Tapping the clock opens the system Clock & Alarms app.
* **Smart Battery & Charging Indicator:** Displays current battery percentage, estimated time remaining (or time until full charge), and a dynamic battery icon that illuminates with a **glowing emerald lightning badge** when plugged in.
* **One-Tap Quick Toggles:**
  * **Bluetooth:** Direct one-tap toggle without opening system settings.
  * **Silent Mode:** Instant one-tap switch between Normal and Silent ringer modes, synchronized with hardware volume buttons.
  * **Wi-Fi & Mobile Data:** Live connection status indicators (`Connected`, `On`, `Off`) with instant access to system connectivity panels.

### 2. 🎵 Emi Music Player (`4×2`)
* **Dedicated Media App Lock:** Choose a specific preferred music player (e.g., *Spotify*, *YouTube Music*, *Samsung Music*, etc.) inside the Emi companion app so the widget stays locked to your music—even when videos play in Telegram, Instagram, or browsers.
* **Rich Live Metadata:** Displays rounded-corner album artwork, track title, artist name, playback progress bar, and elapsed/total duration.
* **Full Playback Controls:** Responsive Play/Pause, Next, and Previous buttons with direct app launch when tapping the album art.

### 3. 🕰️ Emi Clock & Dual Calendar (`4×2`)
* **Hardware-Rendered Analog Clock:** Uses native Android `AnalogClock` with a custom dark dial and signature cobalt-blue sweep second hand for near-zero battery consumption.
* **Gregorian & Persian (Solar Hijri) Calendar:** Displays the day of the week, Gregorian date (`Apr 26`), and native Persian calendar date (`1404/02/06`) powered by `android.icu.util` with zero third-party date libraries. Tapping opens the default Calendar app.

### 4. 📈 Emi Battery Wave (`4×2`)
* **Dynamic Cubic-Bezier Wave Chart:** Custom `Canvas`-rendered smooth gradient wave that dynamically **ascends upward while charging** and **descends downward while discharging**.
* **Adaptive Health Color Coding:** Automatically shifts wave colors based on battery thresholds (Emerald Green for normal/charging, Amber below 30%, Crimson below 15%) alongside 4 compact quick-toggle icons.

---
<div align="center">
  
  <img src="https://github.com/White-Wolf-dv/White-Wolf-dv/blob/main/Gif/127.gif" alt="preview" width="500" />
  
</div>

## 🎨 Design System & Tokens

Emi uses a unified color palette and geometry system across all widgets and the companion configuration app:

| UI Element | Hex / Value | Description |
| :--- | :--- | :--- |
| **Widget Card Surface** | `#0F1724` (`92%` opacity) | Deep midnight navy with `26dp` corner radius & subtle `1dp` border |
| **Active Toggle / Accent** | `#1677FF` | Vibrant cobalt blue (`14dp–16dp` rounded square) |
| **Inactive Toggle Surface** | `#323B4B` | Muted slate gray for low-glare contrast |
| **Charging / Healthy Wave** | `#30D158` → `#0E4D28` | Vertical emerald green gradient |
| **Primary Typography** | `#F8FAFC` | Crisp off-white for clocks, percentages, and titles |
| **Secondary Typography** | `#94A3B8` | Cool slate gray for dates, artists, and time estimates |
| **Divider Stroke** | `#1E293B` | `1dp` structural separator |

---

## 🏗️ Project Architecture & Structure

```text
Emi/
├── .github/
│   └── workflows/
│       └── build-apk.yml                        # Automated CI/CD APK build workflow
├── app/
│   ├── build.gradle.kts                         # App module config (Kotlin, WorkManager, SDK 35)
│   └── src/main/
│       ├── AndroidManifest.xml                  # Receivers, permissions & widget metadata
│       ├── java/com/emi/widgets/
│       │   ├── MainActivity.kt                  # Companion setup, permissions & app picker UI
│       │   ├── AnalogCalendarWidgetProvider.kt  # Analog clock + Gregorian/Persian calendar
│       │   ├── DigitalClockControlsWidgetProvider.kt # Digital clock, battery & quick toggles
│       │   ├── BatteryWaveWidgetProvider.kt     # Dynamic charging/discharging Bezier graph
│       │   ├── MusicPlayerWidgetProvider.kt     # Media session UI & playback controller
│       │   ├── MediaNotificationListenerService.kt # Real-time active media session listener
│       │   ├── QuickToggleReceiver.kt           # Direct Bluetooth & Silent mode state handler
│       │   ├── SystemStatusHelper.kt            # Battery stats, Canvas wave drawing & ICU dates
│       │   ├── BatterySampleWorker.kt           # Periodic 15-min WorkManager battery logger
│       │   └── MusicPrefsHelper.kt              # Preferred music player persistence
│       └── res/
│           ├── drawable/                        # Vector icons, clock hands, dials & card shapes
│           ├── layout/                          # XML RemoteViews layouts & companion UI
│           ├── values/                          # Design tokens (colors, strings, themes)
│           └── xml/                             # AppWidgetProvider metadata & sizing rules
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

---

## 🛠️ Tech Stack & Under the Hood

* **Language:** Kotlin 1.9+
* **Widget Framework:** Native `AppWidgetProvider` & `RemoteViews` (chosen over Jetpack Glance for native `AnalogClock` second-hand support and custom `Canvas` Bezier rendering).
* **Custom Graphics:** Offscreen `Bitmap` + `Canvas` rendering with `LinearGradient` shaders and Cubic Bezier paths for smooth wave curves.
* **Background Processing:**
  * `WorkManager` (`PeriodicWorkRequest`) for lightweight 15-minute battery history sampling.
  * System `BroadcastReceiver` listening to `ACTION_POWER_CONNECTED`, `ACTION_POWER_DISCONNECTED`, `BATTERY_CHANGED`, `RINGER_MODE_CHANGED`, `BLUETOOTH_STATE_CHANGED`, and `DATE_CHANGED`.
* **Media Integration:** `MediaSessionManager` paired with `NotificationListenerService` for real-time track metadata and transport controls.
* **Localization & Calendars:** Built-in `android.icu.util.Calendar` (`@calendar=persian`) requiring zero external dependencies.

---

<div align="center">
  
  <img src="https://github.com/White-Wolf-dv/White-Wolf-dv/blob/main/Gif/59.gif" alt="preview" width="500" />
  
</div>

## 🚀 Building the APK

### Option 1: Automated Build via GitHub Actions (Recommended)
This repository includes a pre-configured workflow at `.github/workflows/build-apk.yml`:
1. Push the contents of the `Emi/` directory to the root of your GitHub repository.
2. Navigate to the **Actions** tab in your repository and select **Build Emi Final APK**.
3. Once the workflow completes, download **`Emi-v1.0.0-Final-APK`** from the **Artifacts** section at the bottom of the run summary.

### Option 2: Local Command-Line Build
Ensure you have **JDK 17**, **Android SDK (API 35)**, and **Gradle 8.9+** configured:
```bash
# Set ANDROID_HOME or create local.properties with sdk.dir=/path/to/Android/Sdk
gradle assembleDebug
```
The compiled APK will be generated at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## ⚙️ Initial Setup & Permissions

After installing **Emi** on your device, open the companion app once to complete setup:

1. **Add Widgets:** Tap any of the **Add to Home Screen** buttons inside Emi (or long-press your launcher's home screen → *Widgets* → *Emi*).
2. **Notification Access:** Grant *Notification Listener* permission so the Music Player widget can read track info, album art, and control playback.
3. **Do Not Disturb Access:** Grant *Do Not Disturb* policy access to enable instant one-tap **Silent Mode** toggling directly from the widgets.
4. **Bluetooth Permission:** Allow nearby devices/Bluetooth permission for one-tap Bluetooth toggling without opening Settings.
5. **Select Music App:** Tap **Select Music App** to lock the Music Player widget to your preferred audio player.

---

## 📋 Requirements

* **Minimum OS:** Android 8.0 Oreo (API Level 26)
* **Target / Compile SDK:** Android 15 (API Level 35)
* **Build Toolchain:** JDK 17 / Gradle 8.9 / Android Gradle Plugin 8.7

---

## 📄 License

This project is licensed under the **PolyForm Noncommercial License 1.0.0**, with additional attribution requirements.

- Free for personal and non-commercial use.
- Modification and redistribution are permitted for non-commercial purposes.
- Commercial use, sale, or monetization is prohibited without prior written permission from the original author.
- Proper credit to the original author must be preserved in any project using this software or any part of it.

**Original Author:** White-Wolf-dv

**Original Repository:** [[Emi]](https://github.com/White-Wolf-dv/Emi-Widget)

See the [LICENSE](./LICENSE) file for the complete license terms and additional attribution requirements.

© 2026 White-Wolf-dv. All rights reserved.
