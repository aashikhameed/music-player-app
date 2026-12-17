# Layout Specification & UI Freeze Document

> **STRICT LAYOUT FREEZE ACTIVE**
> **MANDATE:** For any prompt or task, the AI agent **MUST REQUEST EXPLICIT USER PERMISSION** before making any changes, refactoring, or adjustments to any layout, styling, dimensions, or UI structure documented herein.

---

## 1. Overview & Target Display Profiles

This document specifies the exact, frozen user interface architecture and screen layouts of the Music Player application across all supported target form factors:

| Form Factor | Orientation | Resolution / Density | Touch Target & Navigation Standard |
| :--- | :--- | :--- | :--- |
| **Car (Automotive Headunit)** | Landscape (`Configuration.ORIENTATION_LANDSCAPE`) | 1280 × 720 px @ density 280 (≈ 731 × 411 dp; every car screen is in its short-height layout) | Minimum 56dp for glanceable automotive touch targets |
| **Mobile Device** | Portrait (`Configuration.ORIENTATION_PORTRAIT`) | Standard Android Phones (360–412dp width) | Minimum 48dp touch targets |
| **Android TV / Google TV** | Landscape (Leanback Launcher) | 1080p / 4K 16:9 Display | Full 10-foot D-Pad remote navigation & high-contrast focus rings |

---

## 1.5 Material 3 Component & Design Token Specifications (m3.material.io/components)

All UI elements strictly adhere to official **Material Design 3 (M3)** component design tokens and structural specifications while preserving the zero-GC-churn and flat solid fill-rate constraints for low-spec automotive headunits:

### A. Material 3 Shape System
- **Extra Small (4dp)**: Badges (`LiveBadgeShape`, `MiniCodecBadgeShape`, `PresetBadgeShape`).
- **Small (8dp)**: Chips & FilterChips (`GenreChipShape`, `EqChipShape`, `ChipPillShape`), Action buttons (`ActionButtonShape`, `ActionBtnShape`), Tooltips, Album art thumbnails (`SongArtShape`, `ActionArtThumbnailShape`, `ArtPlaceholderShape`).
- **Medium (12dp)**: Cards (`SongCardShape`, `FolderCardShape`, `EqCardShape`, `CardSectionShape`, `MoreCardShape`), Header capsules, Minimized artwork.
- **Large (16dp)**: Large Cards & Docks (`RadioCardShape`, `MoodCardShape`, `PortraitSongCardShape`, `LandscapeFullSongShape`, `PortraitDockShape`, `BottomMusicCardShape`, `EqContainerShape`, `SettingsContainerShape`, `DrawerShapeLandscape`).
- **Extra Large (28dp)**: Dialogs (`DialogContainerShape`), Navigation Bars (`MobileNavBarShape`), Modal Bottom Sheets (`DrawerShapePortrait`).
- **Full (CircleShape)**: Navigation bar active indicator pills (64×32dp), Circular transport buttons, FABs, Avatars.

### B. Material 3 Color Role Tokens (m3.material.io/styles/color)
- **Primary / OnPrimary**: Luminous Cyber Cyan `#00E5FF` (Dark) / Cobalt Azure `#0066FF` (Light). Used for primary CTAs, active equalizers, progress sliders.
- **PrimaryContainer / OnPrimaryContainer**: `#004E5B` / `#B5F4FF` (Dark), `#D6E4FF` / `#001B3F` (Light). Used for active cards and focused pills.
- **Secondary / OnSecondary**: Vibrant Amber `#FFFFB300` (Dark) / Daylight Amber `#D97706` (Light). Used for folder icons, secondary tags.
- **Tertiary / OnTertiary**: Status Emerald `#00E676` (Dark) / `#059669` (Light). Used for download statuses, live indicators.
- **Surface / SurfaceContainer (Lowest to Highest)**: `#090C12` base up to `#1B2230` container highest (Dark) / `#FFFFFF` to `#CBD5E1` (Light).
- **Outline / OutlineVariant**: Structural separation borders `#252F42` / `#1C2433` (Dark) and `#CBD5E1` / `#E2E8F0` (Light).

