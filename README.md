# YouTube Pro

### A fast, private, and feature-rich YouTube client for Android

**No ads · No tracking · No data collection**

---

## 👨‍💻 Developer

**Manoj Pundir** ([@realmanojpundir](https://github.com/realmanojpundir))

---

## 📥 Download & Releases

Download the APK file for app release:

* 🚀 **[Download Latest Release APK](https://github.com/realmanojpundir/YouTube-Pro/releases/latest](https://github.com/realmanojpundir/YouTube-Player/releases/tag/v1.4.4))**

---

## 🚀 Latest Updates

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
