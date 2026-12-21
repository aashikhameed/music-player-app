package com.aashik.music.ui.car.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.aashik.music.model.DriveSide
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aashik.music.ui.designsystem.Text
import com.aashik.music.ui.mobile.glass.AppThemeMode
import com.aashik.music.ui.mobile.glass.LiquidGlassConfig
import com.aashik.music.ui.mobile.glass.LocalGlassConfig
import com.aashik.music.ui.mobile.glass.MobileTheme
import com.aashik.music.ui.mobile.screens.MobileAboutSettingsCard
import com.aashik.music.ui.mobile.screens.MobileHeadunitSettingsCard
import com.aashik.music.ui.mobile.screens.MobileLibraryStorageSettingsCard
import com.aashik.music.ui.mobile.screens.MobilePlaybackSettingsCard
import com.aashik.music.ui.mobile.screens.MobileSpeedVolumeSettingsCard
import com.aashik.music.viewmodel.MusicViewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** Flat cards on the headunit: no blur / lens on the settings surfaces (AGENTS.md §7). */
private val CarFlatCardGlass = LiquidGlassConfig(
    blurRadius = 0.dp,
    refractionHeight = 0.dp,
    refractionAmount = 0.dp,
    chromaticAberration = false,
    surfaceAlpha = 1f
)

private enum class CarSettingsSection(val label: String, val icon: ImageVector) {
    APPEARANCE("Appearance", Icons.Rounded.Palette),
    PLAYBACK("Playback", Icons.Rounded.PlayCircle),
    DRIVING("Driving & Volume", Icons.Rounded.Speed),
    HEADUNIT("Headunit", Icons.Rounded.DirectionsCar),
    LIBRARY("Library & Storage", Icons.Rounded.LibraryMusic),
    AUDIO("Equalizer & Audio", Icons.Rounded.GraphicEq),
    ABOUT("About", Icons.Rounded.Info)
}

/**
 * Master-detail settings: section list on the left, that section's controls on the right.
 * Every legacy headunit setting is here (the cards are the same ones the mobile UI uses).
 */
