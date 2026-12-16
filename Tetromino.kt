package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonOrange
import com.example.ui.theme.NeonViolet

data class CellPos(val row: Int, val col: Int)

enum class TetrominoType(
    val color: Color,
    val highlightColor: Color,
    val shadowColor: Color,
    val spawnCol: Int,
) {
    I(
        color = NeonCyan,
        highlightColor = Color(0xFF9EFFFF),
        shadowColor = Color(0xFF007A99),
        spawnCol = 3,
    ),
    O(
        color = NeonGold,
        highlightColor = Color(0xFFFFF394),
        shadowColor = Color(0xFF9E7B00),
        spawnCol = 3,
    ),
    T(
        color = NeonViolet,
        highlightColor = Color(0xFFDAB6FF),
        shadowColor = Color(0xFF5D1D99),
        spawnCol = 3,
    ),
    S(
        color = NeonEmerald,
        highlightColor = Color(0xFFA6FFCC),
        shadowColor = Color(0xFF0C8A44),
        spawnCol = 3,
    ),
    Z(
        color = NeonCrimson,
        highlightColor = Color(0xFFFF9AAD),
        shadowColor = Color(0xFF99122B),
        spawnCol = 3,
    ),
    J(
        color = NeonBlue,
        highlightColor = Color(0xFF96C0FF),
        shadowColor = Color(0xFF174199),
        spawnCol = 3,
    ),
    L(
        color = NeonOrange,
        highlightColor = Color(0xFFFFBC80),
        shadowColor = Color(0xFF9E4200),
        spawnCol = 3,
    );

    fun cells(rotation: Int): List<CellPos> {
        val r = ((rotation % 4) + 4) % 4
        return SRS_SHAPES.getValue(this)[r]
    }
}

private val SRS_SHAPES: Map<TetrominoType, List<List<CellPos>>> = mapOf(
    TetrominoType.I to listOf(
        listOf(CellPos(1, 0), CellPos(1, 1), CellPos(1, 2), CellPos(1, 3)),
        listOf(CellPos(0, 2), CellPos(1, 2), CellPos(2, 2), CellPos(3, 2)),
        listOf(CellPos(2, 0), CellPos(2, 1), CellPos(2, 2), CellPos(2, 3)),
        listOf(CellPos(0, 1), CellPos(1, 1), CellPos(2, 1), CellPos(3, 1)),
    ),
    TetrominoType.O to listOf(
        listOf(CellPos(0, 1), CellPos(0, 2), CellPos(1, 1), CellPos(1, 2)),
        listOf(CellPos(0, 1), CellPos(0, 2), CellPos(1, 1), CellPos(1, 2)),
        listOf(CellPos(0, 1), CellPos(0, 2), CellPos(1, 1), CellPos(1, 2)),
        listOf(CellPos(0, 1), CellPos(0, 2), CellPos(1, 1), CellPos(1, 2)),
    ),
    TetrominoType.T to listOf(
        listOf(CellPos(0, 1), CellPos(1, 0), CellPos(1, 1), CellPos(1, 2)),
        listOf(CellPos(0, 1), CellPos(1, 1), CellPos(1, 2), CellPos(2, 1)),
        listOf(CellPos(1, 0), CellPos(1, 1), CellPos(1, 2), CellPos(2, 1)),
        listOf(CellPos(0, 1), CellPos(1, 0), CellPos(1, 1), CellPos(2, 1)),
    ),
    TetrominoType.S to listOf(
        listOf(CellPos(0, 1), CellPos(0, 2), CellPos(1, 0), CellPos(1, 1)),
        listOf(CellPos(0, 1), CellPos(1, 1), CellPos(1, 2), CellPos(2, 2)),
        listOf(CellPos(1, 1), CellPos(1, 2), CellPos(2, 0), CellPos(2, 1)),
        listOf(CellPos(0, 0), CellPos(1, 0), CellPos(1, 1), CellPos(2, 1)),
    ),
    TetrominoType.Z to listOf(
        listOf(CellPos(0, 0), CellPos(0, 1), CellPos(1, 1), CellPos(1, 2)),
        listOf(CellPos(0, 2), CellPos(1, 1), CellPos(1, 2), CellPos(2, 1)),
        listOf(CellPos(1, 0), CellPos(1, 1), CellPos(2, 1), CellPos(2, 2)),
        listOf(CellPos(0, 1), CellPos(1, 0), CellPos(1, 1), CellPos(2, 0)),
    ),
    TetrominoType.J to listOf(
        listOf(CellPos(0, 0), CellPos(1, 0), CellPos(1, 1), CellPos(1, 2)),
        listOf(CellPos(0, 1), CellPos(0, 2), CellPos(1, 1), CellPos(2, 1)),
        listOf(CellPos(1, 0), CellPos(1, 1), CellPos(1, 2), CellPos(2, 2)),
        listOf(CellPos(0, 1), CellPos(1, 1), CellPos(2, 0), CellPos(2, 1)),
    ),
    TetrominoType.L to listOf(
        listOf(CellPos(0, 2), CellPos(1, 0), CellPos(1, 1), CellPos(1, 2)),
        listOf(CellPos(0, 1), CellPos(1, 1), CellPos(2, 1), CellPos(2, 2)),
        listOf(CellPos(1, 0), CellPos(1, 1), CellPos(1, 2), CellPos(2, 0)),
        listOf(CellPos(0, 0), CellPos(0, 1), CellPos(1, 1), CellPos(2, 1)),
    ),
)

