package com.aashik.music.ui.car.glass

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.graphics.TransformOrigin
import com.aashik.music.ui.AlbumArtImage
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import android.graphics.Bitmap
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.aashik.music.ui.mobile.glass.AppThemeMode
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FastForward
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aashik.music.model.PlaybackMode
import com.aashik.music.model.Song
import com.aashik.music.service.DownloadStatus
import com.aashik.music.ui.VideoPlayerView
import com.aashik.music.ui.designsystem.Text
import com.aashik.music.ui.mobile.glass.LiquidSlider
import com.aashik.music.ui.mobile.glass.MobileTheme
import com.aashik.music.viewmodel.MusicViewModel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val FavoriteRed = Color(0xFFFF375F)
private val DownloadedGreen = Color(0xFF30D158)
private val VideoScrim = Color(0x8C000000)
/** Flat dark pill behind the time on the artwork, so it reads on any cover. */
private val TimePillFill = Color(0x99000000)
private val TimePillShape = RoundedCornerShape(12.dp)
private val WashScrim = Color(0x8C000000)
private val OrbitMax = 620.dp
private val TabularDigits = TextStyle(fontFeatureSettings = "tnum")
private val HudBarHeight = 52.dp
/** HUD artwork at 70% brightness, so it sits back behind the controls. A colour filter: no extra layer or fill. */
private val HudArtDim = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(0.7f, 0.7f, 0.7f, 1f) })

/** NONE = stage (hero artwork + controls); LYRICS / UP_NEXT = split (compact left column + panel). */
private enum class CarPane { NONE, LYRICS, UP_NEXT }

/**
 * Car Now Playing / Drive HUD:
 *  - **Default** (Orbit): round artwork inside a seek ring (drag or tap the ring to seek) on the left;
 *    title, time, transport and actions on the right.
 *  - **Lyrics / Queue** (toggles, top right): the panel replaces the player. Tap again or Back to return.
 * Close: chevron (top left), swipe down or Back.
 * Gestures: swipe the artwork ← / → for next / previous, double-tap to play / pause.
 */
@Composable
internal fun CarNowPlaying(
    viewModel: MusicViewModel,
    albumArt: ImageBitmap?,
    onClose: () -> Unit,
    onSongActions: (Song) -> Unit
) {
    val song by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val playVideoForStreams by viewModel.playVideoForStreams.collectAsState()
    val currentVideoId by viewModel.currentVideoId.collectAsState()
    val currentSpeedKmh by viewModel.currentSpeedKmh.collectAsState()
    val isQueueOpen by viewModel.isQueueOpen.collectAsState()
    val isSpeedLockActive = currentSpeedKmh > 1.0f
    val isVideoActive = playVideoForStreams && !isSpeedLockActive &&
        (!currentVideoId.isNullOrBlank() || song?.isVideo() == true)

    var pane by rememberSaveable { mutableStateOf(CarPane.NONE) }
    BackHandler(enabled = pane != CarPane.NONE && !isQueueOpen) { pane = CarPane.NONE }
    val togglePane: (CarPane) -> Unit = { pane = if (pane == it) CarPane.NONE else it }

    // ── Video: controls auto-hide after 4.5 s while playing; tap toggles them ──
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteraction by remember { mutableLongStateOf(0L) }
    LaunchedEffect(song?.id) { controlsVisible = true; lastInteraction = System.currentTimeMillis() }
    LaunchedEffect(isVideoActive, controlsVisible, isPlaying, lastInteraction) {
        if (isVideoActive && controlsVisible && isPlaying) {
            delay(4500L)
            controlsVisible = false
        }
    }
    val toggleControls = {
        controlsVisible = !controlsVisible
        if (controlsVisible) lastInteraction = System.currentTimeMillis()
    }

    val backdrop = rememberLayerBackdrop()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var dy = 0f
                detectVerticalDragGestures(
                    onDragStart = { dy = 0f },
                    onDragEnd = { if (dy > 120f) onClose(); dy = 0f },
                    onDragCancel = { dy = 0f }
                ) { _, d -> dy += d }
            }
            .pointerInput(isVideoActive) {
                detectTapGestures(
                    onTap = { if (isVideoActive) toggleControls() },
                    onDoubleTap = { viewModel.togglePlayPause() }
                )
            }
    ) {
        // Background (recorded for the seek slider's lens)
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(if (isVideoActive) Color.Black else MobileTheme.background)
        ) {
            if (!isVideoActive) ArtworkWash(viewModel, albumArt)
        }

        if (isVideoActive) {
            VideoPlayerView(
                videoId = currentVideoId ?: song?.getVideoStreamId(),
                videoUrl = if (song?.isLocalVideo() == true) song?.path else null,
                viewModel = viewModel,
                onTap = toggleControls,
                modifier = Modifier.fillMaxSize()
            )
            AnimatedVisibility(visible = controlsVisible, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.fillMaxSize().background(VideoScrim))
            }
        }

        AnimatedVisibility(
            visible = !isVideoActive || controlsVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220))
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 16.dp)) {
                if (isVideoActive) {
                    VideoTopBar(viewModel = viewModel, song = song, onClose = onClose, onSongActions = onSongActions)
                    Spacer(Modifier.weight(1f))
                    VideoControlDeck(viewModel = viewModel, song = song, backdrop = backdrop)
                    Spacer(Modifier.height(16.dp))
                } else {
                    NowPlayingBody(
                        viewModel = viewModel,
                        song = song,
                        albumArt = albumArt,
                        isPlaying = isPlaying,
                        pane = pane,
                        onTogglePane = togglePane,
                        onClose = onClose,
                        backdrop = backdrop,
                        onSongActions = onSongActions,
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 16.dp)
                    )
                }
            }
        }

        // Queue in video mode slides in as a sheet (audio mode shows it in the Up Next panel).
        if (isVideoActive) {
            CarQueueSheet(visible = isQueueOpen, viewModel = viewModel, onClose = { viewModel.closeQueue() })
        }

    }

    // A queue opened in video mode carries over to the Up Next panel if video turns off.
    LaunchedEffect(isQueueOpen, isVideoActive) {
        if (isQueueOpen && !isVideoActive) {
            pane = CarPane.UP_NEXT
            viewModel.closeQueue()
        }
    }
}

// ─── Body: top bar, centred player, optional side panel ──────────────────────

