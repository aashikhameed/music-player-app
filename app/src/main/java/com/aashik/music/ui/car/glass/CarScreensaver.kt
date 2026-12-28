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
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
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
    ANTCLOCK("Ant clock", "Ants march out of their nest into the time, scatter and re-form it every minute"),
    MINIMAL("Minimal", "Dim black screen with a small clock and the song")
}

private val SaverBg = Color(0xFF000000)

/** Nest scenery colours; day and night differ in light, not in layout. */
private class NestLook(
    val skyTop: Color, val skyLow: Color, val hillFar: Color, val hillNear: Color, val grass: Color, val blade: Color, val bladeHi: Color,
    val mound: Color, val moundHi: Color, val humus: Color, val soilTop: Color, val soilLow: Color, val strata: Color, val pebble: Color,
    val rock: Color, val rockHi: Color, val root: Color, val wall: Color, val egg: Color
)
private val NestDay = NestLook(
    skyTop = Color(0xFF3F6E9C), skyLow = Color(0xFFA9C3CF), hillFar = Color(0xFF6E9490), hillNear = Color(0xFF4A7A4C), grass = Color(0xFF3A6B2E),
    blade = Color(0xFF477F36), bladeHi = Color(0xFF6BA24A), mound = Color(0xFF6B4629), moundHi = Color(0xFF85593A), humus = Color(0xFF3A2415),
    soilTop = Color(0xFF5E3D25), soilLow = Color(0xFF1C110A), strata = Color(0xFF7A5233), pebble = Color(0xFF7D5A3E),
    rock = Color(0xFF6A5445), rockHi = Color(0xFF8A7362), root = Color(0xFF8A6845), wall = Color(0xFF75502F), egg = Color(0xFFE2D3B4)
)
private val NestNight = NestLook(
    skyTop = Color(0xFF0A1222), skyLow = Color(0xFF22344C), hillFar = Color(0xFF1B2B3A), hillNear = Color(0xFF14241F), grass = Color(0xFF172A17),
    blade = Color(0xFF20391F), bladeHi = Color(0xFF305030), mound = Color(0xFF38251A), moundHi = Color(0xFF4A3325), humus = Color(0xFF1C120B),
    soilTop = Color(0xFF342216), soilLow = Color(0xFF0F0906), strata = Color(0xFF452E1E), pebble = Color(0xFF4A3526),
    rock = Color(0xFF41352D), rockHi = Color(0xFF55473D), root = Color(0xFF4F3B28), wall = Color(0xFF452F1F), egg = Color(0xFFB3A78E)
)
private val TunnelCol = Color(0xFF120A06)                 // dug-out earth: nest tunnels and the clock's digits
private val CLOCK_BLOCK = 224.dp                          // height of the clock block (8 cells)
private const val CLOCK_CY = 0.47f                        // its vertical centre, as a fraction of the saver's height
private val SAVER_BOTTOM = 40.dp                          // kept free under the saver's content
private val NEST_HOLES = floatArrayOf(0.12f, 0.5f, 0.88f)   // x of the three entrances, as a fraction of the width
private const val NEST_SURFACE = 0.15f                     // ground level, as a fraction of the height

private fun isDaytime(): Boolean = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) in 6..17

/** Where ants live: a cross-section of a nest (soil, tunnels, chambers, a strip of grass). Painted once into a bitmap, then one blit per frame. */
@Composable
private fun Modifier.antNest(day: Boolean): Modifier {
    var size by remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Painted off the main thread, at half resolution, as an opaque bitmap (no blending on the GPU); black until it is ready
    val bmp by androidx.compose.runtime.produceState<ImageBitmap?>(null, size, day) {
        val w = size.width; val h = size.height
        if (w <= 0 || h <= 0) return@produceState
        val clockTop = with(density) { (h - SAVER_BOTTOM.toPx()) * CLOCK_CY - CLOCK_BLOCK.toPx() * 3.5f / 8f }
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val hw = (w / 2).coerceAtLeast(1); val hh = (h / 2).coerceAtLeast(1)
            val b = ImageBitmap(hw, hh, hasAlpha = false)
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
                androidx.compose.ui.graphics.Canvas(b), Size(hw.toFloat(), hh.toFloat())
            ) { scale(hw / w.toFloat(), hh / h.toFloat(), pivot = Offset.Zero) { paintNest(w.toFloat(), h.toFloat(), if (day) NestDay else NestNight, day, clockTop) } }
            b
        }
    }
    return this.onSizeChanged { size = it }.drawBehind {
        val b = bmp
        if (b == null) drawRect(Color.Black)
        else drawImage(b, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(b.width, b.height),
            androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(size.width, size.height), filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
    }
}

