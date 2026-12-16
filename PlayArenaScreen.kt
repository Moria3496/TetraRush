package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameMode
import com.example.game.GameSnapshot
import com.example.game.MusicSelection
import com.example.game.MusicTrack
import com.example.game.PlayStatus
import com.example.game.SPRINT_TARGET_LINES
import com.example.ui.components.ArcadeControlsBar
import com.example.ui.components.PieceSlotCard
import com.example.ui.components.TetrisBoardCanvas
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian

@Composable
fun PlayArenaScreen(
    snapshot: GameSnapshot,
    bestScore: Long,
    showGhostPiece: Boolean,
    musicEnabled: Boolean,
    musicSelection: MusicSelection,
    currentMusicTrack: MusicTrack,
    selectedMode: GameMode,
    selectedStartLevel: Int,
    onSelectMode: (GameMode) -> Unit,
    onSelectStartLevel: (Int) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onSelectMusic: (MusicSelection) -> Unit,
    onSkipMusicTrack: () -> Unit,
    onStartGame: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReturnToModeSelect: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRotateCW: () -> Unit,
    onRotateCCW: () -> Unit,
    onSoftDrop: () -> Unit,
    onHardDrop: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (snapshot.status == PlayStatus.PLAYING) {
        BackHandler { onPause() }
    } else if (snapshot.status == PlayStatus.PAUSED) {
        BackHandler { onResume() }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(VoidObsidian, Color(0xFF0A1020), VoidObsidian)
                )
            ),
    ) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            WideArenaLayout(
                snapshot = snapshot,
                bestScore = bestScore,
                showGhostPiece = showGhostPiece,
                onPause = onPause,
                onMoveLeft = onMoveLeft,
                onMoveRight = onMoveRight,
                onRotateCW = onRotateCW,
                onRotateCCW = onRotateCCW,
                onSoftDrop = onSoftDrop,
                onHardDrop = onHardDrop,
                onHold = onHold,
            )
        } else {
            CompactArenaLayout(
                snapshot = snapshot,
                bestScore = bestScore,
                showGhostPiece = showGhostPiece,
                onPause = onPause,
                onMoveLeft = onMoveLeft,
                onMoveRight = onMoveRight,
                onRotateCW = onRotateCW,
                onRotateCCW = onRotateCCW,
                onSoftDrop = onSoftDrop,
                onHardDrop = onHardDrop,
                onHold = onHold,
            )
        }

        // Mode Selection / Start Overlay
        AnimatedVisibility(
            visible = snapshot.status == PlayStatus.IDLE,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            ModeSelectionOverlay(
                selectedMode = selectedMode,
                selectedStartLevel = selectedStartLevel,
                bestScore = bestScore,
                musicEnabled = musicEnabled,
                musicSelection = musicSelection,
                onSelectMode = onSelectMode,
                onSelectStartLevel = onSelectStartLevel,
                onToggleMusic = onToggleMusic,
                onSelectMusic = onSelectMusic,
                onStartGame = onStartGame,
            )
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = snapshot.status == PlayStatus.PAUSED,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            PauseOverlay(
                score = snapshot.score,
                lines = snapshot.lines,
                level = snapshot.level,
                musicEnabled = musicEnabled,
                currentMusicTrack = currentMusicTrack,
                onToggleMusic = onToggleMusic,
                onSkipMusicTrack = onSkipMusicTrack,
                onResume = onResume,
                onRestart = onStartGame,
                onChangeMode = onReturnToModeSelect,
            )
        }

        // Game Over / Sprint Victory Overlay
        AnimatedVisibility(
            visible = snapshot.status == PlayStatus.GAME_OVER || snapshot.status == PlayStatus.VICTORY,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            GameSummaryOverlay(
                snapshot = snapshot,
                onRestart = onStartGame,
                onChangeMode = onReturnToModeSelect,
            )
        }
    }
}

