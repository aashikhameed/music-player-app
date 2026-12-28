package com.aashik.music.ui.mobile.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest

private val SliderCapsuleShape = Capsule()

/**
 * Flat seek/value slider: solid capsule track, solid fill and a solid knob that grows a little
 * while it is dragged. Tap anywhere on the track to jump there. No glass, border or shadow (AGENTS.md §7).
 */
@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    modifier: Modifier = Modifier,
    accentColor: Color = MobileTheme.accent,
    /** White on dark themes; on the light theme white would vanish into the page, so it takes the fill colour. */
    thumbColor: Color = if (MobileTheme.isDark) Color.White else accentColor,
    trackHeight: Dp = 6.dp,
    thumbWidth: Dp = 40.dp,
    thumbHeight: Dp = 24.dp,
    onValueChangeFinished: (() -> Unit)? = null,
    trackColorOverride: Color? = null,
    /** Fluid scrubber: no thumb at rest; it fades in and the track swells while seeking. */
    thumbOnlyWhileSeeking: Boolean = false,
    /**
     * D-pad / TV remote: fraction of the range one Left/Right press moves. Null keeps the slider
     * touch-only (not focusable). While focused the thumb stays enlarged as the focus cue.
     */
    keyStep: Float? = null
) {
    // Follow the app theme (Light / Dark / Album Art), not the system setting.
    val isLightTheme = !MobileTheme.isDark
    val trackColor = trackColorOverride
        ?: if (isLightTheme) Color(0xFF787878).copy(0.2f)
        else Color(0xFF787880).copy(0.36f)

    val viewConfiguration = LocalViewConfiguration.current
    val touchSlop = viewConfiguration.touchSlop
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    val dampedDragAnimation = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = value(),
            valueRange = valueRange,
            visibilityThreshold = visibilityThreshold,
            initialScale = 1f,
            pressedScale = 1.25f
        )
    }

    // The caller's value lambda changes whenever it recomposes; always read the latest one.
    val currentValue by rememberUpdatedState(value)
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { currentValue() }
            .collectLatest { v ->
                if (!dampedDragAnimation.isDragging && dampedDragAnimation.targetValue != v) {
                    dampedDragAnimation.updateValue(v)
                }
            }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(thumbHeight.coerceAtLeast(44.dp))
            .then(
                if (keyStep == null) Modifier else Modifier
                    .onFocusChanged {
                        if (it.isFocused) dampedDragAnimation.press()
                        else if (dampedDragAnimation.isDragging) dampedDragAnimation.release()
                    }
                    .onKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                        val dir = when (e.key) {
                            Key.DirectionRight -> 1f
                            Key.DirectionLeft -> -1f
                            else -> return@onKeyEvent false
                        }
                        val span = valueRange.endInclusive - valueRange.start
                        val current = dampedDragAnimation.targetValue
                        // RTL mirrors the track, so visual Right moves toward the start
                        val next = (current + (if (isLtr) dir else -dir) * keyStep * span).coerceIn(valueRange)
                        // At either end let the key fall through so focus can leave sideways
                        if (next == current) return@onKeyEvent false
                        dampedDragAnimation.updateValue(next)
                        currentOnValueChange(next)
                        currentOnValueChangeFinished?.invoke()
                        true
                    }
                    .focusable()
            )
            .pointerInput(isLtr, valueRange) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downX = down.position.x
                    val pointerId = down.id
                    var hasDragged = false
                    var currentX = downX
                    val rangeSpan = valueRange.endInclusive - valueRange.start
                    val currentTrackWidth = size.width.toFloat()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        currentX = change.position.x
                        if (!change.pressed) {
                            break
                        }

                        val dragDistance = kotlin.math.abs(currentX - downX)

                        if (!hasDragged && dragDistance > touchSlop) {
                            hasDragged = true
                            dampedDragAnimation.press()
                        }

                        if (hasDragged) {
                            change.consume()
                            val fraction = if (currentTrackWidth > 0f) (currentX / currentTrackWidth).coerceIn(0f, 1f) else 0f
                            val currentVal = if (isLtr) {
                                valueRange.start + fraction * rangeSpan
                            } else {
                                valueRange.endInclusive - fraction * rangeSpan
                            }
                            dampedDragAnimation.snapToValue(currentVal)
                            currentOnValueChange(currentVal)
                        }
                    }

                    if (hasDragged) {
                        val fraction = if (currentTrackWidth > 0f) (currentX / currentTrackWidth).coerceIn(0f, 1f) else 0f
                        val finalVal = if (isLtr) {
                            valueRange.start + fraction * rangeSpan
                        } else {
                            valueRange.endInclusive - fraction * rangeSpan
                        }
                        currentOnValueChange(finalVal)
                        dampedDragAnimation.release()
                        currentOnValueChangeFinished?.invoke() ?: currentOnValueChange(finalVal)
                    } else {
                        // Direct tap-to-seek anywhere along the track
                        val fraction = if (currentTrackWidth > 0f) (downX / currentTrackWidth).coerceIn(0f, 1f) else 0f
                        val targetVal = if (isLtr) {
                            valueRange.start + fraction * rangeSpan
                        } else {
                            valueRange.endInclusive - fraction * rangeSpan
                        }
                        currentOnValueChange(targetVal)
                        dampedDragAnimation.animateToValue(targetVal) {
                            currentOnValueChangeFinished?.invoke() ?: currentOnValueChange(targetVal)
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth

        // Visual Track Layer
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .graphicsLayer {
                    if (thumbOnlyWhileSeeking) {
                        val p = dampedDragAnimation.pressProgress
                        scaleY = 1f + 0.5f * p
                    }
                }
        ) {
            Box(
                Modifier
                    .clip(SliderCapsuleShape)
                    .background(trackColor)
                    .height(trackHeight)
                    .fillMaxWidth()
            )

            Box(
                Modifier
                    .clip(SliderCapsuleShape)
                    .background(accentColor)
                    .height(trackHeight)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val width = (constraints.maxWidth * dampedDragAnimation.progress).fastRoundToInt()
                        layout(width, placeable.height) {
                            placeable.place(0, 0)
                        }
                    }
            )
        }

        // Knob
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    translationX =
                        (-size.width / 2f + trackWidth * dampedDragAnimation.progress)
                            .fastCoerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f) * if (isLtr) 1f else -1f
                    if (thumbOnlyWhileSeeking) alpha = dampedDragAnimation.pressProgress
                    scaleX = dampedDragAnimation.scaleX
                    scaleY = dampedDragAnimation.scaleY
                }
                .background(thumbColor, SliderCapsuleShape)
                .size(thumbWidth, thumbHeight)
        )
    }
}

/**
 * Convenient overload for value/progress state.
 */
@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    accentColor: Color = MobileTheme.accent,
    trackHeight: Dp = 6.dp,
    thumbWidth: Dp = 36.dp,
    thumbHeight: Dp = 22.dp,
    onValueChangeFinished: (() -> Unit)? = null,
    keyStep: Float? = null
) {
    LiquidSlider(
        value = { value },
        onValueChange = onValueChange,
        valueRange = valueRange,
        visibilityThreshold = 0.001f,
        modifier = modifier,
        accentColor = accentColor,
        trackHeight = trackHeight,
        thumbWidth = thumbWidth,
        thumbHeight = thumbHeight,
        onValueChangeFinished = onValueChangeFinished,
        keyStep = keyStep
    )
}
