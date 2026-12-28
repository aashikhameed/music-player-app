package com.aashik.music.ui.mobile.glass

import android.graphics.Bitmap
import androidx.compose.animation.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Content colour for the Now Playing sheet, whose background is the song's own artwork: the sheet
 * records that background into [layer], a 5×5 thumbnail is averaged for luminance about three
 * times a second, and [contentColor] animates to dark text on bright covers and white on dark ones.
 */
@Stable
class AdaptiveLuminance internal constructor(
    val layer: GraphicsLayer,
    private val colorAnimation: androidx.compose.animation.core.Animatable<Color, androidx.compose.animation.core.AnimationVector4D>
) {
    val contentColor: Color get() = colorAnimation.value
}

private val DarkContent = Color(0xFF0F172A)
private val LightContent = Color.White

@Composable
fun rememberAdaptiveLuminance(
    /** Colour to start from before the first sample; defaults to the app theme. */
    startDark: Boolean = !MobileTheme.isDark
): AdaptiveLuminance {
    val layer = rememberGraphicsLayer()
    val initial = if (startDark) LightContent else DarkContent
    val colorAnimation = remember { Animatable(initial) }
    val adaptive = remember(layer) { AdaptiveLuminance(layer, colorAnimation) }

    LaunchedEffect(layer) {
        val buffer = IntArray(25)
        while (isActive) {
            delay(300)
            val luminance = runCatching {
                val image = layer.toImageBitmap()
                withContext(Dispatchers.Default) {
                    val thumb = Bitmap.createScaledBitmap(image.asAndroidBitmap(), 5, 5, false)
                        .copy(Bitmap.Config.ARGB_8888, false)
                    thumb.getPixels(buffer, 0, 5, 0, 0, 5, 5)
                    buffer.sumOf { argb ->
                        val r = (argb shr 16 and 0xFF) / 255.0
                        val g = (argb shr 8 and 0xFF) / 255.0
                        val b = (argb and 0xFF) / 255.0
                        0.2126 * r + 0.7152 * g + 0.0722 * b
                    } / buffer.size
                }
            }.getOrNull() ?: continue
            launch {
                colorAnimation.animateTo(if (luminance > 0.5) DarkContent else LightContent, tween(160))
            }
        }
    }
    return adaptive
}