@Composable
private fun NowPlayingBody(
    viewModel: MusicViewModel,
    song: Song?,
    albumArt: ImageBitmap?,
    isPlaying: Boolean,
    pane: CarPane,
    onTogglePane: (CarPane) -> Unit,
    onClose: () -> Unit,
    backdrop: Backdrop,
    onSongActions: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        AnimatedContent(
            targetState = pane,
            transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(140)) },
            // Switching Lyrics ⇄ Queue keeps the pane (and its header); only player ⇄ pane cross-fades
            contentKey = { it == CarPane.NONE },
            label = "npBody",
            modifier = Modifier.fillMaxSize().padding(top = HudBarHeight + 12.dp)
        ) { p ->
            if (p == CarPane.NONE) {
                Player(viewModel, song, albumArt, isPlaying, onSongActions, Modifier.fillMaxSize())
            } else {
                HudPane(viewModel, p, song, albumArt, onClosePane = { onTogglePane(p) }, onSongActions = onSongActions, modifier = Modifier.fillMaxSize())
            }
        }
        Box(Modifier.fillMaxWidth().height(HudBarHeight).align(Alignment.TopStart)) {
            CarIconButton(
                Icons.Rounded.ArrowBackIosNew, "Close Now Playing", onClick = onClose,
                size = HudBarHeight, glyph = 24.dp, modifier = Modifier.align(Alignment.CenterStart).offset(x = -(HudBarHeight - 24.dp) / 2)
            )
            // Fixed x positions (absolute), so the bar never shifts with the content below
            Box(Modifier.align(Alignment.CenterStart).offset(x = HudBarHeight - 10.dp)) { HudRadioButton(viewModel) }
            Box(Modifier.align(Alignment.CenterStart).offset(x = HudBarHeight * 2 - 6.dp)) {
                CarIconButton(
                    Icons.Rounded.AutoAwesome, "Screensavers", onClick = { viewModel.openScreensaverPicker() },
                    size = HudBarHeight, glyph = 26.dp, tint = MobileTheme.text.copy(alpha = 0.6f)
                )
            }
            CarClock(fontSize = 20f, modifier = Modifier.align(Alignment.Center))
            Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (song != null) DownloadButton(viewModel, song, size = HudBarHeight, glyph = 26.dp, filled = false)
                PaneToggle(Icons.Rounded.FormatQuote, "Lyrics", pane == CarPane.LYRICS) { onTogglePane(CarPane.LYRICS) }
                PaneToggle(Icons.AutoMirrored.Rounded.FormatListBulleted, "Queue", pane == CarPane.UP_NEXT) { onTogglePane(CarPane.UP_NEXT) }
            }
        }

    }
}

/** Soft wash of the cover's colours, only in the Artwork theme. One 4×4 bitmap stretched: cheap on the GPU. */
@Composable
private fun ArtworkWash(viewModel: MusicViewModel, albumArt: ImageBitmap?) {
    val themeMode by viewModel.resolvedThemeMode.collectAsState()
    if (themeMode != AppThemeMode.ALBUM_ART || albumArt == null) return
    val wash = remember(albumArt) {
        // Halve repeatedly so every source pixel counts; one big jump would sample only a few
        var bitmap = albumArt.asAndroidBitmap()
        while (bitmap.width > 8) bitmap = Bitmap.createScaledBitmap(bitmap, bitmap.width / 2, bitmap.height / 2, true)
        Bitmap.createScaledBitmap(bitmap, 4, 4, true).asImageBitmap()
    }
    Image(wash, contentDescription = null, contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Low, modifier = Modifier.fillMaxSize())
    Box(Modifier.fillMaxSize().background(WashScrim))
}

/** Radio from this song, in the top bar. */
@Composable
private fun HudRadioButton(viewModel: MusicViewModel, modifier: Modifier = Modifier) {
    val radioName by viewModel.activeRadioStationName.collectAsState()
    val radioLoading by viewModel.isRadioLoading.collectAsState()
    val radio = radioName != null
    CarIconButton(
        Icons.Rounded.Radio, "Radio from this song", onClick = { viewModel.startRadioForCurrentSong() },
        modifier = modifier, size = HudBarHeight, glyph = 26.dp, filled = radio, loading = radioLoading,
        tint = if (radio) MobileTheme.accent else MobileTheme.text.copy(alpha = 0.6f)
    )
}

/** Shuffle (left of the transport) or repeat-one (right of it). */
@Composable
private fun HudModeButton(viewModel: MusicViewModel, shuffleButton: Boolean, keys: HudKeys) {
    val mode by viewModel.playbackMode.collectAsState()
    val on = mode == if (shuffleButton) PlaybackMode.SHUFFLE else PlaybackMode.REPEAT_ONE
    val icon = when {
        shuffleButton -> Icons.Rounded.Shuffle
        on -> Icons.Rounded.RepeatOne
        else -> Icons.Rounded.Repeat
    }
    val name = if (shuffleButton) "Shuffle" else "Repeat one"
    CarIconButton(
        icon, if (on) "$name on" else "$name off",
        onClick = {
            val target = if (shuffleButton) PlaybackMode.SHUFFLE else PlaybackMode.REPEAT_ONE
            viewModel.setPlaybackMode(if (on) PlaybackMode.QUEUE else target)
        },
        size = keys.action, glyph = keys.actionGlyph, filled = on,
        tint = if (on) MobileTheme.accent else MobileTheme.text.copy(alpha = 0.6f)
    )
}

/** Lyrics / Queue toggle: a plain glyph, on a soft disc while its panel is open. */
@Composable
private fun PaneToggle(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    CarIconButton(
        icon, label, onClick = onClick, size = HudBarHeight, glyph = 26.dp,
        filled = selected, tint = if (selected) MobileTheme.accent else MobileTheme.text
    )
}

/** Orbit layout: two rows — artwork in its seek ring beside the title, then the transport. */
@Composable
private fun Player(
    viewModel: MusicViewModel,
    song: Song?,
    albumArt: ImageBitmap?,
    isPlaying: Boolean,
    onSongActions: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    // Shared by the ring (while dragging) and the time readout; only those two leaves read it
    val scrub = remember { mutableStateOf<Float?>(null) }
    BoxWithConstraints(modifier) {
        val compact = maxHeight < 440.dp
        val keys = if (compact) HudKeysCompact else HudKeysFull
        // Two rows: dial + title/artist on top, transport underneath. Ring takes what the transport leaves.
        val ring = minOf(maxHeight - keys.play - if (compact) 36.dp else 56.dp, maxWidth * 0.44f, OrbitMax)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.weight(1f).fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                OrbitRing(viewModel, song, albumArt, isPlaying, scrub, compact, Modifier.size(ring))
                // Centred between the dial and the right gutter, so both side gaps match
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // Full-size type even on the headunit: the top row has the whole right half for it
                    SongInfo(song, false, Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 12.dp))
                }
            }
            // Shuffle and repeat fill the space either side of the transport, centred in their halves
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { HudModeButton(viewModel, true, keys) }
                HudTransport(viewModel, isPlaying, keys)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { HudModeButton(viewModel, false, keys) }
            }
            Spacer(Modifier.height(if (compact) 14.dp else 24.dp))
        }
    }
}