/**
 * Official SRS wall kick offsets expressed as (dRow, dCol), where positive dRow is DOWNWARD.
 */
object SrsKickTables {
    private val jlstzKicks: Map<Pair<Int, Int>, List<CellPos>> = mapOf(
        (0 to 1) to listOf(CellPos(0, 0), CellPos(0, -1), CellPos(-1, -1), CellPos(2, 0), CellPos(2, -1)),
        (1 to 0) to listOf(CellPos(0, 0), CellPos(0, 1), CellPos(1, 1), CellPos(-2, 0), CellPos(-2, 1)),
        (1 to 2) to listOf(CellPos(0, 0), CellPos(0, 1), CellPos(1, 1), CellPos(-2, 0), CellPos(-2, 1)),
        (2 to 1) to listOf(CellPos(0, 0), CellPos(0, -1), CellPos(-1, -1), CellPos(2, 0), CellPos(2, -1)),
        (2 to 3) to listOf(CellPos(0, 0), CellPos(0, 1), CellPos(-1, 1), CellPos(2, 0), CellPos(2, 1)),
        (3 to 2) to listOf(CellPos(0, 0), CellPos(0, -1), CellPos(1, -1), CellPos(-2, 0), CellPos(-2, -1)),
        (3 to 0) to listOf(CellPos(0, 0), CellPos(0, -1), CellPos(1, -1), CellPos(-2, 0), CellPos(-2, -1)),
        (0 to 3) to listOf(CellPos(0, 0), CellPos(0, 1), CellPos(-1, 1), CellPos(2, 0), CellPos(2, 1)),
    )

    private val iKicks: Map<Pair<Int, Int>, List<CellPos>> = mapOf(
        (0 to 1) to listOf(CellPos(0, 0), CellPos(0, -2), CellPos(0, 1), CellPos(1, -2), CellPos(-2, 1)),
        (1 to 0) to listOf(CellPos(0, 0), CellPos(0, 2), CellPos(0, -1), CellPos(-1, 2), CellPos(2, -1)),
        (1 to 2) to listOf(CellPos(0, 0), CellPos(0, -1), CellPos(0, 2), CellPos(-2, -1), CellPos(1, 2)),
        (2 to 1) to listOf(CellPos(0, 0), CellPos(0, 1), CellPos(0, -2), CellPos(2, 1), CellPos(-1, -2)),
        (2 to 3) to listOf(CellPos(0, 0), CellPos(0, 2), CellPos(0, -1), CellPos(-1, 2), CellPos(2, -1)),
        (3 to 2) to listOf(CellPos(0, 0), CellPos(0, -2), CellPos(0, 1), CellPos(1, -2), CellPos(-2, 1)),
        (3 to 0) to listOf(CellPos(0, 0), CellPos(0, 1), CellPos(0, -2), CellPos(2, 1), CellPos(-1, -2)),
        (0 to 3) to listOf(CellPos(0, 0), CellPos(0, -1), CellPos(0, 2), CellPos(-2, -1), CellPos(1, 2)),
    )

    fun getKicks(type: TetrominoType, fromRot: Int, toRot: Int): List<CellPos> {
        val f = ((fromRot % 4) + 4) % 4
        val t = ((toRot % 4) + 4) % 4
        return when (type) {
            TetrominoType.O -> listOf(CellPos(0, 0))
            TetrominoType.I -> iKicks[f to t] ?: listOf(CellPos(0, 0))
            else -> jlstzKicks[f to t] ?: listOf(CellPos(0, 0))
        }
    }
}
