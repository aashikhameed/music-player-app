package com.aashik.music.ui.mobile.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.aashik.music.ui.designsystem.Icon
import com.aashik.music.ui.designsystem.Text
import com.kyant.shapes.Capsule
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private val TabCapsuleShape = Capsule()

val LocalLiquidBottomTabAlpha =
    staticCompositionLocalOf<(Int) -> Float> { { 1f } }

/** One tab: icon over label. Its alpha follows how far the pill is from it. */
@Composable
fun RowScope.LiquidBottomTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int = -1,
    content: @Composable ColumnScope.() -> Unit
) {
    val alphaProvider = LocalLiquidBottomTabAlpha.current
    Column(
        modifier
            .clip(TabCapsuleShape)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                if (index >= 0) {
                    alpha = alphaProvider(index)
                }
            },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

/**
 * Solid tab bar with a solid pill behind the current tab; the pill can be dragged across the tabs
 * and drops onto the nearest one. No glass, border or shadow (AGENTS.md §7).
 */
@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    accentColor: Color = MobileTheme.accent,
    containerColor: Color = MobileTheme.floating,
    content: @Composable RowScope.() -> Unit
) {
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount
        }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        // Used to detect the finger leaving the screen: the pill then drops onto the nearest tab.
        var indicatorCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        val windowInfo = LocalWindowInfo.current
        val edgeSlopPx = with(density) { 6.dp.toPx() }
        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat().coerceIn(0f, (tabsCount - 1).toFloat()),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 60f / 56f,
                onDragStarted = {},
                shouldRelease = { change ->
                    val coords = indicatorCoords
                    if (coords == null || !coords.isAttached) false
                    else {
                        val p = coords.localToWindow(change.position)
                        val w = windowInfo.containerSize.width
                        val h = windowInfo.containerSize.height
                        p.x <= edgeSlopPx || p.x >= w - edgeSlopPx || p.y <= edgeSlopPx || p.y >= h - edgeSlopPx
                    }
                },
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(
                            0f,
                            spring(1f, 300f, 0.5f)
                        )
                    }
                    currentOnTabSelected(targetIndex)
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }

        val targetIndex = selectedTabIndex()
        LaunchedEffect(targetIndex) {
            if (targetIndex in 0 until tabsCount && dampedDragAnimation.targetValue.fastRoundToInt() != targetIndex) {
                dampedDragAnimation.animateToValue(targetIndex.toFloat())
            }
        }

        val indicatorColor = lerp(containerColor, MobileTheme.text, 0.12f)

        Box(
            Modifier
                .graphicsLayer {
                    translationX = panelOffset
                    val scale = lerp(1f, 1f + 8f.dp.toPx() / size.width, dampedDragAnimation.pressProgress)
                    scaleX = scale
                    scaleY = scale
                }
                .background(containerColor, TabCapsuleShape)
                .height(64f.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.CenterStart
        ) {
            if (targetIndex in 0 until tabsCount) {
                // Solid pill behind the current tab
                Box(
                    Modifier
                        .padding(horizontal = 4f.dp)
                        .graphicsLayer {
                            translationX = indicatorX(size.width, dampedDragAnimation.value, tabWidth, isLtr)
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                        }
                        .background(indicatorColor, TabCapsuleShape)
                        .height(56f.dp)
                        .fillMaxWidth(1f / tabsCount)
                )
            }

            // Two copies of the tabs cross-fade under the pill as it moves: plain and accent-tinted.
            CompositionLocalProvider(
                LocalLiquidBottomTabAlpha provides { tabIndex: Int ->
                    if (targetIndex < 0) 1f
                    else (abs(dampedDragAnimation.value - tabIndex.toFloat()) / 0.5f).fastCoerceIn(0f, 1f)
                }
            ) {
                TabRow(Modifier, content)
            }

            if (targetIndex in 0 until tabsCount) {
                CompositionLocalProvider(
                    LocalLiquidBottomTabAlpha provides { tabIndex: Int ->
                        1f - (abs(dampedDragAnimation.value - tabIndex.toFloat()) / 0.5f).fastCoerceIn(0f, 1f)
                    }
                ) {
                    TabRow(
                        Modifier
                            .clearAndSetSemantics {}
                            .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                        content
                    )
                }

                // Drag handle on top of the pill
                Box(
                    Modifier
                        .padding(horizontal = 4f.dp)
                        .graphicsLayer {
                            translationX = indicatorX(size.width, dampedDragAnimation.value, tabWidth, isLtr)
                        }
                        .onGloballyPositioned { indicatorCoords = it }
                        .then(dampedDragAnimation.modifier)
                        .height(56f.dp)
                        .fillMaxWidth(1f / tabsCount)
                )
            }
        }
    }
}

private fun indicatorX(width: Float, value: Float, tabWidth: Float, isLtr: Boolean): Float =
    if (isLtr) value * tabWidth else width - (value + 1f) * tabWidth

@Composable
private fun TabRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .height(64f.dp)
            .fillMaxWidth()
            .padding(4f.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Mobile application bottom navigation bar wrapper for LiquidBottomTabs.
 */
@Composable
fun LiquidBottomBar(
    tabs: List<MobileNavTab>,
    selectedTab: MobileNavTab,
    onTabSelected: (MobileNavTab) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MobileTheme.accent
) {
    val selectedIndex = tabs.indexOf(selectedTab)

    LiquidBottomTabs(
        selectedTabIndex = { selectedIndex },
        onTabSelected = { index ->
            if (index in tabs.indices) {
                onTabSelected(tabs[index])
            }
        },
        tabsCount = tabs.size,
        modifier = modifier.fillMaxWidth(),
        accentColor = accentColor
    ) {
        tabs.forEachIndexed { index, tab ->
            LiquidBottomTab(
                index = index,
                onClick = {
                    if (index in tabs.indices) {
                        onTabSelected(tabs[index])
                    }
                }
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.title,
                    tint = MobileTheme.text,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = tab.title,
                    color = MobileTheme.text,
                    fontSize = 11.sp
                )
            }
        }
    }
}
