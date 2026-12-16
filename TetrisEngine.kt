package com.example.game

import com.example.data.GameMode
import kotlin.math.max
import kotlin.random.Random

const val BOARD_COLS = 10
const val BUFFER_ROWS = 2
const val VISIBLE_ROWS = 20
const val TOTAL_ROWS = BUFFER_ROWS + VISIBLE_ROWS
const val SPRINT_TARGET_LINES = 40L
const val LOCK_DELAY_MS = 500L
const val MAX_LOCK_RESETS = 15

enum class PlayStatus {
    IDLE,
    PLAYING,
    PAUSED,
    GAME_OVER,
    VICTORY,
}

enum class SoundEvent {
    MOVE,
    ROTATE,
    HOLD,
    LOCK,
    HARD_DROP,
    LINE_CLEAR,
    TETRIS,
    T_SPIN,
    LEVEL_UP,
    GAME_OVER,
    VICTORY,
}

data class ActivePiece(
    val type: TetrominoType,
    val row: Int,
    val col: Int,
    val rotation: Int = 0,
) {
    fun worldCells(): List<CellPos> =
        type.cells(rotation).map { CellPos(row + it.row, col + it.col) }
}

data class ActionCallout(
    val id: Long,
    val title: String,
    val subtitle: String? = null,
    val isSpecial: Boolean = false,
)

data class GameSnapshot(
    val board: List<List<TetrominoType?>>,
    val activePiece: ActivePiece?,
    val ghostRow: Int?,
    val nextPieces: List<TetrominoType>,
    val holdPiece: TetrominoType?,
    val holdUsed: Boolean,
    val status: PlayStatus,
    val mode: GameMode,
    val startLevel: Int,
    val level: Int,
    val score: Long,
    val lines: Long,
    val tetrises: Long,
    val tSpins: Long,
    val combo: Int,
    val maxCombo: Int,
    val backToBack: Boolean,
    val elapsedMs: Long,
    val clearingRows: List<Int>,
    val lastCallout: ActionCallout?,
    val isGrounded: Boolean,
    val lockProgress: Float,
    val isNewRecord: Boolean,
)

