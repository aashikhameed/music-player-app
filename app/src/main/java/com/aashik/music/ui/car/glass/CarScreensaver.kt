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
import androidx.compose.ui.graphics.Path as GPath
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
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

/** What the car shows after it has been idle for a while. Gradients are painted once into bitmaps, never per frame. */
enum class ScreensaverStyle(val label: String, val blurb: String) {
    ANTCLOCK("Ant clock", "Ants march out of their nest into the time, scatter and re-form it every minute"),
    MINIMAL("Minimal", "A large, quiet clock with the date and the song")
}

private val SaverBg = Color(0xFF000000)

/** Nest scenery for one part of the day; only the light differs, never the layout. */
private class NestLook(
    val skyTop: Color, val skyMid: Color, val skyLow: Color, val orb: Color, val orbY: Float,
    val hills: List<Color>, val turf: Color, val blade: Color, val bladeHi: Color, val soilTop: Color, val soilLow: Color, val lit: Color,
    val cloud: Color, val drizzle: Color, val night: Boolean = false
)
private val NestDawn = NestLook(
    Color(0xFF34476B), Color(0xFF8C7F96), Color(0xFFE9B48E), Color(0xFFFFDDAE), 0.66f,
    listOf(Color(0xFFA88C8E), Color(0xFF6F6A70), Color(0xFF3F4A42)), Color(0xFF26331F), Color(0xFF36482A), Color(0xFF6E7A48),
    Color(0xFF4A3021), Color(0xFF120B08), Color(0xFFD9A878), Color(0xFFE6C4B4), Color(0xFFF3E4DC).copy(alpha = 0.30f)
)
private val NestDay = NestLook(
    Color(0xFF2F5D89), Color(0xFF6E9ABA), Color(0xFFBFD3D6), Color(0xFFFFF1CC), 0.34f,
    listOf(Color(0xFF93AFB3), Color(0xFF66877C), Color(0xFF43624A)), Color(0xFF2C4423), Color(0xFF3F6130), Color(0xFF7C9A50),
    Color(0xFF563925), Color(0xFF150D09), Color(0xFFE0B587), Color(0xFFEDF2F4), Color(0xFFEAF2FA).copy(alpha = 0.34f)
)
private val NestDusk = NestLook(
    Color(0xFF231F42), Color(0xFF7A4664), Color(0xFFE08A5B), Color(0xFFFFC27E), 0.70f,
    listOf(Color(0xFF8A5560), Color(0xFF513D4E), Color(0xFF2B2B33)), Color(0xFF1C2219), Color(0xFF2A3223), Color(0xFF66593A),
    Color(0xFF40271C), Color(0xFF0F0807), Color(0xFFD9956A), Color(0xFFB27C80), Color(0xFFE8C9BE).copy(alpha = 0.28f)
)
private val NestNight = NestLook(
    Color(0xFF060B18), Color(0xFF0F1A30), Color(0xFF23344F), Color(0xFFEDEBDD), 0.36f,
    listOf(Color(0xFF1B293D), Color(0xFF131E2B), Color(0xFF0D151B)), Color(0xFF0D150F), Color(0xFF152218), Color(0xFF2C3F33),
    Color(0xFF2A1B13), Color(0xFF090504), Color(0xFFA98A6E), Color(0xFF2A3A54), Color(0xFFA9C4E8).copy(alpha = 0.26f), night = true
)
private fun nestLookNow(): NestLook = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..7 -> NestDawn
    in 8..16 -> NestDay
    in 17..18 -> NestDusk
    else -> NestNight
}
/** Follows the clock, so a saver left open moves from dusk into night. */
@Composable
private fun rememberNestLook(): NestLook {
    val look by produceState(nestLookNow()) { while (true) { delay(60_000L); value = nestLookNow() } }
    return look
}
private val TunnelCol = Color(0xFF0D0705)                 // dug-out earth: nest tunnels and the clock's digits
private val TunnelFloor = Color(0xFF24160E)               // where light still reaches the floor of a tunnel
private val Glow = Color(0xFFE8954A)                      // warm light inside the chambers
private val EggCol = Color(0xFFEBDDC2)
private val CLOCK_BLOCK = 224.dp                          // height of the clock block (8 cells)
private const val CLOCK_CY = 0.47f                        // its vertical centre, as a fraction of the saver's height
private val SAVER_BOTTOM = 40.dp                          // kept free under Minimal's content
private val NEST_HOLES = floatArrayOf(0.12f, 0.88f)   // x of the two entrances, as a fraction of the width
private const val NEST_SURFACE = 0.15f                     // ground level, as a fraction of the height

/**
 * A full-screen picture painted once, off the main thread, at half resolution into an opaque bitmap: one blit per frame, no blending.
 * Fades in from black, and from the old picture to the new one when a key changes.
 */
@Composable
private fun Modifier.painted(vararg keys: Any?, paint: (ImageBitmap, Float, Float) -> Unit): Modifier {
    var size by remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val forSize = size   // the key's own value: reading the live state would paint once early and again when the key changes
    val bmp by produceState<ImageBitmap?>(null, forSize, *keys) {
        val w = forSize.width; val h = forSize.height
        if (w <= 0 || h <= 0) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            ImageBitmap((w / 2).coerceAtLeast(1), (h / 2).coerceAtLeast(1), hasAlpha = false).also { paint(it, w.toFloat(), h.toFloat()) }
        }
    }
    var shown by remember { androidx.compose.runtime.mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(bmp) { if (bmp != null) { fade.snapTo(0f); fade.animateTo(1f, tween(600)); shown = bmp } }
    return this.onSizeChanged { size = it }.drawBehind {
        fun blit(b: ImageBitmap, a: Float) = drawImage(b, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(b.width, b.height),
            androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(this.size.width.toInt(), this.size.height.toInt()),
            alpha = a, filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
        val old = shown; val new = bmp
        if (old == null) drawRect(Color.Black) else blit(old, 1f)
        if (new != null && new !== old) blit(new, if (fade.isRunning) fade.value else 0f)
    }
}

/** Draws into [this] bitmap in the coordinates of the full-size [w] x [h] screen. */
private fun ImageBitmap.paintIn(w: Float, h: Float, block: DrawScope.() -> Unit) {
    val b = this
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(b), Size(b.width.toFloat(), b.height.toFloat())
    ) { scale(b.width / w, b.height / h, pivot = Offset.Zero) { block() } }
}

/**
 * Fine grain over the rows [fromRow]..<[toRow]; it also hides the banding of dark gradients. [mottle] adds soft light and dark patches,
 * which is what makes flat brown read as earth.
 */
private fun ImageBitmap.grain(fromRow: Int, toRow: Int, amount: Int, mottle: Float = 0f) {
    val bmp = asAndroidBitmap(); val bw = bmp.width; val row = IntArray(bw)
    val seeds = kotlin.random.Random(11); val n = 64; val grid = FloatArray(n * n) { seeds.nextFloat() - 0.5f }
    fun patch(x: Float, y: Float): Float {
        val xi = x.toInt(); val yi = y.toInt(); val fx = x - xi; val fy = y - yi
        val sx = fx * fx * (3f - 2f * fx); val sy = fy * fy * (3f - 2f * fy)
        fun g(i: Int, j: Int) = grid[(j and 63) * n + (i and 63)]
        val top = g(xi, yi) + (g(xi + 1, yi) - g(xi, yi)) * sx; val low = g(xi, yi + 1) + (g(xi + 1, yi + 1) - g(xi, yi + 1)) * sx
        return top + (low - top) * sy
    }
    var r = 0x2F6E2B1
    for (y in fromRow.coerceAtLeast(0) until toRow.coerceAtMost(bmp.height)) {
        bmp.getPixels(row, 0, bw, 0, y, bw, 1)
        for (x in 0 until bw) {
            r = r xor (r shl 13); r = r xor (r ushr 17); r = r xor (r shl 5)
            val k = if (mottle > 0f) 1f + mottle * (patch(x / 46f, y / 26f) + 0.7f * patch(x / 13f + 9f, y / 8f + 5f) + 0.45f * patch(x / 3.1f, y / 2.6f)) else 1f
            val d = (r ushr 8) % (amount * 2 + 1) - amount; val c = row[x]
            fun ch(shift: Int) = (((c ushr shift) and 255) * k + d).toInt().coerceIn(0, 255) shl shift
            row[x] = (0xFF shl 24) or ch(16) or ch(8) or ch(0)
        }
        bmp.setPixels(row, 0, bw, 0, y, bw, 1)
    }
}

private fun softGlow(col: Color, at: Offset, r: Float) =
    androidx.compose.ui.graphics.Brush.radialGradient(listOf(col, col.copy(alpha = col.alpha * 0.32f), col.copy(alpha = 0f)), at, r)

private fun roundStroke(wd: Float) = Stroke(wd, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)

/** A passage cut into the soil: shaded upper lip, lit lower lip, dark hollow and a floor that catches a little light. */
private fun DrawScope.carve(path: androidx.compose.ui.graphics.Path, wd: Float, lit: Color, litAlpha: Float) {
    val e = wd * 0.05f
    withTransform({ translate(0f, e) }) { drawPath(path, lit.copy(alpha = litAlpha), style = roundStroke(wd + e * 1.3f)) }
    withTransform({ translate(0f, -e * 0.8f) }) { drawPath(path, Color.Black.copy(alpha = 0.45f), style = roundStroke(wd + e * 1.6f)) }
    drawPath(path, TunnelCol, style = roundStroke(wd))
    withTransform({ translate(0f, e * 2.2f) }) {
        drawPath(path, TunnelFloor.copy(alpha = 0.45f), style = roundStroke(wd * 0.72f)); drawPath(path, TunnelFloor.copy(alpha = 0.6f), style = roundStroke(wd * 0.42f))
    }
}

