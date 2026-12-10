# YouTube Pro

### A fast, private, and feature-rich YouTube client for Android with Pro DJ Studio

**No ads · No tracking · No data collection**

---

## 👨‍💻 Developer

**Manoj Pundir** ([@realmanojpundir](https://github.com/realmanojpundir))

---

## 📥 Download & Releases

Download the APK file for app release:

* 🚀 **[Download Latest Release APK (v1.4.8)](https://github.com/realmanojpundir/YouTube-Player/releases/tag/v1.4.8)**

---

# 🚀 YouTube Pro v1.4.8 Release Notes

A fast, private, and feature-rich YouTube client for Android. No ads, no tracking, no data collection.

---

### 🎧 What's New in v1.4.8 (Pro DJ Studio Upgrade)

#### 🤖 AI Automix & Auto-Crossfade Mode
* **Automatic Track Transition (`🤖 Automix ON/OFF`):** Smart DJ transition engine that automatically detects when a playing track is ending (~10s remaining) and executes a smooth 8-second S-curve crossfade transition to the other deck, automatically managing playback and queue progression.
* **Instant Auto-Fade Button (`⚡ Auto-Fade`):** Dedicated manual button to instantly trigger a smooth 6-second S-curve crossfade between Deck 1 and Deck 2 without abrupt volume drops or clipping.
* **Equal-Power Cosine Interpolation:** Smooth mathematical S-curve crossfader interpolation (`(1 - cos(t * PI)) / 2`) ensuring constant audio energy during deck transitions.

#### 📱 3-Page Seamless Horizontal Swipe Layout
* **Page 0 (Swipe Right from Queues):** **Main Track Playlist & Search** with Infinite Scroll (YouTube-style continuous auto-loading of search results as you scroll down) and quick `+ D1` / `+ D2` queue addition buttons.
* **Page 1 (Default Initial Mode):** Side-by-side **Deck 1 Queue & Deck 2 Queue** track lists for instant track queuing, reordering, and deck transfer.
* **Page 2 (Swipe Left from Queues):** Clean **Presets & Sound FX** interface featuring:
  * **EQ Presets:** *Flat, Bass Boost, Vocal Cut, Bass Kill, Club Mix, Treble Boost*.
  * **Trending Audio Presets:** *Flanger / Phaser, Slowed + Reverb, Nightcore, Lo-Fi, 8D Audio, Echo Effect, Delay, Reverb*.
  * **Real-Time FX Volume Slider & Upload Button:** Dedicated volume slider for FX audio and quick file picker to add custom `.mp3` / `.wav` FX.
  * **Custom FX Sampler Grid:** 4-column fixed-width grid layout for triggering custom uploaded sound effects with quick delete buttons.

#### 🚦 Real-Time 4-Beat LED Pulse Counter (`[1] [2] [3] [4]`)
* **Live Rhythmic Beat Pulse:** 4-LED Beat Counter for each deck flashing in exact `1` ➔ `2` ➔ `3` ➔ `4` rhythm in real-time with track position and BPM.
* **Optical Centering & Accent Glow:** Perfectly centered numbers inside glowing accent LED boxes (Green for Deck 1, Blue for Deck 2) with `includeFontPadding = false`.

#### 📊 Dynamic DJ Beat-Grid Overlay & Waveform Spectrum
* **Beat-Grid Lines:** Vertical beat-grid lines (major 4-beat lines & minor beat lines) overlaying the waveform spectrum for precise visual beat-drop tracking.
* **Transient Peak Light Glow:** High beat peak light glow intensity on spectrum bars pulsing in real-time with sub-bass drum kicks.

#### 🎛️ Max Space UI/UX Optimization
* **Ultra-Sleek 30dp Header Bar:** Replaced bulky TopAppBar with a minimal centered title header ("YouTube DJ Studio" + `GraphicEq` icon), removing back arrow & extra buttons to maximize vertical screen space.
* **Fixed Master Volume & Crossfader:** Master volume slider, mute toggle, pilot LED VU meter, and crossfader slider permanently fixed directly below the dual decks (`top = 0.dp` margin under header).

---

## Features

* **Pro YouTube DJ Studio:** Dual virtual turntables, 3-page swipe layout, AI Automix & Auto-Crossfade mode, 4-beat LED pulse counter, Beat-Grid waveform spectrum, BPM Sync, 4-beat Jump, Sound Color Filter (HPF/LPF), Sound FX Pads Grid, and 100% Offline Pre-Caching.
* **15-Band Equalizer & Audio DSP:** Custom 15-band equalizer, Environmental Reverb, 3D Surround, Loudness Normalizer, and Voice Enhancer.
* **Trending Audio Transformations:** Slowed + Reverb, Nightcore, Lo-Fi, and 8D Audio modes.
* **Deep Links & Share Integration:** Open YouTube links directly or share videos from other apps to play in YouTube Pro.
* **Fluid Glass UI:** A modern, dynamic, and smooth full-screen browsing experience.
* **Background Playback:** Continue listening with full media controls.
* **Picture-in-Picture:** Watch videos while using other apps.
* **MP4 Video & MP3 Audio Downloads:** Download high-quality videos in **MP4** format and audio in **MP3 / M4A** formats for offline listening.
* **Comments and Replies:** Browse comments and view replies.
* **Multi-language Subtitles:** Watch content with subtitle support.
* **Incognito Mode:** Browse without affecting personalized recommendations.
* **Gesture Controls:** Control brightness, volume, and playback with gestures.
* **Subscription Management:** Subscribe to and manage channels without a Google account.
* **Privacy First:** No ads, tracking, or data collection.

---

## Technology Stack

| Category                 | Technology         | Description                                    |
| ------------------------ | ------------------ | ---------------------------------------------- |
| **Architecture**         | MVVM + Clean       | Domain, Data, UI separation with Repository    |
| **UI**                   | Jetpack Compose    | Material Design 3, dynamic theming & animations|
| **Audio & Pro DJ DSP**   | Android AudioFX    | Equalizer, EnvironmentalReverb, LoudnessEnhancer, Visualizer (FFT Sub-Bass Analysis) |
|                          | Media3 & Cache     | Media3 ExoPlayer, SimpleCache, CacheWriter     |
| **Media and Networking** | AndroidX Media3    | Video and audio playback                       |
|                          | Coil 3             | Image loading and caching                      |
|                          | NewPipeExtractor   | Stream and metadata extraction                 |
|                          | OkHttp             | HTTP networking                                |
| **Background and DI**    | Hilt (Dagger)      | Dependency injection                           |
|                          | WorkManager        | Reliable background tasks and downloads        |
| **Build Tools**          | KSP                | Kotlin Symbol Processing                       |
|                          | Version Catalogs   | Centralized dependency and version management  |

---

## Acknowledgements

YouTube Pro would not have been possible without the work of the open-source community.
Special thanks to:
* NewPipe
* NewPipe Extractor
* LibreTube
* PipePipe
* Flow

---

## Important Notice

> [!WARNING]
> Publishing this application on the Google Play Store may violate Google's policies and/or the platform's terms of service. Always review the applicable policies and terms before distributing the application.

---

## License and Code Usage

YouTube Pro is licensed under the **GNU General Public License v3.0 (GPL-3.0)**.

You are free to:

* Use the source code.
* Study how the application works.
* Modify the source code.
* Fork the project.
* Redistribute copies of the project.

For the complete license terms, see the [LICENSE](LICENSE) file.

---

### If you enjoy YouTube Pro, consider giving the project a star ⭐

It helps more people discover the project and supports its continued development.