@Composable
internal fun CarSettingsScreen(viewModel: MusicViewModel, onClose: () -> Unit) {
    var section by rememberSaveable { mutableStateOf(CarSettingsSection.APPEARANCE) }
    val backdrop = rememberLayerBackdrop()
    // D-pad / TV remote: start on the open section in the section list, so Up/Down picks a
    // section and Right (Left when mirrored) moves into its controls.
    val sectionFocus = remember { FocusRequester() }

    Box(Modifier.fillMaxSize().dpadFocusScope(sectionFocus)) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(MobileTheme.background))
        val driveSide by viewModel.driveSide.collectAsState()
        // Narrow headunits (1280×720 at density 280 ≈ 731 dp): icon rail, smaller type and touch targets.
        // Read from the configuration, not layout constraints: a density change keeps the same pixel
        // constraints and the activity handles it in place, so constraints alone would not re-run.
        val compact = LocalConfiguration.current.screenWidthDp.dp < SettingsCompactWidth
        CompositionLocalProvider(
            LocalLayoutDirection provides if (driveSide == DriveSide.RIGHT) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalSettingsCompact provides compact
        ) {
        Row(Modifier.fillMaxSize()) {
            val detailSlot = Modifier.weight(1f).fillMaxHeight()
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            // ── Master: section list on the driver's side (solid panel, like the library sidebar) ──
            if (compact) SettingsRail(section, sectionFocus, onSelect = { section = it }, onClose = onClose) else Column(
                Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .background(MobileTheme.panel)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
                    CarIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onClose, filled = true, glyph = 26.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("Settings", color = MobileTheme.text, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
                }
                Spacer(Modifier.height(8.dp))
                CarSettingsSection.entries.forEach { s ->
                    val selected = s == section
                    val interaction = remember { MutableInteractionSource() }
                    val isFocused by interaction.collectIsFocusedAsState()
                    val isHighlighted = selected || isFocused
                    val fill by animateColorAsState(
                        when {
                            selected -> carSelectedFill
                            isFocused -> MobileTheme.accent.copy(alpha = 0.25f)
                            else -> Color.Transparent
                        },
                        tween(200), label = "setFill"
                    )
                    val tint = if (isHighlighted) MobileTheme.accent else MobileTheme.text
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(CarDims.SidebarRowHeight)
                            .then(if (selected) Modifier.focusRequester(sectionFocus) else Modifier)
                            .clip(CarSidebarItemShape)
                            .background(fill)
                            .clickable(interactionSource = interaction, indication = null) { section = s }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CarGlyph(s.icon, null, tint, 24.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(s.label, color = tint, fontSize = 17.sp, fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium)
                    }
                }
            }
            }

            // ── Detail ──
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, LocalGlassConfig provides CarFlatCardGlass) {
                AnimatedContent(
                    targetState = section,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                    label = "carSettings",
                    modifier = detailSlot
                ) { s ->
                    LazyColumn(
                        Modifier.fillMaxSize().statusBarsPadding(),
                        contentPadding = if (compact) PaddingValues(start = 20.dp, end = 24.dp, top = 12.dp, bottom = 24.dp)
                        else PaddingValues(start = 32.dp, end = 48.dp, top = 20.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp)
                    ) {
                        item {
                            Text(s.label, color = MobileTheme.text, fontSize = if (compact) 26.sp else 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
                                modifier = Modifier.padding(bottom = if (compact) 0.dp else 4.dp))
                        }
                        when (s) {
                            CarSettingsSection.APPEARANCE -> {
                                item { AppearanceCard(viewModel) }
                                item { AlbumArtCard(viewModel) }
                                item { AntDensityCard(viewModel) }
                            }
                            CarSettingsSection.PLAYBACK -> item { CarScaledText { MobilePlaybackSettingsCard(viewModel, backdrop) } }
                            CarSettingsSection.DRIVING -> item { CarScaledText { MobileSpeedVolumeSettingsCard(viewModel, backdrop) } }
                            CarSettingsSection.HEADUNIT -> {
                                item { OrientationCard(viewModel) }
                                item { DriveSideCard(viewModel) }
                                item { CarScaledText { MobileHeadunitSettingsCard(viewModel, backdrop, showDriveSide = false) } }
                            }
                            CarSettingsSection.LIBRARY -> {
                                item { LibraryCard(viewModel) }
                                item { CarScaledText { MobileLibraryStorageSettingsCard(viewModel, backdrop) } }
                            }
                            CarSettingsSection.AUDIO -> item { AudioCard(viewModel) }
                            CarSettingsSection.ABOUT -> {
                                item { CarScaledText { MobileAboutSettingsCard(viewModel, backdrop) } }
                                item { SystemCard() }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * The reused mobile cards use 11–14 sp text; enlarge it 1.2× for the headunit's viewing distance.
 * Not on a compact (high-density) screen, where that text is already large enough.
 */
@Composable
private fun CarScaledText(content: @Composable () -> Unit) {
    if (LocalSettingsCompact.current) return content()
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * 1.2f), content = content)
}

private val SettingsCompactWidth = 900.dp
private val SettingsRailWidth = 72.dp
/** True on narrow headunits: the section list is an icon rail and type / touch targets step down. */
private val LocalSettingsCompact = staticCompositionLocalOf { false }

/** Compact section list: back plus one icon per section; the open section's name is the detail title. */
@Composable
private fun SettingsRail(section: CarSettingsSection, sectionFocus: FocusRequester, onSelect: (CarSettingsSection) -> Unit, onClose: () -> Unit) {
    BoxWithConstraints(
        Modifier
            .width(SettingsRailWidth)
            .fillMaxHeight()
            .background(MobileTheme.panel)
            .statusBarsPadding()
    ) {
        // Back + seven sections share the height: rows shrink to 40 dp before the rail has to scroll
        val row = ((maxHeight - 32.dp) / 8).coerceIn(40.dp, 48.dp)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CarIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onClose, filled = true, size = row, glyph = 20.dp)
            Spacer(Modifier.height(8.dp))
            CarSettingsSection.entries.forEach { s ->
                val selected = s == section
                val interaction = remember { MutableInteractionSource() }
                val isFocused by interaction.collectIsFocusedAsState()
                val fill by animateColorAsState(
                    when {
                        selected -> carSelectedFill
                        isFocused -> MobileTheme.accent.copy(alpha = 0.25f)
                        else -> Color.Transparent
                    },
                    tween(200), label = "railFill"
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(row)
                        .then(if (selected) Modifier.focusRequester(sectionFocus) else Modifier)
                        .clip(CarSidebarItemShape)
                        .background(fill)
                        .clickable(interactionSource = interaction, indication = null) { onSelect(s) },
                    contentAlignment = Alignment.Center
                ) {
                    CarGlyph(s.icon, s.label, if (selected || isFocused) MobileTheme.accent else MobileTheme.text, 22.dp)
                }
            }
        }
    }
}

// ─── Car-specific cards (flat panel, same look as the reused mobile cards) ────

@Composable
private fun CarCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val compact = LocalSettingsCompact.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(MobileTheme.panel, CarCardShape)
            .padding(if (compact) 16.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp)
    ) {
        Text(title, color = MobileTheme.textSecondary, fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        content()
    }
}