/** Ring geometry, inside out: artwork, gap, progress ring, gap, dial ticks. */
private class OrbitGeometry(val stroke: Dp, val tickLong: Dp, val tickShort: Dp, val gap: Dp, val artGap: Dp, val artCorner: Dp) {
    val artInset get() = tickLong + gap + stroke + artGap
    /** Track corner, concentric with the artwork's: art radius + the gap + half the stroke. */
    val trackCorner get() = artCorner + artGap + stroke / 2
    val artShape = RoundedCornerShape(artCorner)
}
private val OrbitFull = OrbitGeometry(stroke = 10.dp, tickLong = 14.dp, tickShort = 7.dp, gap = 10.dp, artGap = 14.dp, artCorner = 28.dp)
private val OrbitCompact = OrbitGeometry(stroke = 8.dp, tickLong = 10.dp, tickShort = 5.dp, gap = 7.dp, artGap = 10.dp, artCorner = 20.dp)

/** Rounded square traced clockwise from the middle of its top edge, so length fraction = playback fraction. */
private fun roundedSquarePath(c: Offset, half: Float, corner: Float): Path = Path().apply {
    val l = c.x - half; val t = c.y - half; val r = c.x + half; val b = c.y + half
    val d = corner * 2f
    moveTo(c.x, t)
    lineTo(r - corner, t)
    arcTo(Rect(r - d, t, r, t + d), -90f, 90f, false)
    lineTo(r, b - corner)
    arcTo(Rect(r - d, b - d, r, b), 0f, 90f, false)
    lineTo(l + corner, b)
    arcTo(Rect(l, b - d, l + d, b), 90f, 90f, false)
    lineTo(l, t + corner)
    arcTo(Rect(l, t, l + d, t + d), 180f, 90f, false)
    close()
}

/** Track samples for hit-testing a touch to the nearest point along the track. */
private class OrbitTrack { var points: Array<Offset> = emptyArray() }

/**
 * Round artwork inside a 60-tick dial and a progress ring. Drag or tap the ring to seek.
 * Leaf: playback position is read only in the draw phase, so ticks redraw the ring without recomposing.
 */
