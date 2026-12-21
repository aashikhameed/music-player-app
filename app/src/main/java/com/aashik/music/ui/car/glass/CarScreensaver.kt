package com.aashik.music.ui.car.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.scale
import com.aashik.music.ui.designsystem.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aashik.music.ui.mobile.glass.MobileTheme
import com.aashik.music.viewmodel.MusicViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** What the car shows after it has been idle for a while. Flat colours only: no gradients, no blur. */
enum class ScreensaverStyle(val label: String, val blurb: String) {
    CLOCK("Clock", "Big clock with the song and cover, drifting slowly"),
    ANTCLOCK("Ant clock", "Ants march out of their nest into the time, scatter and re-form it every minute"),
    BARS("Bars", "Level bars that move with the music"),
    RINGS("Rings", "Rings that swell on every beat"),
    WAVE("Waveform", "A glowing waveform that follows the music"),
    VINYL("Vinyl", "A spinning record with the cover as its label"),
    MOSAIC("Mosaic", "The cover in tiles that shuffle on the beat"),
    STARS("Night sky", "Twinkling stars and the odd shooting star"),
    FIREFLIES("Fireflies", "Glowing fireflies that brighten on the beat"),
    MINIMAL("Minimal", "Dim black screen with a small clock and the song")
}

private val SaverBg = Color(0xFF000000)

private val SkyCol = Color(0xFF111B2B)
private val HillCol = Color(0xFF16261F)
private val GrassCol = Color(0xFF223A1D)
private val GrassBladeCol = Color(0xFF30502A)
private val MoundCol = Color(0xFF4B3322)
private val SoilCol = Color(0xFF2B1B11)
private val SoilBandCol = Color(0xFF311F14)
private val TunnelWallCol = Color(0xFF3B281B)
private val TunnelCol = Color(0xFF1B100A)
private val PebbleCol = Color(0xFF3A271A)
private val RockCol = Color(0xFF45342A)
private val RockHiCol = Color(0xFF574438)
private val RootCol = Color(0xFF4F3926)
private val EggCol = Color(0xFF9A8A72)
private val NEST_HOLES = floatArrayOf(0.12f, 0.5f, 0.88f)   // x of the three entrances, as a fraction of the width
private const val NEST_SURFACE = 0.15f                     // ground level, as a fraction of the height

/** Where ants live: a cross-section of a nest (soil, tunnels, chambers with eggs, a strip of grass). Painted once into a bitmap, then one blit per frame. */
private fun isDaytime(): Boolean = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) in 6..17

private fun Modifier.antNest(day: Boolean): Modifier = this.drawWithCache {
    val w = size.width.toInt().coerceAtLeast(1); val h = size.height.toInt().coerceAtLeast(1)
    // Painted at half resolution (a quarter of the pixels to paint, upload and sample) and stretched: it is a soft dark scene
    val hw = (w / 2).coerceAtLeast(1); val hh = (h / 2).coerceAtLeast(1)
    val bmp = ImageBitmap(hw, hh)
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(bmp), Size(hw.toFloat(), hh.toFloat())
    ) { scale(hw / w.toFloat(), hh / h.toFloat(), pivot = Offset.Zero) { paintNest(w.toFloat(), h.toFloat(), day) } }
    onDrawBehind {
        drawImage(bmp, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(hw, hh),
            androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(w, h), filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
    }
}

private fun DrawScope.paintNest(w: Float, h: Float, day: Boolean) {
    val rnd = kotlin.random.Random(42)
    val ground = h * NEST_SURFACE
    // Sky: night = stars + moon, day = sun with a halo; clouds either way (it is raining), far hills
    val sky = if (day) Color(0xFF6C93B8) else SkyCol
    drawRect(sky, Offset.Zero, Size(w, ground))
    if (day) {
        val sun = Offset(w * 0.27f, ground * 0.5f)
        drawCircle(Color(0xFFFFE9A0).copy(alpha = 0.14f), 78f, sun)
        drawCircle(Color(0xFFFFE9A0).copy(alpha = 0.22f), 52f, sun)
        drawCircle(Color(0xFFFFD84A), 27f, sun)
        for (k in 0 until 12) {   // short rays
            val ang = k * 0.5236f
            drawLine(Color(0xFFFFD84A), sun + Offset(kotlin.math.cos(ang) * 34f, kotlin.math.sin(ang) * 34f), sun + Offset(kotlin.math.cos(ang) * 46f, kotlin.math.sin(ang) * 46f), 3.5f, androidx.compose.ui.graphics.StrokeCap.Round)
        }
    } else {
        repeat(34) { drawCircle(Color(0xFFC9D2E3).copy(alpha = 0.25f + rnd.nextFloat() * 0.5f), 1f + rnd.nextFloat() * 1.6f, Offset(rnd.nextFloat() * w, rnd.nextFloat() * ground * 0.7f)) }
        drawCircle(Color(0xFFE9E5D0), 17f, Offset(w * 0.27f, ground * 0.3f))
        drawCircle(sky, 14f, Offset(w * 0.27f + 9f, ground * 0.3f - 4f))
    }
    val cloud = if (day) Color(0xFFDCE4EC).copy(alpha = 0.92f) else Color(0xFF243247)
    for (cx in floatArrayOf(0.12f, 0.45f, 0.62f, 0.9f)) {
        val x = w * cx; val y = ground * (0.2f + rnd.nextFloat() * 0.25f)
        drawOval(cloud, Offset(x - 70f, y - 9f), Size(140f, 28f)); drawOval(cloud, Offset(x - 38f, y - 26f), Size(76f, 34f)); drawOval(cloud, Offset(x + 6f, y - 20f), Size(60f, 28f))
    }
    val hills = androidx.compose.ui.graphics.Path().apply {
        moveTo(0f, ground)
        var x = 0f
        while (x <= w + 40f) { lineTo(x, ground - 20f - 16f * kotlin.math.sin(x / 190f) - 9f * kotlin.math.sin(x / 71f + 1f)); x += 40f }
        lineTo(w, ground); close()
    }
    drawPath(hills, if (day) Color(0xFF3D6B3A) else HillCol)
    // Soil
    drawRect(SoilCol, Offset(0f, ground), Size(w, h - ground))
    var y = ground + h * 0.08f
    while (y < h) { val bh = h * (0.05f + rnd.nextFloat() * 0.07f); drawRect(SoilBandCol, Offset(0f, y), Size(w, bh)); y += bh + h * (0.10f + rnd.nextFloat() * 0.12f) }
    repeat(60) {
        val r = 2.5f + rnd.nextFloat() * 8f
        drawOval(PebbleCol, Offset(rnd.nextFloat() * w, ground + 10f + rnd.nextFloat() * (h - ground)), Size(r * 2f, r * (1.2f + rnd.nextFloat() * 0.5f)))
    }
    repeat(7) {   // buried rocks with a lighter top edge
        val rw = 22f + rnd.nextFloat() * 34f; val rh = rw * (0.55f + rnd.nextFloat() * 0.3f)
        val rx = rnd.nextFloat() * w; val ry = ground + 40f + rnd.nextFloat() * (h - ground - 60f)
        drawOval(RockCol, Offset(rx, ry), Size(rw, rh))
        drawOval(RockHiCol, Offset(rx + rw * 0.18f, ry + rh * 0.12f), Size(rw * 0.45f, rh * 0.28f))
    }
    // Roots hanging from the grass
    fun root(x0: Float, len: Float, width: Float) {
        val path = androidx.compose.ui.graphics.Path(); var x = x0; var yy = ground; path.moveTo(x, yy)
        var t = 0f
        while (t < len) { x += (rnd.nextFloat() - 0.5f) * 14f; yy += 14f; t += 14f; path.lineTo(x, yy)
            if (rnd.nextFloat() < 0.18f) { val bx = x + (if (rnd.nextBoolean()) 26f else -26f); drawLine(RootCol, Offset(x, yy), Offset(bx, yy + 18f), width * 0.6f, androidx.compose.ui.graphics.StrokeCap.Round) } }
        drawPath(path, RootCol, style = androidx.compose.ui.graphics.drawscope.Stroke(width, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
    repeat(16) { root(rnd.nextFloat() * w, 40f + rnd.nextFloat() * 120f, 2f + rnd.nextFloat() * 2f) }

    // Tunnels: collect, then draw all walls, then all interiors, so junctions merge cleanly
    class Tun(val path: androidx.compose.ui.graphics.Path, val width: Float)
    val tunnels = ArrayList<Tun>(); val chambers = ArrayList<FloatArray>()
    fun tunnel(x0: Float, y0: Float, a0: Float, steps: Int, width: Float, depth: Int) {
        val path = androidx.compose.ui.graphics.Path(); var x = x0; var yy = y0; var a = a0
        path.moveTo(x, yy)
        for (i in 0 until steps) {
            a += (rnd.nextFloat() - 0.5f) * 0.7f
            a = a.coerceIn(0.35f, 2.75f)
            x += kotlin.math.cos(a) * 34f; yy += kotlin.math.sin(a) * 34f
            if (x < 0f || x > w || yy > h - 20f) break
            path.lineTo(x, yy)
            if (depth < 2 && i > 3 && i % 6 == 0 && rnd.nextFloat() < 0.6f) {
                val side = if (rnd.nextBoolean()) 0.9f else -0.9f
                tunnel(x, yy, (a + side).coerceIn(0.2f, 2.9f), steps / 2, width * 0.75f, depth + 1)
            }
        }
        tunnels.add(Tun(path, width))
        if (steps > 6) chambers.add(floatArrayOf(x, yy, 56f + rnd.nextFloat() * 28f, 26f + rnd.nextFloat() * 10f))
    }
    for (ex in NEST_HOLES) tunnel(w * ex, ground + 4f, 1.57f + (rnd.nextFloat() - 0.5f) * 0.6f, 22, 22f, 0)
    // Galleries joining neighbouring entrances at depth
    val st = { wd: Float -> androidx.compose.ui.graphics.drawscope.Stroke(wd, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round) }
    for (t in tunnels) drawPath(t.path, TunnelWallCol, style = st(t.width + 9f))
    for (c in chambers) drawOval(TunnelWallCol, Offset(c[0] - c[2] - 4.5f, c[1] - c[3] - 4.5f), Size((c[2] + 4.5f) * 2f, (c[3] + 4.5f) * 2f))
    for (t in tunnels) drawPath(t.path, TunnelCol, style = st(t.width))
    for (c in chambers) {
        drawOval(TunnelCol, Offset(c[0] - c[2], c[1] - c[3]), Size(c[2] * 2f, c[3] * 2f))
        repeat(3 + rnd.nextInt(5)) {   // eggs and larvae on the chamber floor
            val ex = c[0] + (rnd.nextFloat() - 0.5f) * c[2] * 1.3f; val ey = c[1] + c[3] * 0.35f + rnd.nextFloat() * c[3] * 0.3f
            drawOval(EggCol, Offset(ex - 6f, ey - 4f), Size(12f, 8f + rnd.nextFloat() * 3f))
        }
    }
    // Grass, mounds and entrances
    drawRect(if (day) Color(0xFF3F7A33) else GrassCol, Offset(0f, ground - 10f), Size(w, 10f))
    var gx = 0f
    while (gx < w) {
        val bh = 8f + rnd.nextFloat() * 20f
        drawLine(if (day) Color(0xFF5AA046) else GrassBladeCol, Offset(gx, ground - 5f), Offset(gx + (rnd.nextFloat() - 0.5f) * 10f, ground - 5f - bh), 3f, androidx.compose.ui.graphics.StrokeCap.Round)
        gx += 8f + rnd.nextFloat() * 8f
    }
    for (ex in NEST_HOLES) {
        val hx = w * ex
        val mound = androidx.compose.ui.graphics.Path().apply { moveTo(hx - 58f, ground + 2f); quadraticBezierTo(hx, ground - 46f, hx + 58f, ground + 2f); close() }
        drawPath(mound, MoundCol)
        drawOval(TunnelCol, Offset(hx - 17f, ground - 13f), Size(34f, 14f))
    }
    // Keep it dark so the time reads undisturbed: dim the sky a little, the soil a lot, and fade to near-black towards the bottom
    drawRect(Color.Black.copy(alpha = 0.22f), Offset.Zero, Size(w, ground))
    drawRect(Color.Black.copy(alpha = 0.62f), Offset(0f, ground), Size(w, h - ground))
    drawRect(
        androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)), startY = h * 0.45f, endY = h),
        Offset(0f, h * 0.45f), Size(w, h * 0.55f)
    )
}