/** Where ants live: a cross-section of a nest under a strip of sky. Tunnels keep to the sides, so nothing crosses the digits. */
private fun paintNest(b: ImageBitmap, w: Float, h: Float, look: NestLook) {
    val rnd = kotlin.random.Random(42)
    val u = minOf(w / 1280f, h / 720f)                    // drawn for 1280x720, scaled to other screens
    val ground = h * NEST_SURFACE; val groundRow = (ground / h * b.height).toInt()
    fun sinf(v: Float) = kotlin.math.sin(v)
    fun vertical(top: Float, end: Float, a: Color, b2: Color, c: Color? = null) = androidx.compose.ui.graphics.Brush.verticalGradient(listOfNotNull(a, b2, c), top, end)

    b.paintIn(w, h) {
        // Sky, with the sun or moon glowing through the haze
        drawRect(vertical(0f, ground, look.skyTop, look.skyMid, look.skyLow), Offset.Zero, Size(w, ground))
        val orb = Offset(w * 0.27f, ground * look.orbY)
        drawRect(softGlow(look.orb.copy(alpha = if (look.night) 0.20f else 0.62f), orb, (if (look.night) 90f else 210f) * u), Offset.Zero, Size(w, ground))
        if (look.night) {
            repeat(70) {
                val big = it % 14 == 0; val at = Offset(rnd.nextFloat() * w, rnd.nextFloat() * ground * 0.8f)
                if (big) drawCircle(softGlow(Color(0xFFDCE5F5).copy(alpha = 0.5f), at, 6f * u), 6f * u, at)
                drawCircle(Color(0xFFDCE5F5).copy(alpha = if (big) 0.95f else 0.15f + rnd.nextFloat() * 0.45f), (if (big) 1.3f else 0.6f + rnd.nextFloat() * 0.5f) * u, at)
            }
            val disc = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(orb, 13f * u)) }
            val bite = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(orb + Offset(6.5f * u, -3.5f * u), 11.5f * u)) }
            drawPath(androidx.compose.ui.graphics.Path().apply { op(disc, bite, androidx.compose.ui.graphics.PathOperation.Difference) }, look.orb)
        } else drawCircle(look.orb, 15f * u, orb)
        // Three ranges fading into the haze
        look.hills.forEachIndexed { i, col ->
            val base = ground - (27f - i * 9f) * u; val amp = (11f - i * 2f) * u; val wave = (210f - i * 45f) * u
            drawPath(androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, ground); var x = 0f
                while (x <= w + 8f * u) { lineTo(x, base - amp * (0.6f * sinf(x / wave + i * 2.1f) + 0.3f * sinf(x / (wave * 0.41f) + i) + 0.1f * sinf(x / (wave * 0.13f)))); x += 8f * u }
                lineTo(w, ground); close()
            }, vertical(base - amp, ground, col, androidx.compose.ui.graphics.lerp(col, look.skyLow, 0.28f)))
        }
        // Earth, with a pool of light where the clock sits
        drawRect(vertical(ground, h, look.soilTop, androidx.compose.ui.graphics.lerp(look.soilTop, look.soilLow, 0.55f), look.soilLow), Offset(0f, ground), Size(w, h - ground))
        var y = ground + 54f * u; var band = 0
        while (y < h) {   // faint strata
            val th = (10f + rnd.nextFloat() * 30f) * u; val ph = band * 1.7f
            val path = androidx.compose.ui.graphics.Path(); var x = 0f
            fun edge(xx: Float, k: Float) = 9f * u * sinf(xx / (190f * u) + ph * k) + 3f * u * sinf(xx / (47f * u) + ph)
            path.moveTo(0f, y + edge(0f, 1f)); while (x <= w) { x += 12f * u; path.lineTo(x, y + edge(x, 1f)) }
            while (x >= 0f) { path.lineTo(x, y + th + edge(x, 1.5f)); x -= 12f * u }
            path.close(); drawPath(path, (if (band % 2 == 0) look.lit else Color.Black).copy(alpha = if (band % 2 == 0) 0.055f else 0.13f))
            y += th + (26f + rnd.nextFloat() * 38f) * u; band++
        }
        drawRect(softGlow(look.lit.copy(alpha = 0.17f), Offset(w / 2f, h * 0.43f), w * 0.52f), Offset(0f, ground), Size(w, h - ground))
    }
    b.grain(groundRow, b.height, 5, 0.36f)
    b.paintIn(w, h) {
        // Stones: half sunk, lit from above
        for (i in 0 until 46) {
            val big = i < 7; val r = (if (big) 9f + rnd.nextFloat() * 9f else 1.6f + rnd.nextFloat() * 3f) * u
            val at = if (big) Offset(w * floatArrayOf(0.205f, 0.79f, 0.345f, 0.665f, 0.975f, 0.43f, 0.30f)[i], h * floatArrayOf(0.76f, 0.75f, 0.93f, 0.95f, 0.70f, 0.965f, 0.80f)[i])
                else Offset(rnd.nextFloat() * w, ground + 22f * u + rnd.nextFloat() * (h - ground))
            val deep = 1f - 0.7f * ((at.y - ground) / (h - ground)).coerceIn(0f, 1f)
            val body = androidx.compose.ui.graphics.lerp(look.soilLow, look.lit, 0.42f * deep)
            drawOval(Color.Black.copy(alpha = 0.35f), Offset(at.x - r * 1.12f, at.y - r * 0.55f), Size(r * 2.24f, r * 1.5f))
            drawOval(vertical(at.y - r * 0.65f, at.y + r * 0.7f, body, androidx.compose.ui.graphics.lerp(body, look.soilLow, 0.75f)), Offset(at.x - r, at.y - r * 0.65f), Size(r * 2f, r * 1.3f))
        }
        // Hair-fine roots
        repeat(34) {
            var x = rnd.nextFloat() * w; var yy = ground; val steps = 5 + rnd.nextInt(8); val lean = (rnd.nextFloat() - 0.5f) * 5f * u
            for (k in 0 until steps) {
                val nx = x + lean + (rnd.nextFloat() - 0.5f) * 7f * u; val ny = yy + 6.5f * u
                drawLine(look.lit.copy(alpha = 0.26f * (1f - k / steps.toFloat())), Offset(x, yy), Offset(nx, ny), 1.7f * u * (1f - 0.7f * k / steps), StrokeCap.Round)
                x = nx; yy = ny
            }
        }

        // Tunnels and chambers
        fun px(f: Float) = f * w
        fun py(f: Float) = f * h
        val shafts = androidx.compose.ui.graphics.Path().apply {
            moveTo(px(NEST_HOLES[0]), ground - 4f * u)
            cubicTo(px(0.115f), py(0.26f), px(0.045f), py(0.28f), px(0.05f), py(0.44f))
            cubicTo(px(0.055f), py(0.60f), px(0.115f), py(0.62f), px(0.12f), py(0.82f))
            cubicTo(px(0.17f), py(0.92f), px(0.20f), py(0.93f), px(0.225f), py(1.04f))
            moveTo(px(0.0685f), py(0.59f)); cubicTo(px(0.05f), py(0.67f), px(0.02f), py(0.67f), px(-0.02f), py(0.72f))
            moveTo(px(NEST_HOLES[1]), ground - 4f * u)
            cubicTo(px(0.885f), py(0.25f), px(0.955f), py(0.27f), px(0.955f), py(0.40f))
            cubicTo(px(0.955f), py(0.56f), px(0.90f), py(0.64f), px(0.875f), py(0.83f))
            cubicTo(px(0.82f), py(0.90f), px(0.79f), py(0.91f), px(0.765f), py(1.04f))
            moveTo(px(0.952f), py(0.46f)); cubicTo(px(0.97f), py(0.52f), px(0.985f), py(0.54f), px(1.02f), py(0.55f))
        }
        val rooms = arrayOf(   // x, y, half width, half height
            floatArrayOf(px(0.05f), py(0.45f), 42f * u, 23f * u), floatArrayOf(px(0.125f), py(0.845f), 92f * u, 38f * u),
            floatArrayOf(px(0.953f), py(0.385f), 38f * u, 21f * u), floatArrayOf(px(0.868f), py(0.84f), 100f * u, 42f * u)
        )
        /** Hand-dug rather than elliptical: a flatter floor and an uneven roof. */
        fun roomPath(c: FloatArray) = androidx.compose.ui.graphics.Path().apply {
            for (k in 0..40) {
                val a = k / 40f * TWO_PI; val sy = sinf(a); val wob = 1f + 0.035f * sinf(a * 3f + c[0]) + 0.02f * sinf(a * 5f)
                val x = c[0] + kotlin.math.cos(a) * c[2] * wob; val yy = c[1] + (if (sy > 0f) sy * 0.82f else sy * wob) * c[3]
                if (k == 0) moveTo(x, yy) else lineTo(x, yy)
            }
            close()
        }
        val lit = if (look.night) 0.20f else 0.34f
        for (c in rooms) carve(roomPath(c), 5f * u, look.lit, lit)
        carve(shafts, 19f * u, look.lit, lit)
        for (c in rooms) {   // a warm light burns in every chamber and spills into the shafts
            drawPath(roomPath(c), TunnelCol)
            withTransform({ clipPath(roomPath(c)) }) {
                val at = Offset(c[0], c[1] + c[3] * 0.75f)
                drawRect(softGlow(Glow.copy(alpha = 0.50f), at, c[2] * 1.15f), Offset(c[0] - c[2] * 1.1f, c[1] - c[3] * 1.2f), Size(c[2] * 2.2f, c[3] * 2.4f))
            }
            drawCircle(softGlow(Glow.copy(alpha = 0.13f), Offset(c[0], c[1]), c[2] * 2f), c[2] * 2f, Offset(c[0], c[1]))
        }

        fun egg(x: Float, yy: Float, k: Float) {
            val ew = 12f * u * k; val eh = 8f * u * k
            drawOval(Color.Black.copy(alpha = 0.35f), Offset(x - ew / 2f, yy - eh * 0.3f), Size(ew, eh))
            drawOval(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White, EggCol, Color(0xFFA9825A)), Offset(x - ew * 0.15f, yy - eh * 0.25f), ew * 0.75f),
                Offset(x - ew / 2f, yy - eh / 2f), Size(ew, eh))
        }
        fun resident(x: Float, yy: Float, len: Float, deg: Float) = withTransform({
            translate(x, yy); rotate(deg, Offset.Zero); scale(len / FRAME, len / FRAME, Offset.Zero); translate(-FRAME / 2f, -FRAME / 2f)
        }) { drawAntFrame(8, DefaultAntPalette, 0f) }
        rooms[1].let { c ->   // nursery
            for (row in 0..2) for (k in 0 until 6 - row * 2) egg(c[0] + ((k - (5 - row * 2) / 2f) * 11.5f - 20f) * u, c[1] + (21f - row * 7f) * u, 1f)
            resident(c[0] + 46f * u, c[1] + 9f * u, 32f * u, -78f)
        }
        rooms[3].let { c ->   // the queen
            for (k in 0..3) egg(c[0] - (54f + k * 9f) * u, c[1] + (17f - (k % 2) * 6f) * u, 0.85f)
            resident(c[0] - 4f * u, c[1] + 4f * u, 72f * u, 84f); resident(c[0] + 62f * u, c[1] + 7f * u, 30f * u, -80f)
        }
        rooms[0].let { c -> for (k in 0..5) drawOval(Color(0xFFD79A45), Offset(c[0] + (-24f + k * 8f) * u, c[1] + (9f - (k % 2) * 4f) * u), Size(7.5f * u, 5f * u)) }   // seeds
        rooms[2].let { c -> for (k in 0..3) egg(c[0] + (-14f + k * 9f) * u, c[1] + (12f - (k % 2) * 5f) * u, 0.75f) }

        // Mounds of loose earth
        for (ex in NEST_HOLES) {
            val hx = w * ex; val top = ground - 21f * u; val half = 62f * u
            val heap = androidx.compose.ui.graphics.Path().apply {
                moveTo(hx - half, ground + 3f * u); cubicTo(hx - half * 0.5f, ground, hx - half * 0.42f, top, hx, top)
                cubicTo(hx + half * 0.42f, top, hx + half * 0.5f, ground, hx + half, ground + 3f * u); quadraticTo(hx, ground + half * 0.2f, hx - half, ground + 3f * u); close()
            }
            drawPath(heap, vertical(top, ground + 8f * u, androidx.compose.ui.graphics.lerp(look.soilTop, look.lit, 0.38f), look.soilTop))
            repeat(40) {   // crumbs
                val t = rnd.nextFloat() * 2f - 1f; val r = (0.8f + rnd.nextFloat() * 1.5f) * u
                drawCircle((if (it % 3 == 0) look.lit else Color.Black).copy(alpha = 0.28f), r, Offset(hx + t * half * 0.85f, ground - (1f - kotlin.math.abs(t)) * 17f * u * rnd.nextFloat() + 1f * u))
            }
        }
        // Turf: dark at the root, blades catching the light at the tips
        val clear = { x: Float -> NEST_HOLES.none { kotlin.math.abs(x - it * w) < 44f * u } }
        var gx = -6f * u
        while (gx < w) {
            if (clear(gx + 7f * u)) {
                drawOval(Color.Black.copy(alpha = 0.30f), Offset(gx - 8f * u, ground - 3f * u), Size(30f * u, (9f + rnd.nextFloat() * 9f) * u))
                drawOval(look.turf, Offset(gx - 6f * u, ground - 6f * u), Size(26f * u, 10f * u))
            }
            gx += (8f + rnd.nextFloat() * 8f) * u
        }
        gx = 0f
        while (gx < w) {
            if (clear(gx)) {
                val tall = (6f + 8f * (0.5f + 0.5f * sinf(gx / (61f * u))) * (0.5f + 0.5f * sinf(gx / (23f * u) + 1f)) + rnd.nextFloat() * 8f) * u
                val bend = (rnd.nextFloat() - 0.42f) * 9f * u; val half = 1.15f * u; val tipY = ground - 2f * u - tall
                drawPath(androidx.compose.ui.graphics.Path().apply {
                    moveTo(gx - half, ground); quadraticTo(gx - half * 0.4f, ground - tall * 0.6f, gx + bend, tipY)
                    quadraticTo(gx + half * 1.6f, ground - tall * 0.5f, gx + half, ground); close()
                }, vertical(tipY, ground, if (rnd.nextFloat() < 0.4f) look.bladeHi else look.blade, look.turf))
            }
            gx += (1.6f + rnd.nextFloat() * 2.6f) * u
        }
        for (ex in NEST_HOLES) {
            drawOval(TunnelCol, Offset(w * ex - 13f * u, ground - 19f * u), Size(26f * u, 9f * u))
            drawRect(TunnelCol, Offset(w * ex - 9.5f * u, ground - 14f * u), Size(19f * u, 24f * u))
        }
        // Corners fall away into the dark
        drawRect(androidx.compose.ui.graphics.Brush.radialGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f), center = Offset(w / 2f, h * 0.44f), radius = w * 0.68f), Offset(0f, ground + 12f * u), Size(w, h))
    }
    b.grain(0, groundRow, 2)
}

