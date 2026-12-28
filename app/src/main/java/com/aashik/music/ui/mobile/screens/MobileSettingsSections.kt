package com.aashik.music.ui.mobile.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aashik.music.service.AppUpdateManager
import com.aashik.music.service.StreamDownloadManager
import com.aashik.music.service.UpdateState
import com.aashik.music.ui.components.DownloadLocationDialog
import com.aashik.music.ui.mobile.glass.LiquidToggle
import com.aashik.music.ui.designsystem.Text
import com.aashik.music.ui.mobile.glass.LiquidButton
import com.aashik.music.ui.mobile.glass.raised
import com.aashik.music.ui.mobile.glass.LiquidSlider
import com.aashik.music.ui.mobile.glass.MobileTheme
import com.aashik.music.viewmodel.MusicViewModel
import kotlin.math.roundToInt

// Settings sections ported from the headunit SettingsScreen into the mobile style.

private val ChipShape = RoundedCornerShape(50)

private val SettingsCardShape = RoundedCornerShape(18.dp)

/** Solid settings card. */
@Composable
internal fun SettingsCardSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MobileTheme.raised, SettingsCardShape)
    ) { content() }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    SettingsCardSurface {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                color = MobileTheme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            content()
        }
    }
}

@Composable
private fun RowLabel(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = title, color = MobileTheme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        if (subtitle != null) {
            Text(text = subtitle, color = MobileTheme.textSecondary, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

/** One D-pad press moves a settings slider 5% of its range. */
private const val SettingsSliderKeyStep = 0.05f

/**
 * D-pad focus cue for a whole settings row: a rounded accent wash drawn just outside the row's
 * bounds, so focusing never shifts the layout. No border (AGENTS.md §7).
 */
private fun Modifier.rowFocusHighlight(focused: Boolean, color: Color): Modifier =
    if (!focused) this else drawBehind {
        val inset = Offset(10.dp.toPx(), 6.dp.toPx())
        drawRoundRect(
            color = color,
            topLeft = Offset(-inset.x, -inset.y),
            size = Size(size.width + 2 * inset.x, size.height + 2 * inset.y),
            cornerRadius = CornerRadius(12.dp.toPx())
        )
    }

/**
 * Toggle row. The switch is drag/tap only, so the row itself takes D-pad focus and
 * Enter / OK flips it; touch input is unchanged.
 */
@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .rowFocusHighlight(focused, MobileTheme.accent.copy(alpha = 0.16f))
            .onKeyEvent { e ->
                val isOk = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
                if (isOk && e.type == KeyEventType.KeyUp) onChange(!checked)
                isOk
            }
            .focusable(interactionSource = interaction),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowLabel(title, subtitle, Modifier.weight(1f).padding(end = 12.dp))
        LiquidToggle(selected = { checked }, onSelect = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val interaction = remember { MutableInteractionSource() }
            val isFocused by interaction.collectIsFocusedAsState()
            val isHighlighted = isSelected || isFocused
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(ChipShape)
                    .background(
                        when {
                            isFocused -> MobileTheme.accent.copy(alpha = 0.32f)
                            isSelected -> MobileTheme.accent.copy(alpha = 0.22f)
                            else -> MobileTheme.text.copy(alpha = 0.08f)
                        }
                    )
                    .clickable(interactionSource = interaction, indication = null) { onSelect(option) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(option),
                    color = if (isHighlighted) MobileTheme.accent else MobileTheme.text,
                    fontSize = 12.sp,
                    fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun ActionButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    LiquidButton(
        onClick = { if (enabled) onClick() },
        surfaceColor = if (focused) MobileTheme.accent.copy(alpha = 0.30f) else MobileTheme.text.copy(alpha = 0.10f),
        modifier = Modifier.onFocusChanged { focused = it.hasFocus }.height(34.dp)
    ) {
        Text(text, fontSize = 11.sp, color = if (enabled) MobileTheme.accent else MobileTheme.textTertiary)
    }
}

private fun formatClock(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024f * 1024f))
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024f)
    else -> "$bytes B"
}

// ─── PLAYBACK ─────────────────────────────────────────────────────────────────
@Composable
fun MobilePlaybackSettingsCard(viewModel: MusicViewModel) {
    val autoResume by viewModel.autoResume.collectAsState()
    val crossfade by viewModel.crossfadeSeconds.collectAsState()
    val sleepMinutes by viewModel.sleepTimerMinutes.collectAsState()
    val sleepRemaining by viewModel.sleepTimerRemainingSec.collectAsState()
    val playVideo by viewModel.playVideoForStreams.collectAsState()
    val maxQuality by viewModel.maxVideoQuality.collectAsState()

    SettingsCard("PLAYBACK") {
        ToggleRow(
            "Auto-Resume Last Track",
            "Restores the last song and position when the app starts",
            autoResume
        ) { viewModel.setAutoResume(it) }

        RowLabel(
            "Crossfade",
            if (crossfade > 0) "Blends songs over ${crossfade}s" else "Off — gapless playback"
        )
        ChipRow(listOf(0, 1, 2, 3, 5, 8), crossfade, { if (it == 0) "Off" else "${it}s" }) {
            viewModel.setCrossfadeSeconds(it)
        }

        RowLabel(
            "Sleep Timer",
            if (sleepMinutes > 0) "Pausing in ${formatClock(sleepRemaining)}" else "Off"
        )
        ChipRow(listOf(0, 15, 30, 45, 60), sleepMinutes, { if (it == 0) "Off" else "$it min" }) {
            viewModel.setSleepTimer(it)
        }

        ToggleRow(
            "Play Music Videos",
            "Shows the music video instead of artwork when the song has one",
            playVideo
        ) { viewModel.setPlayVideoForStreams(it) }

        if (playVideo) {
            RowLabel("Maximum Video Quality", "Resolution cap for smooth streaming")
            ChipRow(listOf("360p", "480p", "720p", "1080p"), maxQuality, { it }) {
                viewModel.setMaxVideoQuality(it)
            }
        }
    }
}

// ─── LIBRARY, DOWNLOADS & STORAGE ─────────────────────────────────────────────
@Composable
fun MobileLibraryStorageSettingsCard(viewModel: MusicViewModel) {
    val songs by viewModel.songs.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val isRefetching by viewModel.isRefetching.collectAsState()
    val refetchStatus by viewModel.refetchStatus.collectAsState()
    val preset by viewModel.downloadStoragePreset.collectAsState()
    val path by viewModel.downloadLocationPath.collectAsState()
    val autoDownload by viewModel.autoDownloadStreamTracks.collectAsState()
    val cacheSize by viewModel.artworkCacheSize.collectAsState()
    var pickerOpen by remember { mutableStateOf(false) }

    val presetLabel = when (preset) {
        StreamDownloadManager.PRESET_PUBLIC_MUSIC -> "Public Music"
        StreamDownloadManager.PRESET_PUBLIC_DOWNLOADS -> "Public Downloads"
        StreamDownloadManager.PRESET_APP_INTERNAL -> "App Storage"
        StreamDownloadManager.PRESET_CUSTOM -> "Custom Folder"
        else -> "Default Music"
    }

    SettingsCard("LIBRARY & STORAGE") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RowLabel(
                "Deep Rescan",
                refetchStatus ?: "${songs.size} ${if (songs.size == 1) "song" else "songs"} • ${folders.size} ${if (folders.size == 1) "folder" else "folders"} (internal + USB)",
                Modifier.weight(1f).padding(end = 12.dp)
            )
            ActionButton(if (isRefetching) "Scanning…" else "Refetch", enabled = !isRefetching) {
                viewModel.refetchSongs()
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Download Location", color = MobileTheme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(presetLabel, color = MobileTheme.accent, fontSize = 11.sp)
                Text(path, color = MobileTheme.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ActionButton("Change") { pickerOpen = true }
        }

        ToggleRow(
            "Auto-Download Listened Songs",
            "Saves online tracks after you listen for at least a minute",
            autoDownload
        ) { viewModel.setAutoDownloadStreamTracks(it) }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RowLabel(
                "Artwork Cache",
                "${formatBytes(cacheSize)} on disk",
                Modifier.weight(1f).padding(end = 12.dp)
            )
            ActionButton("Clear") { viewModel.clearArtworkCache() }
        }
    }

    if (pickerOpen) {
        DownloadLocationDialog(
            currentPreset = preset,
            currentPath = path,
            onSelectPreset = { p, custom ->
                viewModel.setDownloadStorage(p, custom)
                pickerOpen = false
            },
            onTestPath = { viewModel.testCustomPathWritable(it) },
            onDismiss = { pickerOpen = false }
        )
    }
}

