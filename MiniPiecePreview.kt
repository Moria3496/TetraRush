package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.TetrominoType
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.TextSecondary

@Composable
fun PieceSlotCard(
    label: String,
    piece: TetrominoType?,
    dimmed: Boolean = false,
    boxSize: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DeepNavySurface)
            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextSecondary,
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(boxSize),
        ) {
            if (piece != null) {
                MiniTetrominoCanvas(
                    type = piece,
                    alpha = if (dimmed) 0.35f else 1f,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
fun MiniTetrominoCanvas(
    type: TetrominoType,
    alpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cells = type.cells(0)
        val minRow = cells.minOf { it.row }
        val maxRow = cells.maxOf { it.row }
        val minCol = cells.minOf { it.col }
        val maxCol = cells.maxOf { it.col }
        val spanCols = (maxCol - minCol + 1).coerceAtLeast(1)
        val spanRows = (maxRow - minRow + 1).coerceAtLeast(1)

        val cellSize = minOf(size.width / 4.2f, size.height / 3.2f)
        val totalW = spanCols * cellSize
        val totalH = spanRows * cellSize
        val startX = (size.width - totalW) / 2f
        val startY = (size.height - totalH) / 2f
        val pad = cellSize * 0.08f
        val blockSize = cellSize - pad * 2f
        val corner = blockSize * 0.2f

        for (cell in cells) {
            val x = startX + (cell.col - minCol) * cellSize + pad
            val y = startY + (cell.row - minRow) * cellSize + pad
            drawRoundRect(
                color = type.color.copy(alpha = alpha),
                topLeft = Offset(x, y),
                size = Size(blockSize, blockSize),
                cornerRadius = CornerRadius(corner, corner),
            )
            drawRoundRect(
                color = type.highlightColor.copy(alpha = 0.5f * alpha),
                topLeft = Offset(x + 1.5f, y + 1.5f),
                size = Size((blockSize - 3f).coerceAtLeast(1f), (blockSize * 0.28f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(corner * 0.5f, corner * 0.5f),
            )
        }
    }
}