@Composable
private fun OrbitRing(
    viewModel: MusicViewModel,
    song: Song?,
    albumArt: ImageBitmap?,
    isPlaying: Boolean,
    scrub: MutableState<Float?>,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val position = viewModel.positionFlow.collectAsState()
    val duration = viewModel.durationFlow.collectAsState()
    val g = if (compact) OrbitCompact else OrbitFull
    val accent = MobileTheme.accent
    val trackColor = MobileTheme.text.copy(alpha = 0.12f)
    val tickColor = MobileTheme.text.copy(alpha = 0.22f)
    val passedTick = accent.copy(alpha = 0.7f)
    val hole = MobileTheme.background
    val scrubbing by remember { derivedStateOf { scrub.value != null } }
    val knobGrow by animateFloatAsState(if (scrubbing) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "orbitKnob")
    val scope = rememberCoroutineScope()
    val track = remember { OrbitTrack() }
    var releaseToken by remember { mutableIntStateOf(0) }
    fun progress(): Float = scrub.value ?: duration.value.let { d -> if (d > 1L) (position.value.toFloat() / d).coerceIn(0f, 1f) else 0f }

    // Keep the knob where it was dropped until the player reports the new position
    LaunchedEffect(Unit) {
        snapshotFlow { position.value }.collect {
            val s = scrub.value ?: return@collect
            val d = duration.value
            if (d > 1L && kotlin.math.abs(it.toFloat() / d - s) < 0.02f) scrub.value = null
        }
    }

    Box(
        modifier
            .drawWithCache {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                val strokePx = g.stroke.toPx()
                val half = r - (g.tickLong + g.gap).toPx() - strokePx / 2f
                val path = roundedSquarePath(c, half, g.trackCorner.toPx())
                val measure = PathMeasure().apply { setPath(path, false) }
                val length = measure.length
                track.points = Array(240) { measure.getPosition(length * it / 240f) }
                val stroke = Stroke(strokePx, cap = StrokeCap.Round)
                val tickStroke = 2.dp.toPx()
                val tickStart = strokePx / 2f + g.gap.toPx()
                // 60 dial ticks just outside the track, square to it: every fifth is long
                val ticks = Array(60) { i ->
                    val d = length * i / 60f
                    val p = measure.getPosition(d)
                    val tan = measure.getTangent(d)
                    val n = Offset(tan.y, -tan.x) // outward for a clockwise track
                    val len = (if (i % 5 == 0) g.tickLong else g.tickShort).toPx()
                    p + n * tickStart to p + n * (tickStart + len)
                }
                val progressPath = Path()
                onDrawBehind {
                    val p = progress()
                    ticks.forEachIndexed { i, (from, to) ->
                        drawLine(if (i / 60f <= p && p > 0f) passedTick else tickColor, from, to, tickStroke, StrokeCap.Round)
                    }
                    drawPath(path, trackColor, style = stroke)
                    if (p > 0f) {
                        progressPath.reset()
                        measure.getSegment(0f, length * p, progressPath, true)
                        drawPath(progressPath, accent, style = stroke)
                    }
                    val knob = measure.getPosition(length * p)
                    drawCircle(accent, strokePx * (1f + 0.6f * knobGrow), knob)
                    drawCircle(hole, strokePx * 0.35f, knob)
                }
            }
            .pointerInput(Unit) {
                // Initial pass: a touch on the ring is claimed before the artwork swipe or the screen's double tap see it
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val c = Offset(size.width / 2f, size.height / 2f)
                    // Touches on the artwork itself are its swipe, not a seek
                    val artHalf = size.width / 2f - g.artInset.toPx() + 4.dp.toPx()
                    val onArt = kotlin.math.abs(down.position.x - c.x) < artHalf && kotlin.math.abs(down.position.y - c.y) < artHalf
                    if (onArt || duration.value <= 1L || track.points.isEmpty()) return@awaitEachGesture
                    down.consume()
                    var f = trackFraction(down.position, track.points)
                    // Grabbing the knob a hair either side of 12 o'clock means the end it is at, not the far end
                    val current = progress()
                    if (f > 0.97f && current < 0.5f) f = 0f else if (f < 0.03f && current > 0.5f) f = 1f
                    scrub.value = f
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        var next = trackFraction(change.position, track.points)
                        // Crossing 12 o'clock pins the knob to the end it came from instead of wrapping
                        if (f > 0.75f && next < 0.25f) next = 1f else if (f < 0.25f && next > 0.75f) next = 0f
                        f = next
                        scrub.value = f
                    }
                    // Stop short of the end: a drag should never skip the song
                    val d = duration.value
                    viewModel.seekTo((f * d).toLong().coerceAtMost(d - 2_000L).coerceAtLeast(0L))
                    val token = ++releaseToken
                    scope.launch { delay(1200); if (releaseToken == token) scrub.value = null }
                }
            }
            .semantics { contentDescription = "Seek ring" },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(g.artInset), contentAlignment = Alignment.Center) {
            HeroArt(viewModel, song, albumArt, isPlaying, Modifier.size(maxWidth), shape = g.artShape)
            Box(Modifier.size(maxWidth), contentAlignment = Alignment.BottomEnd) {
                OrbitTime(
                    viewModel, song, scrub, compact,
                    Modifier.padding(if (compact) 8.dp else 12.dp).background(TimePillFill, TimePillShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/** Fraction along the track (0 at the top centre, clockwise to 1) of the sample nearest [p]. */
private fun trackFraction(p: Offset, points: Array<Offset>): Float {
    var best = 0
    var bestD = Float.MAX_VALUE
    points.forEachIndexed { i, q ->
        val d = (q - p).getDistanceSquared()
        if (d < bestD) { bestD = d; best = i }
    }
    return best / points.size.toFloat()
}

/** Elapsed / total in fixed-width digits; follows the knob while the ring is dragged. Leaf: reads position. */
@Composable
private fun OrbitTime(viewModel: MusicViewModel, song: Song?, scrub: MutableState<Float?>, compact: Boolean, modifier: Modifier = Modifier) {
    val positionMs by viewModel.positionFlow.collectAsState()
    val durationMs by viewModel.durationFlow.collectAsState()
    // The player holds a 1 ms placeholder until a track is prepared; fall back to the song's own length
    val total = if (durationMs > 1L) durationMs else song?.duration ?: 0L
    val s = scrub.value
    val shown = when {
        s != null -> (s * total).toLong()
        durationMs > 1L -> positionMs
        else -> 0L
    }
    Row(modifier) {
        Text(
            if (total > 0L) carFormatTime(shown) else "LIVE",
            color = if (s != null) MobileTheme.accent else MobileTheme.text,
            fontSize = if (compact) 18.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
            style = TabularDigits,
            modifier = Modifier.alignByBaseline()
        )
        if (total > 0L) {
            Text(
                " / " + carFormatTime(total),
                color = MobileTheme.text.copy(alpha = 0.65f),
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Medium,
                style = TabularDigits,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

/** Title, artist and album. */
@Composable
private fun SongInfo(song: Song?, compact: Boolean, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = song,
        contentKey = { it?.id },
        transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 }) togetherWith fadeOut(tween(140)) },
        label = "npStageTitle",
        modifier = modifier
    ) { s ->
        val artist = s?.artist?.ifBlank { null } ?: "Unknown Artist"
        // The scanner uses the folder name for untagged files; "Downloads" says nothing
        val album = s?.album.orEmpty().takeUnless { it == "Downloads" }.orEmpty()
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                s?.title?.ifBlank { null } ?: "Not Playing",
                color = MobileTheme.text,
                fontSize = if (compact) 28.sp else 40.sp,
                lineHeight = if (compact) 34.sp else 48.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
            Text(
                listOf(artist, album).filter { it.isNotBlank() }.joinToString("  ·  "),
                color = MobileTheme.text.copy(alpha = 0.7f),
                fontSize = if (compact) 18.sp else 24.sp,
                lineHeight = if (compact) 24.sp else 30.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Widths of the five transport keys; the action row below reuses them so each action sits under a key. */
private class HudKeys(val seek: Dp, val skip: Dp, val play: Dp, val gap: Dp, val action: Dp, val actionGlyph: Dp) {
    val slots get() = listOf(seek, skip, play, skip, seek)
}
private val HudKeysFull = HudKeys(seek = 64.dp, skip = 80.dp, play = 104.dp, gap = 20.dp, action = 60.dp, actionGlyph = 32.dp)
private val HudKeysCompact = HudKeys(seek = 48.dp, skip = 56.dp, play = 76.dp, gap = 10.dp, action = 48.dp, actionGlyph = 26.dp)

/** −10 s · previous · play/pause (accent disc) · next · +10 s */
@Composable
private fun HudTransport(viewModel: MusicViewModel, isPlaying: Boolean, keys: HudKeys) {
    val dim = MobileTheme.text.copy(alpha = 0.6f)
    Row(horizontalArrangement = Arrangement.spacedBy(keys.gap), verticalAlignment = Alignment.CenterVertically) {
        CarIconButton(Icons.Rounded.Replay10, "Back 10 seconds", onClick = { viewModel.skipBackward10s() }, size = keys.seek, glyph = keys.seek * 0.6f, tint = dim)
        CarIconButton(Icons.Rounded.FastRewind, "Previous", onClick = { viewModel.playPreviousSong() }, size = keys.skip, glyph = keys.skip * 0.66f)
        CarIconButton(
            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            if (isPlaying) "Pause" else "Play",
            onClick = { viewModel.togglePlayPause() }, size = keys.play, glyph = keys.play * 0.95f
        )
        CarIconButton(Icons.Rounded.FastForward, "Next", onClick = { viewModel.playNextSong() }, size = keys.skip, glyph = keys.skip * 0.66f)
        CarIconButton(Icons.Rounded.Forward10, "Forward 10 seconds", onClick = { viewModel.skipForward10s() }, size = keys.seek, glyph = keys.seek * 0.6f, tint = dim)
    }
}

@Composable
private fun HeroArt(
    viewModel: MusicViewModel,
    song: Song?,
    albumArt: ImageBitmap?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = CarSheetShape
) {
    val pauseScale by animateFloatAsState(if (isPlaying) 1f else 0.97f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "heroScale")
    AnimatedContent(
        targetState = song?.id to albumArt,
        contentKey = { it.first },
        transitionSpec = {
            (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = 300f)) { it / 3 } + fadeIn(tween(220))) togetherWith fadeOut(tween(160))
        },
        label = "heroArt",
        modifier = modifier
    ) { (_, art) ->
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = pauseScale; scaleY = pauseScale }
                .clip(shape)
                .background(carIdleFill)
                .pointerInput(Unit) {
                    var accumulated = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { accumulated = 0f },
                        onDragEnd = {
                            if (accumulated < -60f) viewModel.playNextSong()
                            else if (accumulated > 60f) viewModel.playPreviousSong()
                            accumulated = 0f
                        },
                        onDragCancel = { accumulated = 0f }
                    ) { change, dragAmount ->
                        change.consume()
                        accumulated += dragAmount
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (art != null) Image(art, contentDescription = "Artwork", contentScale = ContentScale.Crop, colorFilter = HudArtDim, modifier = Modifier.fillMaxSize())
            else CarGlyph(Icons.Rounded.MusicNote, null, MobileTheme.textTertiary, 64.dp)
        }
    }
}

/** Lyrics / Up Next panel shown beside the player deck when toggled open. */
/**
 * Lyrics or Up Next in place of the player: a slim now-playing header (round artwork in a progress ring;
 * tap it to go back to the player) over the panel. The header stays put when switching panels.
 */
@Composable
private fun HudPane(
    viewModel: MusicViewModel,
    shown: CarPane,
    song: Song?,
    albumArt: ImageBitmap?,
    onClosePane: () -> Unit,
    onSongActions: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val userQueue by viewModel.userQueue.collectAsState()
    val mode by viewModel.playbackMode.collectAsState()
    val fromUserQueue = userQueue.isNotEmpty()
    val hasLyrics = viewModel.currentLyrics.collectAsState().value.isNotEmpty()
    val upcoming = remember(shown, userQueue, song, mode) {
        when {
            shown != CarPane.UP_NEXT -> emptyList()
            fromUserQueue -> userQueue
            else -> viewModel.getUpcomingSongs(40)
        }
    }
    BoxWithConstraints(modifier) {
        val compact = maxHeight < 440.dp
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MiniOrbit(
                    viewModel, albumArt,
                    Modifier
                        .size(if (compact) 56.dp else 72.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClosePane)
                        .semantics { contentDescription = "Back to player" }
                )
                Spacer(Modifier.width(if (compact) 14.dp else 20.dp))
                Column(Modifier.weight(1f)) {
                    PaneEyebrow("NOW PLAYING", compact)
                    Text(
                        song?.title?.ifBlank { null } ?: "Not Playing",
                        color = MobileTheme.text, fontSize = if (compact) 20.sp else 24.sp, lineHeight = if (compact) 24.sp else 30.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        song?.artist?.ifBlank { null } ?: "Unknown Artist",
                        color = MobileTheme.text.copy(alpha = 0.7f), fontSize = if (compact) 15.sp else 18.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(16.dp))
                // What the panel below is: its name, and a line about it
                Column(horizontalAlignment = Alignment.End) {
                    PaneEyebrow(if (shown == CarPane.LYRICS) "LYRICS" else "UP NEXT", compact)
                    val detail = when {
                        shown == CarPane.LYRICS -> if (hasLyrics) "Tap a line to jump to it" else null
                        upcoming.isEmpty() -> null
                        else -> queueSummary(upcoming, fromUserQueue, mode)
                    }
                    if (detail != null) {
                        Text(
                            detail, color = MobileTheme.textSecondary, fontSize = if (compact) 15.sp else 17.sp,
                            fontWeight = FontWeight.Medium, style = TabularDigits, maxLines = 1
                        )
                    }
                }
                if (shown == CarPane.UP_NEXT && fromUserQueue) {
                    Spacer(Modifier.width(16.dp))
                    CarTextPillButton("Clear", accent = false) { viewModel.clearQueue() }
                }
            }
            Spacer(Modifier.height(if (compact) 10.dp else 20.dp))
            AnimatedContent(
                targetState = shown,
                transitionSpec = { (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 16 }) togetherWith fadeOut(tween(140)) },
                label = "npPane",
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { p ->
                if (p == CarPane.LYRICS) LyricsPane(viewModel, compact, Modifier.fillMaxSize())
                else HudQueue(viewModel, upcoming, fromUserQueue, compact, onSongActions, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun PaneEyebrow(label: String, compact: Boolean) {
    Text(label, color = MobileTheme.accent, fontSize = if (compact) 12.sp else 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, maxLines = 1)
}

private fun queueSummary(upcoming: List<Song>, fromUserQueue: Boolean, mode: PlaybackMode): String {
    if (!fromUserQueue) return if (mode == PlaybackMode.SHUFFLE) "Shuffle" else "In order"
    val minutes = (upcoming.sumOf { it.duration.coerceAtLeast(0L) } / 60_000L).coerceAtLeast(1L)
    return "${upcoming.size} queued  ·  $minutes min"
}

private val MiniArtCorner = 12.dp
private val MiniArtShape = RoundedCornerShape(MiniArtCorner)

/** Rounded-square artwork inside a thin progress track. Leaf: position is read only in the draw phase. */
@Composable
private fun MiniOrbit(viewModel: MusicViewModel, albumArt: ImageBitmap?, modifier: Modifier = Modifier) {
    val position = viewModel.positionFlow.collectAsState()
    val duration = viewModel.durationFlow.collectAsState()
    val accent = MobileTheme.accent
    val track = MobileTheme.text.copy(alpha = 0.14f)
    Box(
        modifier
            .drawWithCache {
                val strokePx = 3.dp.toPx()
                val half = size.minDimension / 2f - strokePx / 2f
                // Concentric with the artwork: its 12 dp corner + the 7 dp inset - half the stroke
                val path = roundedSquarePath(Offset(size.width / 2f, size.height / 2f), half, (MiniArtCorner + 7.dp).toPx() - strokePx / 2f)
                val measure = PathMeasure().apply { setPath(path, false) }
                val progressPath = Path()
                val stroke = Stroke(strokePx, cap = StrokeCap.Round)
                onDrawBehind {
                    val d = duration.value
                    val p = if (d > 1L) (position.value.toFloat() / d).coerceIn(0f, 1f) else 0f
                    drawPath(path, track, style = stroke)
                    if (p > 0f) {
                        progressPath.reset()
                        measure.getSegment(0f, measure.length * p, progressPath, true)
                        drawPath(progressPath, accent, style = stroke)
                    }
                }
            }
            .padding(7.dp),
        contentAlignment = Alignment.Center
    ) {
        if (albumArt != null) {
            Image(albumArt, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(MiniArtShape))
        } else {
            Box(Modifier.fillMaxSize().background(carIdleFill, MiniArtShape), contentAlignment = Alignment.Center) {
                CarGlyph(Icons.Rounded.MusicNote, null, MobileTheme.textSecondary, 26.dp)
            }
        }
    }
}

/** Up Next as numbered tiles: two columns on a wide screen. Tap plays, long press opens the song's options. */
@Composable
private fun HudQueue(
    viewModel: MusicViewModel,
    upcoming: List<Song>,
    fromUserQueue: Boolean,
    compact: Boolean,
    onSongActions: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    if (upcoming.isEmpty()) {
        PaneEmpty(Icons.AutoMirrored.Rounded.FormatListBulleted, "Nothing up next", "Long-press a song to play it next or add it to the queue", modifier)
        return
    }
    BoxWithConstraints(modifier) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (maxWidth >= 880.dp) 2 else 1),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            itemsIndexed(upcoming, key = { i, s -> "${s.id}-$i" }) { i, s ->
                QueueTile(
                    song = s,
                    number = i + 1,
                    compact = compact,
                    onClick = { if (fromUserQueue) viewModel.playFromQueue(i) else viewModel.play(s, direction = 1) },
                    onLongPress = { onSongActions(s) },
                    trailing = if (!fromUserQueue) null else {
                        {
                            CarIconButton(Icons.Rounded.ArrowUpward, "Move up", onClick = { viewModel.moveQueueItem(i, i - 1) },
                                size = 48.dp, glyph = 22.dp, tint = MobileTheme.textSecondary, enabled = i > 0)
                            CarIconButton(Icons.Rounded.ArrowDownward, "Move down", onClick = { viewModel.moveQueueItem(i, i + 1) },
                                size = 48.dp, glyph = 22.dp, tint = MobileTheme.textSecondary, enabled = i < upcoming.lastIndex)
                            CarIconButton(Icons.Rounded.Close, "Remove from queue", onClick = { viewModel.removeFromQueue(i) },
                                size = 48.dp, glyph = 22.dp, tint = MobileTheme.textSecondary)
                        }
                    }
                )
            }
        }
    }
}

private val QueueTileShape = RoundedCornerShape(18.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QueueTile(
    song: Song,
    number: Int,
    compact: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    trailing: (@Composable () -> Unit)?
) {
    val art = if (compact) 44.dp else 52.dp
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (compact) 64.dp else 76.dp)
            .clip(QueueTileShape) // bounds the press ripple
            .background(carIdleFill)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(start = 16.dp, end = if (trailing != null) 4.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            number.toString().padStart(2, '0'),
            color = if (number == 1) MobileTheme.accent else MobileTheme.textTertiary,
            fontSize = if (compact) 15.sp else 17.sp, fontWeight = FontWeight.Bold, style = TabularDigits,
            modifier = Modifier.width(if (compact) 32.dp else 38.dp)
        )
        AlbumArtImage(path = song.path, artworkUrl = song.artworkUrl, size = art, borderRadius = 10.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title.ifBlank { "Untitled" }, color = MobileTheme.text,
                fontSize = if (compact) 17.sp else 20.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                song.artist.ifBlank { "Unknown Artist" }, color = MobileTheme.text.copy(alpha = 0.6f),
                fontSize = if (compact) 14.sp else 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            trailing()
        } else if (song.duration > 0L) {
            Spacer(Modifier.width(12.dp))
            Text(carFormatTime(song.duration), color = MobileTheme.text.copy(alpha = 0.5f), fontSize = if (compact) 14.sp else 16.sp, style = TabularDigits)
        }
    }
}

/** Centred empty / loading state for a panel. */
@Composable
private fun PaneEmpty(icon: ImageVector, title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(88.dp).background(carIdleFill, CarCircle), contentAlignment = Alignment.Center) {
            CarGlyph(icon, null, MobileTheme.textSecondary, 40.dp)
        }
        Spacer(Modifier.height(18.dp))
        Text(title, color = MobileTheme.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = MobileTheme.textSecondary, fontSize = 17.sp)
        }
    }
}

// ─── Titles & chips ──────────────────────────────────────────────────────────

/** Video-mode title block that cross-fades on track change. */
@Composable
private fun SongTitles(song: Song?, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = song,
        contentKey = { it?.id },
        transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 }) togetherWith fadeOut(tween(140)) },
        label = "npTitle",
        modifier = modifier
    ) { s ->
        val artist = s?.artist?.ifBlank { null } ?: "Unknown Artist"
        val album = s?.album.orEmpty()
        Column {
            Text(
                s?.title?.ifBlank { null } ?: "Not Playing",
                color = MobileTheme.text,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOf(artist, album).filter { it.isNotBlank() }.joinToString(" • "),
                color = MobileTheme.textSecondary, fontSize = 17.sp, lineHeight = 22.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Heart pops when the favourite state flips. */
@Composable
private fun rememberHeartScale(isFavorite: Boolean): Animatable<Float, AnimationVector1D> {
    val heartScale = remember { Animatable(1f) }
    var seenFavorite by remember { mutableStateOf(isFavorite) }
    LaunchedEffect(isFavorite) {
        if (isFavorite != seenFavorite) {
            seenFavorite = isFavorite
            heartScale.snapTo(0.6f)
            heartScale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 700f))
        }
    }
    return heartScale
}

/** Video-mode title row: titles + favourite + download + ⋯. */
@Composable
private fun TitleRow(viewModel: MusicViewModel, song: Song?, onSongActions: (Song) -> Unit) {
    val favoritePaths by viewModel.favoritePaths.collectAsState()
    val isFavorite = song?.path?.let { favoritePaths.contains(it) } == true
    val heartScale = rememberHeartScale(isFavorite)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SongTitles(song, modifier = Modifier.weight(1f))
        if (song != null) {
            CarIconButton(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isFavorite) "Remove from favorites" else "Add to favorites",
                onClick = { viewModel.toggleFavorite(song.path) },
                tint = if (isFavorite) FavoriteRed else MobileTheme.text,
                filled = true,
                glyph = 24.dp,
                modifier = Modifier.graphicsLayer { scaleX = heartScale.value; scaleY = heartScale.value }
            )
            DownloadButton(viewModel, song)
            CarIconButton(Icons.Rounded.MoreHoriz, "More actions", onClick = { onSongActions(song) }, filled = true, glyph = 24.dp)
        }
    }
}

