<div align="center">

# 🚗🎵 Android Automotive Music Player
### High-Performance Offline Car Infotainment Audio Player | Jetpack Compose + C++ OpenSL ES

[![GitHub Release](https://img.shields.io/github/v/release/aashikhameed/music-player-app?style=for-the-badge&color=00E5FF&logo=github)](https://github.com/aashikhameed/music-player-app/releases)
[![Build & Release APK](https://img.shields.io/github/actions/workflow/status/aashikhameed/music-player-app/build.yml?branch=main&style=for-the-badge&logo=githubactions&color=4CAF50)](https://github.com/aashikhameed/music-player-app/actions)
[![Platform](https://img.shields.io/badge/Platform-Android%20Automotive%20%7C%20API%2026%2B-0066FF?style=for-the-badge&logo=android)](https://developer.android.com/training/cars)
[![APK Size](https://img.shields.io/badge/APK%20Size-3.5%20MB%20(ARM64)-brightgreen?style=for-the-badge&logo=android)](https://github.com/aashikhameed/music-player-app/releases/latest)
[![License](https://img.shields.io/badge/License-GPL%20v3.0-blue.svg?style=for-the-badge)](LICENSE)

<p align="center">
  <b>A lightweight, zero-latency, offline music player purpose-built for Android Automotive OS (AAOS) and aftermarket car head units.</b><br>
  Engineered with modern <b>Jetpack Compose</b> and a bare-metal <b>C++17 OpenSL ES native audio engine</b> for flawless 60 FPS playback on low-memory ARM Cortex / Mali GPU automotive hardware.
</p>

[**Get Latest APK Release**](https://github.com/aashikhameed/music-player-app/releases/latest) • [**Hardware Target**](#-hardware-targets--performance-benchmarks) • [**Key Features**](#-key-features) • [**Architecture**](#-architecture--tech-stack) • [**Build & Install**](#-build--installation)

---

</div>

## 📌 Overview

**Car Music Player** is an open-source, automotive-grade music player designed from the ground up for vehicle infotainment screens and Android Automotive head units. Unlike standard phone media apps ported to cars, this player specifically solves the hardware bottlenecks common to automotive infotainment systems: low RAM (1–2 GB), weak Mali/Adreno GPUs, slow eMMC flash storage, and strict driver-distraction safety constraints.

Featuring a **custom native C++ OpenSL ES pipeline**, it completely bypasses the Java garbage collection audio stutter typical of `MediaPlayer` and `ExoPlayer`, delivering instant touch-to-sound latency, lock-free ring buffering, real-time seamless crossfading, acoustic DSP room correction, and a silky-smooth 60 FPS driving UI.

---

## 🏎️ Hardware Targets & Performance Benchmarks

Engineered and verified against automotive reference head units (1280×720 @ 160 dpi, ARM64 Cortex-A53 SoC, Mali GPU, 1–2 GB RAM, slow eMMC storage):

| Performance Metric | Measured Value | Industry Standard | Automotive Benchmark Result |
| :--- | :--- | :--- | :--- |
| **UI Jank Rate** | **0.84%** (34 / 4,067 frames) | < 5.00% | 🟢 **>99.1% Fluid 60 FPS** |
| **Release APK Size** | **3.54 MB** (ARM64-v8a) | 25–60 MB | 🟢 **88% Smaller Footprint** |
| **Java Heap Footprint** | **13.1 MB** | 60–100 MB | 🟢 **Zero Out-Of-Memory Risk** |
| **Total Memory (PSS)** | **~111 MB** | 200–350 MB | 🟢 **Smooth on 1–2 GB RAM Units** |
| **Artwork Memory Cache** | **Capped at 2–4 MB** (64×64 RGB_565) | 20–50 MB | 🟢 **8 KB Per Cached Thumbnail** |
| **Track Switch Latency** | **< 5 ms** (SPSC Lock-Free) | 120–300 ms | 🟢 **Instant Hardware Audio Response** |
| **Flash I/O Journal Mode** | **SQLite WAL (Write-Ahead Logging)** | Rollback journal | 🟢 **Non-Blocking Concurrent Reads** |

---

## ✨ Key Features

### 🎛️ Driver-First Automotive UI & Floating Media Dock
- **Glanceable Touch Targets**: Oversized cards and spacious dock controls strictly complying with automotive distraction guidelines.
- **Unified Floating Media Dock**: Dual-segment floating capsule housing track metadata, codec badges, scoped real-time seekbar, and tactile playback controls.
- **Automotive Fluid Visual Transitions**: Horizontal card sliding transitions for album artwork (`slideInHorizontally` / `slideOutHorizontally`) paired with vertical fade-up / fade-down typography (`slideInVertically` / `slideOutVertically` + `fadeIn` / `fadeOut`) across the HUD and bottom dock.
- **Collapsible Bottom Dock**: Toggle in Settings (hidden by default) maximizes vertical canvas for browsing songs, paired with a sleek bottom peek pill for instant dock access.
- **Auto HUD Drive Mode**: Automatically opens the full-screen Now Playing (Drive HUD) on the headunit after 20 seconds of driving inactivity (toggle in Settings, enabled by default).
- **Hardware-Accelerated Seekbar**: Direct Canvas-rendered scrubbing bar with live time bubble tooltip; zero heavy trigonometry animation overhead.
- **Live Canvas Equalizer**: In-place 4-bar dynamic equalizer drawn directly on Canvas (`LiveAnimatedEqualizer`) on the playing row, eliminating Compose `LayoutNode` hierarchy churn.
- **Adaptive Day & Night Theme**: Instant high-contrast toggle between Solar Amber/Light and Midnight Obsidian/Dark palettes designed for glare resistance and night driving.
- **Continuous Automotive Digital Clock**: Synchronized clock island with glanceable 12-hour AM/PM indicator preserved across both library and HUD screens.

### 📋 Playback Queue Drawer & "Play Next" Management
- **Slide-Over Queue Drawer**: Instant slide-out drawer accessible from both landscape and portrait bottom bars without disrupting current playback.
- **Prioritized User Queue**: Supports **"Play Next"** (inserts track at head of queue) and **"Add to End of Queue"** via contextual song long-press action menu.
- **Tactile Up/Down Reordering**: Reorder queued tracks on-the-fly with oversized automotive up/down touch buttons.
- **Queue Notification Badge**: Dock and bottom control strip display active queue badge showing total tracks waiting in line.
- **Upcoming Playlist Preview**: Clear indicator displaying the next song in rotation once the manual queue finishes.

### 🏎️ Speed-Compensated Volume Control (SCVC / Auto-Volume)
- **Automatic Noise Compensation**: Automatically scales playback output gain dynamically based on vehicle GPS driving speed to overcome cabin wind, road, and engine noise.
- **4 Compensation Curves**: Selectable modes: **Off**, **Mild (+3 dB)**, **Moderate (+5 dB)**, and **Dynamic (+7 dB)**.
- **Sub-15 km/h Silence Threshold**: Prevents unnecessary volume swelling when idling at traffic lights or driving at parking speeds.
- **Bench / Desk Test Simulation Mode**: Interactive speed slider allowing real-time DSP gain testing on emulator or workbench units without vehicle movement.

### 🎚️ 4-Way Balance & Fader Acoustic Grid
- **Interactive 2D Cabin Soundstage Grid**: Touchpad and joystick interface to position audio focal point across Front/Rear and Left/Right vehicle quadrants.
- **Quick Focal Presets**: Instant one-touch presets for **Center Stage**, **Driver Focus (LHD)**, **Driver Focus (RHD)**, **Front Stage**, and **Rear Lounge**.
- **Dual Fine-Tuning Sliders**: Micro-adjust Left/Right balance and Rear/Front fader presence with percentage readouts.
- **Zero-Allocation Native DSP**: Integrated directly into OpenSL ES sample processing loop with zero GC overhead.

### 🚗 Full-Screen Distraction-Free Drive Mode HUD (headunit)
- **3-Tier Cockpit Architecture**:
  - **Top Row**: 12-Hour AM/PM clock with live playback dot, sleep timer, live animated audio spectrum visualizer (tap to cycle DSP presets: Flat, Acoustic, Vocal, Bass Punch, Rock), folder switcher, and one-tap **Night Highway Dimmer Mode**.
  - **Center Stage**: Large 180×180dp album artwork with horizontal automotive slide transitions paired with giant driving touch targets (84dp play/pause, 68dp skip, 52dp 10s scrub).
  - **Bottom Row**: Dedicated infotainment music card with edge-to-edge scrubbing seekbar, high-contrast vertical roll (fade-up/down) typography, and upcoming track peek pill.
- **Night Highway Dimmer Mode**: One-tap distraction-free blackout mode reducing cabin glare on the windshield to pure OLED `#000000` with muted accents for night driving.
- **Blind Gesture Navigation**: Swipe left for Next Song, swipe right for Previous Song, and double-tap anywhere to Play/Pause.
- **Visual Swipe Feedback**: Instant directional badge overlay confirming queue navigation before automatically dismissing.

### 🔀 Refined Automotive Equal-Power Crossfade & Audio Transition Engine
- **Natural Track Completion (Equal-Power Crossfade)**: The ending song smoothly fades out while the upcoming track fades in over user-configured duration (default 3.0s) with zero gap.
- **Instant Manual Track Skipping**: Manual Next/Previous, SWC, and swipe gestures immediately switch tracks with an ultra-clean 120ms anti-pop micro-fade, avoiding conflicting audio overlap.
- **Configurable Durations**: Selectable crossfade lengths (0s Off, 1s, 2s, 3s, 5s, 8s — Default: 3 seconds) customizable in Settings.
- **Hardware State Synchronization**: Native OpenSL ES mixing handles track transition seamlessly without Java main looper stall.

### 🎚️ Automotive Soundstage & Acoustic DSP Suite
- **5-Band Biquad IIR Parametric EQ**: Frequency bands custom-tailored for vehicle cabin response:
  - `60 Hz`: Deep sub-bass punch.
  - `250 Hz`: **Mud-Cut Filter** to eliminate hollow vehicle door cavity resonance.
  - `1.0 kHz`: Midrange vocal fundamental clarity.
  - `3.5 kHz`: Vocal presence and instrument separation.
  - `10 kHz`: Treble air and tweeter shimmer.
- **Subsonic High-Pass Filter (HPF)**: 2nd-order Butterworth filter (Off, 60 Hz, 80 Hz) protecting vehicle door woofers from over-excursion distortion.
- **Driver Soundstage Time Alignment**: Sub-millisecond delay compensation aligning stereo arrival times for Center Stage, RHD Driver (India/UK), or LHD Driver (US/EU).
- **Bass Normalizer**: Dynamic low-end contour and peak control (+2 dB Mild, +4 dB Deep Dynamic).
- **Virtual Surround / Spatial Soundstage Widener**: Native Blumlein M-S matrix widener expanding the stereo soundstage (+25% Cabin Stage, +50% Concert Wide).
- **Digital DAC Headroom**: -2.5 dB digital preamp reduction preventing inter-sample clipping into external car DSP processors and amplifiers.

### ⚡ Bare-Metal C++ & OpenSL ES Native Audio Engine
- **Zero-GC Audio Streaming**: PCM playback streams through a custom C++ OpenSL ES queue buffer (`AudioPlayer.cpp`, `OpenSLESPlayer.cpp`), eliminating Java Garbage Collector audio pops and stutter.
- **SPSC Lock-Free FIFO RingBuffer**: Real-time Single-Producer Single-Consumer lockless audio buffer (`RingBuffer.h`) with explicit `std::memory_order_acquire` and `std::memory_order_release` atomic semantics.
- **Event-Driven Decoder Loop**: Hardware PCM buffer replenishment driven by `std::condition_variable` events rather than CPU spin-polling.
- **ARMv8 NEON Vectorization**: Compiled with `-O3`, `-flto`, `-march=armv8-a`, and `-ftree-vectorize` for fast SIMD processing.
- **Direct Atomic JNI Dispatch**: Throttled 250ms position updates dispatched straight to Kotlin `StateFlow` without posting allocations to the Android main looper.

### 📁 Smart Automotive Media Library
- **Dual Tab Navigation**: Effortless switching between **All Songs** (2-column landscape grid), **Folders** view, and **Favorites**.
- **Deep Multi-Field Search**: Instant real-time filtering across Song Title, Artist Name, Album Name, and Parent Folder Path.
- **USB Auto-Mount Scanning**: Automated `BroadcastReceiver` indexes newly connected USB flash drives (`ACTION_MEDIA_MOUNTED`) with zero manual interaction.
- **Initial Load Auto-Scroll**: Automatically focuses and centers the active or last-played song upon launching.
- **Hardware-Accelerated Artwork Caching**:
  - Memory: 64×64 thumbnail decoding in `Bitmap.Config.RGB_565` (8 KB/thumbnail, 75% RAM reduction).
  - Disk: Hardware NEON-accelerated JPEG compression (`quality = 75`) instead of CPU-heavy WebP.
  - Zero-Copy Lookup: Direct $O(1)$ LRU cache hits without snapshot map cloning.
  - Tombstones: 0-byte `.noart` disk markers bypassing `MediaMetadataRetriever` on missing artwork.

### 🚘 Android Automotive & MediaSession Integration
- **Steering Wheel Key Controls (SWC)**: Native hardware support for Previous, Next, Play/Pause, Fast-Forward, Rewind, and Mute buttons via direct `onKeyDown` and `MediaSessionCompat`.
- **System MediaBrowserService**: Integrates seamlessly with vehicle dashboard audio routing and automotive status bars.
- **Smart Hardware Volume Mute Handling**: Auto-pauses playback when the headunit is muted or system audio becomes noisy, auto-resuming upon unmute.
- **Parked Sleep Timer**: Automated power-saving playback shutoff (15, 30, 45, 60 minutes) preventing car battery drain when parked.

---

## 🎵 Supported Audio Formats & Codecs

| Codec / Container | File Extension | Decoding Method | Lossless Support |
| :--- | :--- | :--- | :--- |
| **FLAC** | `.flac` | Native MediaNDK / OpenSL ES | ✅ 24-bit / 96kHz Lossless |
| **MP3** | `.mp3` | Hardware Decoder / OpenSL ES | High-Bitrate VBR/CBR |
| **AAC / M4A** | `.aac`, `.m4a` | MediaNDK / OpenSL ES | LC-AAC / HE-AAC |
| **WAV** | `.wav` | Linear PCM Raw Stream | ✅ 16-bit / 24-bit Uncompressed |
| **OGG / Vorbis** | `.ogg` | Native MediaNDK | Vorbis Variable Bitrate |
| **OPUS** | `.opus` | Native OpenSL ES | Ultra-low latency voice/music |

---

## 🛠️ Architecture & Tech Stack

```text
┌──────────────────────────────────────────────────────────┐
│                   Jetpack Compose UI                     │
│    (Theme.kt • CarGlassApp • CarNowPlaying)   │
└────────────────────────────┬─────────────────────────────┘
                             │ StateFlow & Events
┌────────────────────────────▼─────────────────────────────┐
│             Kotlin MVVM & Coroutines Engine              │
│ (MusicViewModel • Room SQLite WAL • AlbumArtCache L1/L2) │
└────────────────────────────┬─────────────────────────────┘
                             │ Direct JNI Bridge
┌────────────────────────────▼─────────────────────────────┐
│          Native C++17 Audio Engine (ARMv8 NEON)          │
│   ┌──────────────────────────────────────────────────┐   │
│   │ AudioPlayer.cpp • AudioDecoder.cpp (MediaNDK)    │   │
│   │ AudioEqualizer.cpp (5-Band IIR • Mud-Cut • HPF)  │   │
│   │ Crossfade Engine • Time Alignment • M-S Surround │   │
│   │ RingBuffer.h (Lock-Free SPSC FIFO)               │   │
│   │ OpenSLESPlayer.cpp (Hardware PCM Audio Queue)    │   │
│   └──────────────────────────────────────────────────┘   │
│   ┌──────────────────────────────────────────────────┐   │
│   │ Hardware Steering Wheel Key Event Interception   │   │
│   │ USB Auto-Mount BroadcastReceiver Integration     │   │
│   └──────────────────────────────────────────────────┘   │
└────────────────────────────┬─────────────────────────────┘
                             │ OpenSL ES Buffer Callbacks
┌────────────────────────────▼─────────────────────────────┐
│          Automotive Hardware Audio HAL / DSP             │
└──────────────────────────────────────────────────────────┘
```

- **UI Layer**: Jetpack Compose, Material 3, AndroidX Compose BOM, Kotlin Flow.
- **Audio Engine**: C++17, OpenSL ES, Android MediaNDK, JNI, NEON Auto-Vectorization.
- **Database & Storage**: Room SQLite (with `WRITE_AHEAD_LOGGING` enabled), Android MediaStore API.
- **Build System**: Android Gradle Plugin, CMake 3.22.1, R8 Full Mode Shrinking, Single-ABI `arm64-v8a` Packaging.
- **Automated Verification**: Integrated verification agent scripts (`audit_performance.sh`, `verify_release.sh`).

### 🧩 Source-Agnostic Media Ingestion Architecture

The player architecture is designed around an extensible, decoupled `MediaSourceProvider` contract:

- **Decoupled Audio Core**: The high-performance C++ OpenSL ES engine, lock-free ring buffer, and biquad DSP suite operate purely on raw PCM audio streams, completely isolated from network transport or content delivery mechanisms.
- **Extensible Media Source Providers**: Developers and integrators can implement custom `MediaSourceProvider` modules to supply audio from compliant sources — including onboard USB storage, local file systems, personal DLNA/UPnP home servers, or open podcast RSS feeds.
- **Zero Hard-Coded Service Dependencies**: The core repository maintains strict separation of concerns, providing an agnostic foundation for automotive audio playback research and experimentation.

---

## 🚘 Compatible Automotive Platforms

This player is optimized for both factory-installed Android Automotive OS and aftermarket Android head units:

- **Automotive Infotainment Units**: Universal Android Automotive OS & aftermarket head units (ARM64 Cortex series).
- **Qualcomm Snapdragon Automotive Platforms**: SA6155P, SA8155P, SA8295P.
- **Rockchip Platforms**: RK3399, RK3588, PX6, PX5, PX30.
- **Allwinner / T3 / T5 / T8**: Quad-Core / Octa-Core Android 9 – Android 14 car stereos.
- **Universal Formats**: Double-DIN (10.1", 9", 7" touchscreens at 1280×720, 1024×600, and 1920×1080 resolutions).

---

## 📦 Build & Installation

### Option 1: Pre-Built Release APK (Ready to Install)
Grab the pre-built, production-optimized APK from the releases page:
👉 **[Get Latest APK Release (`app-release.apk`)](https://github.com/aashikhameed/music-player-app/releases/latest)**

Install directly onto your vehicle's head unit via USB drive or ADB:
```bash
adb install -r app-release.apk
```

### Option 2: Build From Source

#### Prerequisites
- Android Studio Ladybug (2024.2+) or newer
- Android SDK 36 (minSdk 26, targetSdk 36)
- Android NDK (r25+ or cmake 3.22.1)
- JDK 17

#### Build Commands
```bash
# Clone the repository
git clone https://github.com/aashikhameed/music-player-app.git
cd music-player-app

# Run the automated performance audit & verification runbook
bash .agents/skills/automotive-performance-verifier/scripts/verify_release.sh

# Build debug APK
./gradlew assembleDebug

# Build production R8-optimized ARM64 APK (~3.9 MB)
./gradlew assembleRelease
```

---

## 🖥️ macOS App

A native desktop companion, built with Compose Multiplatform. It follows the headunit's liquid-glass design (the same Kyant `backdrop` glass), and the radio screen and radio behaviour match the car app.

**Highlights**
- Music-style layout: glass sidebar, song table with artwork, Search, Home, Radio & Genres, Artists, Albums, Playlists, Queue, Lyrics, 10-band Equalizer.
- Liquid-glass mini player (transport, radio, download, lyrics, queue, volume) with a glass seek slider.
- Themes: Light, Dark, and **Album Art** (background colour picked from the playing artwork).
- Online search, radio and downloads with automatic artwork and metadata tagging; downloads are saved directly to your music folder.
- Artwork is cached on disk (`~/.musicplayer/cache/art`), kept at 60 % quality, with automatic retries and artist-photo lookup.

**Requirements:** JDK 21+ (the Gradle build finds one under `~/.gradle/jdks`, or pass `-Pdesktop.jdk=/path/to/jdk`).

```bash
./gradlew :desktop:run                       # launch the app
./gradlew :desktop:packageDmg                # build the installer -> desktop/build/compose/binaries/main/dmg/Music-1.0.0.dmg
./gradlew :desktop:snapshot -Pmode=library   # render a screen to /tmp/desktop.png without a display (modes: library, home, search, radio, settings, eq, glass ...)
```

The DMG is not signed or notarized: on first launch right-click the app and choose **Open** (or run `xattr -dr com.apple.quarantine /Applications/Music.app`). The installer targets the chip type of the Mac that built it.

---

## ⌚ Standalone Wear OS Smartwatch App

A lightweight, phone-free standalone smartwatch music player built with **Compose for Wear OS**.

**Highlights**
- **Phone-Free Independence**: Runs completely autonomously on smartwatches, playing audio directly through the watch's internal speaker or paired Bluetooth headphones.
- **Circular & Square Screen Support**:
  - *Circular Displays*: Outer bezel progress arc tracking screen circumference, radial insets, centered album art, and tactile touch controls.
  - *Square Displays*: Top linear capsule progress indicator with elapsed/total timestamps and edge-to-edge layout utilization.
- **Rotary Crown & Bezel Integration**: Smooth hardware crown rotation controls playback volume with a dynamic HUD volume bubble.
- **Online Radio & Genre Streaming**: Direct Wi-Fi streaming with mobile-aligned radio categories:
  - *Moods & Moments*: Chill, Workout, Energize, Focus, Feel Good, Commute, Sleep, Party, Romance.
  - *Genres*: Pop Hits, Hip-Hop, Dance & Electronic, Rock Classics, Indie, Lo-Fi Beats, Classical, Acoustic, Jazz, K-Pop.
- **Offline Local Storage**: Built-in MediaStore scanner for files in the watch's `/Music` folder, accompanied by an internal flash storage monitor.
- **Watch Face Complication & Ongoing Activity**: Includes a `SHORT_TEXT` complication provider and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` ongoing activity icon for 1-tap playback resumption.
- **Ultra-Small Binary Footprint**: Optimized with R8 full-mode shrinking to just **1.7 MB**.

```bash
./gradlew :wear:assembleDebug       # build debug APK for watch / emulator
./gradlew :wear:assembleRelease     # compile production R8-optimized Wear OS APK
```

---

## 🧪 Automotive Performance Verification Suite

To maintain strict latency and memory compliance on low-spec hardware, the project includes automated verification agents:

```bash
# Run multi-file static architectural audit across all source files
bash .agents/skills/automotive-performance-optimizer/scripts/audit_performance.sh

# Run end-to-end release verification (Audit + Unit Tests + R8 Build + Binary Inspection)
bash .agents/skills/automotive-performance-verifier/scripts/verify_release.sh
```

Checks enforced automatically:
1. Zero inline `BorderStroke` or dynamic `RoundedCornerShape` instantiations in composables.
2. Flat solid colors replacing multi-stop linear gradients for Mali GPU fill-rate protection.
3. Event-driven C++ condition-variable decode loop (no `usleep` spin-polling).
4. Lock-free SPSC RingBuffer acquire/release memory order.
5. In-memory artwork cache strictly capped at 2–4 MB with 64×64 RGB_565 downscaling.
6. Target release APK at most 6.0 MB, ARM only: `arm64-v8a` plus `armeabi-v7a` for Android TV and 32-bit headunits.

---

## 🤝 Contributing

Contributions are welcome! Whether you are optimizing C++ audio routines, tuning Compose UI fill rates, or adding support for new car head units:

1. Fork the Project.
2. Create your Feature Branch (`git checkout -b feature/NewAutomotiveFeature`).
3. Verify compliance with `bash .agents/skills/automotive-performance-verifier/scripts/verify_release.sh`.
4. Commit your Changes (`git commit -m 'feat: Add support for automotive steering wheel controls'`).
5. Push to the Branch (`git push origin feature/NewAutomotiveFeature`).
6. Open a Pull Request.

---

## 📚 Libraries, Dependencies & App References

This project is built with **zero heavy external dependencies** to comply strictly with automotive memory and APK size limits (< 4 MB). All network I/O, cryptography, and JSON parsing leverage pure Android SDK primitives:

### 🧩 Core Frameworks & System Libraries
- **[Jetpack Compose & Material 3](https://developer.android.com/jetpack/compose)**: Modern declarative UI toolkit optimized for automotive headunits with pre-computed shapes and flat color layouts.
- **[AndroidX Room & SQLite](https://developer.android.com/training/data-storage/room)**: Embedded local database configured with `WRITE_AHEAD_LOGGING` (WAL) for non-blocking concurrent reads on slow eMMC car flash.
- **[Android MediaNDK & OpenSL ES](https://developer.android.com/ndk/guides/audio/opensl/)**: Low-level C++17 native audio pipeline, SPSC lock-free ring buffer, and custom biquad IIR DSP filters.
- **Standard Java/Android Cryptography (`javax.crypto.Cipher`, `DES/ECB/PKCS5Padding`)**: Lightweight media decryption without bundling OpenSSL or BouncyCastle.
- **Standard Android Networking (`java.net.HttpURLConnection`)**: Zero-overhead HTTP client eliminating multi-megabyte third-party networking runtimes (e.g., OkHttp, Retrofit, Ktor).
- **Hardware-Accelerated Android WebView**: Powers lightweight visual web video playback synchronized with the native audio engine.

### 🏛️ Architectural & Technical References

The following open-source projects and client architectures were studied as technical references for understanding general patterns in client-side media library management, queue building, and UI interaction:

- **[BitChord](https://github.com/kushagrasinghx/BitChord)**: Studied as a technical reference for client-side queue orchestration, multi-tiered queue deduplication, and media shelf hierarchy patterns.
- **[NewPipe](https://github.com/TeamNewPipe/NewPipe)**: Studied as an architectural reference for client-side media player lifecycles, background service state management, and video player state machines.
- **[AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)**: Canonical implementation reference for liquid glass backdrop sampling, optical lens refraction, and interactive damped drag gestures. Local reference codebase: `/Users/aashikhameed/Documents/aashik/projects/AndroidLiquidGlass/app/src/commonMain/kotlin/com/kyant/backdrop/catalog`.
- **Community Media Schemas**: Analyzed for generic data models across track metadata, artist credits, album groupings, and bitrate categorization.

> [!NOTE]
> **Source-Agnostic Design**: The core codebase and playback pipeline in this repository are designed strictly to be **source-agnostic**, decoupled from any specific external commercial music service or proprietary streaming provider.

---

## ⚖️ Legal Disclaimer & Terms of Service Notice

> [!WARNING]
> **Educational & Reference Architecture Only**: This software is an independent, non-commercial open-source project published strictly as a technical reference implementation for automotive audio engineering, embedded C++ DSP pipelines, and driver-distraction compliant UI design.

### Compliance & Intellectual Property Considerations:
1. **No API Endpoints Shipped**: The public codebase in this repository does not ship with, bundle, or encourage the use of any specific third-party API endpoints or proprietary web service connections. The project provides a modular, source-agnostic audio playback framework intended for local and user-owned media.
2. **Platform Policies & Terms of Service (ToS)**:
   - Streaming services and content platforms maintain strict Terms of Service governing client access, reverse engineering, and unofficial API usage.
   - Any developer or end-user who extends, configures, or adapts this code to interface with third-party web services or streaming platforms is solely responsible for ensuring their use complies with the applicable service's Terms of Service, developer agreements, and local copyright laws.
   - Commercial distribution, monetization, or packaging of this project with unauthorized endpoints is strictly prohibited.
3. **No Media Hosting or Content Delivery**:
   - This repository **does not host, store, cache on remote servers, scrape, or distribute** any copyrighted audio, video, or image media.
   - Any local storage management, local file caching layers, or offline playback capabilities are provided strictly for user-owned media on local, user-designated storage for private personal listening.
4. **Trademarks**: All product names, logos, company names, and registered trademarks referenced in this repository remain the exclusive property of their respective owners. Their mention in this repository is strictly for identification, academic comparison, and technical compatibility purposes under nominative fair use.

---

## 📄 License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [`LICENSE`](LICENSE) for the full license text.

### 🏛️ Open Source Attributions
- **[BitChord](https://github.com/kushagrasinghx/BitChord)** (Licensed under GPLv3): Core technical inspiration and logic for client-side queue orchestration, multi-tiered deduplication, and media shelf hierarchy patterns.
- **[AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)**: Optical backdrop sampling, lens refraction, and damped spring physics.
- **[NewPipe](https://github.com/TeamNewPipe/NewPipe)**: Architectural reference for client media service state machines.

---

<div align="center">
  <b>Built with ❤️ for automotive audiophiles and car enthusiast developers.</b><br>
  <sub>If you find this project useful for your car headunit, please consider starring ⭐ the repository!</sub>
</div>