@Composable
private fun saverBgFor(style: ScreensaverStyle, art: ImageBitmap?): Color =
    if (style == ScreensaverStyle.ANTCLOCK) remember(art) { antPaletteFor(art).bg } else SaverBg
private val CoverShape = RoundedCornerShape(20.dp)

@Composable
private fun SaverContent(viewModel: MusicViewModel, style: ScreensaverStyle, albumArt: ImageBitmap?, demo: Boolean) {
    when (style) {
        ScreensaverStyle.CLOCK -> ClockSaver(viewModel, albumArt)
        ScreensaverStyle.ANTCLOCK -> AntClockSaver(viewModel, albumArt)
        ScreensaverStyle.BARS -> BarsSaver(viewModel, demo)
        ScreensaverStyle.RINGS -> RingsSaver(viewModel, demo)
        ScreensaverStyle.WAVE -> WaveSaver(viewModel, demo)
        ScreensaverStyle.VINYL -> VinylSaver(viewModel, albumArt, demo)
        ScreensaverStyle.MOSAIC -> MosaicSaver(viewModel, albumArt, demo)
        ScreensaverStyle.STARS -> StarsSaver(viewModel, demo)
        ScreensaverStyle.FIREFLIES -> FirefliesSaver(viewModel, demo)
        ScreensaverStyle.MINIMAL -> MinimalSaver(viewModel)
    }
}

/** Output loudness; in the picker, with nothing playing, a steady synthetic ~110 bpm pulse so the preview still moves. */
private fun saverLevel(viewModel: MusicViewModel, demo: Boolean, nowNs: Long): Float {
    val real = viewModel.outputLevel()
    if (!demo || real > 0.01f) return real
    val phase = (nowNs / 1_000_000L % 545L) / 545f
    return 0.05f + 0.28f * kotlin.math.exp(-phase * 7f) + 0.03f * (((nowNs / 70_000_000L) % 5L) / 5f)
}