### C. Material 3 Typography Scale (m3.material.io/styles/typography)
Full 15-tier type hierarchy powered by `Inter` (`AppFontFamily`):
- `displayLarge` (57sp), `displayMedium` (45sp), `displaySmall` (36sp)
- `headlineLarge` (32sp), `headlineMedium` (28sp), `headlineSmall` (24sp) — Screen titles, Dialog titles
- `titleLarge` (22sp), `titleMedium` (16sp), `titleSmall` (14sp) — Track titles, Card titles, Folder names
- `bodyLarge` (16sp), `bodyMedium` (14sp), `bodySmall` (12sp) — Artist names, Settings descriptions
- `labelLarge` (14sp), `labelMedium` (12sp), `labelSmall` (11sp) — Button text, Chip labels, Durations, Badges

### D. Component Alignments (m3.material.io/components)
- **Buttons (`Button`, `OutlinedButton`, `TextButton`)**: Standard 40dp height, 16/24dp padding, `labelLarge` typography.
- **Icon Buttons (`IconButton`)**: Standard 40×40dp container, 24dp icon glyph, minimum 48dp tactile interaction target.
- **Chips (`FilterChip`)**: Standard 32dp height, 8dp radius (`shapes.small`), 12dp horizontal padding, `labelLarge` text.
- **Cards (`Card`, `OutlinedCard`)**: Standard 12dp corner radius (`shapes.medium`), flat solid fill, 1dp `outlineVariant` border.
- **Navigation Bar (`NavigationBar`)**: Standard 80dp height, `surfaceContainer` container, active 64×32dp `CircleShape` pill indicator.
- **Dialogs (`AlertDialog`)**: Standard 28dp radius (`shapes.extraLarge`), `headlineSmall` title, 24dp structural padding.
- **Sliders (`Slider`)**: 4dp active/inactive track height, 20×20dp circular thumb with tactile hit target.

---

## 2. Core Screen Layouts

### 2.0 Car / Landscape Liquid Glass Layout (`ui/car/glass/`, approved redesign — see `CAR_LAYOUT_REDESIGN_PLAN.md`)

This is the only car (landscape) layout; the earlier Material-style car screens have been removed. Root: `CarGlassApp` (from `MusicApp` when landscape).
Themes: Light / Dark / Artwork via `MobileTheme`; Night Highway Dimmer swaps in `CarNightPalette` while Now Playing is open.
Only the Now Playing seek slider samples a backdrop (`LiquidSlider`); all other car surfaces are flat theme colours, no borders, no shadows.