/** Tunnels keep to the sides and the bottom corners, so nothing crosses the digits; [clockTop] is where the middle shaft ends. */
private fun DrawScope.paintNest(w: Float, h: Float, look: NestLook, day: Boolean, clockTop: Float) {
    val rnd = kotlin.random.Random(42)
    val u = minOf(w / 1280f, h / 720f)                    // drawn for 1280x720, scaled to other screens
    val ground = h * NEST_SURFACE
    fun sinf(v: Float) = kotlin.math.sin(v)
    /** Filled shape under a gently rolling line. */
    fun rolling(base: Float, amp: Float, wave: Float, phase: Float, bottom: Float, col: Color) {
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, bottom)
            var x = 0f
            while (x <= w + 12f * u) { lineTo(x, base - amp * (0.65f * sinf(x / (wave * u) + phase) + 0.35f * sinf(x / (wave * 0.37f * u) + phase * 2f))); x += 12f * u }
            lineTo(w, bottom); close()
        }
        drawPath(path, col)
    }

    // Sky: lighter towards the horizon, sun or moon with a soft halo, two ranges of hills
    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(look.skyTop, look.skyLow), 0f, ground), Offset.Zero, Size(w, ground))
    val orb = Offset(w * 0.27f, ground * 0.42f)
    if (day) {
        for (k in 1..4) drawCircle(Color(0xFFFFE7A8).copy(alpha = 0.13f), (20f + k * 11f) * u, orb)
        drawCircle(Color(0xFFFFE08A), 20f * u, orb)
    } else {
        repeat(46) {
            val big = it % 9 == 0
            drawCircle(Color(0xFFDCE5F5).copy(alpha = if (big) 0.9f else 0.2f + rnd.nextFloat() * 0.4f), (if (big) 1.9f else 0.8f + rnd.nextFloat() * 0.6f) * u,
                Offset(rnd.nextFloat() * w, rnd.nextFloat() * ground * 0.72f))
        }
        for (k in 1..3) drawCircle(Color(0xFFCAD7EE).copy(alpha = 0.06f), (15f + k * 10f) * u, orb)
        val disc = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(orb, 15f * u)) }
        val bite = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(orb + Offset(8f * u, -4f * u), 13f * u)) }
        drawPath(androidx.compose.ui.graphics.Path().apply { op(disc, bite, androidx.compose.ui.graphics.PathOperation.Difference) }, Color(0xFFF0EAD2))
    }
    rolling(ground - 24f * u, 12f * u, 170f, 0.6f, ground, look.hillFar)
    rolling(ground - 13f * u, 8f * u, 120f, 2.4f, ground, look.hillNear)

    // Soil: warm under the grass, darker with depth, in wavy layers
    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(look.soilTop, look.soilLow), ground, h), Offset(0f, ground), Size(w, h - ground))
    var y = ground + 66f * u; var band = 0
    while (y < h) {
        val th = (16f + rnd.nextFloat() * 26f) * u; val ph = band * 1.7f; val fade = 0.30f * (1f - (y - ground) / (h - ground))
        val path = androidx.compose.ui.graphics.Path()
        var x = 0f; path.moveTo(0f, y + 7f * u * sinf(ph))
        while (x <= w) { x += 16f * u; path.lineTo(x, y + 7f * u * sinf(x / (150f * u) + ph)) }
        while (x >= 0f) { path.lineTo(x, y + th + 6f * u * sinf(x / (110f * u) + ph * 1.6f)); x -= 16f * u }
        path.close(); drawPath(path, look.strata.copy(alpha = fade))
        y += th + (44f + rnd.nextFloat() * 40f) * u; band++
    }
    val depth = { yy: Float -> 1f - 0.75f * ((yy - ground) / (h - ground)) }    // things sink into the dark
    repeat(110) {
        val r = (1.2f + rnd.nextFloat() * 3.4f) * u; val py = ground + 14f * u + rnd.nextFloat() * (h - ground)
        drawOval(look.pebble.copy(alpha = 0.55f * depth(py).coerceAtLeast(0f)), Offset(rnd.nextFloat() * w, py), Size(r * 2.2f, r * 1.5f))
    }
    for (rk in floatArrayOf(0.215f, 0.80f, 0.35f, 0.70f, 0.965f).withIndex()) {   // buried stones, clear of the digits
        val ry = h * floatArrayOf(0.77f, 0.72f, 0.92f, 0.95f, 0.71f)[rk.index]; val rw = (26f + rk.index * 5f) * u; val a = 0.4f + 0.6f * depth(ry).coerceAtLeast(0f)
        drawOval(look.rock.copy(alpha = a), Offset(w * rk.value - rw / 2f, ry), Size(rw, rw * 0.62f))
        drawOval(look.rockHi.copy(alpha = a), Offset(w * rk.value - rw * 0.3f, ry + rw * 0.08f), Size(rw * 0.45f, rw * 0.16f))
    }
    // Fine roots under the grass, tapering off
    repeat(26) {
        var x = rnd.nextFloat() * w; var yy = ground; val steps = 3 + rnd.nextInt(5); val lean = (rnd.nextFloat() - 0.5f) * 7f * u
        for (k in 0 until steps) {
            val nx = x + lean + (rnd.nextFloat() - 0.5f) * 8f * u; val ny = yy + 9f * u
            drawLine(look.root.copy(alpha = 0.55f * (1f - k / steps.toFloat())), Offset(x, yy), Offset(nx, ny), 2.4f * u * (1f - 0.7f * k / steps), StrokeCap.Round)
            x = nx; yy = ny
        }
    }

    // Tunnels and chambers: all walls first, then all interiors, so junctions merge cleanly
    fun px(f: Float) = f * w
    fun py(f: Float) = f * h
    val shafts = androidx.compose.ui.graphics.Path().apply {
        moveTo(px(NEST_HOLES[0]), ground - 6f * u)
        cubicTo(px(0.115f), py(0.26f), px(0.045f), py(0.28f), px(0.05f), py(0.44f))
        cubicTo(px(0.055f), py(0.60f), px(0.115f), py(0.62f), px(0.12f), py(0.82f))
        moveTo(px(0.12f), py(0.82f)); cubicTo(px(0.17f), py(0.90f), px(0.21f), py(0.88f), px(0.265f), py(0.965f))
        moveTo(px(0.072f), py(0.61f)); cubicTo(px(0.05f), py(0.68f), px(0.02f), py(0.68f), px(-0.02f), py(0.73f))
        moveTo(px(NEST_HOLES[2]), ground - 6f * u)
        cubicTo(px(0.885f), py(0.25f), px(0.955f), py(0.27f), px(0.955f), py(0.40f))
        cubicTo(px(0.955f), py(0.56f), px(0.90f), py(0.64f), px(0.875f), py(0.83f))
        moveTo(px(0.952f), py(0.46f)); cubicTo(px(0.97f), py(0.52f), px(0.985f), py(0.54f), px(1.02f), py(0.55f))
        moveTo(px(0.875f), py(0.83f)); cubicTo(px(0.82f), py(0.90f), px(0.79f), py(0.91f), px(0.745f), py(1.02f))
        moveTo(px(NEST_HOLES[1]), ground - 6f * u)       // the middle shaft leads into the clock
        lineTo(px(NEST_HOLES[1]), (clockTop - 4f * u).coerceAtLeast(ground + 6f * u))
    }
    val rooms = arrayOf(   // x, y, half width, half height
        floatArrayOf(px(0.05f), py(0.45f), 44f * u, 25f * u), floatArrayOf(px(0.125f), py(0.845f), 92f * u, 40f * u),
        floatArrayOf(px(0.953f), py(0.385f), 40f * u, 23f * u), floatArrayOf(px(0.868f), py(0.84f), 100f * u, 44f * u)
    )
    val rim = 4.5f * u
    fun stroke(wd: Float) = Stroke(wd, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    fun room(c: FloatArray, grow: Float, col: Color) = drawOval(col, Offset(c[0] - c[2] - grow, c[1] - c[3] - grow), Size((c[2] + grow) * 2f, (c[3] + grow) * 2f))
    drawPath(shafts, look.wall, style = stroke(20f * u + rim * 2f)); for (c in rooms) room(c, rim, look.wall)
    drawPath(shafts, TunnelCol, style = stroke(20f * u)); for (c in rooms) room(c, 0f, TunnelCol)

    fun egg(x: Float, yy: Float, k: Float) {
        drawOval(look.egg, Offset(x - 6f * u * k, yy - 4.2f * u * k), Size(12f * u * k, 8.4f * u * k))
        drawOval(Color.White.copy(alpha = 0.35f), Offset(x - 3.4f * u * k, yy - 2.8f * u * k), Size(5f * u * k, 2.4f * u * k))
    }
    fun resident(x: Float, yy: Float, len: Float, deg: Float) = withTransform({
        translate(x, yy); rotate(deg, Offset.Zero); scale(len / FRAME, len / FRAME, Offset.Zero); translate(-FRAME / 2f, -FRAME / 2f)
    }) { drawAntFrame(8, DefaultAntPalette, 0f) }
    // Nursery: a heap of eggs with a nurse
    rooms[1].let { c ->
        for (row in 0..2) for (k in 0 until 6 - row * 2) egg(c[0] + ((k - (5 - row * 2) / 2f) * 12.5f - 20f) * u, c[1] + (24f - row * 8f) * u, 1f)
        resident(c[0] + 46f * u, c[1] + 8f * u, 34f * u, -78f)
    }
    // Queen's chamber
    rooms[3].let { c ->
        resident(c[0] - 6f * u, c[1] + 6f * u, 74f * u, 84f)
        resident(c[0] + 62f * u, c[1] + 4f * u, 30f * u, -80f)
        for (k in 0..3) egg(c[0] - (52f + k * 10f) * u, c[1] + (18f - (k % 2) * 7f) * u, 0.85f)
    }
    // Pantry: seeds and a piece of leaf
    rooms[0].let { c ->
        for (k in 0..4) drawOval(Color(0xFFC08A3E).copy(alpha = if (day) 1f else 0.7f), Offset(c[0] + (-26f + k * 9f) * u, c[1] + (9f - (k % 2) * 4f) * u), Size(9f * u, 6f * u))
        drawOval(look.bladeHi, Offset(c[0] + 14f * u, c[1] + 2f * u), Size(18f * u, 9f * u))
    }
    rooms[2].let { c -> for (k in 0..3) egg(c[0] + (-16f + k * 10f) * u, c[1] + (12f - (k % 2) * 5f) * u, 0.8f) }

    // Mounds, then turf with an uneven underside and curved blades in tufts
    for (ex in NEST_HOLES) {
        val hx = w * ex
        fun heap(half: Float, top: Float, col: Color) = drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(hx - half * u, ground + 3f * u)
            cubicTo(hx - half * 0.5f * u, ground, hx - half * 0.42f * u, ground - top * u, hx, ground - top * u)
            cubicTo(hx + half * 0.42f * u, ground - top * u, hx + half * 0.5f * u, ground, hx + half * u, ground + 3f * u)
            quadraticBezierTo(hx, ground + half * 0.22f * u, hx - half * u, ground + 3f * u); close()
        }, col)
        heap(66f, 24f, look.mound); heap(40f, 21f, look.moundHi)
    }
    var gx = 0f
    val clear = { x: Float -> NEST_HOLES.none { kotlin.math.abs(x - it * w) < 46f * u } }
    while (gx < w) {
        val next = gx + (9f + rnd.nextFloat() * 9f) * u
        if (clear(gx + 7f * u)) {
            drawOval(look.humus, Offset(gx - 10f * u, ground - 5f * u), Size(34f * u, (12f + rnd.nextFloat() * 8f) * u))
            drawOval(look.grass, Offset(gx - 8f * u, ground - 8f * u), Size(30f * u, 12f * u))
        }
        gx = next
    }
    gx = 0f
    while (gx < w) {
        if (clear(gx)) {
            val tall = 7f + 9f * (0.5f + 0.5f * sinf(gx / (47f * u))) + rnd.nextFloat() * 5f
            for (k in -1..1) {
                val bend = (k * 5f + (rnd.nextFloat() - 0.5f) * 5f) * u; val top = tall * (1f - 0.25f * kotlin.math.abs(k)) * u; val half = 1.7f * u
                drawPath(androidx.compose.ui.graphics.Path().apply {
                    moveTo(gx - half, ground - 2f * u)
                    quadraticBezierTo(gx, ground - top * 0.6f, gx + bend, ground - 3f * u - top)
                    quadraticBezierTo(gx + half * 2f, ground - top * 0.5f, gx + half, ground - 2f * u); close()
                }, if (rnd.nextFloat() < 0.35f) look.bladeHi else look.blade)
            }
        }
        gx += (5f + rnd.nextFloat() * 6f) * u
    }
    for (f in floatArrayOf(0.045f, 0.20f, 0.355f, 0.41f, 0.635f, 0.77f)) {   // a few small flowers
        val fx = f * w; val fy = ground - 17f * u
        drawLine(look.blade, Offset(fx, ground - 3f * u), Offset(fx, fy), 1.6f * u)
        val petal = (if (f * 1000 % 2f < 1f) Color(0xFFF2E9D8) else Color(0xFFE7B24C)).copy(alpha = if (day) 1f else 0.5f)
        for (k in 0 until 5) drawCircle(petal, 2.1f * u, Offset(fx + 2.7f * u * sinf(k * 1.2566f), fy - 2.7f * u * sinf(k * 1.2566f + 1.5708f)))
        drawCircle(Color(0xFFB9742A), 1.5f * u, Offset(fx, fy))
    }
    for (ex in NEST_HOLES) drawOval(TunnelCol, Offset(w * ex - 15f * u, ground - 21f * u), Size(30f * u, 11f * u))
    for (ex in NEST_HOLES) drawRect(TunnelCol, Offset(w * ex - 10f * u, ground - 15f * u), Size(20f * u, 26f * u))
}