@Composable
private fun CompactArenaLayout(
    snapshot: GameSnapshot,
    bestScore: Long,
    showGhostPiece: Boolean,
    onPause: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRotateCW: () -> Unit,
    onRotateCCW: () -> Unit,
    onSoftDrop: () -> Unit,
    onHardDrop: () -> Unit,
    onHold: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        // Top Compact HUD
        TopHudStrip(
            snapshot = snapshot,
            bestScore = bestScore,
            onPause = onPause,
        )

        // Middle Playfield Row: [Left Info] + [Board] + [Next Queue]
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            // Left slender rail: Hold + Secondary metrics
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(68.dp),
            ) {
                PieceSlotCard(
                    label = stringResource(R.string.label_hold),
                    piece = snapshot.holdPiece,
                    dimmed = snapshot.holdUsed,
                    boxSize = 46.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                MetricMiniCard(
                    label = if (snapshot.mode == GameMode.SPRINT_40) {
                        stringResource(R.string.label_remaining)
                    } else {
                        stringResource(R.string.label_level)
                    },
                    value = if (snapshot.mode == GameMode.SPRINT_40) {
                        (SPRINT_TARGET_LINES - snapshot.lines).coerceAtLeast(0L).toString()
                    } else {
                        snapshot.level.toString()
                    },
                    accent = NeonCyan,
                )
                MetricMiniCard(
                    label = if (snapshot.mode == GameMode.SPRINT_40) {
                        stringResource(R.string.label_time)
                    } else {
                        stringResource(R.string.label_lines)
                    },
                    value = if (snapshot.mode == GameMode.SPRINT_40) {
                        formatElapsedShort(snapshot.elapsedMs)
                    } else {
                        snapshot.lines.toString()
                    },
                    accent = NeonEmerald,
                )
                if (snapshot.backToBack || snapshot.combo > 0) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElevatedNavyCard)
                            .border(1.dp, NeonGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                    ) {
                        if (snapshot.backToBack) {
                            Text(
                                text = "B2B",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = NeonGold,
                            )
                        }
                        if (snapshot.combo > 0) {
                            Text(
                                text = "x${snapshot.combo + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = NeonMagenta,
                            )
                        }
                    }
                }
            }

            // Center Playfield Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                TetrisBoardCanvas(
                    snapshot = snapshot,
                    showGhostPiece = showGhostPiece,
                    onMoveLeft = onMoveLeft,
                    onMoveRight = onMoveRight,
                    onRotateCW = onRotateCW,
                    onSoftDrop = onSoftDrop,
                    onHardDrop = onHardDrop,
                    modifier = Modifier.fillMaxHeight(),
                )
            }

            // Right slender rail: Next 3 Pieces
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(68.dp),
            ) {
                Text(
                    text = stringResource(R.string.label_next),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextSecondary,
                )
                snapshot.nextPieces.forEachIndexed { idx, pieceType ->
                    PieceSlotCard(
                        label = "#${idx + 1}",
                        piece = pieceType,
                        boxSize = if (idx == 0) 44.dp else 36.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Bottom Arcade Controls
        ArcadeControlsBar(
            enabled = snapshot.status == PlayStatus.PLAYING,
            holdUsed = snapshot.holdUsed,
            onMoveLeft = onMoveLeft,
            onMoveRight = onMoveRight,
            onSoftDrop = onSoftDrop,
            onHardDrop = onHardDrop,
            onRotateCCW = onRotateCCW,
            onRotateCW = onRotateCW,
            onHold = onHold,
        )
    }
}

@Composable
private fun WideArenaLayout(
    snapshot: GameSnapshot,
    bestScore: Long,
    showGhostPiece: Boolean,
    onPause: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRotateCW: () -> Unit,
    onRotateCCW: () -> Unit,
    onSoftDrop: () -> Unit,
    onHardDrop: () -> Unit,
    onHold: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        // Left side panel
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            TopHudStrip(snapshot = snapshot, bestScore = bestScore, onPause = onPause)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PieceSlotCard(
                    label = stringResource(R.string.label_hold),
                    piece = snapshot.holdPiece,
                    dimmed = snapshot.holdUsed,
                    boxSize = 64.dp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    MetricMiniCard(
                        label = stringResource(R.string.label_level),
                        value = snapshot.level.toString(),
                        accent = NeonCyan,
                    )
                    MetricMiniCard(
                        label = stringResource(R.string.label_lines),
                        value = snapshot.lines.toString(),
                        accent = NeonEmerald,
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            ArcadeControlsBar(
                enabled = snapshot.status == PlayStatus.PLAYING,
                holdUsed = snapshot.holdUsed,
                onMoveLeft = onMoveLeft,
                onMoveRight = onMoveRight,
                onSoftDrop = onSoftDrop,
                onHardDrop = onHardDrop,
                onRotateCCW = onRotateCCW,
                onRotateCW = onRotateCW,
                onHold = onHold,
            )
        }

        // Center board
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxHeight(),
        ) {
            TetrisBoardCanvas(
                snapshot = snapshot,
                showGhostPiece = showGhostPiece,
                onMoveLeft = onMoveLeft,
                onMoveRight = onMoveRight,
                onRotateCW = onRotateCW,
                onSoftDrop = onSoftDrop,
                onHardDrop = onHardDrop,
                modifier = Modifier.fillMaxHeight(),
            )
        }

        // Right side next queue
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(120.dp)
                .fillMaxHeight(),
        ) {
            Text(
                text = stringResource(R.string.label_next),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            snapshot.nextPieces.forEachIndexed { idx, type ->
                PieceSlotCard(
                    label = "#${idx + 1}",
                    piece = type,
                    boxSize = 64.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun TopHudStrip(
    snapshot: GameSnapshot,
    bestScore: Long,
    onPause: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DeepNavySurface)
            .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1.1f)) {
            Text(
                text = stringResource(R.string.label_score),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextSecondary,
            )
            Text(
                text = formatNumber(snapshot.score),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 18.sp,
                ),
                color = NeonCyan,
                maxLines = 1,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.label_best),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextSecondary,
            )
            Text(
                text = formatNumber(maxOf(bestScore, snapshot.score)),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 16.sp,
                ),
                color = NeonGold,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ElevatedNavyCard)
                .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (snapshot.mode == GameMode.SPRINT_40) "40S" else "MAR",
                style = MaterialTheme.typography.labelSmall,
                color = if (snapshot.mode == GameMode.SPRINT_40) NeonMagenta else NeonEmerald,
            )
        }
        IconButton(
            onClick = onPause,
            enabled = snapshot.status == PlayStatus.PLAYING,
            modifier = Modifier
                .size(48.dp)
                .testTag("pause_button"),
        ) {
            Icon(
                imageVector = Icons.Default.Pause,
                contentDescription = stringResource(R.string.pause_game),
                tint = if (snapshot.status == PlayStatus.PLAYING) TextPrimary else TextSecondary.copy(alpha = 0.4f),
            )
        }
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    accent: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DeepNavySurface)
            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = TextSecondary,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            ),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModeSelectionOverlay(
    selectedMode: GameMode,
    selectedStartLevel: Int,
    bestScore: Long,
    musicEnabled: Boolean,
    musicSelection: MusicSelection,
    onSelectMode: (GameMode) -> Unit,
    onSelectStartLevel: (Int) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onSelectMusic: (MusicSelection) -> Unit,
    onStartGame: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian.copy(alpha = 0.88f))
            .padding(20.dp),
    ) {
        Surface(
            color = DeepNavySurface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    brush = Brush.verticalGradient(listOf(NeonCyan, NeonMagenta)),
                    shape = RoundedCornerShape(22.dp),
                ),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "TETRARUSH",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    IconButton(
                        onClick = { onToggleMusic(!musicEnabled) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(48.dp)
                            .testTag("mode_music_toggle"),
                    ) {
                        Icon(
                            imageVector = if (musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                            contentDescription = stringResource(
                                if (musicEnabled) R.string.music_on else R.string.music_off
                            ),
                            tint = if (musicEnabled) NeonCyan else TextSecondary,
                        )
                    }
                }
                if (bestScore > 0L) {
                    Text(
                        text = "Kişisel Rekor: ${formatNumber(bestScore)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonGold,
                    )
                }

                // Mode Cards
                ModeOptionCard(
                    title = stringResource(R.string.mode_marathon),
                    description = stringResource(R.string.mode_marathon_desc),
                    selected = selectedMode == GameMode.MARATHON,
                    accent = NeonCyan,
                    icon = Icons.Default.Bolt,
                    onClick = { onSelectMode(GameMode.MARATHON) },
                    modifier = Modifier.testTag("mode_marathon_card"),
                )
                ModeOptionCard(
                    title = stringResource(R.string.mode_sprint_40),
                    description = stringResource(R.string.mode_sprint_desc),
                    selected = selectedMode == GameMode.SPRINT_40,
                    accent = NeonMagenta,
                    icon = Icons.Default.Timer,
                    onClick = { onSelectMode(GameMode.SPRINT_40) },
                    modifier = Modifier.testTag("mode_sprint_card"),
                )

                if (selectedMode == GameMode.MARATHON) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Başlangıç Seviyesi",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 3, 5, 8, 10).forEach { lvl ->
                                val isSel = selectedStartLevel == lvl
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 48.dp, height = 40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) NeonCyan.copy(alpha = 0.22f) else ElevatedNavyCard)
                                        .border(
                                            1.dp,
                                            if (isSel) NeonCyan else BorderSlate,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable { onSelectStartLevel(lvl) },
                                ) {
                                    Text(
                                        text = "$lvl",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSel) NeonCyan else TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact interactive retro music style selector
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElevatedNavyCard)
                        .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                        .clickable {
                            val entries = MusicSelection.entries
                            val next = entries[(entries.indexOf(musicSelection) + 1) % entries.size]
                            onSelectMusic(next)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("mode_music_style_cycle"),
                ) {
                    Icon(
                        imageVector = if (musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                        contentDescription = null,
                        tint = if (musicEnabled) NeonMagenta else TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Müzik Tarzı: ${musicSelection.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (musicEnabled) TextPrimary else TextSecondary,
                        )
                        Text(
                            text = "Değiştirmek için dokun (4 özgün retro parça)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = TextSecondary,
                        )
                    }
                }

                Button(
                    onClick = onStartGame,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = VoidObsidian,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_game_button"),
                ) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.start_game),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else ElevatedNavyCard)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else BorderSlate,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    score: Long,
    lines: Long,
    level: Int,
    musicEnabled: Boolean,
    currentMusicTrack: MusicTrack,
    onToggleMusic: (Boolean) -> Unit,
    onSkipMusicTrack: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onChangeMode: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian.copy(alpha = 0.86f))
            .padding(24.dp),
    ) {
        Surface(
            color = DeepNavySurface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(22.dp)),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
            ) {
                Text(
                    text = stringResource(R.string.paused_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = NeonCyan,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Skor: ${formatNumber(score)}  •  Satır: $lines  •  Seviye: $level",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Text(
                    text = "♪ ${currentMusicTrack.title} (${currentMusicTrack.styleSubtitle})",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (musicEnabled) NeonMagenta else TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidObsidian),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resume_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.resume_game), style = MaterialTheme.typography.labelLarge)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { onToggleMusic(!musicEnabled) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_music_toggle"),
                    ) {
                        Icon(
                            imageVector = if (musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                            contentDescription = null,
                            tint = if (musicEnabled) NeonCyan else TextSecondary,
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = stringResource(if (musicEnabled) R.string.music_on else R.string.music_off),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (musicEnabled) NeonCyan else TextSecondary,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onSkipMusicTrack,
                        enabled = musicEnabled,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_music_next"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = null,
                            tint = if (musicEnabled) NeonMagenta else TextSecondary,
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.next_track),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (musicEnabled) NeonMagenta else TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRestart,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restart_button"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.restart_game), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onChangeMode,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(stringResource(R.string.change_mode), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun GameSummaryOverlay(
    snapshot: GameSnapshot,
    onRestart: () -> Unit,
    onChangeMode: () -> Unit,
) {
    val isVictory = snapshot.status == PlayStatus.VICTORY
    val accent = if (isVictory) NeonEmerald else NeonMagenta
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian.copy(alpha = 0.88f))
            .padding(24.dp),
    ) {
        Surface(
            color = DeepNavySurface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(22.dp)),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(22.dp),
            ) {
                if (snapshot.isNewRecord) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(NeonGold.copy(alpha = 0.18f))
                            .border(1.dp, NeonGold, RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = NeonGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.new_record_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonGold,
                        )
                    }
                }
                Text(
                    text = if (isVictory) {
                        stringResource(R.string.sprint_victory_title)
                    } else {
                        stringResource(R.string.game_over_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = formatNumber(snapshot.score),
                    style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMonoFamily),
                    color = TextPrimary,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SummaryStatBox("SATIR", snapshot.lines.toString(), Modifier.weight(1f))
                    SummaryStatBox("SEVİYE", snapshot.level.toString(), Modifier.weight(1f))
                    SummaryStatBox("SÜRE", formatElapsedShort(snapshot.elapsedMs), Modifier.weight(1f))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SummaryStatBox("TETRIS", snapshot.tetrises.toString(), Modifier.weight(1f))
                    SummaryStatBox("T-SPIN", snapshot.tSpins.toString(), Modifier.weight(1f))
                    SummaryStatBox("MAX KOMBO", if (snapshot.maxCombo > 0) "x${snapshot.maxCombo + 1}" else "-", Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidObsidian),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("play_again_button"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.restart_game), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onChangeMode,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(stringResource(R.string.change_mode), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SummaryStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ElevatedNavyCard)
            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextSecondary)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = TextPrimary,
        )
    }
}

fun formatNumber(value: Long): String {
    return "%,d".format(value).replace(',', '.')
}

fun formatElapsedShort(elapsedMs: Long): String {
    val totalSec = (elapsedMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}