@Composable
private fun rememberClock(): Pair<String, String> {
    val state by produceState(initialValue = clockNow()) {
        while (true) {
            value = clockNow()
            // Wake exactly on the minute
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    return state
}

private fun clockNow(): Pair<String, String> {
    val now = Date()
    val time = java.text.SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
    val ampm = java.text.SimpleDateFormat("a", Locale.getDefault()).format(now)
    val date = DateFormat.getDateInstance(DateFormat.FULL).format(now)
    return (time + "|" + ampm) to date
}

@Composable
private fun SongLine(viewModel: MusicViewModel, dim: Float, size: Int, modifier: Modifier = Modifier, align: Alignment.Horizontal = Alignment.CenterHorizontally) {
    val song by viewModel.currentSong.collectAsState()
    Column(modifier, horizontalAlignment = align) {
        Text(
            song?.title.orEmpty(), color = Color.White.copy(alpha = dim), fontSize = size.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            song?.artist.orEmpty(), color = Color.White.copy(alpha = dim * 0.65f), fontSize = (size * 0.7f).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

// ─── 1. Clock + now playing ─────────────────────────────────────────────────
@Composable
private fun ClockSaver(viewModel: MusicViewModel, albumArt: ImageBitmap?) {
    val (time, date) = rememberClock()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        if (albumArt != null) {
            Image(albumArt, null, Modifier.size(150.dp).clip(CoverShape), contentScale = ContentScale.Crop)
        }
        Column(Modifier.widthIn(max = 400.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(time.substringBefore('|'), color = Color.White.copy(alpha = 0.92f), fontSize = 96.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(time.substringAfter('|'), color = Color.White.copy(alpha = 0.5f), fontSize = 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 8.dp, bottom = 18.dp))
            }
            Text(date, color = Color.White.copy(alpha = 0.45f), fontSize = 20.sp, maxLines = 1)
            Spacer(Modifier.size(18.dp))
            SongLine(viewModel, 0.85f, 26, align = Alignment.Start)
        }
    }
}

// ─── 2. Level bars ──────────────────────────────────────────────────────────
private const val BAR_COUNT = 32

@Composable
private fun BarsSaver(viewModel: MusicViewModel, demo: Boolean = false) {
    val levels = remember { FloatArray(BAR_COUNT) }
    val tick = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (isActive) {
            withFrameNanos { now ->
                // A new bar about every 70 ms: the row scrolls like a level history
                if (now - last < 70_000_000L) return@withFrameNanos
                last = now
                for (i in 0 until BAR_COUNT - 1) levels[i] = levels[i + 1]
                levels[BAR_COUNT - 1] = (saverLevel(viewModel, demo, now) * 3.2f).coerceIn(0f, 1f)
                tick.intValue++
            }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth(0.8f).size(width = 0.dp, height = 170.dp)) {
            tick.intValue // draw-phase read only
            val gap = size.width / BAR_COUNT
            val barW = gap * 0.62f
            val mid = size.height / 2f
            for (i in 0 until BAR_COUNT) {
                // Mirrored around the centre line; newest bar on the right, fading to the left
                val h = (levels[i].coerceAtLeast(0.03f)) * size.height
                val a = 0.25f + 0.75f * (i / (BAR_COUNT - 1f))
                drawRoundRect(
                    MobileTheme.accent.copy(alpha = a), Offset(i * gap + (gap - barW) / 2f, mid - h / 2f),
                    Size(barW, h), CornerRadius(barW / 2f)
                )
            }
        }
        Spacer(Modifier.size(28.dp))
        SongLine(viewModel, 0.8f, 24)
    }
}

// ─── 3. Beat rings ──────────────────────────────────────────────────────────
private class Ring(var age: Float)

@Composable
private fun RingsSaver(viewModel: MusicViewModel, demo: Boolean = false) {
    val rings = remember { ArrayList<Ring>() }
    val tick = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        var avg = 0f
        var lastBeatNs = 0L
        var lastNs = 0L
        var frame = 0
        while (isActive) {
            withFrameNanos { now ->
                if (++frame % 2 != 0) return@withFrameNanos // ~30 fps
                val dt = if (lastNs == 0L) 0f else ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.1f)
                lastNs = now
                val level = saverLevel(viewModel, demo, now)
                if (level > 0.04f && level > avg * 1.3f + 0.015f && now - lastBeatNs > 280_000_000L) {
                    lastBeatNs = now
                    rings.add(Ring(0f))
                }
                avg = avg * 0.94f + level * 0.06f
                val it = rings.iterator()
                while (it.hasNext()) { val r = it.next(); r.age += dt / 2.2f; if (r.age >= 1f) it.remove() }
                tick.intValue++
            }
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            tick.intValue // draw-phase read only
            val c = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.height * 0.48f
            // Core dot: the song's heartbeat
            drawCircle(MobileTheme.accent.copy(alpha = 0.9f), maxR * 0.07f, c)
            for (r in rings) {
                val e = 1f - (1f - r.age) * (1f - r.age) // ease-out
                drawCircle(MobileTheme.accent.copy(alpha = (1f - r.age) * 0.85f), maxR * (0.08f + 0.92f * e), c, style = Stroke(width = 5.dp.toPx() * (1f - r.age) + 1.dp.toPx()))
            }
        }
        SongLine(viewModel, 0.55f, 22, Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp).width(560.dp))
    }
}

// ─── Shared beat clock for the animated styles ──────────────────────────────
private class BeatState {
    val tick = mutableIntStateOf(0)
    var level = 0f
    var pulse = 0f      // 1 on a beat, decays to 0
    var time = 0f       // seconds the loop has run (only advances while [running])
    val hist = FloatArray(128)
    var onBeat: (() -> Unit)? = null
}

/** ~30 fps loop: level, beat pulse, time and a level history. Everything is read in draw/layer phases only. */
@Composable
private fun rememberBeat(viewModel: MusicViewModel, demo: Boolean, running: Boolean = true): BeatState {
    val st = remember { BeatState() }
    LaunchedEffect(running) {
        var avg = 0f; var lastBeatNs = 0L; var lastNs = 0L; var frame = 0
        while (isActive) {
            withFrameNanos { now ->
                if (++frame % 2 != 0) return@withFrameNanos
                val dt = if (lastNs == 0L) 0f else ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.1f)
                lastNs = now
                val level = saverLevel(viewModel, demo, now)
                st.level = level
                if (level > 0.04f && level > avg * 1.3f + 0.015f && now - lastBeatNs > 280_000_000L) {
                    lastBeatNs = now; st.pulse = 1f; st.onBeat?.invoke()
                } else st.pulse = (st.pulse - dt * 3.2f).coerceAtLeast(0f)
                avg = avg * 0.94f + level * 0.06f
                if (running) st.time += dt
                System.arraycopy(st.hist, 1, st.hist, 0, st.hist.size - 1)
                st.hist[st.hist.size - 1] = (level * 3.2f).coerceIn(0f, 1f)
                st.tick.intValue++
            }
        }
    }
    return st
}