@Composable
private fun saverBgFor(style: ScreensaverStyle, art: ImageBitmap?): Color =
    if (style == ScreensaverStyle.ANTCLOCK) remember(art) { antPaletteFor(art).bg } else SaverBg

@Composable
private fun SaverContent(viewModel: MusicViewModel, style: ScreensaverStyle, albumArt: ImageBitmap?) {
    when (style) {
        ScreensaverStyle.ANTCLOCK -> AntClockSaver(viewModel, albumArt)
        ScreensaverStyle.MINIMAL -> MinimalSaver(viewModel)
    }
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
/** Where the ants of one cell stand (x, y pairs, in cells from its middle): spread out, so a stroke is evenly filled. */
private val ANT_SPOTS = arrayOf(floatArrayOf(0f, 0f), floatArrayOf(-0.19f, -0.2f, 0.19f, 0.2f), floatArrayOf(-0.24f, -0.2f, 0.25f, -0.08f, -0.03f, 0.27f))
private const val DIG_WIDTH = 0.92f   // width of the galleries dug for the digits, in cells
private const val ANT_XR = 0.78f      // column pitch / row pitch: ants are longer than wide
private const val ANT_LEN = 0.72f     // ant length in row pitches (no vertical overlap)
private const val FRAME = 64          // sprite frame size in px
private const val HEADINGS = 24      // pre-rotated headings in the sprite sheet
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
private fun DrawScope.drawAntFrame(f: Int, pal: AntPalette, ox: Float = f * FRAME.toFloat()) {
    val AntLeg = pal.leg; val AntOutline = pal.outline; val AntBodyCol = pal.body; val AntThoraxCol = pal.thorax; val AntShineCol = pal.shine
    val k = FRAME / 64f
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

/** Soft edge of the dug-out digits; translucent, so it suits the day and the night soil. */
private val DigRim = Color(0xFFDDAE7C).copy(alpha = 0.55f)

private class AntColony {
    val x = FloatArray(ANT_CAP); val y = FloatArray(ANT_CAP); val th = FloatArray(ANT_CAP)   // th: radians, 0 = up, clockwise
    val speed = FloatArray(ANT_CAP); val gait = FloatArray(ANT_CAP)
    val tx = FloatArray(ANT_CAP); val ty = FloatArray(ANT_CAP)
    val mode = IntArray(ANT_CAP); val slot = IntArray(ANT_CAP)
    val cellAt = IntArray(ANT_CAP)       // glyph cell (row * 5 + column) an ant belongs to
    val dug = BooleanArray(8 * 35)       // cells of each slot that already have an ant in place: these are dug out
    val digPath = androidx.compose.ui.graphics.Path()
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
    var layerTop = 0f                   // the parked-ant layer only covers the clock block (full width, ~9 cells high)
    var sheet: androidx.compose.ui.graphics.ImageBitmap? = null   // pre-rotated sprites: HEADINGS rows × FRAMES columns, each SPR×SPR px
    var spr = 0
    val sizeKey = mutableIntStateOf(0)   // ant diameter in px; a change rebuilds the sheet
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

private fun headingOf(th: Float): Int {
    val t = th / TWO_PI
    return (Math.round((t - kotlin.math.floor(t)) * HEADINGS) % HEADINGS)
}

private fun wrapPi(a: Float): Float { var r = a; while (r > 3.1415927f) r -= TWO_PI; while (r < -3.1415927f) r += TWO_PI; return r }

// The rain steps at 30 fps (every ~33 ms). If its real spacing stays above this the device holds less than ~22 fps.
private const val LOW_POWER_DT = 0.045f

/**
 * Watches the real spacing between rain redraws, but only while the ants are settled (the walk-in is always the busiest moment).
 * If the device can't hold the 30 fps target for ~2 s, [on] flips and the ants drop to 2 per tile; after a pause it is tried again
 * (10 s, then 20, 40 … up to 80 s) so one bad moment doesn't cost the rain for the whole session.
 */
private class LowPower {
    var on by androidx.compose.runtime.mutableStateOf(false)
    private var slow = 0f
    private var offFor = 0f
    private var backoff = 10f
    fun sample(dt: Float) {
        if (on || dt > 0.25f) return             // long gaps are pauses, not slowness
        if (dt > LOW_POWER_DT) slow += dt else slow = (slow - dt * 2f).coerceAtLeast(0f)
        if (slow > 2f) { on = true; offFor = 0f }
    }
    /** Call with elapsed seconds while the clock is settled; after the pause the full scene comes back on probation. */
    fun restTick(dt: Float) {   // (the drizzle and clouds are never switched off)
        if (!on) return
        offFor += dt
        if (offFor >= backoff) { on = false; slow = 0f; backoff = (backoff * 2f).coerceAtMost(80f) }
    }
}

// ─── Surface critters: a frog or a grasshopper hops across the grass now and then ───
private class Critter {
    var kind = 0            // 0 = none, 1 = frog, 2 = grasshopper
    var dir = 1
    var px = 0f
    var air = -1f           // seconds into the current hop; <0 = sitting
    var pause = 0f
    var spawnIn = 4f
    var sheet: ImageBitmap? = null
    var size = 0
}

private val FrogCol = Color(0xFF4F9B3C); private val FrogDark = Color(0xFF357A2B); private val FrogBelly = Color(0xFFB7D98A)
private val HopCol = Color(0xFF9DBA3B); private val HopDark = Color(0xFF6E8A25)

/** Frog (jump=false sitting, true mid-hop) facing right, in a 40-unit box scaled to [s] px. */
private fun DrawScope.drawFrog(s: Float, jump: Boolean) {
    val u = s / 40f
    fun o(x0: Float, y0: Float, x1: Float, y1: Float, c: Color) = drawOval(c, Offset(x0 * u, y0 * u), Size((x1 - x0) * u, (y1 - y0) * u))
    fun l(x0: Float, y0: Float, x1: Float, y1: Float, c: Color, w: Float) = drawLine(c, Offset(x0 * u, y0 * u), Offset(x1 * u, y1 * u), w * u, StrokeCap.Round)
    if (!jump) {
        o(5f, 22f, 29f, 38f, FrogCol); o(8f, 29f, 26f, 38f, FrogBelly)
        o(5f, 25f, 19f, 39f, FrogDark)                       // folded hind leg
        o(22f, 15f, 36f, 29f, FrogCol)                       // head
        l(27f, 31f, 29f, 38.5f, FrogDark, 3.2f)             // front leg
    } else {
        l(12f, 28f, 1.5f, 36f, FrogDark, 4f)                // hind legs stretched back
        o(6f, 17f, 30f, 31f, FrogCol); o(9f, 24f, 27f, 31f, FrogBelly)
        o(23f, 10f, 37f, 24f, FrogCol)
        l(28f, 26f, 38f, 31f, FrogDark, 3.2f)               // front legs reaching
    }
    val ey = if (jump) 12.5f else 17.5f
    drawCircle(Color.White, 2.6f * u, Offset(31f * u, ey * u)); drawCircle(Color(0xFF101010), 1.2f * u, Offset(31.8f * u, ey * u))
}

private fun DrawScope.drawHopper(s: Float, jump: Boolean) {
    val u = s / 40f
    fun o(x0: Float, y0: Float, x1: Float, y1: Float, c: Color) = drawOval(c, Offset(x0 * u, y0 * u), Size((x1 - x0) * u, (y1 - y0) * u))
    fun l(x0: Float, y0: Float, x1: Float, y1: Float, c: Color, w: Float) = drawLine(c, Offset(x0 * u, y0 * u), Offset(x1 * u, y1 * u), w * u, StrokeCap.Round)
    val by = if (jump) 20f else 26f
    o(4f, by - 4f, 30f, by + 4f, HopCol)                     // long body
    o(28f, by - 5f, 37f, by + 3f, HopCol)                     // head
    l(34f, by - 4f, 39f, by - 12f, HopDark, 1.4f); l(32f, by - 5f, 35f, by - 13f, HopDark, 1.4f)   // antennae
    drawCircle(Color(0xFF101010), 1.3f * u, Offset(34.5f * u, (by - 2f) * u))
    if (jump) { l(12f, by + 2f, 1.5f, by + 11f, HopDark, 2.6f); l(25f, by + 3f, 33f, by + 9f, HopDark, 1.6f) }
    else { l(13f, by + 1f, 8f, by - 9f, HopDark, 2.6f); l(8f, by - 9f, 15f, 37.5f, HopDark, 2.2f); l(26f, by + 3f, 28f, 37.5f, HopDark, 1.6f) }
}

private fun buildCritterSheet(s: Int): ImageBitmap {
    val b = ImageBitmap(s * 4, s * 2)
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(b), Size(b.width.toFloat(), b.height.toFloat())
    ) {
        for (row in 0..1) for (c in 0..3) {
            withTransform({
                translate(c * s.toFloat(), row * s.toFloat())
                if (row == 1) scale(-1f, 1f, Offset(s / 2f, 0f))      // facing left
            }) { if (c < 2) drawFrog(s.toFloat(), c == 1) else drawHopper(s.toFloat(), c == 3) }
        }
    }
    return b
}

/**
 * Sky layer: clouds drifting across (fading out and back in, so they sometimes hide) over a light, endless drizzle.
 * ~20 thin streaks plus 5 clouds, stepped at 30 fps, only over the sky band, on its own layer so nothing else is redrawn.
 */
@Composable
private fun NestSky(day: Boolean, low: LowPower, settled: () -> Boolean, modifier: Modifier = Modifier) {
    val n = 20; val nc = 5
    val xs = remember { FloatArray(n) }; val ys = remember { FloatArray(n) }
    val vs = remember { FloatArray(n) }; val ls = remember { FloatArray(n) }
    val cx = remember { FloatArray(nc) }; val cyf = remember { FloatArray(nc) }; val csc = remember { FloatArray(nc) }
    val cv = remember { FloatArray(nc) }; val cph = remember { FloatArray(nc) }; val cper = remember { FloatArray(nc) }
    val critter = remember { Critter() }
    val sprPx = with(androidx.compose.ui.platform.LocalDensity.current) { 34.dp.toPx() }.toInt().coerceAtLeast(16)
    LaunchedEffect(sprPx) {
        critter.sheet = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { buildCritterSheet(sprPx) }
        critter.size = sprPx
    }
    var clockS by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val tick = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var w by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var h by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(w, h) {
        if (w <= 0f || h <= 0f) return@LaunchedEffect
        val rnd = kotlin.random.Random(9)
        for (i in 0 until n) { xs[i] = rnd.nextFloat() * w; ys[i] = rnd.nextFloat() * h; vs[i] = 300f + rnd.nextFloat() * 160f; ls[i] = 8f + rnd.nextFloat() * 8f }
        for (i in 0 until nc) { cx[i] = (i + rnd.nextFloat()) * w / nc; cyf[i] = 0.25f + rnd.nextFloat() * 0.3f; csc[i] = 0.8f + rnd.nextFloat() * 0.5f
            cv[i] = 5f + rnd.nextFloat() * 9f; cph[i] = rnd.nextFloat(); cper[i] = 28f + rnd.nextFloat() * 24f }
        var last = 0L
        while (isActive) withFrameNanos { now ->
            if (last != 0L && now - last < 30_000_000L) return@withFrameNanos   // ~30 fps; no state change = no redraw
            if (last != 0L && settled()) low.sample((now - last) / 1_000_000_000f)   // slow device while settled: the ants get thinner (the sky never stops)
            val dt = if (last == 0L) 0.033f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f); last = now
            clockS += dt
            for (i in 0 until n) { ys[i] += vs[i] * dt; if (ys[i] > h) { ys[i] = -ls[i]; xs[i] = rnd.nextFloat() * w } }
            for (i in 0 until nc) { cx[i] += cv[i] * dt; if (cx[i] > w + 90f) cx[i] = -90f }
            // Critter: waits a while, then hops across the grass from one side to the other
            val cr = critter; val sz = cr.size
            if (sz > 0) {
                if (cr.kind == 0) {
                    cr.spawnIn -= dt
                    if (cr.spawnIn <= 0f) { cr.kind = 1 + rnd.nextInt(2); cr.dir = if (rnd.nextBoolean()) 1 else -1; cr.px = if (cr.dir > 0) -sz.toFloat() else w + sz; cr.air = -1f; cr.pause = 0.2f }
                } else {
                    val dur = if (cr.kind == 1) 0.55f else 0.4f
                    if (cr.air >= 0f) {
                        cr.air += dt
                        cr.px += cr.dir * (if (cr.kind == 1) 1.9f else 1.5f) * sz * dt / dur
                        if (cr.air >= dur) { cr.air = -1f; cr.pause = 0.3f + rnd.nextFloat() * 0.9f }
                    } else { cr.pause -= dt; if (cr.pause <= 0f) cr.air = 0f }
                    if ((cr.dir > 0 && cr.px > w + sz) || (cr.dir < 0 && cr.px < -sz)) { cr.kind = 0; cr.spawnIn = 5f + rnd.nextFloat() * 10f }
                }
            }
            tick.intValue++
        }
    }
    val lines = remember { FloatArray(n * 4) }
    val paint = remember { android.graphics.Paint().apply { strokeWidth = 1.4f; strokeCap = android.graphics.Paint.Cap.ROUND; isAntiAlias = false } }
    val drizzle = if (day) Color(0xFFEAF2FA).copy(alpha = 0.38f) else Color(0xFFA9C4E8).copy(alpha = 0.30f)
    val cloudBase = if (day) Color(0xFFDCE4EC) else Color(0xFF243247)
    // One opaque cloud sprite (baked off the main thread); each cloud is a single scaled blit with its fade as alpha
    var cloud by remember { androidx.compose.runtime.mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(day) {
        cloud = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val b = ImageBitmap(142, 48)
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
                androidx.compose.ui.graphics.Canvas(b), Size(142f, 48f)
            ) {
                drawOval(cloudBase, Offset(1f, 17f), Size(140f, 28f))
                drawOval(cloudBase, Offset(33f, 0f), Size(76f, 34f))
                drawOval(cloudBase, Offset(77f, 6f), Size(60f, 28f))
            }
            b
        }
    }
    Canvas(modifier.fillMaxWidth().fillMaxHeight(NEST_SURFACE).graphicsLayer().onSizePx { ww, hh -> w = ww; h = hh }) {
        tick.intValue
        for (i in 0 until nc) {   // visible part of a slow sine: each cloud fades out and back in as it drifts
            val a = (kotlin.math.sin(TWO_PI * (clockS / cper[i] + cph[i])) * 1.4f + 0.35f).coerceIn(0f, 1f) * (if (day) 0.92f else 0.85f)
            if (a < 0.02f) continue
            val cl = cloud ?: continue
            val x = cx[i]; val y = h * cyf[i]; val k = csc[i]
            drawImage(cl, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(142, 48),
                androidx.compose.ui.unit.IntOffset((x - 71f * k).toInt(), (y - 26f * k).toInt()),
                androidx.compose.ui.unit.IntSize((142f * k).toInt(), (48f * k).toInt()), alpha = a)
        }
        critter.sheet?.let { sh ->
            val cr = critter; val sz = cr.size
            if (cr.kind != 0) {
                val dur = if (cr.kind == 1) 0.55f else 0.4f
                val k = if (cr.air >= 0f) (cr.air / dur).coerceIn(0f, 1f) else 0f
                val lift = 4f * k * (1f - k) * sz * (if (cr.kind == 1) 0.75f else 1f)
                val frame = (cr.kind - 1) * 2 + (if (cr.air >= 0f) 1 else 0)
                val sizeI = androidx.compose.ui.unit.IntSize(sz, sz)
                drawImage(sh, androidx.compose.ui.unit.IntOffset(frame * sz, if (cr.dir > 0) 0 else sz), sizeI,
                    androidx.compose.ui.unit.IntOffset((cr.px - sz / 2f).toInt(), (h - sz * 0.97f - lift).toInt()), sizeI,
                    alpha = if (day) 1f else 0.8f, filterQuality = androidx.compose.ui.graphics.FilterQuality.None)
            }
        }
        // All streaks in one native call with a reused paint
        var m = 0
        for (i in 0 until n) {
            val y0 = ys[i]; val y1 = minOf(y0 + ls[i], h)
            if (y1 > y0) { lines[m++] = xs[i]; lines[m++] = y0; lines[m++] = xs[i] - (y1 - y0) * 0.1f; lines[m++] = y1 }
        }
        paint.color = drizzle.toArgb()
        drawContext.canvas.nativeCanvas.drawLines(lines, 0, m, paint)
    }
}

