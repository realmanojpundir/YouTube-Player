# 🔴 YouTube Pro

<div align="center">

<img src="Git_Banner.jpg" alt="YouTube Pro Banner" width="100%" />

### **A Fast, Private, and Feature-Rich YouTube Client for Android featuring Pro DJ Studio**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-purple.svg)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20%28API%2026%2B%29-green.svg)](https://developer.android.com)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-brightgreen.svg)](https://developer.android.com/jetpack/compose)
[![Latest Release](https://img.shields.io/badge/Release-v1.5.1-orange.svg)](https://github.com/realmanojpundir/YouTube-Player/releases/tag/v1.5.1)

**No Ads · No Tracking · No Data Collection · No Google Account Required**

[📥 Download Latest APK (v1.5.2)](https://github.com/realmanojpundir/YouTube-Player/releases/tag/v1.5.2) • [✨ Features](#-key-features) • [🎧 Pro DJ Studio](#-pro-dj-studio) • [🛠️ Tech Stack](#%EF%B8%8F-technology-stack) • [📜 License](#-license)

</div>

---

## 👨‍💻 Developer & Author

**Manoj Pundir** — [@realmanojpundir](https://github.com/realmanojpundir)

---

## ✨ Key Features

### 🎬 Advanced Video & Audio Player
* **Fluid Glassmorphic UI:** Modern Material Design 3 full-screen experience with glassmorphic top and bottom action bars.
* **Background Playback & PiP:** Keep audio playing seamlessly with background service controls, Lock Screen media notification, and Picture-in-Picture (PiP) window.
* **Intuitive Gesture Controls:**
  * **Vertical Swipe:** Left side for Brightness level, Right side for Volume control with real-time HUD overlays.
  * **Double Tap:** Fast forward / rewind by 10 seconds with animated feedback.
  * **Pinch to Zoom:** Instantly cycle aspect ratios (Fit, Crop, Stretch, Fill).
* **High Resolution & Frame Rates:** Stream in 4K, 1440p, 1080p60, 720p, and audio-only modes.
* **Persistent Progress Bar:** Integrated chapter markers, SponsorBlock segment highlights, A-B Loop markers, and scrub time preview badge.
* **Multi-Language Subtitles:** Closed Captioning (CC) support with customizable font, size, and background opacity.
* **Stats for Nerds Overlay:** Live technical overlay displaying current resolution, frame rate, audio/video codecs, and playback bitrate.

---

### 🎧 Pro DJ Studio (v1.5.1 + Upgrade)
Turn YouTube into a full-fledged DJ performance deck!
* **Dual Virtual Turntables (Deck 1 & Deck 2):** Simultaneous playback control, real-time vinyl rotation animations, BPM counter, pitch bend, and cue controls.
* **🤖 AI Automix & Auto-Crossfade Engine:**
  * **Smart Transition (`Automix ON`):** Detects when a track reaches ~10s remaining and performs an automatic, equal-power S-curve crossfade to the opposite deck.
  * **Instant Auto-Fade (`⚡ Auto-Fade`):** Dedicated button for instant 6-second smooth crossfade transitions between decks on demand.
* **📱 3-Page Horizontal Swipe Interface:**
  * **Page 0 (Search & Library):** Search YouTube songs/videos with infinite scrolling and one-tap queue buttons (`+ D1` / `+ D2`).
  * **Page 1 (Main DJ Decks):** Side-by-side Deck 1 & Deck 2 track queues for instant reordering and deck transfers.
  * **Page 2 (Audio FX & Presets):** Built-in EQ presets, trending audio transformations, and Sound FX Sampler grid.
* **🚦 Real-Time 4-Beat LED Pulse Counter (`[1] [2] [3] [4]`):** Rhythmic glowing LED indicators synchronized to sub-bass kick drums.
* **📊 Dynamic DJ Beat-Grid Overlay & Waveform Spectrum:** Live visual spectrum bars with vertical beat-grid lines and transient peak lights.
* **🎛️ Sound FX Sampler Grid:** Trigger preset FX (Siren, Airhorn, Scratch, Drop, Applause) or upload custom `.mp3` / `.wav` samples with master FX volume control.

---

### 🎛️ Audio FX & DSP Sound Studio
* **15-Band Graphic Equalizer:** Precise frequency band adjustment with one-tap presets (*Bass Boost, Vocal Cut, Bass Kill, Club Mix, Treble Boost, Flat*).
* **3D Spatializer & Surround Sound:** Immersion engine with 3D Spatial Audio and Loudness Enhancer.
* **Environmental Reverb:** Realistic acoustic simulation (*Room, Studio, Hall, Stadium*).
* **Trending Audio Transformations:**
  * **Slowed + Reverb:** Creates atmospheric, slowed-down music tracks.
  * **Nightcore:** Speed up tempo and pitch shift.
  * **8D Audio:** Real-time 360-degree binaural panning.
  * **Lo-Fi & Echo/Delay FX:** Dynamic audio filtering and echo delay loops.

---

### 🤖 AI Content Detector
* **Smart Metadata Analysis:** High-precision AI detector identifying AI-generated music, covers, videos, and channels by analyzing tags, titles, and descriptions.
* **Visual Indicator Badge:** Displays an AI badge on detected videos to help filter synthetic content.

---

### 📥 High-Speed Multi-Threaded Downloader
* **Interleaved Media Muxing:** Native client-side muxing of separate high-res video and audio streams into unified MP4/WEBM files.
* **High Quality Audio Extraction:** Download audio in high-bitrate **MP3** and **M4A** formats.
* **🎵 Smart Audio ID3 Metadata Tagger:** Automatically embeds track Title, Artist, Album name, Year, and high-resolution Cover Art directly into MP3/M4A files for third-party music players.
* **Download Manager:** Track speed, pause/resume downloads, retry failed chunks, and manage downloaded files offline.

---

### 🛡️ Privacy & Personalization
* **No Google Account Required:** Subscribe to channels, build playlists, and track watch history locally without logging into Google.
* **Incognito Mode:** One-tap toggle for private browsing without recording watch history or modifying recommendations.
* **Data Backup & Import:** Import and export subscriptions and watch history via Google Takeout or JSON backups.

---

## 🛠️ Technology Stack

| Layer | Technology | Purpose / Description |
| :--- | :--- | :--- |
| **Architecture** | MVVM + Clean Architecture | Strict separation of Data, Domain, and Presentation layers |
| **UI Framework** | Jetpack Compose + Material 3 | Declarative UI with dynamic Material You theming |
| **Media Player** | AndroidX Media3 (ExoPlayer) | High-performance audio and video playback engine |
| **Audio DSP** | Android AudioFX & Visualizer | 15-band EQ, Environmental Reverb, FFT Sub-Bass Analysis |
| **Network & Parsing** | NewPipe Extractor + OkHttp | Stream extraction and network operations |
| **Local Storage** | Room Database + DataStore | Persistent storage for history, playlists, and settings |
| **Audio Tagging** | Jaudiotagger | Direct ID3v2 tag writing for MP3 / M4A metadata |
| **Dependency Injection** | Google Hilt (Dagger) | Centralized DI binding across modules |
| **Background Processing**| WorkManager | Reliable download worker tasks and media processing |
| **Image Loading** | Coil 3 | Efficient asynchronous image loading and caching |

---

## 🚀 Getting Started & Installation

### Prerequisites
* Android 8.0 (API Level 26) or higher.
* Android Studio Ladybug (2024.2.1+) or newer for building from source.

### Building from Source

```bash
# 1. Clone the repository
git clone https://github.com/realmanojpundir/YouTube-Player.git

# 2. Navigate to the project directory
cd YouTube-Player

# 3. Build Debug APK using Gradle
./gradlew :app:assembleDebug
```

The output APK will be located at `app/build/outputs/apk/debug/app-debug.apk`.

---

## 📂 Project Structure

```
YouTube-Player/
├── app/src/main/java/com/realmanojpundir/youtubepro/
│   ├── data/             # Local database (Room), Network extractors, Repositories
│   ├── di/               # Hilt Dependency Injection modules
│   ├── domain/           # Use cases, Data models, Repository interfaces
│   ├── services/         # Background Download and Playback services
│   ├── ui/
│   │   ├── components/   # Reusable Compose UI widgets, Bottom bars, Progress bars
│   │   ├── navigation/   # Jetpack Navigation graph & destinations
│   │   ├── screens/      # Feature screens (Home, Player, DJ Studio, Search, Library)
│   │   └── theme/        # Material 3 Color schemes, Typography, Shapes
│   └── utils/            # Helper utilities, Video formatters, Audio tagger
└── build.gradle.kts      # Project build configuration & Version Catalogs
```

---

## 🙏 Acknowledgements

YouTube Pro is built with love and gratitude to the open-source community:
* [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) — Powerful media extraction library.
* [LibreTube](https://github.com/libre-tube/LibreTube) & [PipePipe](https://github.com/InfinityLoop1308/PipePipe) — Open-source inspiration.

---

## 📜 License & Disclaimer

> [!WARNING]
> **Notice:** YouTube Pro is an independent project intended for educational and personal research purposes. Distributing this app on commercial app platforms (such as Google Play Store) may conflict with third-party terms of service.

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See the [LICENSE](LICENSE) file for details.

---

<div align="center">

### ⭐ If you find YouTube Pro useful, please star this repository on GitHub!

Developed with ❤️ by **[Manoj Pundir](https://github.com/realmanojpundir)**

</div>