- **Library shell**: 240 dp solid sidebar (collapsible to an 84 dp icon-only rail via the header toggle, remembered across launches; entire sidebar is scrollable as a single unit; `CarSidebar`: clock at top over collapse/expand hamburger toggle; Songs, Favorites, Radio & Genres; Drive HUD, Settings; 56 dp rows, r 14 selected pill; on short screens (e.g. 1280×720 at 260–320 dpi) the rows shrink evenly down to 44 dp so Settings always keeps ≥ 20 dp clear below it) + content pane (`CarLibraryPane`: 96 dp title row, 34 sp title, search button in Songs header on right side expanding into 460×56 dp search field, back chevron for genre drill-down).
- **Song rows** (`CarSongRow`): 64 dp, 48 dp r 8 artwork, 16 sp title over 13 sp `Artist • Album`, duration, heart and "⋯" (48 dp targets), hairline under the text. Grid columns follow the 2/3-column setting.
- **Playback capsule** (`CarPlaybackCapsule`): 68 dp, r 34, `panel` @ 94%, floats 12 dp above the bottom of the content pane. Mode, previous, play/pause (accent), next · artwork + title (tap → Now Playing) + format badge + time · locate current song, queue. 3 dp scrubbable progress line along the bottom. Hidden when "Hide Bottom Player Dock" is on.
- **Now Playing / Drive HUD** (`CarNowPlaying`):
  - **Top bar** (52 dp): back chevron, 24 dp glyph (left); clock, 20 sp (centre); download (streams and saved downloads only), **Lyrics** and **Queue** 26 dp glyphs (right).
  - **Default** (Orbit): two zones, 46% / 54% of the width. Left: the dial, centred, ≤ 620 dp, ≤ 44% of width and 24 dp shorter than the area (8 dp when compact) so it never meets the top bar or the bottom edge; a rounded square: artwork (r 28, r 20 compact) inside a 10 dp progress track that runs clockwise from the top centre around a concentric rounded square (corner = art radius + gap + half the stroke), with an accent knob and 60 ticks set square to the track outside it (passed ticks accent); drag or tap the track to seek (nearest point along the track). Right: one centred column (≤ 600 dp) spanning the track square (info on its top edge, controls on its bottom edge, time centred between with equal gaps), centred between the dial and the right gutter: "RADIO · name" accent caps only while a station plays, title (40 sp, 2 lines), "artist · album" (one line), elapsed / total in tabular digits, then the transport −10 s · previous · play/pause (104 dp accent disc) · next · +10 s, then shuffle · repeat · radio (radio glyph) · favourite (heart) · ⋯ with each action centred under the transport key above it. Compact (area < 440 dp tall, e.g. 1280×720 at 260 dpi): smaller dial geometry, 76 dp play key, title on one line. In the Artwork theme the background is a soft wash of the cover (4×4 bitmap stretched, 55% scrim).
  - **Lyrics / Queue open**: the panel replaces the player at full width, with no card behind it. Header: a small rounded-square artwork (r 12) inside a thin progress track (tap it to go back to the player), "NOW PLAYING" with title and artist; on the right the panel's name ("LYRICS" / "UP NEXT") over one line about it ("Tap a line to jump to it" / "2 queued · 6 min", "Shuffle" or "In order") and **Clear** for a queue you built. The header stays put when switching Lyrics ⇄ Queue.
    - **Lyrics**: 44 sp bold lines (32 sp compact), left aligned; the sung line holds a focus line 30% down, the others shrink to 86% and fade with distance (sung lines fade faster); tap a line to seek. Empty / loading: a round glyph with "No lyrics for this song" / "Finding lyrics…".
    - **Up Next**: numbered tiles (76 dp, r 18, flat `text` 8% fill; 64 dp compact), two columns when the panel is ≥ 880 dp wide, one otherwise: number (first one accent), artwork (r 10), title / artist, length, or move up / move down / remove for a queue you built. Tap plays, long press opens the song's options.
    - Tap the toggle again or press Back to close.
  - **Song lists** (car and phone): 50 rows at a time; the next 50 load automatically on reaching the end.
  - **Song / station rows** (car and phone): no heart or ⋯ button; long press shows the actions.
  - Video mode: full-bleed video with auto-hiding overlay controls. Gestures: swipe ←/→ next/previous, double-tap play/pause.
