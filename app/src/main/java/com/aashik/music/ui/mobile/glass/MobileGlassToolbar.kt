package com.aashik.music.ui.mobile.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aashik.music.ui.designsystem.Icon
import com.aashik.music.ui.designsystem.Text
import com.kyant.shapes.Capsule

data class ToolbarAction(val icon: ImageVector, val contentDescription: String, val onClick: () -> Unit)

private val ActionCapsuleShape = Capsule()

/** Height of the toolbar row below the status bar; screens pad their content by this + the status bar. */
val MobileToolbarHeight = 60.dp

/**
 * Floating toolbar for detail screens (designScreen/mobile/Playlist.png, Album.png):
 * a round back button on the left, a capsule of actions on the right, and the
 * screen title fading in once the header has scrolled away. Sits inside the status-bar safe area.
 */
@Composable
fun MobileGlassToolbar(
    title: String,
    titleVisibility: () -> Float,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: List<ToolbarAction> = emptyList()
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(MobileToolbarHeight)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassCircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            size = 44.dp
        )

        Text(
            text = title,
            color = MobileTheme.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
                .graphicsLayer { alpha = titleVisibility() }
        )

        if (actions.isNotEmpty()) {
            GlassActionCapsule(actions = actions)
        } else {
            Spacer(Modifier.size(44.dp))
        }
    }
}

@Composable
private fun GlassActionCapsule(actions: List<ToolbarAction>) {
    Row(
        modifier = Modifier
            .height(44.dp)
            .background(MobileTheme.floating, ActionCapsuleShape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { action ->
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = action.onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.contentDescription,
                    tint = MobileTheme.text,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
