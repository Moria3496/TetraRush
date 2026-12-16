package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameMode
import com.example.data.GameRun
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ScoresScreen(
    profileState: UiState<UserProfile?>,
    runsState: UiState<List<GameRun>>,
    onDeleteRun: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var modeFilter by remember { mutableStateOf<GameMode?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.scores_header),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
        )

        val profile = (profileState as? UiState.Success)?.data
        CareerSummaryBanner(profile = profile)

        // Filter Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 12.dp),
        ) {
            FilterChip(
                selected = modeFilter == null,
                onClick = { modeFilter = null },
                label = { Text(stringResource(R.string.filter_all)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                    selectedLabelColor = NeonCyan,
                ),
            )
            FilterChip(
                selected = modeFilter == GameMode.MARATHON,
                onClick = { modeFilter = GameMode.MARATHON },
                label = { Text(stringResource(R.string.mode_marathon)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                    selectedLabelColor = NeonCyan,
                ),
            )
            FilterChip(
                selected = modeFilter == GameMode.SPRINT_40,
                onClick = { modeFilter = GameMode.SPRINT_40 },
                label = { Text(stringResource(R.string.mode_sprint_40)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonMagenta.copy(alpha = 0.2f),
                    selectedLabelColor = NeonMagenta,
                ),
            )
        }

        when (runsState) {
            is UiState.Loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    CircularProgressIndicator(color = NeonCyan)
                }
            }
            is UiState.Error -> {
                Surface(
                    color = NeonCrimson.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = runsState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeonCrimson,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            is UiState.Success -> {
                val filtered = remember(runsState.data, modeFilter) {
                    if (modeFilter == null) runsState.data
                    else runsState.data.filter { GameMode.fromRaw(it.mode) == modeFilter }
                }
                if (filtered.isEmpty()) {
                    EmptyScoresState(modifier = Modifier.weight(1f))
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("runs_list"),
                    ) {
                        items(filtered, key = { it.id }) { run ->
                            GameRunCard(
                                run = run,
                                onDelete = { onDeleteRun(run.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CareerSummaryBanner(profile: UserProfile?) {
    Surface(
        color = DeepNavySurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.6f), NeonGold.copy(alpha = 0.6f))),
                shape = RoundedCornerShape(18.dp),
            ),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = NeonGold,
                    modifier = Modifier.size(28.dp),
                )
                Column {
                    Text(
                        text = "EN YÜKSEK SKOR",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Text(
                        text = formatNumber(profile?.bestScore ?: 0L),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = NeonGold,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                CareerTile("OYUN", "${profile?.gamesPlayed ?: 0L}", NeonCyan, Modifier.weight(1f))
                CareerTile("TOPLAM SATIR", "${profile?.totalLines ?: 0L}", NeonEmerald, Modifier.weight(1f))
                CareerTile("TETRIS", "${profile?.totalTetrises ?: 0L}", NeonMagenta, Modifier.weight(1f))
                CareerTile("T-SPIN", "${profile?.totalTSpins ?: 0L}", NeonGold, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CareerTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ElevatedNavyCard)
            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = TextSecondary,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun GameRunCard(
    run: GameRun,
    onDelete: () -> Unit,
) {
    val mode = GameMode.fromRaw(run.mode)
    val accent = if (mode == GameMode.SPRINT_40) NeonMagenta else NeonCyan
    val dateStr = remember(run.createdAt) {
        val date = run.createdAt?.toDate()
        if (date != null) {
            SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(date)
        } else {
            "Az önce"
        }
    }

    Surface(
        color = DeepNavySurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSlate, RoundedCornerShape(14.dp)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (mode == GameMode.SPRINT_40) "40 SATIR" else "MARATON",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accent,
                        )
                    }
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }

                Text(
                    text = formatNumber(run.score),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                    color = TextPrimary,
                )

                Text(
                    text = "${run.lines} satır  •  Sv.${run.level}  •  ${formatElapsedShort(run.durationSec * 1000L)}" +
                        if (run.tetrises > 0) "  •  ${run.tetrises} Tetris" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Skor kaydını sil",
                    tint = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun EmptyScoresState(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
    ) {
        Icon(
            imageVector = Icons.Default.SportsEsports,
            contentDescription = null,
            tint = NeonCyan.copy(alpha = 0.7f),
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.size(12.dp))
        Text(
            text = stringResource(R.string.scores_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = stringResource(R.string.scores_empty_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}