/** Minimal's backdrop: black, with a breath of the cover's colour rising from below. */
private fun paintGlow(b: ImageBitmap, w: Float, h: Float, tint: Color) {
    b.paintIn(w, h) {
        drawRect(Color.Black, Offset.Zero, Size(w, h))
        drawRect(softGlow(tint.copy(alpha = 0.36f), Offset(w * 0.5f, h * 1.22f), w * 0.72f), Offset.Zero, Size(w, h))
    }
    b.grain(0, b.height, 1)
}

@Composable
private fun SaverContent(viewModel: MusicViewModel, style: ScreensaverStyle, albumArt: ImageBitmap?, look: NestLook, resting: Boolean) {
    when (style) {
        ScreensaverStyle.ANTCLOCK -> AntClockSaver(viewModel, albumArt, look)
        ScreensaverStyle.MINIMAL -> MinimalSaver(viewModel, albumArt, resting)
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
            song?.title.orEmpty(), color = Color.White.copy(alpha = dim), fontSize = size.sp, fontFamily = com.aashik.music.theme.AppFontFamily, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            song?.artist.orEmpty(), color = Color.White.copy(alpha = dim * 0.65f), fontSize = (size * 0.7f).sp, fontFamily = com.aashik.music.theme.AppFontFamily,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

// ─── Ant clock ──────────────────────────────────────────────────────────────
// One ant is drawn once into a sprite sheet (8 walking frames + 1 idle frame, tripod gait, wiggling antennae).
// Every ant on screen is that sprite, rotated to its heading: textured quads only, no per-frame geometry.
// Each digit is a smooth centre line; its ants stand along it in two lanes going opposite ways, like a real trail. Only the digit
// that changed scatters and re-forms; parked ants are perfectly still. New ants walk out of the nest, spare ones walk back in.
private const val GLYPH_W = 3f          // centre-line width of a digit, in cells (its height is 6)
private const val GLYPH_STEP = 4.5f     // from one digit to the next
private const val COLON_STEP = 1.65f

private fun glyphPath(ch: Char) = android.graphics.Path().apply {
    fun six() {
        moveTo(2.45f, 0f); cubicTo(1.1f, 1.3f, 0f, 2.75f, 0f, 4.25f); cubicTo(0f, 5.25f, 0.7f, 6f, 1.6f, 6f)
        cubicTo(2.5f, 6f, 3.2f, 5.25f, 3.2f, 4.25f); cubicTo(3.2f, 3.25f, 2.5f, 2.55f, 1.6f, 2.55f); cubicTo(0.75f, 2.55f, 0.02f, 3.2f, 0f, 4.2f)
    }
    val cw = android.graphics.Path.Direction.CW
    when (ch) {
        '0' -> addRoundRect(android.graphics.RectF(0f, 0f, 3.2f, 6f), 1.6f, 1.75f, cw)
        '1' -> { moveTo(0.55f, 1.2f); cubicTo(1.1f, 0.95f, 1.6f, 0.5f, 1.95f, 0f); lineTo(1.95f, 6f) }
        '2' -> { moveTo(0.1f, 1.6f); cubicTo(0.1f, 0.65f, 0.75f, 0f, 1.6f, 0f); cubicTo(2.5f, 0f, 3.1f, 0.65f, 3.1f, 1.55f); cubicTo(3.1f, 2.5f, 2.45f, 3.2f, 1.75f, 3.95f); lineTo(0f, 6f); lineTo(3.2f, 6f) }
        '3' -> { moveTo(0.15f, 1.25f); cubicTo(0.35f, 0.5f, 0.9f, 0f, 1.6f, 0f); cubicTo(2.45f, 0f, 3f, 0.6f, 3f, 1.4f); cubicTo(3f, 2.25f, 2.4f, 2.8f, 1.35f, 2.8f)
            cubicTo(2.5f, 2.8f, 3.2f, 3.4f, 3.2f, 4.35f); cubicTo(3.2f, 5.35f, 2.5f, 6f, 1.6f, 6f); cubicTo(0.8f, 6f, 0.2f, 5.5f, 0f, 4.7f) }
        '4' -> { moveTo(2.45f, 6f); lineTo(2.45f, 0f); lineTo(0f, 4.15f); lineTo(3.3f, 4.15f) }
        '5' -> { moveTo(2.95f, 0f); lineTo(0.6f, 0f); lineTo(0.3f, 2.75f); cubicTo(0.65f, 2.4f, 1.1f, 2.25f, 1.6f, 2.25f); cubicTo(2.6f, 2.25f, 3.2f, 3f, 3.2f, 4.05f)
            cubicTo(3.2f, 5.2f, 2.5f, 6f, 1.5f, 6f); cubicTo(0.8f, 6f, 0.25f, 5.6f, 0f, 4.95f) }
        '6' -> six()
        '7' -> { moveTo(0f, 0f); lineTo(3.2f, 0f); cubicTo(2.3f, 1.7f, 1.45f, 3.6f, 1.15f, 6f) }
        '8' -> { addOval(android.graphics.RectF(0.25f, 0f, 2.95f, 2.85f), cw); addOval(android.graphics.RectF(0f, 2.85f, 3.2f, 6f), cw) }
        '9' -> { six(); transform(android.graphics.Matrix().apply { setRotate(180f, 1.6f, 3f) }) }
        else -> { moveTo(0f, 1.6f); lineTo(0.01f, 1.6f); moveTo(0f, 4.4f); lineTo(0.01f, 4.4f) }
    }
    if (ch != ':') transform(android.graphics.Matrix().apply { setScale(GLYPH_W / 3.2f, 1f) })
}

/** A digit's centre line and where its ants stand, in cells. [per] is the density setting (1..3). */
private class Glyph(ch: Char, per: Int) {
    val path = glyphPath(ch)
    val n: Int; val x: FloatArray; val y: FloatArray; val dir: FloatArray
    /** The stretch of centre line each ant digs. */
    val piece: Array<android.graphics.Path>
    init {
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>(); val ds = ArrayList<Float>(); val ps = ArrayList<android.graphics.Path>()
        if (ch == ':') for (cy in floatArrayOf(1.6f, 4.4f)) for (k in 0 until per.coerceAtMost(2)) {
            val o = if (per == 1) 0f else if (k == 0) -0.19f else 0.19f
            xs += o; ys += cy; ds += if (k == 0) 0f else 3.1416f
            ps += android.graphics.Path().apply { moveTo(0f, cy); lineTo(0.01f, cy) }
        } else {
            val gap = when (per) { 1 -> 0.98f; 2 -> 0.62f; else -> 0.43f }; val lane = if (per == 1) 0f else 0.205f
            val m = android.graphics.PathMeasure(path, false); val at = FloatArray(2); val tan = FloatArray(2)
            do {
                val len = m.length; val count = Math.round(len / gap).coerceAtLeast(1); val step = len / count
                for (k in 0 until count) {
                    val d = (k + 0.5f) * step; m.getPosTan(d, at, tan)
                    val side = if (k % 2 == 0) 1f else -1f
                    val sx = at[0] - tan[1] * lane * side; val sy = at[1] + tan[0] * lane * side
                    if (xs.indices.any { (xs[it] - sx) * (xs[it] - sx) + (ys[it] - sy) * (ys[it] - sy) < 0.40f * 0.40f }) continue   // no pile-ups in sharp corners
                    xs += sx; ys += sy
                    ds += kotlin.math.atan2(tan[0], -tan[1]) + (if (side < 0f && per > 1) 3.1416f else 0f)
                    ps += android.graphics.Path().also { m.getSegment((d - step * 0.6f).coerceAtLeast(0f), (d + step * 0.6f).coerceAtMost(len), it, true) }
                }
            } while (m.nextContour())
        }
        n = xs.size; x = xs.toFloatArray(); y = ys.toFloatArray(); dir = ds.toFloatArray(); piece = ps.toTypedArray()
    }
    companion object {
        private val cache = HashMap<Int, Glyph>()
        fun of(ch: Char, per: Int): Glyph = cache.getOrPut(ch.code * 4 + per) { Glyph(ch, per) }
    }
}
private const val SPOTS_MAX = 64
private const val ANT_CAP = 260
private const val NEST_NHOLES = 2
private const val ANT_PER = 3         // how closely the ants follow each other (1..3)
private const val DIG_WIDTH = 0.98f   // width of the galleries dug for the digits, in cells
private const val ANT_LEN = 0.72f     // ant length in row pitches (no vertical overlap)
private const val FRAME = 64          // sprite frame size in px
private const val HEADINGS = 24      // pre-rotated headings in the sprite sheet
private const val FRAMES = 9          // 0..7 walking, 8 idle
private const val M_OFF = 0; private const val M_WALK = 1; private const val M_PARK = 2; private const val M_EXIT = 3; private const val M_HOLD = 4
private const val TWO_PI = 6.2831855f

private val AntOutline = Color(0xFF3A1708)
private val AntBodyCol = Color(0xFFC4672C)
private val AntThoraxCol = Color(0xFFD9813F)
private val AntShineCol = Color(0xFFFFD2A0)

private class AntPalette(val outline: Color, val body: Color, val thorax: Color, val shine: Color, val leg: Color, val bg: Color, val panel: Color)
private val DefaultAntPalette = AntPalette(AntOutline, AntBodyCol, AntThoraxCol, AntShineCol, Color(0xFF8E4A22), Color(0xFF22140B), Color(0xFF22140B))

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
    return AntPalette(c(0.75f, 0.24f), c(0.62f, 0.80f), c(0.52f, 0.90f), c(0.18f, 1f), c(0.55f, 0.58f), c(0.6f, 0.13f), c(0.6f, 0.13f))
}

/** The single ant design. Faces up (head at the top) inside a FRAME×FRAME cell; [f] picks the walking frame (8 = idle). */
private fun DrawScope.drawAntFrame(f: Int, pal: AntPalette, ox: Float = f * FRAME.toFloat()) {
    val AntLeg = pal.leg; val AntOutline = pal.outline; val AntBodyCol = pal.body; val AntThoraxCol = pal.thorax; val AntShineCol = pal.shine
    val k = FRAME / 64f
    val phase = if (f < 8) f / 8f else 0f
    fun p(x: Float, y: Float) = Offset(ox + x * k, y * k)
    val leg = AntLeg
    val lw = 2.5f * k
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
        drawLine(leg, base, elbow, 1.7f * k, StrokeCap.Round)
        drawLine(leg, elbow, tip, 1.7f * k, StrokeCap.Round)
    }
    // Body, each part over a slightly larger dark ellipse for the outline
    fun part(cx: Float, cy: Float, rx: Float, ry: Float, col: Color) {
        val mid = p(cx - rx * 0.25f, cy - ry * 0.2f)      // rounded by light, not by an outline
        drawOval(androidx.compose.ui.graphics.Brush.radialGradient(0f to androidx.compose.ui.graphics.lerp(col, AntShineCol, 0.55f), 0.45f to col, 1f to AntOutline, center = mid, radius = maxOf(rx, ry) * 1.25f * k),
            Offset(ox + (cx - rx) * k, (cy - ry) * k), Size(rx * 2f * k, ry * 2f * k))
    }
    part(32f, 45f, 7.4f, 12.5f, AntBodyCol)       // abdomen
    for (b in 0..2) drawLine(AntOutline.copy(alpha = 0.5f), p(32f - 5.6f + b * 0.5f, 43f + b * 4f), p(32f + 5.6f - b * 0.5f, 43f + b * 4f), 0.9f * k)   // segments
    drawOval(AntShineCol.copy(alpha = 0.75f), Offset(ox + 28.6f * k, 37f * k), Size(2.2f * k, 6f * k))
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
    val cellAt = IntArray(ANT_CAP)       // which spot of its digit an ant stands on
    val digPath = androidx.compose.ui.graphics.Path()    // every stretch dug so far, in layer pixels
    val digMatrix = android.graphics.Matrix(); val settled = IntArray(8)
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
    var rested = 0f         // seconds since it landed
    var spawnIn = 4f
    var sheet: ImageBitmap? = null
    var size = 0
}

