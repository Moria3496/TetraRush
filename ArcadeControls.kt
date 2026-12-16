package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tactile arcade control bar with DAS/ARR auto-repeat for movement and soft drop,
 * plus crisp single-press buttons for Hard Drop, Rotate CCW/CW, and Hold.
 */
@Composable
fun ArcadeControlsBar(
    enabled: Boolean,
    holdUsed: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onSoftDrop: () -> Unit,
    onHardDrop: () -> Unit,
    onRotateCCW: () -> Unit,
    onRotateCW: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        // Left side: directional pad (Left, Soft Drop, Right)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1.25f),
        ) {
            RepeatableArcadeButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDesc = stringResource(R.string.btn_move_left),
                accent = NeonCyan,
                enabled = enabled,
                repeatDelayMs = 135L,
                repeatIntervalMs = 45L,
                onTrigger = onMoveLeft,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("btn_move_left"),
            )
            RepeatableArcadeButton(
                icon = Icons.Default.KeyboardArrowDown,
                contentDesc = stringResource(R.string.btn_soft_drop),
                accent = NeonCyan,
                enabled = enabled,
                repeatDelayMs = 95L,
                repeatIntervalMs = 40L,
                onTrigger = onSoftDrop,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("btn_soft_drop"),
            )
            RepeatableArcadeButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDesc = stringResource(R.string.btn_move_right),
                accent = NeonCyan,
                enabled = enabled,
                repeatDelayMs = 135L,
                repeatIntervalMs = 45L,
                onTrigger = onMoveRight,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("btn_move_right"),
            )
        }

        // Right side: Action cluster (Hold, Hard Drop, Rotate CCW, Rotate CW)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1.45f),
        ) {
            ActionArcadeButton(
                icon = Icons.Default.SwapHoriz,
                label = stringResource(R.string.btn_hold),
                contentDesc = stringResource(R.string.btn_hold),
                accent = if (holdUsed) Color.Gray else NeonGold,
                enabled = enabled && !holdUsed,
                onClick = onHold,
                modifier = Modifier
                    .weight(0.95f)
                    .height(54.dp)
                    .testTag("btn_hold"),
            )
            ActionArcadeButton(
                icon = Icons.Default.VerticalAlignBottom,
                label = stringResource(R.string.btn_hard_drop),
                contentDesc = stringResource(R.string.btn_hard_drop),
                accent = NeonMagenta,
                enabled = enabled,
                onClick = onHardDrop,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("btn_hard_drop"),
            )
            ActionArcadeButton(
                icon = Icons.AutoMirrored.Filled.RotateLeft,
                label = null,
                contentDesc = stringResource(R.string.btn_rotate_ccw),
                accent = NeonCyan,
                enabled = enabled,
                onClick = onRotateCCW,
                modifier = Modifier
                    .weight(0.85f)
                    .height(54.dp)
                    .testTag("btn_rotate_ccw"),
            )
            ActionArcadeButton(
                icon = Icons.AutoMirrored.Filled.RotateRight,
                label = null,
                contentDesc = stringResource(R.string.btn_rotate_cw),
                accent = NeonCyan,
                enabled = enabled,
                onClick = onRotateCW,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("btn_rotate_cw"),
            )
        }
    }
}

@Composable
private fun RepeatableArcadeButton(
    icon: ImageVector,
    contentDesc: String,
    accent: Color,
    enabled: Boolean,
    repeatDelayMs: Long,
    repeatIntervalMs: Long,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentTrigger by rememberUpdatedState(onTrigger)
    val currentEnabled by rememberUpdatedState(enabled)
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (pressed && enabled) accent.copy(alpha = 0.24f) else ElevatedNavyCard
            )
            .border(
                width = 1.2.dp,
                color = if (pressed && enabled) accent else BorderSlate,
                shape = RoundedCornerShape(14.dp),
            )
            .semantics {
                role = Role.Button
                contentDescription = contentDesc
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (!currentEnabled) return@awaitEachGesture
                    pressed = true
                    currentTrigger()
                    val repeatJob = scope.launch {
                        delay(repeatDelayMs)
                        while (pressed && currentEnabled) {
                            currentTrigger()
                            delay(repeatIntervalMs)
                        }
                    }
                    waitForUpOrCancellation()
                    pressed = false
                    repeatJob.cancel()
                }
            },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = if (enabled) TextPrimary else TextPrimary.copy(alpha = 0.35f),
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun ActionArcadeButton(
    icon: ImageVector,
    label: String?,
    contentDesc: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = ElevatedNavyCard,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(
            width = 1.2.dp,
            color = if (enabled) accent.copy(alpha = 0.65f) else BorderSlate.copy(alpha = 0.5f),
            shape = RoundedCornerShape(14.dp),
        ),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (enabled) accent else accent.copy(alpha = 0.35f),
                modifier = Modifier.size(if (label == null) 26.dp else 20.dp),
            )
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (enabled) TextPrimary else TextPrimary.copy(alpha = 0.35f),
                    maxLines = 1,
                )
            }
        }
    }
}