class TetrisEngine(
    private val random: Random = Random.Default,
) {
    private val grid = Array(TOTAL_ROWS) { arrayOfNulls<TetrominoType>(BOARD_COLS) }
    private val bag = ArrayDeque<TetrominoType>()

    private var activePiece: ActivePiece? = null
    private var holdPiece: TetrominoType? = null
    private var holdUsed = false

    private var status: PlayStatus = PlayStatus.IDLE
    private var mode: GameMode = GameMode.MARATHON
    private var startLevel: Int = 1
    private var level: Int = 1
    private var score: Long = 0L
    private var lines: Long = 0L
    private var tetrises: Long = 0L
    private var tSpins: Long = 0L
    private var combo: Int = -1
    private var maxCombo: Int = 0
    private var backToBack: Boolean = false
    private var elapsedMs: Long = 0L

    private var lastMoveWasRotation = false
    private var lastRotationKickIndex = 0
    private var isGrounded = false
    private var lockElapsedMs = 0L
    private var lockResets = 0
    private var clearingRows: List<Int> = emptyList()
    private var clearingTimerMs = 0L
    private var calloutSeq = 0L
    private var lastCallout: ActionCallout? = null
    private var isNewRecord = false

    fun gravityIntervalMs(): Long {
        val lvl = level.coerceIn(1, 20)
        // Classic Marathon speed curve: 800ms at L1 down to 65ms at L15+
        return max(65L, 800L - (lvl - 1) * 52L)
    }

    fun startNewGame(
        selectedMode: GameMode,
        initialLevel: Int = 1,
    ): GameSnapshot {
        for (r in 0 until TOTAL_ROWS) {
            for (c in 0 until BOARD_COLS) {
                grid[r][c] = null
            }
        }
        bag.clear()
        refillBag()
        refillBag()

        mode = selectedMode
        startLevel = if (selectedMode == GameMode.SPRINT_40) 1 else initialLevel.coerceIn(1, 10)
        level = startLevel
        score = 0L
        lines = 0L
        tetrises = 0L
        tSpins = 0L
        combo = -1
        maxCombo = 0
        backToBack = false
        elapsedMs = 0L
        holdPiece = null
        holdUsed = false
        clearingRows = emptyList()
        clearingTimerMs = 0L
        lastCallout = null
        isNewRecord = false

        status = PlayStatus.PLAYING
        spawnNextPiece()
        return snapshot()
    }

    fun setModeSelection(selectedMode: GameMode, initialLevel: Int) {
        mode = selectedMode
        startLevel = if (selectedMode == GameMode.SPRINT_40) 1 else initialLevel.coerceIn(1, 10)
        if (status != PlayStatus.PLAYING && status != PlayStatus.PAUSED) {
            status = PlayStatus.IDLE
        }
    }

    fun pause(): GameSnapshot {
        if (status == PlayStatus.PLAYING) {
            status = PlayStatus.PAUSED
        }
        return snapshot()
    }

    fun resume(): GameSnapshot {
        if (status == PlayStatus.PAUSED) {
            status = PlayStatus.PLAYING
        }
        return snapshot()
    }

    fun returnToModeSelect(): GameSnapshot {
        status = PlayStatus.IDLE
        return snapshot()
    }

    fun markNewRecord() {
        isNewRecord = true
    }

    fun moveHorizontal(deltaCol: Int): Pair<GameSnapshot, SoundEvent?> {
        if (status != PlayStatus.PLAYING || clearingRows.isNotEmpty()) return snapshot() to null
        val piece = activePiece ?: return snapshot() to null
        val candidate = piece.copy(col = piece.col + deltaCol)
        return if (isValidPosition(candidate)) {
            activePiece = candidate
            lastMoveWasRotation = false
            resetLockIfGrounded()
            updateGroundedState()
            snapshot() to SoundEvent.MOVE
        } else {
            snapshot() to null
        }
    }

    fun rotate(clockwise: Boolean): Pair<GameSnapshot, SoundEvent?> {
        if (status != PlayStatus.PLAYING || clearingRows.isNotEmpty()) return snapshot() to null
        val piece = activePiece ?: return snapshot() to null
        val toRot = ((piece.rotation + if (clockwise) 1 else 3) % 4)
        val kicks = SrsKickTables.getKicks(piece.type, piece.rotation, toRot)

        for ((idx, kick) in kicks.withIndex()) {
            val candidate = piece.copy(
                row = piece.row + kick.row,
                col = piece.col + kick.col,
                rotation = toRot,
            )
            if (isValidPosition(candidate)) {
                activePiece = candidate
                lastMoveWasRotation = true
                lastRotationKickIndex = idx
                resetLockIfGrounded()
                updateGroundedState()
                return snapshot() to SoundEvent.ROTATE
            }
        }
        return snapshot() to null
    }

    fun softDropStep(): Pair<GameSnapshot, SoundEvent?> {
        if (status != PlayStatus.PLAYING || clearingRows.isNotEmpty()) return snapshot() to null
        val piece = activePiece ?: return snapshot() to null
        val candidate = piece.copy(row = piece.row + 1)
        return if (isValidPosition(candidate)) {
            activePiece = candidate
            score += 1L
            lastMoveWasRotation = false
            updateGroundedState()
            snapshot() to SoundEvent.MOVE
        } else {
            snapshot() to null
        }
    }

    fun hardDrop(): Pair<GameSnapshot, List<SoundEvent>> {
        if (status != PlayStatus.PLAYING || clearingRows.isNotEmpty()) return snapshot() to emptyList()
        val piece = activePiece ?: return snapshot() to emptyList()
        var dropped = 0
        var curr = piece
        while (true) {
            val next = curr.copy(row = curr.row + 1)
            if (isValidPosition(next)) {
                curr = next
                dropped++
            } else {
                break
            }
        }
        activePiece = curr
        if (dropped > 0) {
            score += dropped * 2L
            lastMoveWasRotation = false
        }
        val lockEvents = lockActivePiece(fromHardDrop = true)
        return snapshot() to lockEvents
    }

    fun hold(): Pair<GameSnapshot, SoundEvent?> {
        if (status != PlayStatus.PLAYING || clearingRows.isNotEmpty() || holdUsed) {
            return snapshot() to null
        }
        val current = activePiece ?: return snapshot() to null
        val previousHold = holdPiece
        holdPiece = current.type
        holdUsed = true
        lastMoveWasRotation = false
        isGrounded = false
        lockElapsedMs = 0L
        lockResets = 0

        if (previousHold == null) {
            spawnNextPiece()
        } else {
            spawnType(previousHold)
        }
        return snapshot() to SoundEvent.HOLD
    }

    /**
     * Advances simulation timers (elapsed time, line-clear animation, gravity step, lock delay).
     */
    fun tick(
        deltaMs: Long,
        shouldDropGravity: Boolean,
    ): Pair<GameSnapshot, List<SoundEvent>> {
        if (status != PlayStatus.PLAYING) return snapshot() to emptyList()

        elapsedMs += deltaMs
        val events = mutableListOf<SoundEvent>()

        if (clearingRows.isNotEmpty()) {
            clearingTimerMs -= deltaMs
            if (clearingTimerMs <= 0L) {
                finalizeLineClear()
                if (mode == GameMode.SPRINT_40 && lines >= SPRINT_TARGET_LINES) {
                    status = PlayStatus.VICTORY
                    events.add(SoundEvent.VICTORY)
                    return snapshot() to events
                }
                spawnNextPiece()?.let { events.add(it) }
            }
            return snapshot() to events
        }

        val piece = activePiece ?: return snapshot() to emptyList()

        if (shouldDropGravity) {
            val below = piece.copy(row = piece.row + 1)
            if (isValidPosition(below)) {
                activePiece = below
                lastMoveWasRotation = false
                updateGroundedState()
            }
        }

        updateGroundedState()
        if (isGrounded) {
            lockElapsedMs += deltaMs
            if (lockElapsedMs >= LOCK_DELAY_MS) {
                events.addAll(lockActivePiece(fromHardDrop = false))
            }
        }

        return snapshot() to events
    }

    private fun lockActivePiece(fromHardDrop: Boolean): List<SoundEvent> {
        val piece = activePiece ?: return emptyList()
        val events = mutableListOf<SoundEvent>()
        val isTSpin = detectTSpin(piece)

        for (cell in piece.worldCells()) {
            if (cell.row in 0 until TOTAL_ROWS && cell.col in 0 until BOARD_COLS) {
                grid[cell.row][cell.col] = piece.type
            }
        }
        activePiece = null
        isGrounded = false
        lockElapsedMs = 0L
        lockResets = 0
        holdUsed = false

        val fullRows = (0 until TOTAL_ROWS).filter { r ->
            grid[r].all { it != null }
        }

        if (fullRows.isNotEmpty()) {
            val count = fullRows.size
            val prevLevel = level
            lines += count
            combo += 1
            if (combo > maxCombo) maxCombo = combo

            val isDifficult = count == 4 || isTSpin
            val basePoints = when {
                isTSpin && count == 1 -> 800L
                isTSpin && count == 2 -> 1200L
                isTSpin && count == 3 -> 1600L
                count == 1 -> 100L
                count == 2 -> 300L
                count == 3 -> 500L
                count >= 4 -> 800L
                else -> 0L
            }
            val b2bMultiplier = if (isDifficult && backToBack) 1.5 else 1.0
            val lineScore = (basePoints * level * b2bMultiplier).toLong()
            val comboBonus = if (combo > 0) 50L * combo * level else 0L
            score += lineScore + comboBonus

            if (count == 4) tetrises += 1L
            if (isTSpin) tSpins += 1L
            backToBack = isDifficult

            if (mode == GameMode.MARATHON) {
                val computedLevel = startLevel + (lines / 10L).toInt()
                if (computedLevel > level) {
                    level = computedLevel
                }
            }

            val title = when {
                isTSpin && count == 1 -> "T-SPIN SINGLE!"
                isTSpin && count == 2 -> "T-SPIN DOUBLE!"
                isTSpin && count == 3 -> "T-SPIN TRIPLE!"
                count == 4 -> "TETRIS!"
                count == 3 -> "TRIPLE!"
                count == 2 -> "DOUBLE!"
                else -> "SINGLE"
            }
            val extras = buildList {
                if (isDifficult && b2bMultiplier > 1.0) add("B2B x1.5")
                if (combo > 0) add("KOMBO x${combo + 1}")
            }.joinToString(" • ").ifEmpty { "+${lineScore + comboBonus}" }

            lastCallout = ActionCallout(
                id = ++calloutSeq,
                title = title,
                subtitle = extras,
                isSpecial = count == 4 || isTSpin || combo >= 2,
            )

            clearingRows = fullRows
            clearingTimerMs = 170L

            when {
                isTSpin -> events.add(SoundEvent.T_SPIN)
                count == 4 -> events.add(SoundEvent.TETRIS)
                else -> events.add(SoundEvent.LINE_CLEAR)
            }
            if (level > prevLevel) {
                events.add(SoundEvent.LEVEL_UP)
            }
        } else {
            combo = -1
            if (isTSpin) {
                val pts = 400L * level
                score += pts
                lastCallout = ActionCallout(
                    id = ++calloutSeq,
                    title = "T-SPIN",
                    subtitle = "+$pts",
                    isSpecial = true,
                )
            }
            events.add(if (fromHardDrop) SoundEvent.HARD_DROP else SoundEvent.LOCK)
            spawnNextPiece()?.let { events.add(it) }
        }

        return events
    }

    private fun finalizeLineClear() {
        val clearedSet = clearingRows.toSet()
        val remaining = mutableListOf<Array<TetrominoType?>>()
        for (r in 0 until TOTAL_ROWS) {
            if (r !in clearedSet) {
                remaining.add(grid[r])
            }
        }
        val emptyCount = TOTAL_ROWS - remaining.size
        for (r in 0 until emptyCount) {
            grid[r] = arrayOfNulls(BOARD_COLS)
        }
        for (i in remaining.indices) {
            grid[emptyCount + i] = remaining[i]
        }
        clearingRows = emptyList()
        clearingTimerMs = 0L
    }

    private fun detectTSpin(piece: ActivePiece): Boolean {
        if (piece.type != TetrominoType.T || !lastMoveWasRotation) return false
        val centerRow = piece.row + 1
        val centerCol = piece.col + 1
        val corners = listOf(
            CellPos(centerRow - 1, centerCol - 1),
            CellPos(centerRow - 1, centerCol + 1),
            CellPos(centerRow + 1, centerCol - 1),
            CellPos(centerRow + 1, centerCol + 1),
        )
        val occupiedCorners = corners.count { pos ->
            pos.row < 0 || pos.row >= TOTAL_ROWS || pos.col < 0 || pos.col >= BOARD_COLS ||
                grid[pos.row][pos.col] != null
        }
        return occupiedCorners >= 3
    }

    private fun spawnNextPiece(): SoundEvent? {
        if (bag.size < 7) refillBag()
        val nextType = bag.removeFirst()
        return spawnType(nextType)
    }

    private fun spawnType(type: TetrominoType): SoundEvent? {
        val spawned = ActivePiece(
            type = type,
            row = 0,
            col = type.spawnCol,
            rotation = 0,
        )
        val nudged = if (isValidPosition(spawned)) {
            val stepDown = spawned.copy(row = 1)
            if (isValidPosition(stepDown)) stepDown else spawned
        } else {
            null
        }

        if (nudged == null) {
            activePiece = null
            status = PlayStatus.GAME_OVER
            return SoundEvent.GAME_OVER
        }
        activePiece = nudged
        lastMoveWasRotation = false
        lastRotationKickIndex = 0
        lockElapsedMs = 0L
        lockResets = 0
        updateGroundedState()
        return null
    }

    private fun refillBag() {
        val shuffled = TetrominoType.entries.toMutableList()
        shuffled.shuffle(random)
        bag.addAll(shuffled)
    }

    private fun isValidPosition(piece: ActivePiece): Boolean {
        for (cell in piece.worldCells()) {
            if (cell.col !in 0 until BOARD_COLS) return false
            if (cell.row !in 0 until TOTAL_ROWS) return false
            if (grid[cell.row][cell.col] != null) return false
        }
        return true
    }

    private fun updateGroundedState() {
        val piece = activePiece
        if (piece == null) {
            isGrounded = false
            return
        }
        val below = piece.copy(row = piece.row + 1)
        isGrounded = !isValidPosition(below)
        if (!isGrounded) {
            lockElapsedMs = 0L
        }
    }

    private fun resetLockIfGrounded() {
        if (isGrounded && lockResets < MAX_LOCK_RESETS) {
            lockElapsedMs = 0L
            lockResets++
        }
    }

    private fun computeGhostRow(): Int? {
        val piece = activePiece ?: return null
        var curr = piece
        while (true) {
            val next = curr.copy(row = curr.row + 1)
            if (isValidPosition(next)) {
                curr = next
            } else {
                break
            }
        }
        return curr.row
    }

    fun snapshot(): GameSnapshot {
        val visibleBoard = (BUFFER_ROWS until TOTAL_ROWS).map { r ->
            grid[r].toList()
        }
        val nextList = bag.take(3)
        val visibleClearing = clearingRows.map { it - BUFFER_ROWS }.filter { it >= 0 }
        return GameSnapshot(
            board = visibleBoard,
            activePiece = activePiece,
            ghostRow = computeGhostRow(),
            nextPieces = nextList,
            holdPiece = holdPiece,
            holdUsed = holdUsed,
            status = status,
            mode = mode,
            startLevel = startLevel,
            level = level,
            score = score,
            lines = lines,
            tetrises = tetrises,
            tSpins = tSpins,
            combo = combo,
            maxCombo = maxCombo,
            backToBack = backToBack,
            elapsedMs = elapsedMs,
            clearingRows = visibleClearing,
            lastCallout = lastCallout,
            isGrounded = isGrounded,
            lockProgress = if (isGrounded) (lockElapsedMs.toFloat() / LOCK_DELAY_MS).coerceIn(0f, 1f) else 0f,
            isNewRecord = isNewRecord,
        )
    }
}