@Composable
private fun Label(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    val compact = LocalSettingsCompact.current
    Column(modifier) {
        Text(title, color = MobileTheme.text, fontSize = if (compact) 14.sp else 16.sp, fontWeight = FontWeight.Medium)
        if (subtitle != null) {
            Text(subtitle, color = MobileTheme.textSecondary, fontSize = if (compact) 12.sp else 13.sp, lineHeight = if (compact) 16.sp else 17.sp)
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    val isHighlighted = selected || isFocused
    val fill by animateColorAsState(
        when {
            selected -> carSelectedFill
            isFocused -> MobileTheme.accent.copy(alpha = 0.28f)
            else -> carIdleFill
        },
        tween(200), label = "chipFill"
    )
    val tint = if (isHighlighted) MobileTheme.accent else MobileTheme.text
    val compact = LocalSettingsCompact.current
    Row(
        modifier
            .height(if (compact) 40.dp else 48.dp)
            .clip(CarPillShape)
            .background(fill)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            CarGlyph(icon, null, tint, if (compact) 18.dp else 20.dp)
            Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
        }
        Text(label, color = tint, fontSize = if (compact) 13.sp else 15.sp, fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}

/** Ant clock crowd size: fewer ants means less drawing on slow headunits. */
@Composable
private fun AntDensityCard(viewModel: MusicViewModel) {
    val density by viewModel.antDensity.collectAsState()
    CarCard("ANT CLOCK") {
        Label("Ants per tile", "Fewer ants is lighter on slow headunits.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(3 to "Many", 2 to "Fewer", 1 to "Few").forEach { (n, label) ->
                ChoiceChip(label, density == n, Modifier.weight(1f)) { viewModel.setAntDensity(n) }
            }
        }
    }
}

/** Orientation mode picker: Auto (unlocked), Landscape, Portrait. */
@Composable
private fun OrientationCard(viewModel: MusicViewModel) {
    val orientation by viewModel.appOrientation.collectAsState()
    CarCard("SCREEN ORIENTATION") {
        Label(
            "Screen Orientation",
            orientation.summary
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            com.aashik.music.model.AppOrientation.entries.forEach { option ->
                ChoiceChip(option.label, orientation == option, Modifier.weight(1f)) { viewModel.setAppOrientation(option) }
            }
        }
    }
}

/** Driving side picker: each option shows a miniature of the Now Playing layout it produces. */
@Composable
private fun DriveSideCard(viewModel: MusicViewModel) {
    val side by viewModel.driveSide.collectAsState()
    CarCard("DRIVING SIDE") {
        Label(
            "Where does the driver sit?",
            "Navigation and controls move to the driver's side so they stay in easy reach. Artwork and lists go to the passenger side."
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (LocalSettingsCompact.current) 10.dp else 16.dp)) {
            DriveSide.entries.forEach { option ->
                DriveSideOption(option, selected = side == option, modifier = Modifier.weight(1f)) { viewModel.setDriveSide(option) }
            }
        }
    }
}

@Composable
private fun DriveSideOption(option: DriveSide, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    val isHighlighted = selected || isFocused
    val fill by animateColorAsState(
        when {
            selected -> carSelectedFill
            isFocused -> MobileTheme.accent.copy(alpha = 0.28f)
            else -> carIdleFill
        },
        tween(200), label = "sideFill"
    )
    val accent = MobileTheme.accent
    val screen = MobileTheme.background
    val ink = MobileTheme.text
    val compact = LocalSettingsCompact.current
    Column(
        modifier
            .clip(CarCardShape)
            .background(fill)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(if (compact) 10.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        // Miniature of the Now Playing stage for this driving side
        Canvas(Modifier.fillMaxWidth().height(if (compact) 96.dp else 116.dp)) {
            val pad = 10.dp.toPx()
            val corner = CornerRadius(12.dp.toPx())
            drawRoundRect(screen, size = size, cornerRadius = corner)
            val driverLeft = option == DriveSide.LEFT
            val controlsW = size.width * 0.40f
            val artSide = minOf(size.height - 2 * pad, size.width - controlsW - 3 * pad)
            val controlsX = if (driverLeft) pad else size.width - pad - controlsW
            val artX = if (driverLeft) size.width - pad - artSide else pad
            // artwork (passenger side)
            drawRoundRect(ink.copy(alpha = 0.16f), Offset(artX, pad), Size(artSide, artSide), CornerRadius(6.dp.toPx()))
            // controls (driver side): title, artist, seek track + progress, transport
            val bar = CornerRadius(3.dp.toPx())
            drawRoundRect(ink.copy(alpha = 0.60f), Offset(controlsX, pad + 2.dp.toPx()), Size(controlsW * 0.85f, 7.dp.toPx()), bar)
            drawRoundRect(ink.copy(alpha = 0.28f), Offset(controlsX, pad + 14.dp.toPx()), Size(controlsW * 0.55f, 5.dp.toPx()), bar)
            val seekY = size.height - pad - 44.dp.toPx()
            drawRoundRect(ink.copy(alpha = 0.18f), Offset(controlsX, seekY), Size(controlsW, 5.dp.toPx()), bar)
            drawRoundRect(accent, Offset(controlsX, seekY), Size(controlsW * 0.4f, 5.dp.toPx()), bar)
            val cy = size.height - pad - 15.dp.toPx()
            drawCircle(ink.copy(alpha = 0.35f), 6.dp.toPx(), Offset(controlsX + controlsW * 0.12f, cy))
            drawCircle(accent, 13.dp.toPx(), Offset(controlsX + controlsW * 0.5f, cy))
            drawCircle(ink.copy(alpha = 0.35f), 6.dp.toPx(), Offset(controlsX + controlsW * 0.88f, cy))
        }
        Column {
            Text(
                option.label,
                color = if (isHighlighted) MobileTheme.accent else MobileTheme.text,
                fontSize = if (compact) 15.sp else 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(option.summary, color = MobileTheme.textSecondary, fontSize = if (compact) 12.sp else 13.sp, lineHeight = if (compact) 16.sp else 17.sp)
        }
    }
}

@Composable
private fun AlbumArtCard(viewModel: MusicViewModel) {
    val showArt by viewModel.showAlbumArt.collectAsState()
    CarCard("SONG LIST") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(
                "Album art",
                if (showArt) "Shown in song lists" else "Hidden — lists scroll lighter",
                Modifier.weight(1f)
            )
            CarSwitch(checked = showArt, onCheckedChange = { viewModel.setShowAlbumArt(it) })
        }
    }
}

@Composable
private fun AppearanceCard(viewModel: MusicViewModel) {
    val themeMode by viewModel.themeMode.collectAsState()
    val glassBlur by viewModel.glassBlurRadius.collectAsState()
    val glassHeight by viewModel.glassRefractionHeight.collectAsState()
    val glassAmount by viewModel.glassRefractionAmount.collectAsState()
    val glassChromatic by viewModel.glassChromaticAberration.collectAsState()
    val glassAlpha by viewModel.glassSurfaceAlpha.collectAsState()

    CarCard("THEME") {
        Label(
            "Theme",
            when (themeMode) {
                AppThemeMode.LIGHT -> "Light contrast"
                AppThemeMode.DARK -> "Dark"
                AppThemeMode.ALBUM_ART -> "Tinted from the current song's artwork"
                AppThemeMode.AUTO -> "Light 06:00–18:00, dark at night"
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple(AppThemeMode.LIGHT, Icons.Rounded.LightMode, "Light"),
                Triple(AppThemeMode.DARK, Icons.Rounded.DarkMode, "Dark"),
                Triple(AppThemeMode.ALBUM_ART, Icons.Rounded.Palette, "Artwork"),
                Triple(AppThemeMode.AUTO, Icons.Rounded.Schedule, "Auto")
            ).forEach { (mode, icon, label) ->
                ChoiceChip(label, themeMode == mode, Modifier.weight(1f), icon) { viewModel.setAppThemeMode(mode) }
            }
        }
    }
    Spacer(Modifier.height(if (LocalSettingsCompact.current) 12.dp else 16.dp))
    // Glass Style presets: on the headunit they style the Now Playing seek slider (the only lens element).
    data class GlassPreset(val name: String, val blur: Float, val height: Float, val amount: Float, val chromatic: Boolean, val alpha: Float)
    val presets = remember {
        listOf(
            GlassPreset("Default", 8f, 24f, 24f, true, 0.4f),
            GlassPreset("Frosted", 24f, 6f, 10f, false, 0.75f),
            GlassPreset("Crystal", 4f, 28f, 40f, true, 0.35f),
            GlassPreset("Minimal", 0f, 0f, 0f, false, 0.85f)
        )
    }
    val active = presets.firstOrNull {
        it.blur == glassBlur && it.height == glassHeight && it.amount == glassAmount &&
            it.chromatic == glassChromatic && kotlin.math.abs(it.alpha - glassAlpha) < 0.01f
    }
    CarCard("LIQUID GLASS") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("Glass style", (active?.let { "${it.name} glass" } ?: "Custom glass") + " • used by the seek slider", Modifier.weight(1f))
            CarTextPillButton("Reset", accent = false, compact = LocalSettingsCompact.current) { viewModel.resetGlassSettings() }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            presets.forEach { p ->
                ChoiceChip(p.name, p == active, Modifier.weight(1f)) {
                    viewModel.setGlassPreset(p.blur, p.height, p.amount, p.chromatic, p.alpha)
                }
            }
        }
    }
}

