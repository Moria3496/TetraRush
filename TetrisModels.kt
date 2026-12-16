package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GameMode(val label: String) {
    MARATHON("MARATHON"),
    SPRINT_40("SPRINT_40");

    companion object {
        fun fromRaw(raw: String?): GameMode =
            entries.firstOrNull { it.name == raw } ?: MARATHON
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Oyuncu",
    val bestScore: Long = 0L,
    val bestLines: Long = 0L,
    val maxLevel: Long = 1L,
    val gamesPlayed: Long = 0L,
    val totalLines: Long = 0L,
    val totalTetrises: Long = 0L,
    val totalTSpins: Long = 0L,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ghostPieceEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val score: Long = 0L,
    val lines: Long = 0L,
    val level: Long = 1L,
    val tetrises: Long = 0L,
    val tSpins: Long = 0L,
    val maxCombo: Long = 0L,
    val durationSec: Long = 0L,
    val mode: String = GameMode.MARATHON.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