/** Download / saving ring / saved (tap deletes) / retry; hidden for files that can't be downloaded. */
@Composable
private fun DownloadButton(
    viewModel: MusicViewModel,
    song: Song,
    size: Dp = CarDims.Target,
    glyph: Dp = 24.dp,
    filled: Boolean = true
) {
    val downloads by viewModel.downloadStates.collectAsState()
    val rawStatus = downloads[song.id]
    val isDownloaded = rawStatus is DownloadStatus.Downloaded || viewModel.isSongDownloaded(song) ||
        song.id.startsWith("download_") || song.path.contains("MusicPlayer")
    val downloadable = (song.isStream() && song.duration > 0) || isDownloaded
    if (!downloadable) return
    val status = if (rawStatus is DownloadStatus.Downloading) rawStatus else if (isDownloaded) DownloadStatus.Downloaded else (rawStatus ?: DownloadStatus.Idle)
    when {
        status is DownloadStatus.Downloading -> CarIconButton(
            Icons.Rounded.Download, "Downloading", onClick = {}, size = size, filled = filled, glyph = glyph, progress = status.progress
        )
        isDownloaded -> CarIconButton(
            Icons.Rounded.CheckCircle, "Saved offline — tap to delete download", onClick = { viewModel.deleteDownload(song) },
            size = size, filled = filled, glyph = glyph, tint = DownloadedGreen
        )
        status is DownloadStatus.Failed -> CarIconButton(
            Icons.Rounded.Refresh, "Retry download", onClick = { viewModel.downloadSong(song, force = true) }, size = size, filled = filled, glyph = glyph
        )
        else -> CarIconButton(Icons.Rounded.Download, "Download", onClick = { viewModel.downloadSong(song) }, size = size, filled = filled, glyph = glyph)
    }
}

