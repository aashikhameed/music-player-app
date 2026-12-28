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
  - **Top bar** (52 dp): back chevron, 24 dp glyph, then **Radio from this song** 26 dp glyph (left; accent when on); clock, 20 sp (centre); download (streams and saved downloads only), **Lyrics** and **Queue** 26 dp glyphs (right). No heart or ⋯ in the HUD; long press a song in a list for its actions.
  - **Default** (Orbit): two rows. Top row: the dial at the left (≤ 620 dp, ≤ 44% of width, sized to leave room for the transport row) with the song title (two lines max) and artist · album centred in the remaining width. Bottom row: transport (−10 s, previous, play/pause, next, +10 s) centred, with **Shuffle** and **Repeat one** (accent when on) centred in the free space on its left and right. Elapsed / total time sits on the artwork, bottom right, on a flat dark pill (22 sp / 14 sp; 18 / 12 compact). No radio label and no footer button row.
  - **Lyrics / Queue open**: the panel replaces the player at full width, with no card behind it. Header: a small rounded-square artwork (r 12) inside a thin progress track (tap it to go back to the player), "NOW PLAYING" with title and artist; on the right the panel's name ("LYRICS" / "UP NEXT") over one line about it ("Tap a line to jump to it" / "2 queued · 6 min", "Shuffle" or "In order") and **Clear** for a queue you built. The header stays put when switching Lyrics ⇄ Queue.
    - **Lyrics**: 44 sp bold lines (32 sp compact), left aligned; the sung line holds a focus line 30% down, the others shrink to 86% and fade with distance (sung lines fade faster); tap a line to seek. Empty / loading: a round glyph with "No lyrics for this song" / "Finding lyrics…".
    - **Up Next**: numbered tiles (76 dp, r 18, flat `text` 8% fill; 64 dp compact), two columns when the panel is ≥ 880 dp wide, one otherwise: number (first one accent), artwork (r 10), title / artist, length, or move up / move down / remove for a queue you built. Tap plays, long press opens the song's options.
    - Tap the toggle again or press Back to close.
  - **Song lists** (car and phone): 50 rows at a time; the next 50 load automatically on reaching the end.
  - **Song / station rows** (car and phone): no heart or ⋯ button; long press shows the actions.
  - Video mode: full-bleed video; a tap shows or hides (auto-hides after 4.5 s) a top bar — back, title and artist, clock, favourite, download, **Audio only** (turns Play Music Videos off), queue, ⋯ — and a bottom strip with the seek line and times over shuffle/repeat, previous, ±10 s, play/pause, next and Start radio. No panel behind either. Gestures: swipe ←/→ next/previous, double-tap play/pause.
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

## Car screensaver (headunit)
- Full-screen black overlay on top of everything, shown after 30 s / 1 / 2 / 5 min without touches while music is playing (not while Settings, Equalizer or the Queue are open). Any touch or Back leaves it; the waking touch is swallowed. Content drifts ±36 dp over minutes to avoid burn-in. Flat colours only.
- Opened from the sparkle icon in the Now Playing top bar, right of the radio button (no Settings entry and no automatic start): full-screen, swipe left/right between the two styles (Ant clock, Minimal), round **X** overlay top-right to close, only page dots as an overlay at the bottom centre — both tinted with the cover's colour and fading to 30% after 4 s without a touch (any touch brings them back); the style shown last is remembered and reopens first (default Ant clock): **Minimal** (dim 44 sp clock and song only), **Ant clock** (three ants per lit cell of a 5×7 dot-matrix time, tinted from the cover art on a full-screen ant-nest cross-section (sky with clouds that drift and fade in and out over a light, endless drizzle — sun and blue sky 06:00–18:00, moon and stars otherwise — hills, grass and three mounds with entrance holes; soil with layers, pebbles, rocks, roots, walled tunnels and chambers with eggs; painted once at half resolution and stretched, fading to dark from the middle down; only the clouds and drizzle animate, at 30 fps and never stopped; if a settled clock can't hold ~22 fps for 2 s the ants drop from 3 to 2 per tile, retried after 10 s, then 20, 40 … 80 s) — ants come out of the three entrance holes and the spare ones walk back in; ants walk in zig-zag from any screen edge; a tap on an ant scatters just that digit inside its own block and it re-forms; a tap elsewhere wakes the car; when the time changes only the changed digit's ants scatter and re-form; settled ants are perfectly still and cached in a bitmap layer, so an idle clock draws no frames).


