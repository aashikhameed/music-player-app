package com.aashik.music.ui.mobile.screens

import com.aashik.music.ui.mobile.glass.MobileTheme
import com.aashik.music.ui.mobile.glass.AppThemeMode

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aashik.music.ui.designsystem.Icon
import com.aashik.music.ui.designsystem.Text
import com.aashik.music.ui.mobile.glass.LiquidButton
import com.aashik.music.ui.mobile.glass.LiquidIconButton
import com.aashik.music.viewmodel.MusicViewModel

private val SettingsAccent: androidx.compose.ui.graphics.Color get() = MobileTheme.accent

/** Phone settings: theme, library and equalizer, then the sections shared with the headunit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MobileSettingsScreen(
    viewModel: MusicViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val songs by viewModel.songs.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 175.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ─── TOP BAR WITH BACK BUTTON & TITLE ─────────────────────────────────
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    LiquidIconButton(
                        onClick = onBack,
                        size = 38.dp,
                        surfaceColor = MobileTheme.text.copy(alpha = 0.12f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MobileTheme.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Settings",
                        color = MobileTheme.text,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                }
            }
        }

        // ─── AUDIO & THEME CARD ───────────────────────────────────────────────
        item {
            SettingsCardSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "APP PREFERENCES",
                        color = MobileTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )

                    // Theme Row (Light / Dark / Album Art)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Theme",
                            color = MobileTheme.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = when (themeMode) {
                                AppThemeMode.LIGHT -> "Light contrast"
                                AppThemeMode.DARK -> "Dark AMOLED"
                                AppThemeMode.ALBUM_ART -> "Follows album art colour"
                                AppThemeMode.AUTO -> "Light 06:00–18:00, dark at night"
                            },
                            color = MobileTheme.textSecondary,
                            fontSize = 11.sp
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple(AppThemeMode.LIGHT, Icons.Rounded.LightMode, Color(0xFFFFD54F)),
                                Triple(AppThemeMode.DARK, Icons.Rounded.DarkMode, Color(0xFF7986CB)),
                                Triple(AppThemeMode.ALBUM_ART, Icons.Rounded.Palette, Color(0xFFEC4899)),
                                Triple(AppThemeMode.AUTO, Icons.Rounded.Schedule, Color(0xFF4DB6AC))
                            ).forEach { (mode, icon, tone) ->
                                val selected = themeMode == mode
                                LiquidButton(
                                    onClick = { viewModel.setAppThemeMode(mode) },
                                    surfaceColor = if (selected) tone.copy(alpha = 0.25f) else MobileTheme.text.copy(alpha = 0.08f),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) tone else MobileTheme.text,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(mode.label, fontSize = 11.sp, color = MobileTheme.text)
                                }
                            }
                        }
                    }

                    // Rescan Library Button
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Music Library",
                                color = MobileTheme.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${songs.size} local tracks indexed",
                                color = MobileTheme.textSecondary,
                                fontSize = 11.sp
                            )
                        }

                        LiquidButton(
                            onClick = { viewModel.refetchSongs() },
                            surfaceColor = MobileTheme.text.copy(alpha = 0.10f),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = SettingsAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rescan", fontSize = 11.sp, color = SettingsAccent)
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(text = "Equalizer", color = MobileTheme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(text = "10-band audio DSP & sound enhancement", color = MobileTheme.textSecondary, fontSize = 11.sp)
                        }
                        LiquidButton(
                            onClick = { viewModel.openEqualizer() },
                            surfaceColor = MobileTheme.text.copy(alpha = 0.10f),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Open", fontSize = 11.sp, color = SettingsAccent)
                        }
                    }
                }
            }
        }

        // ─── SECTIONS CARRIED OVER FROM THE HEADUNIT SETTINGS ─────────────────
        item { MobilePlaybackSettingsCard(viewModel) }
        item { MobileLibraryStorageSettingsCard(viewModel) }
        item { MobileHeadunitSettingsCard(viewModel) }
        item { MobileAboutSettingsCard(viewModel) }
    }
}