private const val CLOUD_W = 190; private const val CLOUD_H = 74
private const val POSES = 6             // sit, sit (breathing / feelers moved), blink / feelers moved again, crouch, leap, land / glide
private const val POSE_CROUCH = 3; private const val POSE_LEAP = 4; private const val POSE_AIR = 5
private val FrogBack = Color(0xFF7E9A45); private val FrogSide = Color(0xFF57752F); private val FrogDeep = Color(0xFF33491F)
private val FrogBelly = Color(0xFFE6E2BC); private val FrogMark = Color(0xFF2C3A1B); private val FrogGold = Color(0xFFE0A93A)
private val HopLight = Color(0xFFB9C764); private val HopMid = Color(0xFF86A03E); private val HopDeep = Color(0xFF4E6628)
private val HopWing = Color(0xFFA08F56); private val HopShin = Color(0xFFA9824A); private val BugEye = Color(0xFF3A1E16)

private fun fall(top: Float, end: Float, a: Color, b: Color, c: Color) = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(a, b, c), top, end)

/** A tapering limb segment with rounded joints. */
private fun DrawScope.limb(x0: Float, y0: Float, r0: Float, x1: Float, y1: Float, r1: Float, c: Color) {
    val d = kotlin.math.hypot(x1 - x0, y1 - y0).coerceAtLeast(0.01f); val nx = -(y1 - y0) / d; val ny = (x1 - x0) / d
    drawPath(GPath().apply {
        moveTo(x0 + nx * r0, y0 + ny * r0); lineTo(x1 + nx * r1, y1 + ny * r1); lineTo(x1 - nx * r1, y1 - ny * r1); lineTo(x0 - nx * r0, y0 - ny * r0); close()
    }, c)
    drawCircle(c, r0, Offset(x0, y0)); drawCircle(c, r1, Offset(x1, y1))
}