## Car library title row & HUD bar (2026-12-21)
- Library title row is 68 dp tall: title 24 sp bold, subtitle 12 sp, search button 44 dp (glyph 22 dp).
- Now Playing top bar is an absolutely positioned overlay (fixed x offsets for back / radio / screensavers); the body is padded below it.
- HUD play/pause is a plain glyph (no accent disc), glyph = 95% of the 104 dp / 76 dp key.

### Ant clock render budget (2026-12-21)
No visual change. Nest bitmap and ant sprite sheet are built off the main thread (nest: half-res, opaque). Sprites are pre-rotated (24 headings × 9 frames at on-screen size) and blitted unfiltered; parked-ant cache covers only the clock block; drizzle is one native drawLines call; the sky keeps its own graphics layer (measured: removing it made frames ~4x slower).

### Ant clock density option (2026-12-21)
Settings > Appearance has an "ANT CLOCK" card (Many / Fewer / Few = 3 / 2 / 1 ants per tile, pref `ant_density`). The low-power fallback still caps at 2.

### Surface critters (2026-12-21)
Ant clock: every 5-15 s a frog or grasshopper hops across the grass strip (one at a time, random side/species), drawn from a pre-baked sprite sheet inside the 30 fps sky canvas.

### Ant clock redesign (2026-12-28)
Supersedes the nest description above where they differ.
- **Digits are dug galleries**: a cell opens (near-black `TunnelCol`, thin light rim) once an ant has settled in it and joins its open neighbours; it closes again when the digit scatters. Drawn into the cached parked-ant layer, so a settled clock costs nothing extra. The ants of a cell are spread evenly instead of clumped.
- **Nest stays clear of the clock**: side shafts run down the left and right margins to a pantry, nursery, egg room and queen's chamber in the corners; the middle entrance is a short shaft ending above the digits. Stones and chambers avoid the digits and the song line.
- **Light**: soil is visible (warm brown by day, darker at night) and falls off with depth in wavy layers; graded sky, two hill ranges, sun / moon with a soft halo, curved grass tufts, a few flowers. Colours live in `NestDay` / `NestNight`. Scenery is drawn for 1280x720 and scaled to other screens.
- Song title is 85% white. Entrances, clock size and position, critters, clouds, drizzle, X and page dots are unchanged.

### Premium screensavers (2026-12-28)
Supersedes the two sections above where they differ.
- **Ant clock digits**: smooth rounded numerals (`Glyph`, a centre line per digit) instead of the 5x7 dot matrix. Ants stand along the line in two lanes facing opposite ways (one lane on "Few"); each opens its own stretch. Galleries, shafts and chambers are carved the same way (`carve`): shaded upper lip, lit lower lip, floor catching light. Clock block and song line keep their size and position.
- **Nest**: four looks by hour (dawn 5-7, day 8-16, dusk 17-18, night), followed live: hazy hills, soft clouds, fine grass (no flowers), grained and mottled soil with a pool of light behind the clock, warm light in the chambers, darkened corners. Ants are shaded instead of outlined.
- **Minimal**: date (18 sp, cover tint) over a 150 sp Inter Regular clock, then 52 dp cover, title, artist and hairline progress, on black with a cover-tinted glow rising from below. Dims to 62% after 4 s without a touch; drifts up to 6 dp a minute against burn-in. Only the changed digit fades.
- Shared: Inter type; the current page dot is a 20 dp pill; the X sits on a dark disc over the Ant clock. Gradients exist only in bitmaps painted once off the main thread and in the cached ant layer.
- **Critters** (38 dp): shaded side profiles of a common frog and a meadow grasshopper, six poses each (sit, breathing / feelers moving, blink, crouch, leap, reach or glide with the hind wing open), pre-drawn into one sprite sheet lit for the time of day. The nose follows the arc of the hop, a small shadow stays on the ground, and hops never leave the top of the screen. Some rests last 2-4 s.
- **Two entrances**, left and right (12% and 88% of the width); the middle hole and its mound are gone, so the grass runs unbroken above the clock. Ants come and go through these two.
