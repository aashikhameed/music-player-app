package com.aashik.music.ui.mobile.glass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp

/**
 * Opaque fill of cards, fields and buttons on the page: the theme panel lifted slightly towards the
 * text colour, so it stands out without a border or shadow. AGENTS.md §7: no glass, nothing translucent.
 */
internal val MobileTheme.raised: Color get() = lerp(panel, text, if (isDark) 0.07f else 0.05f)

/** Opaque fill of what floats over scrolling content (tab bar, mini player, toolbar); lifted further so it never merges with a [raised] card passing under it. */
internal val MobileTheme.floating: Color get() = lerp(panel, text, if (isDark) 0.14f else 0.12f)

/**
 * Solid [shape] filled with [color], for controls that move or scale while pressed. Colour and
 * [layer] are read in the draw/layer phase, so press animations never recompose. Things that
 * don't animate should use a plain `background(color, shape)`.
 */
internal fun Modifier.solidSurface(
    shape: Shape,
    layer: GraphicsLayerScope.() -> Unit,
    color: () -> Color
): Modifier = graphicsLayer {
    layer()
    this.shape = shape
    clip = true
}.drawBehind { drawRect(color()) }
