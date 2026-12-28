# Android Automotive Performance & Optimization Agent Rules
Target Hardware: Automotive Headunit (1280×720 px @ density 280 ≈ 731×411 dp — test car UI with `adb shell wm size 1280x720; adb shell wm density 280`, ARM64 Cortex-A53 SoC, Mali GPU, 1–2 GB RAM, slow eMMC flash storage).

Whenever developing, optimizing, or reviewing code in this repository, the agent MUST enforce the following constraints:

---

## 1. Jetpack Compose & GPU Fill Rate (Mali GPU)
- **Flat Solid Colors Over Gradients**: The Mali GPU has limited fragment shader fill rate at 1280×720. Never use multi-stop `Brush.linearGradient` on repeated list items, cards, or docks. Use `SolidColor` or flat hex values.
- **Precompute Shapes & Borders**: Never instantiate `RoundedCornerShape(...)` or `BorderStroke(...)` inside `@Composable` functions. Pre-allocate all shapes as top-level `private val` constants.
- **Eliminate Redundant Clipping**: Never stack `.clip(shape)` right before `.background(..., shape = shape)`. Only use `.clip()` when child content overflows the bounds.
- **Root Window Overdraw Elimination**: Always ensure `window.setBackgroundDrawable(null)` is called in `MainActivity.onCreate()` before `setContent()`.
- **Recomposition Scoping**: High-frequency playback ticks (e.g., `positionMs`, `durationMs`, `progress`) must be read strictly inside leaf composables (car layout: `CapsuleTimeCounter`, `CapsuleProgress`, `SeekSlider`, `LyricsPane`). Never read high-frequency flows at the root `CarGlassApp` or `CarLibraryPane` level.
- **Direct Canvas Drawing**: Avoid recomposition loops in Canvas components. Measure geometry in `Modifier.onSizeChanged` rather than during the draw phase.

---

## 2. C++ & JNI Native Audio Engine
- **Event-Driven Decoder Loop**: The decode thread must never spin-poll with sleeps (e.g. `usleep(5000)`). Use `std::condition_variable` (`mDecoderCv.wait(...)`) driven by buffer-consumed callbacks from the OpenSL ES hardware queue.
- **Lock-Free RingBuffer**: Maintain Single-Producer Single-Consumer (SPSC) lockless FIFO with explicit `std::memory_order_acquire` and `std::memory_order_release` semantics.
- **JNI Attachment Lifecycle**: Attach native threads once on startup via `AttachCurrentThreadAsDaemon` and detach cleanly on exit. Never attach/detach per audio frame.
- **JNI Callback Throttling**: Throttle playback position callbacks to ~250ms. Never allocate `Runnable` objects on the Android Main Looper for state updates that can update atomic `StateFlow` values directly.

---

## 3. Memory, Bitmap & Disk Caching
- **Thumbnail Memory Footprint**: Never load full-resolution album artwork into RAM. Decode artwork to 64×64 pixels in `Bitmap.Config.RGB_565` (8 KB per bitmap, 75% memory drop compared to ARGB_8888).
- **Hardware-Accelerated Disk Cache**: Compress cached artwork with hardware NEON-accelerated JPEG (`quality = 75`), not software WebP.
- **Cache Size Ceiling**: Cap in-memory artwork cache at 3 MB (`AlbumArtCache`).
- **Disk Tombstone Markers**: Write a 0-byte `.noart` marker file on disk when a song has no embedded artwork to permanently bypass `MediaMetadataRetriever` on future launches.
- **Background Thread Priority**: Run artwork background preloading at `THREAD_PRIORITY_LOWEST` with a startup delay to avoid competing with UI initialization.

---

## 4. SQLite & Room Database
- **Write-Ahead Logging (WAL)**: Always enable `setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)` in `Room.databaseBuilder`. This allows concurrent non-blocking reads while writing on slow eMMC automotive flash.
- **Indexed Search Columns**: Ensure queried columns (e.g. `title` used in `ORDER BY title COLLATE NOCASE ASC`) are indexed in `@Entity(indices = [...])`.
- **Pre-sized Collections**: Pre-size `ArrayList<Song>` using `cursor.count` to prevent reallocation and copying during database scans.

---

## 5. Verification Runbook
After any performance modifications, always execute the automated verification suite:
```bash
bash .agents/skills/automotive-performance-verifier/scripts/verify_release.sh
```
This automated gatekeeper enforces:
1. Multi-file static performance audit across all source files (`audit_performance.sh`).
2. `./gradlew testDebugUnitTest` must pass with zero failures.
3. `./gradlew assembleRelease` must succeed with R8 full-mode shrinking enabled.
4. Target APK must contain only ARM binaries (`arm64-v8a`, plus `armeabi-v7a` for Android TV and 32-bit headunits) and stay under 6 MB.

---

## 6. Layout Freeze Mandate
- **STRICT LAYOUT FREEZE**: All visual UI layouts, screen structures, components, dimensions, styles, paddings, and arrangements across Mobile and Automotive Headunit are frozen as specified in `layout.md`.
- **EXPLICIT USER PERMISSION REQUIRED**: Whatever prompt the user provides in the future, the agent MUST explicitly ask and receive user permission BEFORE making any modifications or alterations to the UI layout or visual structure. Backend, logic, bugs, and performance optimizations may be performed without altering layout geometry, but UI changes require explicit user authorization.

---

## 7. Solid Surfaces (no glass)
- **No glass anywhere** (user decision, 2026-12-28; phone, headunit and Mac): no backdrop sampling, blur-behind, lens refraction, specular highlights or translucent panels, and do not re-add the `io.github.kyant0:backdrop` library. `io.github.kyant0:shapes` (capsule shapes) is fine.
- **Fills are opaque**: phone cards, fields and buttons use `MobileTheme.raised`, floating bars `MobileTheme.floating` (`ui/mobile/glass/SolidSurface.kt`); car surfaces use `MobileTheme.panel`; the Mac app uses `Modifier.deskFill`.
- **Sliders and switches** (`LiquidSlider`, `LiquidToggle`) have a solid track and a solid knob that grows slightly while pressed.
- **Names are historical**: `Liquid*` / `Glass*` files and components are plain solid controls.
- **Still allowed**: the blurred cover used as the Now Playing *background*, and dimming scrims behind sheets and over video.
- **Styling Constraints**: Strictly NEVER apply border color or border width (`border = null`, no borders).