@Composable
private fun AntClockSaver(viewModel: MusicViewModel, albumArt: ImageBitmap?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val is24 = remember { android.text.format.DateFormat.is24HourFormat(context) }
    val col = remember { AntColony() }
    val rnd = remember { kotlin.random.Random(5) }
    val low = remember { LowPower() }
    val density by viewModel.antDensity.collectAsState()
    remember { col.per = density }
    // Sprite sheet: every heading (15° steps) × frame pre-rotated at the exact on-screen size, built off the main thread.
    // Drawing an ant is then one unscaled, unfiltered blit: no rotate/save/restore, no texture filtering.
    val pal = remember(albumArt) { antPaletteFor(albumArt) }
    LaunchedEffect(pal, col.sizeKey.intValue) {
        val d = col.sizeKey.intValue
        if (d <= 0) return@LaunchedEffect
        val spr = kotlin.math.ceil(d * 1.42f).toInt() + 2
        val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val b = androidx.compose.ui.graphics.ImageBitmap(spr * FRAMES, spr * HEADINGS)
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
                androidx.compose.ui.graphics.Canvas(b), Size(b.width.toFloat(), b.height.toFloat())
            ) {
                for (hd in 0 until HEADINGS) for (f in 0 until FRAMES) {
                    val c = Offset(f * spr + spr / 2f, hd * spr + spr / 2f)
                    withTransform({
                        translate(c.x, c.y); rotate(hd * (360f / HEADINGS), Offset.Zero)
                        scale(d / FRAME.toFloat(), d / FRAME.toFloat(), Offset.Zero); translate(-FRAME / 2f, -FRAME / 2f)
                    }) { drawAntFrame(f, pal, 0f) }
                }
            }
            b
        }
        col.sheet = bmp; col.spr = spr
        for (i in 0 until ANT_CAP) col.baked[i] = false
        col.needRebake = true; col.forceDraw = true; col.lastBake = -1f
    }

    // Lay the text out in cell units and (re)assign ants for the given slots
    /** Galleries behind the settled ants: a cell opens once an ant stands in it and joins its open neighbours, so the digits look dug. */
    fun digGalleries() {
        val c = col
        c.dug.fill(false)
        for (i in 0 until ANT_CAP) if (c.mode[i] == M_PARK && c.slot[i] in 0..7) c.dug[c.slot[i] * 35 + c.cellAt[i]] = true
        val path = c.digPath; path.rewind()
        val oy = c.cy - 3.5f * c.cell - c.layerTop
        for (sl in c.chars.indices) for (r in 0..6) for (cc in 0..4) {
            fun open(rr: Int, ccc: Int) = rr in 0..6 && ccc in 0..4 && c.dug[sl * 35 + rr * 5 + ccc]
            if (sl > 7 || !open(r, cc)) continue
            fun x(k: Int) = c.w / 2f + (c.slotX[sl] + k + 0.5f) * ANT_XR * c.cell
            fun y(k: Int) = oy + (k + 0.5f) * c.cell
            path.moveTo(x(cc), y(r)); path.lineTo(x(cc) + 0.1f, y(r))
            if (open(r, cc + 1)) { path.moveTo(x(cc), y(r)); path.lineTo(x(cc + 1), y(r)) }
            if (open(r + 1, cc)) { path.moveTo(x(cc), y(r)); path.lineTo(x(cc), y(r + 1)) }
            // Diagonals only where no straight link already joins the two
            if (open(r + 1, cc + 1) && !open(r, cc + 1) && !open(r + 1, cc)) { path.moveTo(x(cc), y(r)); path.lineTo(x(cc + 1), y(r + 1)) }
            if (open(r + 1, cc - 1) && !open(r, cc - 1) && !open(r + 1, cc)) { path.moveTo(x(cc), y(r)); path.lineTo(x(cc - 1), y(r + 1)) }
        }
    }
    fun layout(text: String) {
        val c = col
        c.chars = text.toCharArray()
        c.slotX = FloatArray(c.chars.size)
        var cursor = 0f
        for ((i, ch) in c.chars.withIndex()) { c.slotX[i] = cursor; cursor += if (ch == ':') 2f else 6f }
        val total = cursor - 1f
        c.cell = minOf(c.w * 0.94f / ((total + 1f) * ANT_XR), c.blockH / 8f)
        c.cy = c.h * CLOCK_CY
        c.sizeKey.intValue = (c.cell * ANT_LEN).toInt().coerceAtLeast(8)
        // Parked ants are cached only over the clock block, not the whole page
        val lh = (c.cell * 9f).toInt().coerceAtLeast(1)
        val lw = c.w.toInt().coerceAtLeast(1)
        c.layerTop = (c.cy - c.cell * 4.5f).coerceAtLeast(0f)
        if (c.layer?.width != lw || c.layer?.height != lh) {
            c.layer = androidx.compose.ui.graphics.ImageBitmap(lw, lh)
            c.layerCanvas = androidx.compose.ui.graphics.Canvas(c.layer!!)
            for (i in 0 until ANT_CAP) c.baked[i] = false
            c.needRebake = true
        }
        for (i in c.slotX.indices) c.slotX[i] -= total / 2f
    }
    val bufCell = remember { IntArray(35 * ANT_PER) }
    fun cellsOf(slotIdx: Int, out: FloatArray): Int {
        val c = col
        val ch = c.chars[slotIdx]
        val rows = GLYPHS[ch] ?: return 0
        val oy = c.cy - 3.5f * c.cell
        var n = 0
        for ((r, row) in rows.split(',').withIndex()) for ((cc, bit) in row.withIndex()) if (bit == '1') {
            val spots = ANT_SPOTS[c.per.coerceIn(1, ANT_SPOTS.size) - 1]
            val flip = if ((r + cc) % 2 == 0) 1f else -1f   // mirrored in every other cell, so no pattern shows
            for (k in 0 until c.per) {
                out[n * 2] = c.w / 2f + ((c.slotX[slotIdx] + cc + 0.5f) * ANT_XR + flip * spots[k * 2] + (rnd.nextFloat() - 0.5f) * 0.1f) * c.cell
                out[n * 2 + 1] = oy + (r + 0.5f + spots[k * 2 + 1] + (rnd.nextFloat() - 0.5f) * 0.1f) * c.cell
                bufCell[n] = r * 5 + cc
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
                c.rest[a] = (rnd.nextFloat() - 0.5f) * 1.9f; c.slot[a] = s; c.cellAt[a] = bufCell[cellIdx]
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

    LaunchedEffect(low.on, density) {
        // Slow device: fewer ants per tile (the spare ones walk back into the nest) and no rain; restored when it is tried again
        val want = if (low.on) minOf(2, density) else density
        if (col.chars.isNotEmpty() && col.per != want) { col.per = want; formSlots(col.chars.indices.toList()); col.forceDraw = true }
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
                if (c.idle) low.restTick(rawDt.coerceAtMost(0.3f))
                if (!started) {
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
                val sh = c.sheet
                if ((c.needRebake || unbaked) && c.time - c.lastBake > 0.2f && c.layer != null && sh != null) {
                    c.lastBake = c.time; c.needRebake = false
                    digGalleries()
                    val lay = c.layer!!; val spr = c.spr; val top = c.layerTop
                    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                        androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr, c.layerCanvas!!,
                        Size(lay.width.toFloat(), lay.height.toFloat())
                    ) {
                        drawRect(Color.Transparent, blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
                        val dig = c.cell * DIG_WIDTH
                        fun gallery(wd: Float, col: Color) = drawPath(c.digPath, col, style = Stroke(wd, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                        gallery(dig + c.cell * 0.14f, DigRim); gallery(dig, TunnelCol)
                        for (i in 0 until ANT_CAP) if (c.mode[i] == M_PARK && kotlin.math.abs(wrapPi(c.rest[i] - c.th[i])) < 0.02f) {
                            drawImage(sh, androidx.compose.ui.unit.IntOffset(8 * spr, headingOf(c.th[i]) * spr), androidx.compose.ui.unit.IntSize(spr, spr),
                                androidx.compose.ui.unit.IntOffset((c.x[i] - spr / 2f).toInt(), (c.y[i] - top - spr / 2f).toInt()), androidx.compose.ui.unit.IntSize(spr, spr),
                                filterQuality = androidx.compose.ui.graphics.FilterQuality.None)
                            c.baked[i] = true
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

    col.blockH = with(androidx.compose.ui.platform.LocalDensity.current) { CLOCK_BLOCK.toPx() }
    Box(Modifier.fillMaxSize()) {
        NestSky(remember { isDaytime() }, low, { col.idle }, Modifier.align(Alignment.TopStart))   // never switched off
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
            val sh = col.sheet ?: return@Canvas
            val spr = col.spr; val half = spr / 2f
            col.layer?.let { drawImage(it, Offset(0f, col.layerTop)) }
            val sz = androidx.compose.ui.unit.IntSize(spr, spr)
            for (i in 0 until ANT_CAP) {
                if (col.mode[i] == M_OFF || col.mode[i] == M_HOLD || col.baked[i]) continue
                val moving = col.mode[i] != M_PARK && col.speed[i] > col.cell * 0.15f
                val frame = if (moving) ((col.gait[i] * 8f).toInt() and 7) else 8
                drawImage(
                    sh, androidx.compose.ui.unit.IntOffset(frame * spr, headingOf(col.th[i]) * spr), sz,
                    androidx.compose.ui.unit.IntOffset((col.x[i] - half).toInt(), (col.y[i] - half).toInt()), sz,
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.None
                )
            }
        }
        SongLine(viewModel, 0.85f, 20, Modifier.align(Alignment.BottomCenter).padding(bottom = 62.dp))
    }
}

private fun Modifier.onSizePx(onSize: (Float, Float) -> Unit): Modifier =
    this.then(Modifier.onSizeChanged { onSize(it.width.toFloat(), it.height.toFloat()) })

// ─── Minimal ───────────────────────────────────────────────────────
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
/**
 * Full-screen viewer. Swipe left/right to change style (the last one shown is remembered); X (or Back) to leave.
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
            Box(Modifier.fillMaxSize().then(if (styles[i] == ScreensaverStyle.ANTCLOCK) Modifier.antNest(isDaytime()) else Modifier.background(saverBgFor(styles[i], albumArt)).padding(bottom = SAVER_BOTTOM)), contentAlignment = Alignment.Center) {
                SaverContent(viewModel, styles[i], albumArt)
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