// ─── HEADUNIT (LANDSCAPE) ─────────────────────────────────────────────────────
@Composable
fun MobileHeadunitSettingsCard(viewModel: MusicViewModel, showDriveSide: Boolean = true) {
    val autoHud by viewModel.autoHudEnabled.collectAsState()
    val hideDock by viewModel.hideBottomBar.collectAsState()
    val gridColumns by viewModel.gridColumns.collectAsState()
    val driveSide by viewModel.driveSide.collectAsState()
    val appOrientation by viewModel.appOrientation.collectAsState()

    SettingsCard("HEADUNIT & DISPLAY") {
        RowLabel("Screen Orientation", appOrientation.summary)
        ChipRow(com.aashik.music.model.AppOrientation.entries, appOrientation, { it.label }) { viewModel.setAppOrientation(it) }
        if (showDriveSide) {
            RowLabel("Driving side", driveSide.summary)
            ChipRow(com.aashik.music.model.DriveSide.entries, driveSide, { it.label }) { viewModel.setDriveSide(it) }
        }
        ToggleRow(
            "Auto HUD Drive Mode",
            "Switches to the Drive HUD after 20s of inactivity while playing",
            autoHud
        ) { viewModel.setAutoHudEnabled(it) }
        ToggleRow(
            "Hide Bottom Player Dock",
            "Gives the library the full screen on the headunit",
            hideDock
        ) { viewModel.setHideBottomBar(it) }
        RowLabel("Library Grid Columns", null)
        ChipRow(listOf(2, 3), gridColumns, { "$it columns" }) {
            if (it != gridColumns) viewModel.toggleGridColumns()
        }
        RowLabel(
            "Steering Mute Auto-Pause",
            "Pauses when the volume is muted from the steering wheel (always on)"
        )
    }
}