// ─── Seek + transport ────────────────────────────────────────────────────────

/**
 * Leaf: liquid glass seek slider (backdrop lens, AGENTS.md §7) with elapsed / format / remaining.
 * Position is read here so the rest of the screen doesn't recompose on ticks.
 */
@Composable
private fun SeekSlider(viewModel: MusicViewModel, song: Song?, backdrop: Backdrop) {
    val positionMs by viewModel.positionFlow.collectAsState()
    val durationMs by viewModel.durationFlow.collectAsState()
    var scrub by remember { mutableStateOf<Float?>(null) }
    var scrubToken by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val shownMs = ((scrub ?: progress) * durationMs).toLong()
    // Keep the thumb where the user dropped it until the player reports the new position.
    LaunchedEffect(progress) {
        val s = scrub
        if (s != null && kotlin.math.abs(progress - s) < 0.02f) scrub = null
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(carFormatTime(shownMs), color = MobileTheme.text.copy(alpha = 0.85f), fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        LiquidSlider(
            value = {
                scrub ?: if (viewModel.durationFlow.value > 0)
                    (viewModel.positionFlow.value.toFloat() / viewModel.durationFlow.value).coerceIn(0f, 1f) else 0f
            },
            onValueChange = { v -> if (durationMs > 0) { scrub = v; scrubToken++ } },
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            backdrop = backdrop,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            thumbOnlyWhileSeeking = true,
            accentColor = MobileTheme.text,
            trackColorOverride = MobileTheme.text.copy(alpha = 0.14f),
            trackHeight = 12.dp,
            thumbWidth = 40.dp,
            thumbHeight = 24.dp,
            onValueChangeFinished = {
                val target = scrub
                if (target != null && durationMs > 0) {
                    viewModel.seekTo((target * durationMs).toLong())
                    val token = ++scrubToken
                    scope.launch { delay(1200); if (scrubToken == token) scrub = null }
                } else scrub = null
            }
        )
        Text(
                when {
                    // Nothing played yet: the player still holds its 1 ms placeholder, so use the song's own length
                    shownMs == 0L && (durationMs > 1L || (song?.duration ?: 0L) > 0L) ->
                        carFormatTime(if (durationMs > 1L) durationMs else song?.duration ?: 0L)
                    durationMs > 1L -> "-" + carFormatTime((durationMs - shownMs).coerceAtLeast(0))
                    else -> "Live"
                },
                color = MobileTheme.text.copy(alpha = 0.85f), fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1
        )
    }
}

/** Button sizes per transport style. [skip] = show the ±10 s buttons. */
private class TransportSizes(
    val height: Dp, val mode: Dp, val modeGlyph: Dp, val prevNext: Dp, val prevNextGlyph: Dp,
    val skip: Dp, val skipGlyph: Dp, val play: Dp, val playGlyph: Dp, val showSkip: Boolean
)

private val DeckTransport = TransportSizes(84.dp, 48.dp, 24.dp, 56.dp, 38.dp, 48.dp, 26.dp, 76.dp, 42.dp, true)
/** Video mode: slimmer, so more of the picture stays clear. */
private val VideoTransport = TransportSizes(68.dp, 44.dp, 22.dp, 52.dp, 34.dp, 44.dp, 24.dp, 64.dp, 36.dp, true)

private fun modeLook(mode: PlaybackMode): Triple<ImageVector, String, Boolean> = when (mode) {
    PlaybackMode.SHUFFLE -> Triple(Icons.Rounded.Shuffle, "Shuffle on", true)
    PlaybackMode.REPEAT_ONE -> Triple(Icons.Rounded.RepeatOne, "Repeat one on", true)
    PlaybackMode.QUEUE -> Triple(Icons.Rounded.Repeat, "Playing in order", false)
}

/** Video-mode transport. */
@Composable
private fun TransportRow(viewModel: MusicViewModel, isPlaying: Boolean, s: TransportSizes = DeckTransport) {
    val mode by viewModel.playbackMode.collectAsState()
    val (modeIcon, modeLabel, modeActive) = modeLook(mode)
    Row(
        Modifier.fillMaxWidth().height(s.height),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CarIconButton(modeIcon, modeLabel, onClick = { viewModel.cyclePlaybackMode() }, size = s.mode, glyph = s.modeGlyph,
            tint = if (modeActive) MobileTheme.accent else MobileTheme.textSecondary)
        CarIconButton(Icons.Rounded.FastRewind, "Previous", onClick = { viewModel.playPreviousSong() }, size = s.prevNext, glyph = s.prevNextGlyph)
        if (s.showSkip) {
            CarIconButton(Icons.Rounded.Replay10, "Back 10 seconds", onClick = { viewModel.skipBackward10s() }, size = s.skip, glyph = s.skipGlyph, tint = MobileTheme.textSecondary)
        }
        CarIconButton(
            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            if (isPlaying) "Pause" else "Play",
            onClick = { viewModel.togglePlayPause() },
            size = s.play,
            glyph = s.playGlyph,
            active = true
        )
        if (s.showSkip) {
            CarIconButton(Icons.Rounded.Forward10, "Forward 10 seconds", onClick = { viewModel.skipForward10s() }, size = s.skip, glyph = s.skipGlyph, tint = MobileTheme.textSecondary)
        }
        CarIconButton(Icons.Rounded.FastForward, "Next", onClick = { viewModel.playNextSong() }, size = s.prevNext, glyph = s.prevNextGlyph)
        Spacer(Modifier.size(s.mode)) // balances the mode button so play/pause sits on the centre line
    }
}

// ─── Lyrics ──────────────────────────────────────────────────────────────────

/** Synced lyrics: active line full strength, others dimmed; tap a line to seek. Leaf (reads position). */
/**
 * Synced lyrics. The sung line sits on a focus line a third of the way down; lines fade with distance from it.
 * Tap a line to jump there.
 */
@Composable
private fun LyricsPane(viewModel: MusicViewModel, compact: Boolean, modifier: Modifier = Modifier) {
    val lyrics by viewModel.currentLyrics.collectAsState()
    val isLoading by viewModel.isLoadingLyrics.collectAsState()
    val positionState = viewModel.positionFlow.collectAsState()
    if (lyrics.isEmpty()) {
        PaneEmpty(
            Icons.Rounded.FormatQuote,
            if (isLoading) "Finding lyrics…" else "No lyrics for this song",
            if (isLoading) null else "They show up here when they're available",
            modifier
        )
        return
    }
    val activeIndex by remember(lyrics) {
        derivedStateOf { lyrics.indexOfLast { it.timeMs <= positionState.value }.coerceAtLeast(0) }
    }
    val listState = rememberLazyListState()
    // Follow the song, but not while the driver is scrolling the lines by hand
    LaunchedEffect(activeIndex) { if (!listState.isScrollInProgress) listState.animateScrollToItem(activeIndex) }
    BoxWithConstraints(modifier) {
        val focus = maxHeight * 0.3f
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = focus, bottom = maxHeight - focus),
            verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 22.dp)
        ) {
            itemsIndexed(lyrics, key = { i, line -> "${line.timeMs}-$i" }) { i, line ->
                val distance = kotlin.math.abs(i - activeIndex)
                // Sung lines fade out faster, so the one sliding off the top is barely there when it is cut
                val target = when {
                    distance == 0 -> 1f
                    i < activeIndex -> if (distance == 1) 0.4f else 0.1f
                    else -> when (distance) { 1 -> 0.5f; 2 -> 0.3f; else -> 0.18f }
                }
                val alpha by animateFloatAsState(target, tween(350), label = "lyricAlpha")
                val scale by animateFloatAsState(
                    if (distance == 0) 1f else 0.86f, spring(dampingRatio = 0.85f, stiffness = 300f), label = "lyricScale"
                )
                Text(
                    line.text.ifBlank { "♪" },
                    color = MobileTheme.text,
                    fontSize = if (compact) 32.sp else 44.sp,
                    lineHeight = if (compact) 40.sp else 54.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            this.alpha = alpha
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = LyricOrigin
                        }
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { viewModel.seekTo(line.timeMs) }
                )
            }
        }
    }
}