// ─── 5. Waveform ────────────────────────────────────────────────────────────
@Composable
private fun WaveSaver(viewModel: MusicViewModel, demo: Boolean) {
    val beat = rememberBeat(viewModel, demo)
    val path = remember { androidx.compose.ui.graphics.Path() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth(0.84f).size(width = 0.dp, height = 190.dp)) {
            beat.tick.intValue // draw-phase read only
            val n = beat.hist.size
            val mid = size.height / 2f
            for (layer in 0..1) {
                path.reset()
                for (i in 0 until n) {
                    val x = i * size.width / (n - 1)
                    // Envelope from the level history, carried by a slow sine so it reads as a waveform
                    val y = mid + (if (layer == 0) 1f else -1f) * beat.hist[i] * size.height * 0.46f * kotlin.math.sin(i * 0.75f + beat.time * 4f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, MobileTheme.accent.copy(alpha = if (layer == 0) 0.95f else 0.35f), style = Stroke(width = (if (layer == 0) 4.dp else 2.dp).toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }
        Spacer(Modifier.size(28.dp))
        SongLine(viewModel, 0.8f, 24)
    }
}

// ─── 6. Vinyl ───────────────────────────────────────────────────────────────
@Composable
private fun VinylSaver(viewModel: MusicViewModel, albumArt: ImageBitmap?, demo: Boolean) {
    val playing by viewModel.isPlaying.collectAsState()
    val beat = rememberBeat(viewModel, demo, running = playing || demo)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(36.dp)) {
        Box(
            Modifier.size(230.dp).graphicsLayer {
                beat.tick.intValue // layer-phase read: rotates without recomposing
                rotationZ = beat.time * 100f
                val sc = 1f + beat.pulse * 0.025f
                scaleX = sc; scaleY = sc
            },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(Color(0xFF15161A), size.minDimension / 2f, c)
                var r = size.minDimension / 2f - 6.dp.toPx()
                while (r > size.minDimension * 0.22f) { drawCircle(Color(0xFF24262C), r, c, style = Stroke(1.dp.toPx())); r -= 7.dp.toPx() }
                // Sheen arcs so the spin is visible
                drawArc(Color(0x33FFFFFF), -50f, 28f, false, Offset(8.dp.toPx(), 8.dp.toPx()), Size(size.width - 16.dp.toPx(), size.height - 16.dp.toPx()), style = Stroke(5.dp.toPx()))
                drawArc(Color(0x33FFFFFF), 130f, 28f, false, Offset(8.dp.toPx(), 8.dp.toPx()), Size(size.width - 16.dp.toPx(), size.height - 16.dp.toPx()), style = Stroke(5.dp.toPx()))
            }
            if (albumArt != null) {
                Image(albumArt, null, Modifier.size(92.dp).clip(androidx.compose.foundation.shape.CircleShape), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.size(92.dp).background(MobileTheme.accent, androidx.compose.foundation.shape.CircleShape))
            }
            Box(Modifier.size(12.dp).background(Color.Black, androidx.compose.foundation.shape.CircleShape))
        }
        SongLine(viewModel, 0.85f, 24, Modifier.widthIn(max = 260.dp), Alignment.Start)
    }
}

// ─── 7. Cover mosaic ────────────────────────────────────────────────────────
private const val MOSAIC_N = 4

@Composable
private fun MosaicSaver(viewModel: MusicViewModel, albumArt: ImageBitmap?, demo: Boolean) {
    val beat = rememberBeat(viewModel, demo)
    val perm = remember { IntArray(MOSAIC_N * MOSAIC_N) { it } }
    val flash = remember { FloatArray(MOSAIC_N * MOSAIC_N) }
    LaunchedEffect(Unit) {
        beat.onBeat = {
            val a = kotlin.random.Random.nextInt(perm.size); val b = kotlin.random.Random.nextInt(perm.size)
            val t = perm[a]; perm[a] = perm[b]; perm[b] = t
            flash[a] = 1f; flash[b] = 1f
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(200.dp)) {
            beat.tick.intValue // draw-phase read only
            val tile = size.width / MOSAIC_N
            val gap = 2.dp.toPx()
            for (cell in 0 until MOSAIC_N * MOSAIC_N) {
                val src = perm[cell]
                val dst = Offset((cell % MOSAIC_N) * tile + gap / 2f, (cell / MOSAIC_N) * tile + gap / 2f)
                val dstSize = androidx.compose.ui.unit.IntSize((tile - gap).toInt(), (tile - gap).toInt())
                if (albumArt != null) {
                    val sw = albumArt.width / MOSAIC_N; val sh = albumArt.height / MOSAIC_N
                    drawImage(albumArt, androidx.compose.ui.unit.IntOffset((src % MOSAIC_N) * sw, (src / MOSAIC_N) * sh), androidx.compose.ui.unit.IntSize(sw, sh), androidx.compose.ui.unit.IntOffset(dst.x.toInt(), dst.y.toInt()), dstSize)
                } else {
                    drawRect(MobileTheme.accent.copy(alpha = 0.25f + 0.05f * (src % 5)), dst, Size(tile - gap, tile - gap))
                }
                if (flash[cell] > 0f) {
                    drawRect(Color.White.copy(alpha = flash[cell] * 0.35f), dst, Size(tile - gap, tile - gap))
                    flash[cell] = (flash[cell] - 0.08f).coerceAtLeast(0f)
                }
            }
        }
        Spacer(Modifier.size(22.dp))
        SongLine(viewModel, 0.8f, 22)
    }
}

// ─── 8. Night sky ───────────────────────────────────────────────────────────
private class Star(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Float)

@Composable
private fun StarsSaver(viewModel: MusicViewModel, demo: Boolean) {
    val beat = rememberBeat(viewModel, demo)
    val stars = remember {
        val rnd = kotlin.random.Random(7)
        List(90) { Star(rnd.nextFloat(), rnd.nextFloat(), 0.8f + rnd.nextFloat() * 1.8f, rnd.nextFloat() * 6.28f, 0.6f + rnd.nextFloat() * 1.6f) }
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            beat.tick.intValue // draw-phase read only
            for ((i, st) in stars.withIndex()) {
                val tw = 0.5f + 0.5f * kotlin.math.sin(beat.time * st.speed + st.phase)
                val boost = if (i % 4 == 0) beat.pulse * 0.4f else 0f
                drawCircle(Color.White.copy(alpha = (0.2f + 0.6f * tw + boost).coerceAtMost(1f)), st.r.dp.toPx() * (1f + boost), Offset(st.x * size.width, st.y * size.height))
            }
            // A shooting star every 8 s
            val cycle = (beat.time / 8f).toInt()
            val local = beat.time % 8f
            if (local < 0.9f) {
                val rnd = kotlin.random.Random(cycle)
                val sx = size.width * (0.35f + rnd.nextFloat() * 0.55f); val sy = size.height * rnd.nextFloat() * 0.35f
                val p = local / 0.9f
                val head = Offset(sx - p * size.width * 0.35f, sy + p * size.height * 0.3f)
                for (k in 0 until 6) {
                    val back = Offset(head.x + k * 14.dp.toPx(), head.y - k * 11.dp.toPx())
                    drawCircle(Color.White.copy(alpha = (1f - k / 6f) * (1f - p)), (3.5f - k * 0.5f).dp.toPx(), back)
                }
            }
        }
        SongLine(viewModel, 0.5f, 20, Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).width(520.dp))
    }
}

// ─── 9. Fireflies ───────────────────────────────────────────────────────────
private class Firefly(val x: Float, val y: Float, val speed: Float, val phase: Float, val wander: Float)

@Composable
private fun FirefliesSaver(viewModel: MusicViewModel, demo: Boolean) {
    val beat = rememberBeat(viewModel, demo)
    val flies = remember {
        val rnd = kotlin.random.Random(11)
        List(26) { Firefly(rnd.nextFloat(), rnd.nextFloat(), 0.012f + rnd.nextFloat() * 0.02f, rnd.nextFloat() * 6.28f, 16f + rnd.nextFloat() * 26f) }
    }
    val glow = Color(0xFFD4E85A)
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            beat.tick.intValue // draw-phase read only
            for (f in flies) {
                // Drift upward and wrap; sway side to side
                val y = 1f - ((1f - f.y + beat.time * f.speed) % 1f)
                val x = f.x * size.width + kotlin.math.sin(beat.time * 0.8f + f.phase) * f.wander.dp.toPx()
                val tw = 0.5f + 0.5f * kotlin.math.sin(beat.time * 2.2f + f.phase)
                val c = Offset(x, y * size.height)
                drawCircle(glow.copy(alpha = 0.08f + beat.pulse * 0.12f), (15f + beat.pulse * 6f).dp.toPx(), c)
                drawCircle(glow.copy(alpha = 0.18f + 0.1f * tw), 7.dp.toPx(), c)
                drawCircle(glow.copy(alpha = 0.55f + 0.4f * tw), 2.6.dp.toPx(), c)
            }
        }
        SongLine(viewModel, 0.5f, 20, Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).width(520.dp))
    }
}

// ─── Ant clock ──────────────────────────────────────────────────────────────
// One ant is drawn once into a sprite sheet (8 walking frames + 1 idle frame, tripod gait, wiggling antennae).
// Every ant on screen is that sprite, rotated to its heading: ~70 textured quads per frame, no per-frame geometry.
// Each lit cell of a 5×7 digit font is one ant. Only the digit that changed scatters and re-forms; parked ants are
// perfectly still. New ants walk in from the screen edges, spare ones walk off.
private val GLYPHS = mapOf(
    '0' to "01110,10001,10011,10101,11001,10001,01110", '1' to "00100,01100,00100,00100,00100,00100,01110",
    '2' to "01110,10001,00001,00010,00100,01000,11111", '3' to "11110,00001,00001,01110,00001,00001,11110",
    '4' to "00010,00110,01010,10010,11111,00010,00010", '5' to "11111,10000,11110,00001,00001,10001,01110",
    '6' to "00110,01000,10000,11110,10001,10001,01110", '7' to "11111,00001,00010,00100,01000,01000,01000",
    '8' to "01110,10001,10001,01110,10001,10001,01110", '9' to "01110,10001,10001,01111,00001,00010,01100",
    ':' to "0,0,1,0,1,0,0"
)
private const val ANT_CAP = 260
private const val NEST_NHOLES = 3
private const val ANT_PER = 3         // ants per lit cell: strokes read as small crowds, not a lattice
private const val ANT_XR = 0.78f      // column pitch / row pitch: ants are longer than wide
private const val ANT_LEN = 0.72f     // ant length in row pitches (no vertical overlap)
private const val FRAME = 64          // sprite frame size in px
private const val FRAMES = 9          // 0..7 walking, 8 idle
private const val M_OFF = 0; private const val M_WALK = 1; private const val M_PARK = 2; private const val M_EXIT = 3; private const val M_HOLD = 4
private const val TWO_PI = 6.2831855f

