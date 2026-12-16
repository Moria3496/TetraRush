package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BOARD_COLS
import com.example.game.BUFFER_ROWS
import com.example.game.GameSnapshot
import com.example.game.PlayStatus
import com.example.game.TetrominoType
import com.example.game.VISIBLE_ROWS
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.VoidObsidian
import kotlin.math.abs

@Composable
fun TetrisBoardCanvas(
    snapshot: GameSnapshot,
    showGhostPiece: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRotateCW: () -> Unit,
    onSoftDrop: () -> Unit,
    onHardDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }
    var hardDroppedInGesture by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .aspectRatio(BOARD_COLS.toFloat() / VISIBLE_ROWS.toFloat())
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(VoidObsidian, Color(0xFF0B1222), VoidObsidian)
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = 0.55f),
                        BorderSlate,
                        NeonMagenta.copy(alpha = 0.45f),
                    )
                ),
                shape = RoundedCornerShape(14.dp),
            )
            .testTag("tetris_board")
            .pointerInput(snapshot.status) {
                if (snapshot.status != PlayStatus.PLAYING) return@pointerInput
                detectTapGestures(
                    onTap = { onRotateCW() }
                )
            }
            .pointerInput(snapshot.status) {
                if (snapshot.status != PlayStatus.PLAYING) return@pointerInput
                val cellPx = size.width / BOARD_COLS.toFloat()
                val stepX = (cellPx * 0.9f).coerceAtLeast(24f)
                val stepY = (cellPx * 0.85f).coerceAtLeast(24f)
                detectDragGestures(
                    onDragStart = {
                        dragAccumX = 0f
                        dragAccumY = 0f
                        hardDroppedInGesture = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (hardDroppedInGesture > 0f) return@detectDragGestures
                        dragAccumX += dragAmount.x
                        dragAccumY += dragAmount.y

                        while (dragAccumX >= stepX) {
                            onMoveRight()
                            dragAccumX -= stepX
                        }
                        while (dragAccumX <= -stepX) {
                            onMoveLeft()
                            dragAccumX += stepX
                        }

                        if (dragAmount.y > cellPx * 1.15f && abs(dragAmount.y) > abs(dragAmount.x) * 1.5f) {
                            hardDroppedInGesture = 1f
                            onHardDrop()
                        } else {
                            while (dragAccumY >= stepY) {
                                onSoftDrop()
                                dragAccumY -= stepY
                            }
                        }
                    },
                    onDragEnd = {
                        dragAccumX = 0f
                        dragAccumY = 0f
                        hardDroppedInGesture = 0f
                    },
                    onDragCancel = {
                        dragAccumX = 0f
                        dragAccumY = 0f
                        hardDroppedInGesture = 0f
                    },
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / BOARD_COLS
            val cellH = size.height / VISIBLE_ROWS
            val gridLineColor = Color(0xFF16223B)

            // Subtle board grid
            for (c in 1 until BOARD_COLS) {
                val x = c * cellW
                drawLine(
                    color = gridLineColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f,
                )
            }
            for (r in 1 until VISIBLE_ROWS) {
                val y = r * cellH
                drawLine(
                    color = gridLineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f,
                )
            }

            // Draw locked stack cells
            for (r in 0 until VISIBLE_ROWS) {
                val isClearing = r in snapshot.clearingRows
                for (c in 0 until BOARD_COLS) {
                    val cellType = snapshot.board[r][c]
                    if (cellType != null) {
                        if (isClearing) {
                            drawClearingCell(c, r, cellW, cellH)
                        } else {
                            drawBeveledBlock(c, r, cellW, cellH, cellType, alpha = 1f)
                        }
                    }
                }
            }

            // Draw ghost piece
            val active = snapshot.activePiece
            val ghostRow = snapshot.ghostRow
            if (showGhostPiece && active != null && ghostRow != null && ghostRow > active.row) {
                for (offset in active.type.cells(active.rotation)) {
                    val visRow = (ghostRow + offset.row) - BUFFER_ROWS
                    val col = active.col + offset.col
                    if (visRow in 0 until VISIBLE_ROWS && col in 0 until BOARD_COLS) {
                        drawGhostCell(col, visRow, cellW, cellH, active.type.color)
                    }
                }
            }

            // Draw active falling piece
            if (active != null) {
                val lockDim = if (snapshot.isGrounded) {
                    1f - (snapshot.lockProgress * 0.22f)
                } else {
                    1f
                }
                for (offset in active.type.cells(active.rotation)) {
                    val visRow = (active.row + offset.row) - BUFFER_ROWS
                    val col = active.col + offset.col
                    if (visRow in 0 until VISIBLE_ROWS && col in 0 until BOARD_COLS) {
                        drawBeveledBlock(col, visRow, cellW, cellH, active.type, alpha = lockDim)
                    }
                }
            }
        }

        // Floating Callout Banner (TETRIS!, T-SPIN DOUBLE!, KOMBO x3)
        val callout = snapshot.lastCallout
        AnimatedVisibility(
            visible = callout != null && snapshot.clearingRows.isNotEmpty(),
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp),
        ) {
            if (callout != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeepNavySurface.copy(alpha = 0.92f))
                        .border(
                            width = 1.dp,
                            color = if (callout.isSpecial) NeonGold else NeonCyan,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = callout.title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (callout.isSpecial) NeonGold else NeonCyan,
                    )
                    if (!callout.subtitle.isNullOrBlank()) {
                        Text(
                            text = callout.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBeveledBlock(
    col: Int,
    row: Int,
    cellW: Float,
    cellH: Float,
    type: TetrominoType,
    alpha: Float,
) {
    val pad = (cellW * 0.06f).coerceAtLeast(1f)
    val left = col * cellW + pad
    val top = row * cellH + pad
    val w = cellW - pad * 2f
    val h = cellH - pad * 2f
    val corner = (w * 0.16f).coerceAtLeast(2f)

    // Core jewel body
    drawRoundRect(
        color = type.color.copy(alpha = alpha),
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(corner, corner),
    )

    // Top-left bevel highlight
    val bevel = (w * 0.16f).coerceAtLeast(2f)
    val topPath = Path().apply {
        moveTo(left, top + h)
        lineTo(left, top)
        lineTo(left + w, top)
        lineTo(left + w - bevel, top + bevel)
        lineTo(left + bevel, top + bevel)
        lineTo(left + bevel, top + h - bevel)
        close()
    }
    drawPath(topPath, color = type.highlightColor.copy(alpha = 0.72f * alpha))

    // Bottom-right bevel shadow
    val bottomPath = Path().apply {
        moveTo(left + w, top)
        lineTo(left + w, top + h)
        lineTo(left, top + h)
        lineTo(left + bevel, top + h - bevel)
        lineTo(left + w - bevel, top + h - bevel)
        lineTo(left + w - bevel, top + bevel)
        close()
    }
    drawPath(bottomPath, color = type.shadowColor.copy(alpha = 0.85f * alpha))

    // Inner luminous core glint
    drawRoundRect(
        color = Color.White.copy(alpha = 0.16f * alpha),
        topLeft = Offset(left + bevel * 1.15f, top + bevel * 1.15f),
        size = Size((w - bevel * 2.3f).coerceAtLeast(1f), (h - bevel * 2.3f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(corner * 0.5f, corner * 0.5f),
    )
}

private fun DrawScope.drawGhostCell(
    col: Int,
    row: Int,
    cellW: Float,
    cellH: Float,
    color: Color,
) {
    val pad = (cellW * 0.08f).coerceAtLeast(1.5f)
    val left = col * cellW + pad
    val top = row * cellH + pad
    val w = cellW - pad * 2f
    val h = cellH - pad * 2f
    val corner = (w * 0.16f).coerceAtLeast(2f)

    drawRoundRect(
        color = color.copy(alpha = 0.14f),
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(corner, corner),
    )
    drawRoundRect(
        color = color.copy(alpha = 0.65f),
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(corner, corner),
        style = Stroke(width = 2f),
    )
}

private fun DrawScope.drawClearingCell(
    col: Int,
    row: Int,
    cellW: Float,
    cellH: Float,
) {
    val left = col * cellW
    val top = row * cellH
    drawRect(
        color = Color.White.copy(alpha = 0.92f),
        topLeft = Offset(left, top),
        size = Size(cellW, cellH),
    )
}
