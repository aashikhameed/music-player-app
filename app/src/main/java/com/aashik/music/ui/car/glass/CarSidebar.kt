package com.aashik.music.ui.car.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aashik.music.ui.designsystem.Text
import com.aashik.music.ui.mobile.glass.MobileTheme
import com.aashik.music.utils.getCurrentTimeWithAmPm
import com.aashik.music.viewmodel.LibraryTab
import com.aashik.music.viewmodel.MusicViewModel
import kotlinx.coroutines.delay


/**
 * Solid sidebar (tablet reference, AGENTS.md §7: no glass on navigation).
 * Clock + shortcuts on top, primary library destinations, then Drive HUD / Equalizer / Settings.
 */
@Composable
internal fun CarSidebar(
    viewModel: MusicViewModel,
    selectedTab: LibraryTab,
    isSearchOpen: Boolean,
    onSelectTab: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSearch: () -> Unit = {}
) {
    val favoritePaths by viewModel.favoritePaths.collectAsState()
    val radioStations by viewModel.radioStations.collectAsState()
    // MORE is a portrait-only legacy tab; on the headunit it shows the full song list.
    val activeTab = if (selectedTab == LibraryTab.MORE) LibraryTab.ALL_SONGS else selectedTab

    val collapsed by viewModel.sidebarCollapsed.collectAsState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .background(MobileTheme.panel)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
    // Short viewports (high density, tall system bars) shrink the six 56 dp rows (toggle + 5 items)
    // down to 44 dp, so Settings keeps clear space below it instead of running into the bottom edge.
    val row = ((maxHeight - SidebarChrome) / 6).coerceIn(SidebarRowMin, CarDims.SidebarRowHeight)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = SidebarBottomGap)
    ) {
        // Header: clock at the top, then collapse / expand toggle below it
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (collapsed) 0.dp else 8.dp, bottom = 8.dp),
            horizontalAlignment = if (collapsed) Alignment.CenterHorizontally else Alignment.Start
        ) {
            CarClock(
                fontSize = if (collapsed) 15f else 22f,
                showAmPm = !collapsed,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            CarIconButton(
                if (collapsed) Icons.Rounded.Menu else Icons.Rounded.MenuOpen,
                if (collapsed) "Expand sidebar" else "Collapse sidebar",
                onClick = { viewModel.toggleSidebarCollapsed() },
                size = row,
                glyph = 24.dp,
                tint = MobileTheme.textSecondary
            )
        }
        Spacer(Modifier.height(8.dp))

        SidebarItem(Icons.Rounded.MusicNote, "Songs", collapsed, row, selected = activeTab == LibraryTab.ALL_SONGS) { onSelectTab(LibraryTab.ALL_SONGS) }
        SidebarItem(Icons.Rounded.Favorite, "Favorites", collapsed, row, count = favoritePaths.size, selected = activeTab == LibraryTab.FAVORITES) { onSelectTab(LibraryTab.FAVORITES) }
        SidebarItem(Icons.Rounded.Radio, "Radio & Genres", collapsed, row, count = radioStations.size, selected = activeTab == LibraryTab.RADIO) { onSelectTab(LibraryTab.RADIO) }

        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).height(0.5.dp).background(carHairline))
        Spacer(Modifier.height(4.dp))

        SidebarItem(Icons.Rounded.DirectionsCar, "Drive HUD", collapsed, row, selected = false) { viewModel.openDriveMode() }
        SidebarItem(Icons.Rounded.Settings, "Settings", collapsed, row, selected = false) { viewModel.openSettings() }
    }
    }
}

private val SidebarRowMin = 44.dp
private val SidebarBottomGap = 20.dp
// Everything in the sidebar that is not a row: paddings, clock line, spacers, divider
private val SidebarChrome = 120.dp

@Composable
private fun SidebarItem(
    icon: ImageVector,
    label: String,
    collapsed: Boolean,
    height: Dp,
    selected: Boolean,
    count: Int? = null,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    val isHighlighted = selected || isFocused
    val fill by animateColorAsState(
        when {
            selected -> carSelectedFill
            isFocused -> MobileTheme.accent.copy(alpha = 0.25f)
            else -> Color.Transparent
        },
        tween(220), label = "sideFill"
    )
    val tint = if (isHighlighted) MobileTheme.accent else MobileTheme.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CarSidebarItemShape) // also bounds the press ripple
            .background(fill)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (collapsed) 0.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start
    ) {
        CarGlyph(icon, label, tint, 24.dp)
        if (collapsed) return@Row
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 17.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (count != null && count > 0) {
            Text(text = "$count", color = if (selected) MobileTheme.accent else MobileTheme.textTertiary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Leaf 12-hour clock, refreshed every 15 s. */
@Composable
internal fun CarClock(
    modifier: Modifier = Modifier,
    fontSize: Float = 22f,
    showAmPm: Boolean = true
) {
    var now by remember { mutableStateOf(getCurrentTimeWithAmPm()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = getCurrentTimeWithAmPm()
            delay(15_000L)
        }
    }
    val palette = carPalette
    val digits = now.substringBefore(' ')
    val amPm = now.substringAfter(' ', "")
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = fontSize.sp, letterSpacing = (-0.3).sp)) { append(digits) }
                if (showAmPm && amPm.isNotEmpty()) {
                    append(" ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = (fontSize * 0.55f).sp, color = palette.textSecondary)) { append(amPm) }
                }
            },
            color = palette.text,
            maxLines = 1
        )
    }
}