private val AntOutline = Color(0xFF2A1006)
private val AntBodyCol = Color(0xFFB9531F)
private val AntThoraxCol = Color(0xFFCF6B30)
private val AntShineCol = Color(0xFFE79A5C)

private class AntPalette(val outline: Color, val body: Color, val thorax: Color, val shine: Color, val leg: Color, val bg: Color, val panel: Color)
private val DefaultAntPalette = AntPalette(AntOutline, AntBodyCol, AntThoraxCol, AntShineCol, Color(0xFF5A2A10), Color(0xFF22140B), Color(0xFF22140B))

/** Ant colours taken from the cover art's average hue (vivid, so they stay readable on black); null/grey art keeps the rust default. */
private fun antPaletteFor(art: ImageBitmap?): AntPalette {
    val bmp = try { art?.asAndroidBitmap()?.let { android.graphics.Bitmap.createScaledBitmap(it, 8, 8, true) } } catch (_: Throwable) { null } ?: return DefaultAntPalette
    var sx = 0f; var sy = 0f; var wsum = 0f; val hsv = FloatArray(3)
    for (yy in 0 until 8) for (xx in 0 until 8) {
        android.graphics.Color.colorToHSV(bmp.getPixel(xx, yy), hsv)
        val wgt = hsv[1] * hsv[2] + 0.001f                       // vivid pixels dominate
        val a = Math.toRadians(hsv[0].toDouble())
        sx += kotlin.math.cos(a).toFloat() * wgt; sy += kotlin.math.sin(a).toFloat() * wgt; wsum += wgt
    }
    if (wsum < 0.3f || kotlin.math.hypot(sx, sy) / wsum < 0.15f) return DefaultAntPalette   // grey / no clear hue
    val hue = ((Math.toDegrees(kotlin.math.atan2(sy, sx).toDouble()).toFloat()) + 360f) % 360f
    fun c(sat: Float, v: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, v)))
    return AntPalette(c(0.8f, 0.14f), c(0.75f, 0.78f), c(0.62f, 0.92f), c(0.4f, 1f), c(0.6f, 0.62f), c(0.6f, 0.13f), c(0.6f, 0.13f))
}

/** The single ant design. Faces up (head at the top) inside a FRAME×FRAME cell; [f] picks the walking frame (8 = idle). */
private fun DrawScope.drawAntFrame(f: Int, pal: AntPalette) {
    val AntLeg = pal.leg; val AntOutline = pal.outline; val AntBodyCol = pal.body; val AntThoraxCol = pal.thorax; val AntShineCol = pal.shine
    val k = FRAME / 64f
    val ox = f * FRAME.toFloat()
    val phase = if (f < 8) f / 8f else 0f
    fun p(x: Float, y: Float) = Offset(ox + x * k, y * k)
    val leg = AntLeg
    val lw = 3.4f * k
    // Legs (tripod gait): front/mid/hind on each side; group A = L-front, R-mid, L-hind, group B the rest
    for (side in intArrayOf(-1, 1)) {
        for (row in 0..2) {
            val inA = (side < 0 && row != 1) || (side > 0 && row == 1)
            val swing = if (f < 8) kotlin.math.sin(TWO_PI * (phase + if (inA) 0f else 0.5f)) else 0f
            val lift = if (f < 8) kotlin.math.max(0f, kotlin.math.cos(TWO_PI * (phase + if (inA) 0f else 0.5f))) else 0f
            val ay = 23.5f + row * 3.5f
            val attach = p(32f + side * 2.6f, ay)
            val restY = when (row) { 0 -> 19f; 1 -> 29.5f; else -> 40f }
            val restX = when (row) { 0 -> 11.5f; 1 -> 13.5f; else -> 12.5f }
            val foot = p(32f + side * (restX - lift * 2.2f), restY + swing * 4.5f)
            val knee = Offset((attach.x + foot.x) / 2f + side * 2.5f * k, (attach.y + foot.y) / 2f - 2.5f * k)
            drawLine(leg, attach, knee, lw, StrokeCap.Round)
            drawLine(leg, knee, foot, lw, StrokeCap.Round)
        }
    }
    // Antennae wiggle at twice the gait rate
    for (side in intArrayOf(-1, 1)) {
        val wob = if (f < 8) 1.8f * kotlin.math.sin(TWO_PI * (phase * 2f) + side) else 0f
        val base = p(32f + side * 2.4f, 11f)
        val elbow = p(32f + side * 6f, 5.5f + wob)
        val tip = p(32f + side * 9f + wob, 1.5f)
        drawLine(leg, base, elbow, 2.2f * k, StrokeCap.Round)
        drawLine(leg, elbow, tip, 2.2f * k, StrokeCap.Round)
    }
    // Body, each part over a slightly larger dark ellipse for the outline
    fun part(cx: Float, cy: Float, rx: Float, ry: Float, col: Color) {
        drawOval(AntOutline, Offset(ox + (cx - rx - 1.1f) * k, (cy - ry - 1.1f) * k), Size((rx + 1.1f) * 2f * k, (ry + 1.1f) * 2f * k))
        drawOval(col, Offset(ox + (cx - rx) * k, (cy - ry) * k), Size(rx * 2f * k, ry * 2f * k))
    }
    part(32f, 45f, 7.4f, 12.5f, AntBodyCol)       // abdomen
    drawOval(AntShineCol, Offset(ox + 28.5f * k, 38f * k), Size(3f * k, 8f * k))
    part(32f, 32f, 1.8f, 2.2f, AntBodyCol)        // petiole
    part(32f, 26f, 3.8f, 6.2f, AntThoraxCol)      // thorax
    part(32f, 15f, 5.2f, 4.6f, AntBodyCol)        // head
    drawLine(AntOutline, p(30f, 9.5f), p(28.6f, 6.6f), 1.6f * k, StrokeCap.Round) // mandibles
    drawLine(AntOutline, p(34f, 9.5f), p(35.4f, 6.6f), 1.6f * k, StrokeCap.Round)
    drawCircle(Color(0xFF0B0502), 1.5f * k, p(29.8f, 14f))                       // eyes
    drawCircle(Color(0xFF0B0502), 1.5f * k, p(34.2f, 14f))
}

private class AntColony {
    val x = FloatArray(ANT_CAP); val y = FloatArray(ANT_CAP); val th = FloatArray(ANT_CAP)   // th: radians, 0 = up, clockwise
    val speed = FloatArray(ANT_CAP); val gait = FloatArray(ANT_CAP)
    val tx = FloatArray(ANT_CAP); val ty = FloatArray(ANT_CAP)
    val mode = IntArray(ANT_CAP); val slot = IntArray(ANT_CAP)
    var w = 0f; var h = 0f; var cell = 1f
    var text = ""
    var chars = CharArray(0)
    var slotX = FloatArray(0)         // x offset (in cells) of each character
    var slotChangeAt = FloatArray(0)  // time at which a scattered slot re-forms; <0 = not scattering
    var time = 0f
    var clockCheck = 0f
    var pendingText = ""
    var per = ANT_PER                    // ants per lit cell (2 in low-power mode)
    val delay = FloatArray(ANT_CAP)      // seconds an ant waits inside its tunnel before coming out
    var blockH = 1f                      // height of the clock block, px
    var cy = 0f                          // vertical centre of the clock block
    val rest = FloatArray(ANT_CAP)       // resting heading of a settled ant (each sits a little differently)
    val baked = BooleanArray(ANT_CAP)   // parked ants already painted into [layer]
    var layer: androidx.compose.ui.graphics.ImageBitmap? = null
    var layerCanvas: androidx.compose.ui.graphics.Canvas? = null
    var needRebake = false
    var idle = false
    var forceDraw = true
    var lastBake = 0f
    val tick = mutableIntStateOf(0)
}

private fun clockText(is24: Boolean): String {
    val c = Calendar.getInstance()
    val h = c.get(Calendar.HOUR_OF_DAY); val m = c.get(Calendar.MINUTE)
    return if (is24) "%02d:%02d".format(h, m) else "${if (h % 12 == 0) 12 else h % 12}:%02d".format(m)
}

private fun wrapPi(a: Float): Float { var r = a; while (r > 3.1415927f) r -= TWO_PI; while (r < -3.1415927f) r += TWO_PI; return r }

