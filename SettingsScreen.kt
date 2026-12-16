package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UserProfile
import com.example.game.MusicSelection
import com.example.game.MusicTrack
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian

@Composable
fun SettingsScreen(
    profile: UserProfile?,
    userEmail: String?,
    musicEnabled: Boolean,
    musicSelection: MusicSelection,
    previewingTrack: MusicTrack?,
    onToggleMusic: (Boolean) -> Unit,
    onSelectMusic: (MusicSelection) -> Unit,
    onTogglePreviewTrack: (MusicTrack) -> Unit,
    onTogglePreferences: (sound: Boolean, haptics: Boolean, ghost: Boolean) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val soundOn = profile?.soundEnabled ?: true
    val hapticsOn = profile?.hapticsEnabled ?: true
    val ghostOn = profile?.ghostPieceEnabled ?: true

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_header),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
        )

        // Account Card
        Surface(
            color = DeepNavySurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSlate, RoundedCornerShape(16.dp)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ElevatedNavyCard)
                        .padding(8.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.displayName ?: "Oyuncu",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCrimson),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.sign_out))
                }
            }
        }

        // Gameplay Preferences Card
        Surface(
            color = DeepNavySurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSlate, RoundedCornerShape(16.dp)),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                PreferenceToggleRow(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    title = stringResource(R.string.setting_sound),
                    subtitle = stringResource(R.string.setting_sound_desc),
                    checked = soundOn,
                    onCheckedChange = { onTogglePreferences(it, hapticsOn, ghostOn) },
                    testTag = "switch_sound",
                )
                PreferenceToggleRow(
                    icon = Icons.Default.MusicNote,
                    title = stringResource(R.string.setting_music),
                    subtitle = stringResource(R.string.setting_music_desc),
                    checked = musicEnabled,
                    onCheckedChange = onToggleMusic,
                    testTag = "switch_music",
                )
                PreferenceToggleRow(
                    icon = Icons.Default.Vibration,
                    title = stringResource(R.string.setting_haptics),
                    subtitle = stringResource(R.string.setting_haptics_desc),
                    checked = hapticsOn,
                    onCheckedChange = { onTogglePreferences(soundOn, it, ghostOn) },
                    testTag = "switch_haptics",
                )
                PreferenceToggleRow(
                    icon = Icons.Default.GridOn,
                    title = stringResource(R.string.setting_ghost),
                    subtitle = stringResource(R.string.setting_ghost_desc),
                    checked = ghostOn,
                    onCheckedChange = { onTogglePreferences(soundOn, hapticsOn, it) },
                    testTag = "switch_ghost",
                )
            }
        }

        // Emotional Retro Music Styles Card
        Surface(
            color = DeepNavySurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSlate, RoundedCornerShape(16.dp)),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = NeonCyan)
                    Text(
                        text = stringResource(R.string.setting_music_styles),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                }

                // Auto-cycle 4 tracks option
                val autoSelected = musicSelection == MusicSelection.AUTO_ALL
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (autoSelected) NeonCyan.copy(alpha = 0.14f) else ElevatedNavyCard)
                        .border(
                            width = if (autoSelected) 1.5.dp else 1.dp,
                            color = if (autoSelected) NeonCyan else BorderSlate,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable { onSelectMusic(MusicSelection.AUTO_ALL) }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("music_option_auto"),
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (autoSelected) NeonCyan else TextSecondary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = MusicSelection.AUTO_ALL.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Her döngüde tüm retro tarzlar sırayla çalar",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }

                // Individual track cards with preview button
                MusicTrack.entries.forEach { track ->
                    val optionSelection = when (track) {
                        MusicTrack.STARLIGHT_NOSTALGIA -> MusicSelection.STARLIGHT_NOSTALGIA
                        MusicTrack.NEON_HORIZON -> MusicSelection.NEON_HORIZON
                        MusicTrack.PULSE_MATRIX -> MusicSelection.PULSE_MATRIX
                        MusicTrack.COSMIC_DRIFT -> MusicSelection.COSMIC_DRIFT
                    }
                    val selected = musicSelection == optionSelection
                    val isPreviewing = previewingTrack == track
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) NeonCyan.copy(alpha = 0.14f) else ElevatedNavyCard)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) NeonCyan else BorderSlate,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onSelectMusic(optionSelection) }
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                            .testTag("music_option_${track.name.lowercase()}"),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) NeonCyan else TextPrimary,
                            )
                            Text(
                                text = "${track.styleSubtitle} • ${track.bpm} BPM",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                        IconButton(
                            onClick = { onTogglePreviewTrack(track) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("preview_${track.name.lowercase()}"),
                        ) {
                            Icon(
                                imageVector = if (isPreviewing) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = stringResource(
                                    if (isPreviewing) R.string.preview_stop else R.string.preview_play
                                ),
                                tint = if (isPreviewing) NeonGold else NeonCyan,
                            )
                        }
                    }
                }
            }
        }

        // Controls & Scoring Guide
        Surface(
            color = DeepNavySurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSlate, RoundedCornerShape(16.dp)),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.TouchApp, contentDescription = null, tint = NeonGold)
                    Text(
                        text = "Kontroller & Puanlama",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                }
                Text(
                    text = "• Tahtaya dokun: Sağa döndür (SRS duvar kaydırmalı)\n" +
                        "• Sağa / Sola kaydır veya yön tuşlarına basılı tut: Hızlı hareket\n" +
                        "• Aşağı hızlı kaydır veya SERT tuşu: Anında kilitle (+2 puan/hücre)\n" +
                        "• TUT (Hold): Mevcut bloğu yedeğe al ve değiştir\n" +
                        "• TETRIS (4 satır) & T-SPIN temizlemeleri arka arkaya B2B x1.5 bonus verir!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun PreferenceToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NeonCyan,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidObsidian,
                checkedTrackColor = NeonCyan,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