@Composable
private fun LibraryCard(viewModel: MusicViewModel) {
    val songs by viewModel.songs.collectAsState()
    CarCard("MUSIC LIBRARY") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("Rescan device", (if (songs.size == 1) "1 track in the current view" else "${songs.size} tracks in the current view"), Modifier.weight(1f))
            CarTextPillButton("Rescan", compact = LocalSettingsCompact.current) { viewModel.refetchSongs() }
        }
    }
}

@Composable
private fun AudioCard(viewModel: MusicViewModel) {
    val eqEnabled by viewModel.isEqualizerEnabled.collectAsState()
    CarCard("SOUND") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(
                "Equalizer",
                (if (eqEnabled) "On" else "Off") + " • 10-band EQ, door-speaker HPF, cabin soundstage, bass normaliser",
                Modifier.weight(1f)
            )
            CarTextPillButton("Open", compact = LocalSettingsCompact.current) { viewModel.openEqualizer() }
        }
    }
}

/** Hardware / engine diagnostics (legacy SystemInfoSection + the HUD latency readout, decision D5). */
@Composable
private fun SystemCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    // Read from the device so the card is true on a phone, a TV and a headunit alike
    val platform = remember {
        val device = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL).filter { it.isNotBlank() }.joinToString(" ")
        "$device • Android ${android.os.Build.VERSION.RELEASE} • ${android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown ABI"}"
    }
    val pipeline = remember {
        val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        val rate = am.getProperty(android.media.AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
        val frames = am.getProperty(android.media.AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()
        val out = if (rate != null && rate > 0 && frames != null && frames > 0) {
            "%.1f kHz • %.1f ms output buffer".format(rate / 1000f, frames * 1000f / rate)
        } else "output format unavailable"
        "$out • 96 KB lock-free ring buffer"
    }
    CarCard("SYSTEM") {
        Label("Platform", platform)
        Label("Audio core", "C++ OpenSL ES 1.1 + Direct Form II transposed biquad DSP")
        Label("Audio pipeline", pipeline)
        Label("Storage & cache", "SQLite WAL • NEON JPEG artwork cache • RGB_565 thumbnails")
    }
}