- **Driving side** (`DriveSide`, Settings → Headunit → Driving side; default right-hand drive): navigation and primary controls sit on the driver's side, artwork and lists on the passenger side. Right-hand drive = sidebar, Settings list, Equalizer header, Now Playing controls and the queue sheet on the right; left-hand drive mirrors all of them. In Now Playing the top bar is fixed (close left, toggles right); the dial is always on the left and a panel takes the full width. Only placement is mirrored: text, icons and arrows keep their normal direction.
- **Queue sheet** (`CarQueueSheet`): 480 dp sheet from the capsule, sliding in from the driver's side; reorder, remove, clear.
- **Settings** (`CarSettingsScreen`): master-detail — 300 dp section list (Appearance, Playback, Driving & Volume, Headunit, Library & Storage, Equalizer & Audio, About) + section content. Compact (screen < 900 dp wide, e.g. the headunit at density 280): the list becomes a 72 dp icon rail (back + one 40–48 dp row per section, 22 dp glyphs; the open section's name is the 26 sp detail title), cards use 16 dp padding, 14/12 sp labels, 40 dp choice chips and pill buttons with 13 sp text, and the reused mobile cards drop the 1.2× text boost; includes Screen Orientation mode selector (Auto / Landscape / Portrait) and TV remote D-pad focus traversal.
- **Equalizer** (`CarEqualizerScreen`): liquid glass design system across Mobile and Car/TV, enable switch, preset chips with TV remote focus, single-Canvas 10-band editor with curve, HPF / bass normaliser / soundstage / time-alignment chips.
- **Dialogs**: `CarSongActionSheet` (600 dp, 2-up 64 dp action tiles); delete confirmation `LiquidAlertDialog` capped at 560 dp.

### 2.1 Phone Now Playing (portrait, `MobileGlassNowPlaying`)

There is no separate Drive HUD on the phone. The mini-player opens the Now Playing modal, and anything that used to
request Drive Mode (restoring a playing session, old entry points) is mapped to that same modal in `MobileGlassMusicApp`.

- Grab handle, large artwork (settles back when paused) with favourite and playback-mode buttons in bottom-right corner, title/artist with radio button and (streams) download button to the right.
- Liquid glass scrubber with format badge, previous / play-pause / next.
- Bottom strip morphs the upper area between artwork, synced lyrics and the Playing Next queue; the audio output button opens the system output picker.
- Drag the top area down or press Back to dismiss.

---

### 2.4 Queue (`QueueDrawer` on phone, `CarQueueSheet` on the car)

- Slides in from bottom (Mobile) or right-side sheet (Car).
- Displays active playing queue with drag-to-reorder handles and swipe-to-dismiss.
- Current active playing track highlighted with accent color bar and animated equalizer indicator.

---

### 2.5 10-Band Graphic Equalizer (`EqualizerScreen` on phone, `CarEqualizerScreen` on the car)

- Real-time OpenSL ES native audio engine parametric EQ.
- Automotive-sized vertical sliders for 10 frequency bands (31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz).
- Pre-allocated preset pills (Flat, Bass Boost, Rock, Pop, Classical, Vocal, Heavy Metal).
- Bass Boost & Virtualizer dial knobs.

---

### 2.6 Radio Explorer Screen (`RadioScreen`)

- Live internet radio station browser categorized by Genre, Country, and Language.
- Buffering status indicator and direct-stream OpenSL ES buffer monitoring.

---

### 2.7 Settings Screen (`MobileSettingsScreen` on phone, `CarSettingsScreen` on the car)

- **Audio Engine Diagnostics**: Native OpenSL ES status, buffer latency, sample rate.
- **Auto-Download Setting**: Switch to automatically download songs listened to for at least 1 minute (bypasses already downloaded songs).
- **Video Playback Settings**: Switch for preferring music videos over album art when available.
- **Cache Management**: Display artwork cache size and one-tap cache flush.
- **Theme & Appearance**: High-contrast dark automotive mode options.

---

## 3. Performance & Hardware Constraints (Automotive Headunit)

All layouts must strictly respect the hardware constraints defined in `AGENTS.md`:
1. **Flat Solid Colors**: Never use multi-stop gradients on repeated items.
2. **Precomputed Shapes**: All `RoundedCornerShape` and `BorderStroke` instances must remain top-level constants.
3. **No Redundant Clipping**: Never stack `.clip(shape)` before `.background(..., shape)`.
4. **Leaf-Scoped State**: All fast-updating state flows (`positionMs`, seek progress) must only trigger leaf composables.
5. **No Layout Shift**: Album art containers, Up Next cards, and transport controls must have fixed dimension constraints to prevent layout jump or shifting when metadata or lyrics update.

---

## 4. Layout Freeze Protocol

Any future agent, developer, or automated prompt MUST adhere to the following protocol:
1. **No Layout Edits Without Asking**: Do NOT alter composable layouts, modifier sizes, paddings, arrangements, colors, or structural hierarchies.
2. **Prompting the User**: If a feature or request necessitates a layout modification, the agent must explain the proposed change and wait for user authorization before touching layout files.


> Headunit glass (API 31+): the playback capsule, queue sheet and song-action sheet are frosted (vibrancy + blur over the recorded library list, no lens/border/shadow). Below API 31 (e.g. Android 9) they stay flat solid panels and no backdrop is captured.