/** Common frog in profile, facing right, in a 100-unit box with the ground at 97. */
private fun DrawScope.drawFrog(pose: Int) {
    val airborne = pose >= POSE_LEAP
    fun toes(x: Float, y: Float, dx: Float, dy: Float, c: Color) {   // three spread toes with round tips
        for (k in -1..1) { val ex = x + dx - k * dy * 0.45f; val ey = y + dy + k * dx * (if (airborne) 0.40f else 0.12f)
            drawLine(c, Offset(x, y), Offset(ex, ey), 2.2f, StrokeCap.Round); drawCircle(c, 1.7f, Offset(ex, ey)) }
    }
    fun head(x: Float, y: Float) {   // eye, ear, mouth; (x, y) is the centre of the eye
        drawPath(GPath().apply { moveTo(x + 5f, y + 3f); quadraticTo(x - 6f, y + 4f, x - 17f, y + 15f); quadraticTo(x - 6f, y + 14f, x + 2f, y + 8f); close() }, FrogMark.copy(alpha = 0.75f))
        drawCircle(FrogSide, 3.4f, Offset(x - 7.5f, y + 9.5f)); drawCircle(FrogMark, 3.4f, Offset(x - 7.5f, y + 9.5f), style = Stroke(0.9f))
        drawPath(GPath().apply { moveTo(x + 19.5f, y + 14.5f); quadraticTo(x + 8f, y + 17.5f, x - 7f, y + 18f) }, FrogMark, style = roundStroke(1.3f))
        drawCircle(FrogMark, 0.9f, Offset(x + 16f, y + 8f))
        drawCircle(FrogBack, 7.6f, Offset(x, y))
        if (pose == 2) drawPath(GPath().apply { moveTo(x - 5.5f, y + 1f); quadraticTo(x, y + 4.5f, x + 5.5f, y + 1f) }, FrogDeep, style = roundStroke(1.6f))
        else {
            drawCircle(FrogDeep, 5.9f, Offset(x + 0.6f, y + 0.4f)); drawCircle(FrogGold, 5.1f, Offset(x + 0.8f, y + 0.5f))
            drawOval(Color(0xFF0B0A07), Offset(x - 2.6f, y - 1.9f), Size(7f, 4.8f))
            drawCircle(Color.White.copy(alpha = 0.95f), 1.35f, Offset(x + 2.4f, y - 2f))
        }
    }
    fun spots(body: GPath, vararg at: Float) = withTransform({ clipPath(body) }) {
        for (k in at.indices step 3) drawOval(FrogMark.copy(alpha = 0.55f), Offset(at[k] - at[k + 2], at[k + 1] - at[k + 2] * 0.7f), Size(at[k + 2] * 2f, at[k + 2] * 1.4f))
    }
    if (!airborne) withTransform({ if (pose == POSE_CROUCH) { scale(1.05f, 0.84f, Offset(50f, 97f)) } }) {
        limb(74f, 74f, 4f, 80f, 86f, 2.8f, FrogDeep); limb(80f, 86f, 2.8f, 79f, 94f, 2.2f, FrogDeep); toes(79f, 95f, 8f, 0.8f, FrogDeep)   // far arm
        val puff = if (pose == 1) 3.5f else 0f
        val body = GPath().apply {
            moveTo(94f, 48f); cubicTo(91f, 41f, 84f, 37f, 77f, 35f); cubicTo(66f, 33f, 57f, 38f, 48f, 47f); cubicTo(36f, 55f, 22f, 65f, 12f, 82f)
            cubicTo(8f, 90f, 13f, 95f, 24f, 95f); lineTo(56f, 94f); cubicTo(68f, 91f, 76f, 82f, 79f + puff * 0.4f, 71f)
            cubicTo(82f + puff, 66f + puff, 90f + puff * 0.5f, 58f + puff, 94f, 52f); quadraticTo(95.5f, 50f, 94f, 48f); close()
        }
        drawPath(body, fall(34f, 95f, FrogBack, FrogSide, FrogDeep))
        withTransform({ clipPath(body) }) {
            drawPath(GPath().apply { moveTo(98f, 51f); quadraticTo(78f, 54f, 70f, 62f); cubicTo(64f, 74f, 54f, 84f, 40f, 97f); lineTo(98f, 97f); close() },
                androidx.compose.ui.graphics.Brush.radialGradient(listOf(FrogBelly, FrogBelly, FrogSide), Offset(90f, 60f), 48f))
        }
        spots(body, 50f, 52f, 4.5f, 38f, 60f, 5f, 26f, 71f, 4.5f, 47f, 64f, 3.4f, 60f, 43f, 3.2f)
        drawPath(GPath().apply { moveTo(68f, 40f); cubicTo(54f, 45f, 34f, 58f, 19f, 77f) }, HopLight.copy(alpha = 0.75f), style = roundStroke(1.9f))   // fold along the back
        head(76f, 36f)
        // Folded hind leg: long foot, shin, thigh over them
        limb(20f, 93f, 2.8f, 46f, 95f, 2.2f, FrogDeep); toes(46f, 95.2f, 12f, 0.6f, FrogDeep)
        limb(20f, 92f, 3.2f, 50f, 78f, 4.4f, FrogDeep)
        val thigh = GPath().apply { moveTo(13f, 87f); cubicTo(14f, 73f, 32f, 66f, 49f, 71f); cubicTo(57f, 74f, 55f, 81f, 48f, 82f); cubicTo(38f, 84f, 30f, 92f, 20f, 93f); cubicTo(15f, 93f, 12f, 91f, 13f, 87f); close() }
        drawPath(thigh, fall(67f, 93f, FrogBack, FrogSide, FrogDeep))
        withTransform({ clipPath(thigh) }) { for (k in 0..2) drawLine(FrogMark.copy(alpha = 0.6f), Offset(24f + k * 10f, 66f), Offset(29f + k * 9f, 80f - k * 2f), 3.2f, StrokeCap.Round) }
        // Near arm
        limb(66f, 71f, 5f, 61f, 83f, 3.6f, FrogSide); limb(61f, 83f, 3.5f, 66f, 94f, 2.4f, FrogSide); toes(66f, 95f, 9f, 0.8f, FrogSide)
    } else {
        val leap = pose == POSE_LEAP
        fun hind(dy: Float, c: Color, w: Float) = if (leap) {
            limb(40f, 57f + dy, 6f * w, 28f, 65f + dy, 3.7f * w, c); limb(28f, 65f + dy, 3.6f * w, 15f, 63f + dy, 2.3f * w, c); toes(15f, 63f + dy, -8f, 3f, c)
        } else {
            limb(39f, 58f + dy, 6f * w, 48f, 73f + dy, 3.6f * w, c); limb(48f, 73f + dy, 3.4f * w, 26f, 77f + dy, 2.4f * w, c); limb(26f, 76f + dy, 2.5f * w, 34f, 86f + dy, 1.9f * w, c); toes(34f, 86f + dy, 8f, 3f, c)
        }
        fun arm(dx: Float, c: Color) = if (leap) { limb(68f + dx, 62f, 4f, 60f + dx, 71f, 2.9f, c); limb(60f + dx, 71f, 2.7f, 51f + dx, 74f, 2f, c); toes(51f + dx, 74f, -5f, 2f, c) }
            else { limb(69f + dx, 62f, 4f, 78f + dx, 72f, 2.9f, c); limb(78f + dx, 72f, 2.7f, 84f + dx, 81f, 2f, c); toes(84f + dx, 81f, 4f, 5f, c) }
        hind(-5f, FrogDeep, 0.85f); arm(5f, FrogDeep)
        val body = GPath().apply {
            moveTo(96f, 52f); cubicTo(92f, 44f, 85f, 40f, 78f, 39f); cubicTo(64f, 37f, 46f, 43f, 32f, 53f); cubicTo(28f, 58f, 32f, 63f, 40f, 64f)
            cubicTo(54f, 71f, 70f, 70f, 80f, 65f); cubicTo(88f, 62f, 94f, 58f, 96f, 55f); quadraticTo(97f, 53.5f, 96f, 52f); close()
        }
        drawPath(body, fall(38f, 69f, FrogBack, FrogSide, FrogSide))
        withTransform({ clipPath(body) }) { drawPath(GPath().apply { moveTo(99f, 55f); cubicTo(80f, 59f, 60f, 63f, 36f, 62f); lineTo(36f, 75f); lineTo(99f, 75f); close() }, FrogBelly) }
        spots(body, 60f, 46f, 4f, 49f, 51f, 4.2f, 39f, 54f, 3.4f, 62f, 55f, 3f)
        drawPath(GPath().apply { moveTo(70f, 43f); quadraticTo(52f, 46f, 36f, 55f) }, HopLight.copy(alpha = 0.75f), style = roundStroke(1.8f))
        head(78f, 40f); hind(0f, FrogSide, 1f); arm(0f, FrogSide)
    }
}

