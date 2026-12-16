<div align="center">

<img src="app/src/main/res/drawable/monotube_black_logo_1797408432859.jpg" alt="Monotube Black Obsidian Prism Logo" width="128" style="border-radius: 24px;" />

# Monotube

**A fast, private, ad-free & tracker-free open-source YouTube client for Android.**

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-090A0C?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4%20%2B%20Compose-18181B?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Privacy](https://img.shields.io/badge/Trackers%20%26%20Ads-Zero%20(0%25)-10B981?style=for-the-badge)](https://github.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-2563EB?style=for-the-badge)](#license)

*Built on the PipePipe extraction engine with Piped & Invidious fallback support, Media3 background playback, SponsorBlock, Danmaku overlays, and a crisp Material 3 interface.*

</div>

---

## 📖 About Monotube

**Monotube** replaces bloated, ad-heavy video apps with a sleek, distraction-free Android experience built for speed, battery life, and complete digital privacy.

Unlike mainstream clients that lock background play behind paywalls, flood feeds with algorithmic noise, and harvest behavioral telemetry, Monotube runs **100% locally on your device** with **no Google sign-in required**. Every subscription, folder group, playlist, custom feed, and playback setting stays strictly under your control.

### 🎨 The Monotube Identity & Logo
Monotube features a custom **Obsidian Black Sculptural Prism `M` Monogram** — matte obsidian geometry accented by sharp metallic silver-white bevels. It represents minimalism, privacy, and crisp clarity, standing completely apart from traditional red play-button clones on both your home screen and in-app header.

---

## 🛡️ Why Switch to Monotube? (No Hidden Trackers or Ads)

| Comparison | Standard YouTube App | **Monotube** |
| :--- | :--- | :--- |
| **Video & Banner Ads** | Pre-roll, mid-roll & feed ads | **0% — Completely Ad-Free** |
| **Hidden Trackers & Telemetry** | Extensive analytics & fingerprinting | **Zero trackers, zero analytics SDKs** |
| **Account / Sign-In** | Required for full features | **No account or login needed** |
| **Background Play & PiP** | Locked behind paid subscription | **Free & built-in (Media3 FGS + PiP)** |
| **Sponsor Segments** | Manual skipping | **Built-in SponsorBlock auto-skip** |
| **Data Ownership** | Stored on remote ad servers | **100% local Room + JSON backup** |
| **Region Switching** | Requires VPN | **Instant built-in Region Spoofing** |

### 🔒 Privacy Architecture Guarantee
- **Zero Ad & Analytics SDKs:** No advertising frameworks, no crash-reporting beacons, and no hidden telemetry endpoints.
- **Minimal Permissions Only:** Uses only `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, and `POST_NOTIFICATIONS` for background audio controls.
- **Local-First Persistence:** Subscriptions, custom feeds, folder groups, playlists, and watch history are stored strictly on-device via Room SQLite and Jetpack DataStore — with instant JSON export/import whenever you want to back up or migrate.
- **No APK Dependency Telemetry:** `dependenciesInfo` is explicitly disabled in APK packaging (`includeInApk = false`).

---

## ✨ Full Features of Monotube

### 🚀 Fast Multi-Engine Extraction & Resilient Playback
- **PipePipe Direct Engine + Multi-Instance Fallback:** Powered by `PipePipeExtractor` for fast direct streams with instant switching and latency testing across **Piped**, **Invidious**, and custom user-added instance URLs.
- **Watch Without Sign-In:** Stream videos, live broadcasts, podcasts, music, and channels directly without logging into any Google account or hitting sign-in walls.
- **Persistent Mini Player & Instant Navigation:** Keep playback alive seamlessly while browsing Home, Search, Channels, Subscriptions, and Library with smooth animated transitions and lag-free progress scrubbing.

### 🎧 Background Audio, Overlay & Battery Saver
- **Background Playback Service:** Continue listening with full lock-screen & notification media controls (`Media3 MediaSessionService`) when switching apps or turning off your screen.
- **Audio-Only Battery Saver Mode:** Disable video track decoding to stream audio only — ideal for podcasts, lectures, and music while saving mobile data and battery.
- **Floating Overlay & Picture-in-Picture (PiP):** Auto-enter system PiP or toggle an interactive draggable in-app floating mini player.
- **Sleep Timer:** Set an automatic countdown timer to pause playback before bed.

### 🎛️ Advanced Queue, Loop Modes & Shorts Control
- **Custom Play & Loop Modes:** Switch freely between `Normal`, `Loop Video`, `Loop Queue`, `Shuffle Queue`, and `Audio Loop`.
- **Ephemeral Playback Queue:** Add videos to your playback queue to play next or later without cluttering permanent playlists.
- **Dedicated Shorts Vertical Swipe Player:** Smooth TikTok/Shorts-style vertical pager for short-form clips.
- **Hide Shorts & Storage Cleaner:** One-tap toggle to hide YouTube Shorts across feeds and purge cached Shorts/thumbnail data to save device storage.

### 💬 Interactive Watch Experience & SponsorBlock
- **Danmaku / Live Comment Overlay:** Bilibili-style scrolling comments floating over video playback with adjustable opacity, scroll speed, and live comment composer.
- **Ambient Mode:** Soft dynamic color glow behind the watch player matching the active video artwork.
- **Built-In SponsorBlock:** Automatically skip or show manual skip buttons for **Sponsor**, **Self-Promo**, **Subscribe / Interaction**, **Intro**, **Outro**, **Preview/Recap**, and **Filler** segments.
- **Universal Text Selection & Copy:** Long-press or tap quick-copy buttons to copy video titles, descriptions, links, channel info, and comments anywhere in the app.

### 🌍 Discovery, Subscriptions & Focus Controls
- **Region Spoofing (No VPN Required):** Switch feeds, trending videos, Shorts, and search results across 14+ country presets (`US`, `GB`, `JP`, `KR`, `DE`, `FR`, `BR`, `IN`, `ID`, `TW`, `CA`, `AU`, `ES`, `TR`).
- **Custom Feeds:** Create personalized curated feeds pinned to your Home filter strip.
- **Smart Subscription Management:** Sort subscribed channels by **Latest Upload**, **Oldest Upload**, or **Name A–Z**, filter **Inactive Channels**, and organize channels into color-coded **Folder Groups**.
- **Distraction-Free Toggles:** Independently hide Shorts, comments, related videos, view/like counts, or the Explore tab, and pause local watch history anytime.

### 🎨 Modern Themes, Typography & UI Scaling
- **7 Curated Theme Palettes:** *Cinema Dark*, *Pure Black OLED*, *Midnight Indigo*, *Forest Moss*, *Warm Cream*, *Crisp Light*, and *Follow System* (plus Material 3 Wallpaper Dynamic Color on Android 12+).
- **Full Custom Accent Picker:** Choose from curated swatches or fine-tune any custom accent color with a 360° HSV hue slider.
- **Modern Typography & UI Scale:** Styled with **Plus Jakarta Sans**, **Inter**, and **JetBrains Mono**, plus a real-time **85%–120% UI Scale** slider.

---

## 📥 Quick Download & Installation

### Option 1: Direct Download from GitHub Releases
1. Open the **[Releases](../../releases/latest)** page on this repository.
2. Under **Assets**, tap the latest APK file (e.g., `Monotube-v1.0.apk`).
3. Wait for the download to finish, then tap the APK notification or open it from your **Downloads** folder.

### Option 2: Enable "Install Unknown Apps" on Android
If Android prompts for permission when installing an APK outside the Play Store:
1. Tap **Settings** on the prompt (or open **Android Settings → Apps → Special app access → Install unknown apps**).
2. Select the browser or file manager you used to download the APK (e.g., Chrome, Firefox, or Files).
3. Toggle **Allow from this source** to **On**.
4. Return and tap **Install** to finish installing **Monotube**.

---

## 🛠️ Tech Stack & Requirements

| Component | Specification |
| :--- | :--- |
| **Minimum Android Version** | Android 7.0 Nougat (`minSdk = 24`) |
| **Target & Compile SDK** | Android 16 (`compileSdk = 36` / `targetSdk = 36`) |
| **Language** | Kotlin `2.4.21` |
| **UI Framework** | Jetpack Compose + Material Design 3 |
| **Media Engine** | AndroidX Media3 (`ExoPlayer`, `HLS`, `DASH`, `MediaSession`) |
| **Extraction Engine** | PipePipeExtractor (`main-SNAPSHOT`) + Piped & Invidious REST APIs |
| **Local Storage** | Room Database (`2.7.0` with KSP) + Jetpack DataStore Preferences |
| **Networking & Serialization** | Retrofit, OkHttp, Moshi (`codegen`), Kotlinx Serialization JSON |
| **Image Loading** | Coil Compose |
| **Build Toolchain** | AGP `9.1.1` · Gradle `9.3.1` · Java `17` (Temurin) |

### Building Locally
```bash
# Clone the repository
git clone <repository-url>
cd Monotube

# Build the debug APK
./gradlew :app:assembleDebug
```

---

## 📄 License

This project is open-source software licensed under the **MIT License**.

```text
MIT License — Free to use, inspect, modify, and distribute with attribution.
Zero ads, zero trackers, 100% open source.
```