// ─── ABOUT: UPDATES & SYSTEM ──────────────────────────────────────────────────
@Composable
fun MobileAboutSettingsCard(viewModel: MusicViewModel) {
    val context = LocalContext.current
    val state by viewModel.updateState.collectAsState()
    val installed = remember {
        "v${AppUpdateManager.getInstalledVersionName(context)} (Build ${AppUpdateManager.getInstalledVersionCode(context)})"
    }

    SettingsCard("ABOUT") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val (subtitle, action) = when (val s = state) {
                is UpdateState.Checking -> "Checking for updates…" to null
                is UpdateState.UpdateAvailable -> "Update available: v${s.latestVersion}" to "Install"
                is UpdateState.Downloading -> "Downloading… ${s.progressPercent}%" to null
                is UpdateState.ReadyToInstall -> "Downloaded v${s.version}" to "Install"
                is UpdateState.UpToDate -> "Up to date (v${s.currentVersion})" to "Check"
                is UpdateState.Error -> s.message to "Retry"
                else -> "Installed $installed" to "Check"
            }
            RowLabel("App Updates", subtitle, Modifier.weight(1f).padding(end = 12.dp))
            if (action != null) {
                ActionButton(action) {
                    when (state) {
                        is UpdateState.UpdateAvailable, is UpdateState.ReadyToInstall ->
                            viewModel.downloadAndInstallUpdate(context)
                        else -> viewModel.checkForUpdates()
                    }
                }
            }
        }
        RowLabel(
            "Audio Engine",
            "C++ OpenSL ES • lock-free ring buffer • biquad DSP • SQLite WAL • NEON artwork cache"
        )
        RowLabel("Version", installed)
    }
}