/** Meadow grasshopper in profile, facing right, in the same box. */
private fun DrawScope.drawHopper(pose: Int) {
    val leap = pose == POSE_LEAP; val glide = pose == POSE_AIR; val airborne = leap || glide
    val lift = when { airborne -> -14f; pose == POSE_CROUCH -> 6f; else -> 0f }     // body height; feet stay on the ground
    fun thin(c: Color, w: Float, vararg q: Float) { for (k in 0 until q.size - 2 step 2) drawLine(c, Offset(q[k], q[k + 1]), Offset(q[k + 2], q[k + 3]), w, StrokeCap.Round) }
    fun frontLegs(dx: Float, c: Color) {
        if (airborne) { thin(c, 2f, 64f + dx, 76f + lift, 58f + dx, 84f + lift, 50f + dx, 86f + lift); thin(c, 2f, 73f + dx, 75f + lift, 79f + dx, 82f + lift, 74f + dx, 88f + lift) }
        else { thin(c, 2.1f, 63f + dx, 75f + lift, 56f + dx, 82f + lift * 0.6f, 58f + dx, 96f, 62f + dx, 96.5f); thin(c, 2.1f, 73f + dx, 74f + lift, 81f + dx, 82f + lift * 0.6f, 80f + dx, 96f, 84f + dx, 96.5f) }
    }
    fun hindLeg(dx: Float, body: Color, shin: Color, near: Boolean) {
        val hx = 55f + dx; val hy = 73f + lift
        val kx: Float; val ky: Float; val fx: Float; val fy: Float
        if (leap) { kx = 28f + dx; ky = 76f + lift; fx = 3f; fy = 88f + lift }
        else if (glide) { kx = 30f + dx; ky = 80f + lift; fx = 12f + dx; fy = 72f + lift }
        else { kx = 27f + dx; ky = 45f + lift * 1.6f; fx = 21f + dx; fy = 95.5f }
        thin(shin, 2.2f, kx, ky, fx, fy); if (!airborne) thin(shin, 2f, fx, fy, fx + 7f, 96.5f)
        if (near) for (k in 2..5) { val t = k / 6f; val x = kx + (fx - kx) * t; val y = ky + (fy - ky) * t; drawLine(shin, Offset(x, y), Offset(x - 2.4f, y + 1.6f), 0.8f) }   // spines
        val d = kotlin.math.hypot(kx - hx, ky - hy); val ux = (kx - hx) / d; val uy = (ky - hy) / d
        fun at(t: Float, o: Float) = Offset(hx + (kx - hx) * t - uy * o, hy + (ky - hy) * t + ux * o)
        val femur = GPath().apply {   // thick by the hip, slim at the knee
            val a = at(0f, 2.5f); moveTo(a.x, a.y)
            val b = at(0.12f, 7.5f); val c = at(0.5f, 6f); val e = at(1f, 1.7f); cubicTo(b.x, b.y, c.x, c.y, e.x, e.y)
            val g = at(1f, -1.7f); lineTo(g.x, g.y); val m = at(0.5f, -5f); val n = at(0.12f, -6.5f); val o = at(0f, -2.5f); cubicTo(m.x, m.y, n.x, n.y, o.x, o.y); close()
        }
        drawPath(femur, body)
        if (near) {
            withTransform({ clipPath(femur) }) {
                for (k in 1..6) { val t = 0.08f + k * 0.12f; val m = at(t, 0.3f); val p1 = at(t + 0.09f, 7f); val p2 = at(t + 0.09f, -7f)   // herringbone
                    drawLine(HopDeep.copy(alpha = 0.6f), m, p1, 1f); drawLine(HopDeep.copy(alpha = 0.6f), m, p2, 1f) }
                drawLine(HopLight, at(0.05f, 3.6f), at(0.95f, 1.2f), 1.5f, StrokeCap.Round)
            }
            drawCircle(HopShin, 2.6f, Offset(kx, ky))
        }
    }
    hindLeg(5f, HopDeep, HopDeep, near = false); frontLegs(4f, HopDeep)
    withTransform({ translate(0f, lift) }) {
        if (glide) {   // hind wing spread like a fan
            val fan = GPath().apply { moveTo(62f, 60f); cubicTo(56f, 34f, 40f, 18f, 22f, 17f); cubicTo(10f, 24f, 6f, 40f, 10f, 56f); quadraticTo(34f, 62f, 62f, 60f); close() }
            drawPath(fan, androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFF2D9A0).copy(alpha = 0.85f), Color(0xFFE59A6A).copy(alpha = 0.6f), Color(0xFF5A3A2E).copy(alpha = 0.55f)), Offset(62f, 60f), 62f))
            for (e in arrayOf(Offset(24f, 18f), Offset(14f, 26f), Offset(8f, 36f), Offset(8f, 47f), Offset(12f, 56f))) drawLine(Color(0xFF5A3A2E).copy(alpha = 0.5f), Offset(62f, 60f), e, 0.8f)
        }
        val abdomen = GPath().apply { moveTo(62f, 60f); cubicTo(44f, 60f, 26f, 64f, 13f, 71f); quadraticTo(10f, 74f, 14f, 76f); cubicTo(30f, 80f, 48f, 81f, 64f, 78f); close() }
        drawPath(abdomen, fall(60f, 81f, HopMid, HopLight, HopMid))
        withTransform({ clipPath(abdomen) }) { for (k in 0..6) drawLine(HopDeep.copy(alpha = 0.55f), Offset(19f + k * 6f, 60f), Offset(17f + k * 6f, 82f), 1f) }
        val wing = GPath().apply { moveTo(66f, 57f); cubicTo(44f, 54f, 22f, 60f, 5f, 69f); quadraticTo(4f, 72f, 9f, 72.5f); cubicTo(30f, 73f, 52f, 72f, 66f, 67f); close() }
        withTransform({ if (glide) rotate(24f, Offset(64f, 60f)) }) {
            drawPath(wing, fall(55f, 73f, HopLight, HopWing, HopDeep))
            drawPath(GPath().apply { moveTo(64f, 61f); cubicTo(44f, 60f, 26f, 64f, 9f, 70.5f) }, HopDeep.copy(alpha = 0.6f), style = roundStroke(0.9f))
            for (k in 0..4) drawOval(HopDeep.copy(alpha = 0.4f), Offset(20f + k * 8f, 65.5f - k * 0.8f), Size(3.4f, 2f))
        }
        // Head: slanted face, big eye, jaw
        val face = GPath().apply { moveTo(75f, 56f); cubicTo(79f, 51f, 88f, 51f, 91f, 56f); cubicTo(92f, 63f, 88f, 73f, 82f, 77f); cubicTo(78f, 78f, 75f, 74f, 74f, 68f); close() }
        drawPath(face, fall(52f, 78f, HopLight, HopMid, HopMid))
        drawPath(GPath().apply { moveTo(86f, 65f); quadraticTo(84f, 71f, 80f, 75f) }, HopDeep.copy(alpha = 0.6f), style = roundStroke(1f))
        // Saddle behind the head
        val saddle = GPath().apply { moveTo(55f, 57f); cubicTo(62f, 53f, 71f, 52f, 78f, 54f); quadraticTo(80f, 64f, 77f, 74f); cubicTo(70f, 77f, 63f, 75f, 60f, 70f); quadraticTo(59f, 63f, 55f, 57f); close() }
        drawPath(saddle, fall(53f, 76f, HopLight, HopMid, HopDeep))
        drawPath(GPath().apply { moveTo(59f, 60f); quadraticTo(68f, 57f, 77f, 59f) }, HopLight, style = roundStroke(1.3f))
        drawOval(BugEye, Offset(82f, 53.5f), Size(6.6f, 8.6f)); drawCircle(Color.White.copy(alpha = 0.9f), 1.1f, Offset(86f, 56f))
        val sway = when (pose) { 1 -> 4f; 2 -> -4f; else -> 0f }
        for (k in 0..1) drawPath(GPath().apply {
            moveTo(88f, 53.5f)
            if (airborne) quadraticTo(84f, 40f - k * 4f, 68f - k * 8f, 34f + k * 5f) else quadraticTo(91f + k * 2f, 40f, 97f - k * 9f + sway * 0.5f, 27f + k * 2f + sway * 0.4f)
        }, HopDeep, style = roundStroke(1.2f))
    }
    frontLegs(0f, HopMid); hindLeg(0f, HopMid, HopShin, near = true)
}