// The rain steps at 30 fps (every ~33 ms). If its real spacing stays above this the device holds less than ~22 fps.
private const val LOW_POWER_DT = 0.045f

/** Watches the real spacing between redraws; if the device can't hold the 30 fps target for about 2 s it flips [on] for good and the nest simplifies. */
private class LowPower {
    var on by androidx.compose.runtime.mutableStateOf(false)
    private var slow = 0f
    fun sample(dt: Float) {
        if (on || dt > 0.25f) return             // long gaps are pauses, not slowness
        if (dt > LOW_POWER_DT) slow += dt else slow = (slow - dt * 2f).coerceAtLeast(0f)
        if (slow > 2f) on = true
    }
}

/** Rain falling from the clouds onto the grass: ~28 streaks, stepped at 30 fps, in the sky band only, on its own layer so nothing else is redrawn. */
@Composable
private fun NestRain(day: Boolean, low: LowPower, modifier: Modifier = Modifier) {
    val n = 28
    val xs = remember { FloatArray(n) }; val ys = remember { FloatArray(n) }
    val vs = remember { FloatArray(n) }; val ls = remember { FloatArray(n) }
    val tick = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var w by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var h by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(w, h) {
        if (w <= 0f || h <= 0f) return@LaunchedEffect
        val rnd = kotlin.random.Random(9)
        for (i in 0 until n) { xs[i] = rnd.nextFloat() * w; ys[i] = rnd.nextFloat() * h; vs[i] = 560f + rnd.nextFloat() * 300f; ls[i] = 14f + rnd.nextFloat() * 16f }
        var last = 0L
        while (isActive) withFrameNanos { now ->
            if (last != 0L && now - last < 30_000_000L) return@withFrameNanos
            if (last != 0L) low.sample((now - last) / 1_000_000_000f)   // real spacing between redraws   // ~30 fps: skip every other vsync, no state change = no redraw
            val dt = if (last == 0L) 0.033f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f); last = now
            for (i in 0 until n) { ys[i] += vs[i] * dt; if (ys[i] > h) { ys[i] = -ls[i]; xs[i] = rnd.nextFloat() * w } }
            tick.intValue++
        }
    }
    val col = if (day) Color(0xFFEAF2FA).copy(alpha = 0.55f) else Color(0xFFA9C4E8).copy(alpha = 0.45f)
    Canvas(modifier.fillMaxWidth().fillMaxHeight(NEST_SURFACE).graphicsLayer().onSizePx { ww, hh -> w = ww; h = hh }) {
        tick.intValue
        for (i in 0 until n) {
            val y0 = ys[i]; val y1 = minOf(y0 + ls[i], h)
            if (y1 > y0) drawLine(col, Offset(xs[i], y0), Offset(xs[i] - (y1 - y0) * 0.18f, y1), 2f, androidx.compose.ui.graphics.StrokeCap.Round)
            if (y0 + ls[i] >= h) drawOval(col, Offset(xs[i] - 6f, h - 2f), Size(12f, 4f))   // splash
        }
    }
}

