package com.aashik.music.ui.mobile.glass

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.shapes.Capsule
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

// Pre-allocated static shapes to prevent GC allocations on low-spec automotive hardware
private val LiquidCapsuleShape = Capsule()

/** Opaque button fill: [tint] and [surfaceColor] are mixed over the raised panel; pressing deepens the tint. */
private fun buttonFill(tint: Color, surfaceColor: Color, isActive: Boolean, progress: Float): Color {
    var fill = MobileTheme.raised
    if (isActive) fill = MobileTheme.accent.copy(alpha = 0.22f).compositeOver(fill)
    if (tint.isSpecified) fill = tint.copy(alpha = lerp(0.45f, 0.75f, progress)).compositeOver(fill)
    return if (surfaceColor.isSpecified) {
        surfaceColor.copy(alpha = surfaceColor.alpha * (1f - 0.25f * progress)).compositeOver(fill)
    } else {
        MobileTheme.text.copy(alpha = lerp(0.07f, 0.15f, progress)).compositeOver(fill)
    }
}

/** Solid capsule button that swells slightly and leans towards the finger while pressed. No borders. */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isInteractive: Boolean = true,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    enabled: Boolean = true,
    shape: Shape = LiquidCapsuleShape,
    content: @Composable RowScope.() -> Unit
) {
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope) }

    Row(
        modifier = modifier
            .solidSurface(
                shape = shape,
                layer = {
                    if (isInteractive) {
                        val width = size.width
                        val height = size.height

                        val progress = interactiveHighlight.pressProgress
                        val scale = lerp(1f, 1f + 4f.dp.toPx() / size.height, progress)

                        val maxOffset = size.minDimension
                        val initialDerivative = 0.05f
                        val offset = interactiveHighlight.offset
                        translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                        translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                        val maxDragScale = 4f.dp.toPx() / size.height
                        val offsetAngle = atan2(offset.y, offset.x)
                        scaleX =
                            scale +
                                    maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) *
                                    (width / height).fastCoerceAtMost(1f)
                        scaleY =
                            scale +
                                    maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) *
                                    (height / width).fastCoerceAtMost(1f)
                    }
                },
                color = { buttonFill(tint, surfaceColor, isActive = false, interactiveHighlight.pressProgress) }
            )
            .clickable(
                interactionSource = null,
                indication = if (isInteractive) null else LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .then(if (isInteractive) interactiveHighlight.gestureModifier else Modifier)
            .height(48f.dp)
            .padding(horizontal = 16f.dp),
        horizontalArrangement = Arrangement.spacedBy(8f.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** Accent-tinted primary button (e.g. Play, Scan Media). */
@Composable
fun LiquidPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    LiquidButton(
        onClick = onClick,
        modifier = modifier,
        tint = MobileTheme.accent,
        surfaceColor = MobileTheme.text.copy(alpha = 0.16f),
        enabled = enabled,
        content = content
    )
}

/** Solid round icon button with the same press springs as [LiquidButton]. No borders. */
@Composable
fun LiquidIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    isActive: Boolean = false,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope) }

    Box(
        modifier = modifier
            .size(size)
            .solidSurface(
                shape = CircleShape,
                layer = {
                    val progress = interactiveHighlight.pressProgress
                    val scale = lerp(1f, 1f + 3f.dp.toPx() / this.size.height, progress)
                    val maxOffset = this.size.minDimension * 0.4f
                    val offset = interactiveHighlight.offset
                    translationX = maxOffset * tanh(0.05f * offset.x / maxOffset)
                    translationY = maxOffset * tanh(0.05f * offset.y / maxOffset)
                    scaleX = scale
                    scaleY = scale
                },
                color = { buttonFill(tint, surfaceColor, isActive, interactiveHighlight.pressProgress) }
            )
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .then(interactiveHighlight.gestureModifier),
        contentAlignment = Alignment.Center,
        content = content
    )
}