/** Every pose facing right, frogs in the first row; the light of [look] is baked in. */
private fun buildCritterSheet(s: Int, look: NestLook): ImageBitmap {
    val b = ImageBitmap(s * POSES, s * 2)
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(b), Size(b.width.toFloat(), b.height.toFloat())
    ) {
        for (row in 0..1) for (c in 0 until POSES) withTransform({
            translate(c * s.toFloat(), row * s.toFloat()); clipRect(0f, 0f, s.toFloat(), s.toFloat()); scale(s / 100f, s / 100f, Offset.Zero)
        }) { if (row == 0) drawFrog(c) else drawHopper(c) }
        val shade = when { look.night -> Color(0xFF0A1424).copy(alpha = 0.52f); look === NestDusk -> Color(0xFF34182C).copy(alpha = 0.34f); look === NestDawn -> Color(0xFF3A2A3A).copy(alpha = 0.2f); else -> Color.Transparent }
        drawRect(shade, blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop)
    }
    return b
}

/**
 * Sky layer: clouds drifting across (fading out and back in, so they sometimes hide) over a light, endless drizzle.
 * ~20 thin streaks plus 5 clouds, stepped at 30 fps, only over the sky band, on its own layer so nothing else is redrawn.
 */
@Composable
private fun NestSky(look: NestLook, low: LowPower, settled: () -> Boolean, modifier: Modifier = Modifier) {
    val n = 20; val nc = 5
    val xs = remember { FloatArray(n) }; val ys = remember { FloatArray(n) }
    val vs = remember { FloatArray(n) }; val ls = remember { FloatArray(n) }
    val cx = remember { FloatArray(nc) }; val cyf = remember { FloatArray(nc) }; val csc = remember { FloatArray(nc) }
    val cv = remember { FloatArray(nc) }; val cph = remember { FloatArray(nc) }; val cper = remember { FloatArray(nc) }
    val critter = remember { Critter() }
    val sprPx = with(androidx.compose.ui.platform.LocalDensity.current) { 38.dp.toPx() }.toInt().coerceAtLeast(16)
    LaunchedEffect(sprPx, look) {
        critter.sheet = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { buildCritterSheet(sprPx, look) }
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
            for (i in 0 until nc) { cx[i] += cv[i] * dt; if (cx[i] > w + CLOUD_W) cx[i] = -CLOUD_W.toFloat() }
            // Critter: waits a while, then hops across the grass from one side to the other
            val cr = critter; val sz = cr.size
            if (sz > 0) {
                if (cr.kind == 0) {
                    cr.spawnIn -= dt
                    if (cr.spawnIn <= 0f) { cr.kind = 1 + rnd.nextInt(2); cr.dir = if (rnd.nextBoolean()) 1 else -1; cr.px = if (cr.dir > 0) -sz.toFloat() else w + sz; cr.air = -1f; cr.pause = 0.2f; cr.rested = 1f }
                } else {
                    val dur = if (cr.kind == 1) 0.55f else 0.4f
                    if (cr.air >= 0f) {
                        cr.air += dt; cr.rested = 0f
                        cr.px += cr.dir * (if (cr.kind == 1) 1.9f else 1.5f) * sz * dt / dur
                        if (cr.air >= dur) { cr.air = -1f; cr.pause = if (rnd.nextFloat() < 0.3f) 2f + rnd.nextFloat() * 2f else 0.5f + rnd.nextFloat() * 0.9f }
                    } else { cr.rested += dt; cr.pause -= dt; if (cr.pause <= 0f) cr.air = 0f }
                    if ((cr.dir > 0 && cr.px > w + sz) || (cr.dir < 0 && cr.px < -sz)) { cr.kind = 0; cr.spawnIn = 5f + rnd.nextFloat() * 10f }
                }
            }
            tick.intValue++
        }
    }
    val lines = remember { FloatArray(n * 4) }
    val paint = remember { android.graphics.Paint().apply { strokeWidth = 1.2f; strokeCap = android.graphics.Paint.Cap.ROUND; isAntiAlias = false } }
    // One soft cloud sprite (baked off the main thread); each cloud is a single scaled blit with its fade as alpha
    var cloud by remember { androidx.compose.runtime.mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(look) {
        cloud = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val b = ImageBitmap(CLOUD_W, CLOUD_H)
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
                androidx.compose.ui.graphics.Canvas(b), Size(CLOUD_W.toFloat(), CLOUD_H.toFloat())
            ) {
                // Many overlapping puffs, fading out at the edges, flattened underneath
                val r = kotlin.random.Random(4)
                for (k in 0 until 26) {
                    val t = r.nextFloat() * 2f - 1f; val rad = (15f + 19f * (1f - t * t)) * (0.7f + r.nextFloat() * 0.5f)
                    val at = Offset(CLOUD_W * (0.5f + t * 0.36f), CLOUD_H * 0.66f - rad * 0.5f * r.nextFloat())
                    drawCircle(softGlow(look.cloud.copy(alpha = 0.34f), at, rad), rad, at)
                }
            }
            b
        }
    }
    Canvas(modifier.fillMaxWidth().fillMaxHeight(NEST_SURFACE).graphicsLayer().onSizePx { ww, hh -> w = ww; h = hh }) {
        tick.intValue
        for (i in 0 until nc) {   // visible part of a slow sine: each cloud fades out and back in as it drifts
            val a = (kotlin.math.sin(TWO_PI * (clockS / cper[i] + cph[i])) * 1.4f + 0.35f).coerceIn(0f, 1f) * 0.9f
            if (a < 0.02f) continue
            val cl = cloud ?: continue
            val x = cx[i]; val y = h * cyf[i]; val k = csc[i]
            drawImage(cl, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(CLOUD_W, CLOUD_H),
                androidx.compose.ui.unit.IntOffset((x - CLOUD_W / 2f * k).toInt(), (y - CLOUD_H * 0.55f * k).toInt()),
                androidx.compose.ui.unit.IntSize((CLOUD_W * k).toInt(), (CLOUD_H * k).toInt()), alpha = a)
        }
        critter.sheet?.let { sh ->
            val cr = critter; val sz = cr.size
            if (cr.kind != 0) {
                val dur = if (cr.kind == 1) 0.55f else 0.4f
                val k = if (cr.air >= 0f) (cr.air / dur).coerceIn(0f, 1f) else 0f
                val flying = cr.air >= 0f; val frog = cr.kind == 1
                val high = minOf(sz * (if (frog) 0.62f else 0.8f), h - sz * 0.95f).coerceAtLeast(0f)      // never above the screen
                val lift = 4f * k * (1f - k) * high
                val pose = when {
                    flying -> if (k < 0.55f) POSE_LEAP else POSE_AIR
                    cr.pause < 0.13f || cr.rested < 0.11f -> POSE_CROUCH                                  // gathers itself, and gives on landing
                    frog && clockS % 2.7f < 0.13f -> 2
                    else -> (clockS * (if (frog) 2.2f else 1.6f)).toInt() % (if (frog) 2 else 3)
                }
                val sw = sz * (0.62f - 0.25f * lift / sz)
                drawOval(Color.Black.copy(alpha = 0.30f * (1f - 0.7f * lift / sz)), Offset(cr.px - sw / 2f, h - sz * 0.06f), Size(sw, sz * 0.09f))
                val sizeI = androidx.compose.ui.unit.IntSize(sz, sz); val mid = Offset(sz / 2f, sz * 0.6f)
                withTransform({
                    translate(cr.px - sz / 2f, h - sz * 0.97f - lift)
                    if (cr.dir < 0) scale(-1f, 1f, Offset(sz / 2f, 0f))
                    if (flying) rotate((if (frog) 30f else 24f) * (2f * k - 1f), mid)                      // nose follows the arc
                }) {
                    drawImage(sh, androidx.compose.ui.unit.IntOffset(pose * sz, if (frog) 0 else sz), sizeI, androidx.compose.ui.unit.IntOffset.Zero, sizeI,
                        filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
                }
            }
        }
        // All streaks in one native call with a reused paint
        var m = 0
        for (i in 0 until n) {
            val y0 = ys[i]; val y1 = minOf(y0 + ls[i], h)
            if (y1 > y0) { lines[m++] = xs[i]; lines[m++] = y0; lines[m++] = xs[i] - (y1 - y0) * 0.1f; lines[m++] = y1 }
        }
        paint.color = look.drizzle.toArgb()
        drawContext.canvas.nativeCanvas.drawLines(lines, 0, m, paint)
    }
}

