package com.example

import com.example.data.GameMode
import com.example.game.BOARD_COLS
import com.example.game.PlayStatus
import com.example.game.TetrisEngine
import com.example.game.TetrominoType
import com.example.game.VISIBLE_ROWS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TetrisEngineTest {

    @Test
    fun sevenBagProducesAllSevenDistinctTetrominoes() {
        val engine = TetrisEngine(Random(42))
        val seen = mutableSetOf<TetrominoType>()
        var snap = engine.startNewGame(GameMode.MARATHON, 1)
        seen.add(snap.activePiece!!.type)

        repeat(6) {
            val (nextSnap, _) = engine.hardDrop()
            snap = nextSnap
            seen.add(snap.activePiece!!.type)
        }
        assertEquals(7, seen.size)
    }

    @Test
    fun wallKickPreventsOutOfBoundsAndAllowsRotationNearWall() {
        val engine = TetrisEngine(Random(7))
        engine.startNewGame(GameMode.MARATHON, 1)

        // Move all the way to the left wall
        repeat(BOARD_COLS) {
            engine.moveHorizontal(-1)
        }

        val (rotated, _) = engine.rotate(clockwise = true)
        val piece = rotated.activePiece
        assertNotNull(piece)
        for (cell in piece!!.worldCells()) {
            assertTrue("col ${cell.col} out of bounds", cell.col in 0 until BOARD_COLS)
        }
    }

    @Test
    fun holdSwapsPieceOncePerTurn() {
        val engine = TetrisEngine(Random(123))
        val start = engine.startNewGame(GameMode.MARATHON, 1)
        val firstType = start.activePiece!!.type

        val (afterFirstHold, _) = engine.hold()
        assertEquals(firstType, afterFirstHold.holdPiece)
        assertTrue(afterFirstHold.holdUsed)

        // Second hold before locking should be ignored
        val typeBeforeSecondHold = afterFirstHold.activePiece!!.type
        val (afterSecondHold, _) = engine.hold()
        assertEquals(typeBeforeSecondHold, afterSecondHold.activePiece!!.type)
        assertEquals(firstType, afterSecondHold.holdPiece)
    }

    @Test
    fun hardDropLocksPieceAndIncreasesScore() {
        val engine = TetrisEngine(Random(99))
        val start = engine.startNewGame(GameMode.MARATHON, 1)
        assertEquals(0L, start.score)

        val (afterDrop, _) = engine.hardDrop()
        assertTrue(afterDrop.score > 0L)
        assertEquals(VISIBLE_ROWS, afterDrop.board.size)
        assertEquals(BOARD_COLS, afterDrop.board[0].size)
        assertEquals(PlayStatus.PLAYING, afterDrop.status)
    }
}