@Composable
private fun AntClockSaver(viewModel: MusicViewModel, albumArt: ImageBitmap?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val is24 = remember { android.text.format.DateFormat.is24HourFormat(context) }
    val col = remember { AntColony() }
    val rnd = remember { kotlin.random.Random(5) }
    val low = remember { LowPower() }
    // Sprite sheet: drawn once with the same vector code, then reused for every ant
    val pal = remember(albumArt) { antPaletteFor(albumArt) }
    val sheet = remember(pal) {
        val bmp = androidx.compose.ui.graphics.ImageBitmap(FRAME * FRAMES, FRAME)
        val cv = androidx.compose.ui.graphics.Canvas(bmp)
        androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
            androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr, cv,
            Size(bmp.width.toFloat(), bmp.height.toFloat())
        ) { for (f in 0 until FRAMES) drawAntFrame(f, pal) }
        bmp
    }

    val sheetNow = androidx.compose.runtime.rememberUpdatedState(sheet)
    LaunchedEffect(sheet) { col.needRebake = true; col.forceDraw = true; col.lastBake = -1f }   // new colours: repaint the cached layer

    // Lay the text out in cell units and (re)assign ants for the given slots
    fun layout(text: String) {
        val c = col
        c.chars = text.toCharArray()
        c.slotX = FloatArray(c.chars.size)
        var cursor = 0f
        for ((i, ch) in c.chars.withIndex()) { c.slotX[i] = cursor; cursor += if (ch == ':') 2f else 6f }
        val total = cursor - 1f
        c.cell = minOf(c.w * 0.94f / ((total + 1f) * ANT_XR), c.blockH / 8f)
        c.cy = c.h * 0.47f
        for (i in c.slotX.indices) c.slotX[i] -= total / 2f
    }
    fun cellsOf(slotIdx: Int, out: FloatArray): Int {
        val c = col
        val ch = c.chars[slotIdx]
        val rows = GLYPHS[ch] ?: return 0
        val oy = c.cy - 3.5f * c.cell
        var n = 0
        for ((r, row) in rows.split(',').withIndex()) for ((cc, bit) in row.withIndex()) if (bit == '1') {
            for (k in 0 until c.per) {   // scattered inside the cell like a real crowd
                out[n * 2] = c.w / 2f + (c.slotX[slotIdx] + cc + 0.5f + (rnd.nextFloat() - 0.5f) * 0.45f) * c.cell * ANT_XR
                out[n * 2 + 1] = oy + (r + 0.5f + (rnd.nextFloat() - 0.5f) * 0.55f) * c.cell
                n++
            }
        }
        return n
    }
    val buf = remember { FloatArray(2 * 35 * ANT_PER) }

    /** Give the slots in [slots] new ants for their glyph: scattered ants of that slot first (nearest by x), then newcomers from the edges. */
    fun formSlots(slots: List<Int>) {
        val c = col
        for (s in slots) {
            val n = cellsOf(s, buf)
            val mine = (0 until ANT_CAP).filter { c.mode[it] != M_OFF && c.slot[it] == s }.sortedBy { c.x[it] }.toMutableList()
            val order = (0 until n).sortedBy { buf[it * 2] }
            for ((k, cellIdx) in order.withIndex()) {
                val a = if (k < mine.size) mine[k] else {
                    // Newcomer: waits in a tunnel, then walks out of an entrance
                    val free = (0 until ANT_CAP).firstOrNull { c.mode[it] == M_OFF } ?: continue
                    val hx = c.w * NEST_HOLES[rnd.nextInt(NEST_NHOLES)]   // out of one of the tunnel entrances
                    c.x[free] = hx + (rnd.nextFloat() - 0.5f) * 14f; c.y[free] = c.h * NEST_SURFACE - 2f
                    c.delay[free] = rnd.nextFloat() * 1.8f
                    c.th[free] = kotlin.math.atan2(buf[cellIdx * 2] - c.x[free], -(buf[cellIdx * 2 + 1] - c.y[free]))
                    c.speed[free] = 0f; c.gait[free] = rnd.nextFloat()
                    c.mode[free] = M_HOLD
                    free
                }
                c.tx[a] = buf[cellIdx * 2]; c.ty[a] = buf[cellIdx * 2 + 1]
                c.rest[a] = (rnd.nextFloat() - 0.5f) * 1.9f; c.slot[a] = s
                if (c.mode[a] != M_HOLD) c.mode[a] = M_WALK
            }
            // Spare ants of this slot leave by the nearest edge
            for (k in n until mine.size) {
                val a = mine[k]
                var bestHole = 0; var bestD = Float.MAX_VALUE
                for (k in 0 until NEST_NHOLES) { val dd = kotlin.math.abs(c.x[a] - c.w * NEST_HOLES[k]); if (dd < bestD) { bestD = dd; bestHole = k } }
                c.tx[a] = c.w * NEST_HOLES[bestHole]; c.ty[a] = c.h * NEST_SURFACE - 2f   // back into the nest
                c.mode[a] = M_EXIT; c.slot[a] = -1
            }
        }
    }
    /** A random spot inside the digit's own block (a little padded; the colon gets extra width). */
    fun pickScatterTarget(i: Int, s: Int) {
        val c = col
        val narrow = c.chars[s] == ':'
        val cw = c.cell * ANT_XR
        val x0 = c.w / 2f + c.slotX[s] * cw - (if (narrow) 1.4f else 0.3f) * cw
        val bw = (if (narrow) 1f else 5f) * cw + (if (narrow) 2.8f else 0.6f) * cw
        val y0 = c.cy - 3.5f * c.cell - 0.3f * c.cell
        c.tx[i] = x0 + rnd.nextFloat() * bw
        c.ty[i] = y0 + rnd.nextFloat() * 7.6f * c.cell
    }
    fun scatterSlot(s: Int, until: Float) {
        val c = col
        for (i in 0 until ANT_CAP) if (c.mode[i] != M_OFF && c.slot[i] == s) {
            // Run off to a random spot; they re-form when the slot's timer fires
            pickScatterTarget(i, s)
            c.mode[i] = M_WALK
        }
        c.slotChangeAt[s] = until
    }

    /** A tap on (or near) an ant scatters that digit; it re-forms a moment later. Returns true when it hit one. */
    fun tapAt(px: Float, py: Float): Boolean {
        val c = col
        if (c.chars.isEmpty()) return false
        if (c.slotChangeAt.all { it < 0f }) c.pendingText = c.text
        if (c.pendingText.length != c.chars.size) return false
        var best = -1; var bd = (c.cell * 1.6f) * (c.cell * 1.6f)
        for (i in 0 until ANT_CAP) if (c.mode[i] != M_OFF && c.mode[i] != M_HOLD && c.mode[i] != M_EXIT && c.slot[i] in c.chars.indices) {
            val dx = c.x[i] - px; val dy = c.y[i] - py; val d = dx * dx + dy * dy
            if (d < bd) { bd = d; best = i }
        }
        if (best < 0) return false
        val s = c.slot[best]
        if (c.slotChangeAt[s] >= 0f) return true          // already scattering: still our tap
        scatterSlot(s, c.time + 1.4f)
        c.forceDraw = true
        return true
    }

    LaunchedEffect(low.on) {
        // Slow device: fewer ants per tile (the spare ones walk back into the nest); the rain is already gone
        if (low.on && col.chars.isNotEmpty()) { col.per = 2; formSlots(col.chars.indices.toList()); col.forceDraw = true }
    }

    LaunchedEffect(Unit) {
        val c = col
        var lastNs = 0L
        var started = false
        while (isActive) {
            withFrameNanos { now ->
                val rawDt = if (lastNs == 0L) 0.016f else ((now - lastNs) / 1_000_000_000f)
                val dt = rawDt.coerceIn(0.001f, 0.05f)   // physics step
                lastNs = now
                if (c.w <= 0f) return@withFrameNanos
                c.time += rawDt
                if (!started) {
                    c.layer = androidx.compose.ui.graphics.ImageBitmap(c.w.toInt().coerceAtLeast(1), c.h.toInt().coerceAtLeast(1))
                    c.layerCanvas = androidx.compose.ui.graphics.Canvas(c.layer!!)
                    started = true
                    c.text = clockText(is24); layout(c.text)
                    c.slotChangeAt = FloatArray(c.chars.size) { -1f }
                    formSlots(c.chars.indices.toList())
                }
                // Re-read the clock twice a second (Calendar + format allocate)
                c.clockCheck -= rawDt
                if (c.clockCheck <= 0f) {
                    c.clockCheck = 0.5f
                    val t = clockText(is24)
                    if (t != c.text && c.slotChangeAt.all { it < 0f }) {
                        if (t.length != c.text.length) {
                            // Digit count changed (9:59 → 10:00): the whole line reflows
                            val old = c.chars.indices.toList()
                            for (s in old) scatterSlot(s, c.time + 1.1f)
                            c.pendingText = t
                        } else {
                            // Scatter only the characters that changed
                            c.pendingText = t
                            for (i in t.indices) if (t[i] != c.text[i]) scatterSlot(i, c.time + 1.1f)
                        }
                    }
                }
                // Scattered slots re-form when their time is up
                for (s in c.slotChangeAt.indices) {
                    if (c.slotChangeAt[s] >= 0f && c.time >= c.slotChangeAt[s]) {
                        if (c.pendingText.length != c.chars.size) {
                            // Reflow: swap the layout once every slot has finished scattering
                            c.text = c.pendingText; layout(c.text)
                            c.slotChangeAt = FloatArray(c.chars.size) { -1f }
                            // Ants of slots that no longer exist fold into the remaining ones (extras then walk off)
                            for (i in 0 until ANT_CAP) if (c.mode[i] != M_OFF && c.slot[i] >= 0) c.slot[i] = c.slot[i] % c.chars.size
                            formSlots(c.chars.indices.toList())
                        } else {
                            c.chars[s] = c.pendingText[s]
                            c.slotChangeAt[s] = -1f
                            formSlots(listOf(s))
                            if (c.slotChangeAt.all { it < 0f }) c.text = c.pendingText
                        }
                        break
                    }
                }
                // Move every ant: turn toward the target, walk, park upright
                val cs = c.cell
                for (i in 0 until ANT_CAP) {
                    if (c.mode[i] == M_OFF) continue
                    if (c.mode[i] == M_HOLD) { c.delay[i] -= dt; if (c.delay[i] <= 0f) c.mode[i] = M_WALK; continue }
                    if (c.mode[i] == M_PARK) {
                        // Settled ants are perfectly still; they just finish turning upright
                        val d = wrapPi(c.rest[i] - c.th[i])
                        if (kotlin.math.abs(d) > 0.01f) c.th[i] += d.coerceIn(-6f * dt, 6f * dt)
                        continue
                    }
                    if (c.baked[i]) { c.baked[i] = false; c.needRebake = true }   // a painted ant is leaving its spot
                    val dx = c.tx[i] - c.x[i]; val dy = c.ty[i] - c.y[i]
                    val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                    if (c.mode[i] == M_WALK && dist < cs * 0.05f) {
                        c.x[i] = c.tx[i]; c.y[i] = c.ty[i]; c.speed[i] = 0f
                        // Parked in a digit slot ⇒ stand upright; a scattering ant just waits for its slot timer
                        if (c.slot[i] >= 0 && c.slotChangeAt[c.slot[i]] < 0f) c.mode[i] = M_PARK
                        else if (c.slot[i] >= 0) pickScatterTarget(i, c.slot[i])   // scattered: keep milling about inside the block
                        continue
                    }
                    if (c.mode[i] == M_EXIT && dist < cs * 0.5f) { c.mode[i] = M_OFF; continue }
                    // Zig-zag: head ±~50° off the straight line, switching sides every few cells of travel; straightens near the goal
                    val ph = c.gait[i] * 0.3f + i * 0.37f
                    val tri = kotlin.math.abs(ph - kotlin.math.floor(ph + 0.5f)) * 4f - 1f   // triangle wave in [-1, 1]
                    val amp = 0.9f * (dist / (cs * 3f)).coerceAtMost(1f)
                    val want = kotlin.math.atan2(dx, -dy) + tri * amp
                    val diff = wrapPi(want - c.th[i])
                    c.th[i] += diff.coerceIn(-12f * dt, 12f * dt)
                    val vmax = cs * 8f
                    val target = (dist * 6f + cs * 0.6f).coerceAtMost(vmax) * (0.25f + 0.75f * kotlin.math.max(0f, kotlin.math.cos(diff)))
                    c.speed[i] += (target - c.speed[i]) * (1f - kotlin.math.exp(-10f * dt))
                    val step = kotlin.math.min(c.speed[i] * dt, dist)
                    c.x[i] += kotlin.math.sin(c.th[i]) * step
                    c.y[i] -= kotlin.math.cos(c.th[i]) * step
                    c.gait[i] += c.speed[i] * dt / (cs * 0.5f)   // one gait cycle per ~0.8 cell of travel
                }
                // Parked ants are painted once into a cached layer; only walkers are drawn live each frame
                var live = false
                var unbaked = false
                for (i in 0 until ANT_CAP) {
                    if (c.mode[i] == M_OFF) { if (c.baked[i]) { c.baked[i] = false; c.needRebake = true }; continue }
                    if (c.mode[i] != M_PARK) live = true
                    else if (!c.baked[i] && kotlin.math.abs(wrapPi(c.rest[i] - c.th[i])) < 0.02f) unbaked = true
                    else if (!c.baked[i]) live = true // still turning upright
                }
                if ((c.needRebake || unbaked) && c.time - c.lastBake > 0.12f && c.layer != null) {
                    c.lastBake = c.time; c.needRebake = false
                    val lay = c.layer!!
                    val d = (c.cell * ANT_LEN).toInt().coerceAtLeast(8); val half = d / 2f
                    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                        androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr, c.layerCanvas!!,
                        Size(lay.width.toFloat(), lay.height.toFloat())
                    ) {
                        drawRect(Color.Transparent, blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
                        for (i in 0 until ANT_CAP) if (c.mode[i] == M_PARK && kotlin.math.abs(wrapPi(c.rest[i] - c.th[i])) < 0.02f) {
                            rotate(c.th[i] * 57.29578f, Offset(c.x[i], c.y[i])) { drawImage(sheetNow.value, androidx.compose.ui.unit.IntOffset(8 * FRAME, 0), androidx.compose.ui.unit.IntSize(FRAME, FRAME),
                                androidx.compose.ui.unit.IntOffset((c.x[i] - half).toInt(), (c.y[i] - half).toInt()), androidx.compose.ui.unit.IntSize(d, d),
                                filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
                            } ; c.baked[i] = true
                        }
                    }
                    live = true
                }
                c.idle = !live && !c.needRebake && c.slotChangeAt.all { it < 0f }
                // Nothing moved: no redraw at all (a still colony costs no frames)
                if (!c.idle || c.forceDraw) { c.tick.intValue++; c.forceDraw = false }
            }
            if (c.idle) kotlinx.coroutines.delay(150)
        }
    }

    col.blockH = with(androidx.compose.ui.platform.LocalDensity.current) { 224.dp.toPx() }
    Box(Modifier.fillMaxSize()) {
        if (!low.on) NestRain(remember { isDaytime() }, low, Modifier.align(Alignment.TopStart))
        Canvas(
            Modifier.fillMaxSize()
                .onSizePx { w, h -> col.w = w; col.h = h } // geometry is measured here, never in the draw phase
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Main)
                            val ch = ev.changes.firstOrNull { it.pressed && !it.previousPressed && !it.isConsumed } ?: continue
                            if (tapAt(ch.position.x, ch.position.y)) ch.consume()
                        }
                    }
                }
        ) {
            col.tick.intValue // draw-phase read only
            val d = (col.cell * ANT_LEN).toInt().coerceAtLeast(8)
            val half = d / 2f
            col.layer?.let { drawImage(it) }
            for (i in 0 until ANT_CAP) {
                if (col.mode[i] == M_OFF || col.mode[i] == M_HOLD || col.baked[i]) continue
                val moving = col.mode[i] != M_PARK && col.speed[i] > col.cell * 0.15f
                val frame = if (moving) ((col.gait[i] * 8f).toInt() and 7) else 8
                rotate(col.th[i] * 57.29578f, Offset(col.x[i], col.y[i])) {
                    drawImage(
                        sheet, androidx.compose.ui.unit.IntOffset(frame * FRAME, 0), androidx.compose.ui.unit.IntSize(FRAME, FRAME),
                        androidx.compose.ui.unit.IntOffset((col.x[i] - half).toInt(), (col.y[i] - half).toInt()), androidx.compose.ui.unit.IntSize(d, d),
                        filterQuality = androidx.compose.ui.graphics.FilterQuality.Low
                    )
                }
            }
        }
        SongLine(viewModel, 0.6f, 20, Modifier.align(Alignment.BottomCenter).padding(bottom = 62.dp))
    }
}