@Composable
private fun AntClockSaver(viewModel: MusicViewModel, albumArt: ImageBitmap?, look: NestLook) {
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
    /** Galleries behind the settled ants: each opens its own stretch of the centre line, so the digits look dug. */
    fun digGalleries() {
        val c = col
        val all = c.digPath.asAndroidPath(); all.rewind(); c.settled.fill(0)
        for (i in 0 until ANT_CAP) if (c.mode[i] == M_PARK && c.slot[i] in 0..7) c.settled[c.slot[i]]++
        fun place(sl: Int) = c.digMatrix.apply { setScale(c.cell, c.cell); postTranslate(c.w / 2f + c.slotX[sl] * c.cell, c.cy - 3f * c.cell - c.layerTop) }
        for (sl in 0 until minOf(8, c.chars.size)) {
            val g = Glyph.of(c.chars[sl], c.per)
            if (c.settled[sl] >= g.n) { all.addPath(g.path, place(sl)); c.settled[sl] = -1 }   // complete: the whole line, seamless
        }
        for (i in 0 until ANT_CAP) {
            val sl = c.slot[i]
            if (c.mode[i] != M_PARK || sl !in 0..7 || sl >= c.chars.size || c.settled[sl] < 0) continue
            Glyph.of(c.chars[sl], c.per).piece.getOrNull(c.cellAt[i])?.let { all.addPath(it, place(sl)) }
        }
    }
    fun layout(text: String) {
        val c = col
        c.chars = text.toCharArray()
        c.slotX = FloatArray(c.chars.size)
        var cursor = 0f
        for ((i, ch) in c.chars.withIndex()) { c.slotX[i] = cursor; cursor += if (ch == ':') COLON_STEP else GLYPH_STEP }
        val total = cursor - (GLYPH_STEP - GLYPH_W)
        c.cell = minOf(c.w * 0.94f / (total + 1f), c.blockH / 8f)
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
    val restBuf = remember { FloatArray(SPOTS_MAX) }
    fun cellsOf(slotIdx: Int, out: FloatArray): Int {
        val c = col
        val g = Glyph.of(c.chars[slotIdx], c.per)
        val n = minOf(g.n, SPOTS_MAX)
        for (k in 0 until n) {   // a touch of disorder, or it looks printed
            out[k * 2] = c.w / 2f + (c.slotX[slotIdx] + g.x[k] + (rnd.nextFloat() - 0.5f) * 0.07f) * c.cell
            out[k * 2 + 1] = c.cy + (g.y[k] - 3f + (rnd.nextFloat() - 0.5f) * 0.07f) * c.cell
            restBuf[k] = g.dir[k] + (rnd.nextFloat() - 0.5f) * 0.35f
        }
        return n
    }
    val buf = remember { FloatArray(2 * SPOTS_MAX) }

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
                c.rest[a] = restBuf[cellIdx]; c.slot[a] = s; c.cellAt[a] = cellIdx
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
        val x0 = c.w / 2f + (c.slotX[s] - (if (narrow) 1.1f else 0.6f)) * c.cell
        val bw = (if (narrow) 2.2f else GLYPH_W + 1.2f) * c.cell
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
                        carve(c.digPath, c.cell * DIG_WIDTH, look.lit, if (look.night) 0.42f else 0.62f)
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
        NestSky(look, low, { col.idle }, Modifier.align(Alignment.TopStart))   // never switched off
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
/** Large clock, date and the song on black with a breath of the cover's colour. Settles to a dimmer level when left alone. */
@Composable
private fun MinimalSaver(viewModel: MusicViewModel, albumArt: ImageBitmap?, resting: Boolean) {
    val (time, _) = rememberClock()
    val tint = remember(albumArt) { antPaletteFor(albumArt).thorax }
    val date = remember(time) { java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), Locale.getDefault()).format(Date()) }
    val level by androidx.compose.animation.core.animateFloatAsState(if (resting) 0.62f else 1f, tween(1600), label = "minimalLevel")
    // Moves a few dp every minute so nothing burns into the panel
    val minute = remember(time) { Calendar.getInstance().get(Calendar.MINUTE) }
    val driftX by androidx.compose.animation.core.animateFloatAsState(((minute * 7) % 13 - 6).toFloat(), tween(4000), label = "driftX")
    val driftY by androidx.compose.animation.core.animateFloatAsState(((minute * 5) % 9 - 4).toFloat(), tween(4000), label = "driftY")
    Column(
        Modifier.graphicsLayer { alpha = level; translationX = driftX.dp.toPx(); translationY = driftY.dp.toPx() + 14.dp.toPx() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(date, color = tint, fontSize = 18.sp, fontFamily = com.aashik.music.theme.AppFontFamily, fontWeight = FontWeight.Medium, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            time.substringBefore('|').forEachIndexed { i, ch ->
                androidx.compose.runtime.key(i) {
                    androidx.compose.animation.AnimatedContent(
                        ch,
                        transitionSpec = {
                            (androidx.compose.animation.fadeIn(tween(700, 150)) + androidx.compose.animation.slideInVertically(tween(850)) { it / 10 })
                                .togetherWith(androidx.compose.animation.fadeOut(tween(350)))
                        }, label = "digit"
                    ) { c ->
                        Text(c.toString(), color = Color.White.copy(alpha = 0.94f), fontSize = 150.sp, lineHeight = 168.sp, letterSpacing = (-7).sp, fontFamily = com.aashik.music.theme.AppFontFamily, 
                            fontWeight = FontWeight.Normal, style = if (c == ':') MinimalColon else MinimalDigits, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        Spacer(Modifier.size(6.dp))
        MinimalSong(viewModel, albumArt, tint)
    }
}

private val MinimalDigits = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum, case")
private val MinimalColon = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "case")
private val MinimalArtShape = RoundedCornerShape(9.dp)

@Composable
private fun MinimalSong(viewModel: MusicViewModel, albumArt: ImageBitmap?, tint: Color) {
    val song by viewModel.currentSong.collectAsState()
    val s = song ?: return
    Row(Modifier.widthIn(max = 420.dp), verticalAlignment = Alignment.CenterVertically) {
        val px = with(androidx.compose.ui.platform.LocalDensity.current) { 52.dp.roundToPx() }
        val cover = remember(albumArt, px) {   // halved step by step: one big reduction leaves jagged edges
            runCatching {
                var b = albumArt?.asAndroidBitmap() ?: return@runCatching null
                while (minOf(b.width, b.height) >= px * 2) b = android.graphics.Bitmap.createScaledBitmap(b, b.width / 2, b.height / 2, true)
                b.asImageBitmap()
            }.getOrDefault(albumArt)
        }
        if (cover != null) {
            Image(cover, null, Modifier.size(52.dp).clip(MinimalArtShape), contentScale = ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f, fill = false).width(androidx.compose.foundation.layout.IntrinsicSize.Max).widthIn(min = 190.dp)) {
            Text(s.title, color = Color.White.copy(alpha = 0.9f), fontSize = 17.sp, lineHeight = 23.sp, fontFamily = com.aashik.music.theme.AppFontFamily, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.artist, color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp, lineHeight = 18.sp, fontFamily = com.aashik.music.theme.AppFontFamily, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.size(7.dp))
            MinimalProgress(viewModel, tint)
        }
    }
}

/** Leaf: hairline progress in 200 steps, so it redraws about once a second at most, not on every position tick. */
@Composable
private fun MinimalProgress(viewModel: MusicViewModel, tint: Color) {
    val pos = viewModel.positionFlow.collectAsState()
    val dur = viewModel.durationFlow.collectAsState()
    val step by remember { androidx.compose.runtime.derivedStateOf { if (dur.value > 1L) (pos.value * 200 / dur.value).toInt().coerceIn(0, 200) else 0 } }
    Canvas(Modifier.fillMaxWidth().size(2.dp)) {
        val y = size.height / 2f; val r = size.height
        val x0 = r / 2f; val len = size.width - r   // round caps stay inside the text's edges
        drawLine(Color.White.copy(alpha = 0.14f), Offset(x0, y), Offset(x0 + len, y), r, StrokeCap.Round)
        if (step > 0) drawLine(tint, Offset(x0, y), Offset(x0 + len * step / 200f, y), r, StrokeCap.Round)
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
        val look = rememberNestLook()
        androidx.compose.animation.AnimatedContent(
            targetState = index,
            transitionSpec = {
                (androidx.compose.animation.slideInHorizontally(tween(260)) { it * direction / 3 } + androidx.compose.animation.fadeIn(tween(260)))
                    .togetherWith(androidx.compose.animation.slideOutHorizontally(tween(260)) { -it * direction / 3 } + androidx.compose.animation.fadeOut(tween(200)))
            },
            modifier = Modifier.fillMaxSize(),
            label = "saverPicker"
        ) { i ->
            val backdrop = if (styles[i] == ScreensaverStyle.ANTCLOCK) Modifier.painted(look) { b, w, h -> paintNest(b, w, h, look) }
                else Modifier.painted(tint) { b, w, h -> paintGlow(b, w, h, tint) }.padding(bottom = SAVER_BOTTOM)
            Box(Modifier.fillMaxSize().then(backdrop), contentAlignment = Alignment.Center) {
                SaverContent(viewModel, styles[i], albumArt, look, dim)
            }
        }
        // Close: a small overlay in the top-right corner
        Box(
            Modifier.align(Alignment.TopEnd).padding(20.dp).size(52.dp)
                .graphicsLayer { alpha = overlayAlpha }
                .background(if (styles[index] == ScreensaverStyle.ANTCLOCK) Color.Black.copy(alpha = 0.42f) else tint.copy(alpha = 0.16f), androidx.compose.foundation.shape.CircleShape)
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
                val wide by androidx.compose.animation.core.animateDpAsState(if (i == index) 20.dp else 6.dp, tween(260), label = "dot")
                Box(Modifier.size(wide, 6.dp).background(if (i == index) tint.copy(alpha = 0.95f) else tint.copy(alpha = 0.28f), androidx.compose.foundation.shape.CircleShape))
            }
        }
    }
}

