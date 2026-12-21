# projectmem - music-player-app

_Last updated: 2026-12-21_

## Project purpose
Engineered with modern <b>Jetpack Compose</b> and a bare-metal <b>C++17 OpenSL ES native audio engine</b> for flawless 60 FPS playback on low-memory ARM Cortex / Mali GPU automotive hardware.

## Recent issues
- [DONE] #0001 Scroll crash in portrait list caused by duplicate keys or recycled bitmaps during rapid LazyColumn recycling [app/src/main/java/com/aashik/music/ui/AlbumArtImage.kt:113] (fixed)
- [DONE] #legacy_d41a Legacy issue: fix: resolve installation failure on Android 9 and Android TV via legacy packaging, dual ARM ABIs, and v1+v2 signing (v0.4.7) (fixed)
- [DONE] #legacy_cc3c Legacy issue: fix: enforce strict song recording deduplication in radio queue across all platforms (fixed)
- [DONE] #legacy_bc7c Legacy issue: fix: prevent touch bleed-through on Now Playing & capsule, refine playback and streaming controls (v0.4.10) (fixed)
- [DONE] #legacy_a549 Legacy issue: fix(wear): remove album art, volume and radio buttons from now playing and replenish queue at end of playlist (fixed)
- [DONE] #legacy_6abe Legacy issue: fix(wear): auto-scroll queue to currently playing song and continuously replenish queue (fixed)
- [DONE] #legacy_5ef6 Legacy issue: fix(tv): add bitmap banner and icons, unlock orientation with settings toggle, D-pad TV remote support, and liquid glass equalizer (v0.4.9) (fixed)
- [DONE] #legacy_4ceb Legacy issue: fix(wear): register queue navigation route in WearMainActivity (fixed)
- [DONE] #legacy_2cd4 Legacy issue: feat(wear): enable online streaming over Wi-Fi with async buffering and stream resolver (fixed)
- [DONE] #legacy_14e5 Legacy issue: chore(release): bump version to 0.4.12 (versionCode 93) with cross-platform radio queue deduplication and wear queue fixes (fixed)

## Decisions
- No decisions logged yet.

## Notes
- chore: release 0.4.6
- refactor: remove mobile specification documentation and migration audits
- feat(car): move search inside songs header, time above hamburger, remove folders/eq, scrollable sidebar (v0.4.8)
- feat(wear): add standalone Wear OS music player with circular & square UI and release workflow
- feat: add standalone Wear OS smartwatch app and update app version to 0.4.11
- feat(wear): trim radio genres list to popular genres
- New feature: feat: two-row car HUD, Auto time-based theme, mobile video, video-mode controls and 6 MB APK budget [app/src/main/java/com/aashik/music/service/MusicPlayer.kt]
- New feature: feat: car screensavers (ant clock nest, picker from HUD), radio language fix, HUD and library polish [app/src/main/cpp/audio/AudioPlayer.h]
- New feature: feat: frogs and grasshoppers hop across the grass in the ant-clock screensaver [app/src/main/java/com/aashik/music/ui/car/glass/CarScreensaver.kt]
- New feature: feat: local songs get music videos, redesigned car video controls; remove speed-compensated volume [app/src/main/cpp/audio/AudioEqualizer.cpp]

## Key files
- `app/build.gradle.kts`
- `app/src/main/java/com/aashik/music/ui/car/glass/CarNowPlaying.kt`
- `wear/src/main/java/com/aashik/music/wear/player/WearMusicPlayer.kt`
- `README.md`
- `layout.md`
- `app/src/main/java/com/aashik/music/viewmodel/MusicViewModel.kt`
- `wear/src/main/java/com/aashik/music/wear/presentation/WearMainActivity.kt`
- `app/src/main/java/com/aashik/music/ui/car/glass/CarGlassApp.kt`
- `app/src/main/java/com/aashik/music/ui/mobile/glass/MobileGlassNowPlaying.kt`
- `app/src/main/java/com/aashik/music/ui/car/glass/CarSidebar.kt`
- `app/src/main/java/com/aashik/music/ui/car/glass/CarLibraryPane.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/aashik/music/service/StreamDownloadManager.kt`
- `app/src/main/java/com/aashik/music/service/MusicPlayer.kt`
- `wear/src/main/java/com/aashik/music/wear/presentation/player/WearNowPlayingScreen.kt`
- `wear/build.gradle.kts`
- `wear/src/main/java/com/aashik/music/wear/presentation/search/WearSearchScreen.kt`
- `wear/src/main/java/com/aashik/music/wear/online/WearOnlineRepository.kt`
- `app/src/main/java/com/aashik/music/ui/AlbumArtImage.kt`
- `app/src/main/cpp/jni/NativeAudio.cpp`

## Open questions
- None logged yet.