private fun Modifier.onSizePx(onSize: (Float, Float) -> Unit): Modifier =
    this.then(Modifier.onSizeChanged { onSize(it.width.toFloat(), it.height.toFloat()) })

// ─── 10. Minimal black ───────────────────────────────────────────────────────
@Composable
private fun MinimalSaver(viewModel: MusicViewModel) {
    val (time, _) = rememberClock()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(time.replace('|', ' '), color = Color.White.copy(alpha = 0.32f), fontSize = 44.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.size(10.dp))
        SongLine(viewModel, 0.28f, 18, Modifier.width(560.dp))
    }
}

// ─── Picker: full-screen preview, swipe to change style, Select to keep ─────
private val PillShape = RoundedCornerShape(28.dp)

/**
 * Full-screen preview of every style. Swipe left/right to change, Select to make it the screensaver,
 * Cancel (or Back) to leave. Animates with a demo pulse when nothing is playing.
 */
@Composable
fun CarScreensaverPicker(viewModel: MusicViewModel, albumArt: ImageBitmap?, onClose: () -> Unit) {
    val styles = ScreensaverStyle.entries
    val current by viewModel.screensaverStyle.collectAsState()
    var index by remember { androidx.compose.runtime.mutableIntStateOf(styles.indexOf(current).coerceAtLeast(0)) }
    var direction by remember { androidx.compose.runtime.mutableIntStateOf(1) }
    // The X and the dots take the cover's colour and fade back after a few idle seconds, so they blend into every style
    val tint = remember(albumArt) { antPaletteFor(albumArt).thorax }
    var touches by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var dim by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(touches) { dim = false; delay(4000); dim = true }
    val overlayAlpha by androidx.compose.animation.core.animateFloatAsState(if (dim) 0.3f else 1f, tween(700), label = "saverOverlay")
    fun go(delta: Int) {
        val next = (index + delta).coerceIn(0, styles.lastIndex)
        if (next != index) { direction = delta; index = next; viewModel.setScreensaverStyle(styles[next]) }   // remembered for next time
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(SaverBg)
            .pointerInput(Unit) {   // only watches: any touch brings the overlay back
                awaitPointerEventScope { while (true) { val ev = awaitPointerEvent(PointerEventPass.Initial); if (ev.changes.any { it.pressed }) touches++ } }
            }
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onHorizontalDrag = { change, dx -> total += dx; change.consume() },
                    onDragEnd = { if (total < -90f) go(1) else if (total > 90f) go(-1) }
                )
            }
    ) {
        androidx.compose.animation.AnimatedContent(
            targetState = index,
            transitionSpec = {
                (androidx.compose.animation.slideInHorizontally(tween(260)) { it * direction / 3 } + androidx.compose.animation.fadeIn(tween(260)))
                    .togetherWith(androidx.compose.animation.slideOutHorizontally(tween(260)) { -it * direction / 3 } + androidx.compose.animation.fadeOut(tween(200)))
            },
            modifier = Modifier.fillMaxSize(),
            label = "saverPicker"
        ) { i ->
            // Bottom 96 dp belongs to the Cancel / name / Select bar
            Box(Modifier.fillMaxSize().then(if (styles[i] == ScreensaverStyle.ANTCLOCK) Modifier.antNest(isDaytime()) else Modifier.background(saverBgFor(styles[i], albumArt)).padding(bottom = 40.dp)), contentAlignment = Alignment.Center) {
                SaverContent(viewModel, styles[i], albumArt, demo = true)
            }
        }
        // Close: a small overlay in the top-right corner
        Box(
            Modifier.align(Alignment.TopEnd).padding(20.dp).size(52.dp)
                .graphicsLayer { alpha = overlayAlpha }
                .background(tint.copy(alpha = 0.16f), androidx.compose.foundation.shape.CircleShape)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            com.aashik.music.ui.designsystem.Icon(androidx.compose.material.icons.Icons.Rounded.Close, "Close", tint = tint.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
        }
        // Overlay at the bottom centre: only the page dots
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp).graphicsLayer { alpha = overlayAlpha },
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            styles.forEachIndexed { i, _ ->
                Box(Modifier.size(if (i == index) 10.dp else 7.dp).background(if (i == index) tint.copy(alpha = 0.95f) else tint.copy(alpha = 0.28f), androidx.compose.foundation.shape.CircleShape))
            }
        }
    }
}