private val LyricOrigin = TransformOrigin(0f, 0.5f)

// ─── Video mode controls ─────────────────────────────────────────────────────

/**
 * Video mode, top: back, title and artist, clock, then favourite / download / audio-only / queue / more.
 * Sits straight on the dimmed picture (no panel), so nothing but the glyphs covers the video.
 */
@Composable
private fun VideoTopBar(viewModel: MusicViewModel, song: Song?, onClose: () -> Unit, onSongActions: (Song) -> Unit) {
    val favoritePaths by viewModel.favoritePaths.collectAsState()
    val isFavorite = song?.path?.let { favoritePaths.contains(it) } == true
    val heartScale = rememberHeartScale(isFavorite)
    Row(Modifier.fillMaxWidth().height(HudBarHeight), verticalAlignment = Alignment.CenterVertically) {
        CarIconButton(
            Icons.Rounded.ArrowBackIosNew, "Close Now Playing", onClick = onClose,
            size = HudBarHeight, glyph = 24.dp, modifier = Modifier.offset(x = -(HudBarHeight - 24.dp) / 2)
        )
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(song?.title.orEmpty(), color = MobileTheme.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song?.artist.orEmpty(), color = MobileTheme.textSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        CarClock(fontSize = 20f)
        Spacer(Modifier.width(8.dp))
        if (song != null) {
            CarIconButton(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isFavorite) "Remove from favorites" else "Add to favorites",
                onClick = { viewModel.toggleFavorite(song.path) },
                tint = if (isFavorite) FavoriteRed else MobileTheme.text,
                size = HudBarHeight, glyph = 26.dp, filled = false,
                modifier = Modifier.graphicsLayer { scaleX = heartScale.value; scaleY = heartScale.value }
            )
            DownloadButton(viewModel, song, size = HudBarHeight, glyph = 26.dp, filled = false)
        }
        CarIconButton(
            Icons.Rounded.Headphones, "Audio only", onClick = { viewModel.setPlayVideoForStreams(false) },
            size = HudBarHeight, glyph = 26.dp, filled = false
        )
        CarIconButton(
            Icons.AutoMirrored.Rounded.QueueMusic, "Queue", onClick = { viewModel.toggleQueue() },
            size = HudBarHeight, glyph = 26.dp, filled = false
        )
        if (song != null) {
            CarIconButton(Icons.Rounded.MoreHoriz, "More actions", onClick = { onSongActions(song) }, size = HudBarHeight, glyph = 26.dp, filled = false)
        }
    }
}

/** Video mode, bottom: the seek line with times, then the transport and Start radio. No panel behind it. */
@Composable
private fun VideoControlDeck(viewModel: MusicViewModel, song: Song?, backdrop: Backdrop) {
    val isPlaying by viewModel.isPlaying.collectAsState()
    Column(Modifier.fillMaxWidth()) {
        SeekSlider(viewModel, song, backdrop)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TransportRow(viewModel, isPlaying, VideoTransport) }
            Spacer(Modifier.width(16.dp))
            CarIconButton(Icons.Rounded.Podcasts, "Start radio", onClick = { viewModel.startRadioForCurrentSong() }, filled = false, glyph = 24.dp)
        }
    }
}
