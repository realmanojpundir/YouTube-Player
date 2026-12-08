# YouTube Pro

### A fast, private, and feature-rich YouTube client for Android

**No ads · No tracking · No data collection**

---

## 👨‍💻 Developer

**Manoj Pundir** ([@realmanojpundir](https://github.com/realmanojpundir))

---

## 📥 Download & Releases

Download the APK file for app release:

* 🚀 **[Download Latest Release APK](https://github.com/realmanojpundir/YouTube-Player/releases/tag/v1.4.6)**

---

## 🚀 Latest Updates

### 🎚️ Advanced Audio DSP & 15-Band Equalizer
* **Custom 15-Band Equalizer:** Live frequency sliders (-12 dB to +12 dB) from 31 Hz to 16 kHz with precision millibel (mB) DSP interpolation and a one-tap Reset button.
* **Equalizer Presets:** 10 built-in audio presets (*Normal, Classical, Pop, Rock, Jazz, Hip-Hop, Bass Boost, Treble Boost, Vocal Boost, Folk*) plus Custom 15-band EQ.
* **Environmental Reverb & 3D Spatializer:** Hardware-driven Environmental Reverb (*Room, Tile Room, Studio, Concert Hall, Cathedral, Stadium, Tunnel*) combined with 3D Spatial Virtualizer.
* **Trending Audio Presets:** One-tap audio transformations including *Slowed + Reverb*, *Nightcore*, *Lo-Fi*, and *8D Audio*.
* **Loudness Normalizer (AGC):** Automatic gain control to balance volume levels across quiet and loud videos.
* **Voice / Dialogue Enhancer:** Speech clarity filter isolating vocal frequencies for clear dialogue in podcasts and videos.
* **Mono Audio:** Combine stereo channels into a single mono stream for single-earbud listening.
* **Unified Player & Settings Audio Menu:** Access all audio settings and presets seamlessly from both the main Settings screen and the Video Player controls.

### 🔗 Deep Links & Share Sheet Integration
* **Open YouTube Links:** Tap any YouTube link (`youtube.com`, `youtu.be`, `shorts/`, `playlist?list=`) in WhatsApp, Browser, or other apps to open directly in YouTube Pro.
* **Share Sheet Target:** Share YouTube video links from any app via the Android Share sheet (`ACTION_SEND`) to play instantly in YouTube Pro.
* **Direct Developer & Release Links:** Direct access to GitHub Profile ([@realmanojpundir](https://github.com/realmanojpundir)) and Release pages in Settings.

### Playback & Audio
* **Audio-Only Mode:** Stream or play media in background without loading video streams.
* **Advanced Playback Controls:** Volume Boost, A-B Repeat loop, and interactive Video Chapters sheet.
* **Playback Enhancements:** Fixed audio track selection and playback mode switching issues.

### Downloads & Subtitles
* **Faster & Reliable MP4/MP3 Downloads:** Parallel chunked downloading for **MP4 video** and **MP3/M4A audio** files with higher speed and resilience.
* **Offline Subtitles:** Support for downloading subtitles for offline viewing with WebVTT sanitization.

### UI, Customization & Content Control
* **Category Chips:** Filter the home feed by Trending, Music, Gaming, News, and more.
* **Content Blocking:** Block specific videos and channels directly from the home screen.
* **PlayTube Engine Insights:** View statistics learned by the recommendation engine in Settings.
* **Visual Improvements:** Redesigned bottom navigation bar, new theme colors, and Repeat Mode controls in landscape mode.

### Localization & Performance
* **Multi-language Support:** Added Russian language support and language-independent import worker.
* **Performance:** General under-the-hood stability improvements and bug fixes.

---

## Features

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
* **Orientation Controls:** Easily switch between portrait and landscape modes.
* **Subscription Management:** Subscribe to and manage channels without a Google account.
* **Privacy First:** No ads, tracking, or data collection.

### Personalized Recommendations

YouTube Pro includes a lightweight recommendation system that learns from user activity to provide more relevant video suggestions.

Recommendation learning can be paused, and learned data can be cleared at any time from the app settings.

---

## Technology Stack

| Category                 | Technology         | Description                                    |
| ------------------------ | ------------------ | ---------------------------------------------- |
| **Architecture**         | MVVM               | Model-View-ViewModel architecture              |
|                          | Clean Architecture | Separation between Domain, Data, and UI layers |
|                          | Repository Pattern | Centralized data access and management         |
| **Kotlin and Reactive**  | Kotlin Coroutines  | Asynchronous and background operations         |
|                          | StateFlow          | Reactive UI state management                   |
| **UI**                   | Jetpack Compose    | Modern declarative Android UI                  |
|                          | Material Design 3  | Modern components and dynamic theming          |
|                          | Compose Animations | Smooth transitions and UI animations           |
| **Audio & DSP**          | Android AudioFX    | Equalizer, EnvironmentalReverb, LoudnessEnhancer |
|                          | Media3 Audio DSP   | Real-time pitch, speed, and audio processing   |
| **Storage**              | Room Database      | Local storage for user metadata                |
|                          | Jetpack DataStore  | User preferences and application settings      |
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

### If You Modify or Redistribute YouTube Pro

When distributing a modified or derivative version of YouTube Pro, you must comply with the GPL-3.0 license.

This includes:
* Keeping GPL-covered code under the GPL-3.0 license.
* Providing the corresponding source code when required by the license.
* Preserving applicable copyright and license notices.
* Making GPL-covered source code available to recipients under GPL-3.0.
* Clearly documenting significant changes made to the original code.

For the complete license terms, see the [LICENSE](LICENSE) file.

---

### If you enjoy YouTube Pro, consider giving the project a star ⭐

It helps more people discover the project and supports its continued development.
