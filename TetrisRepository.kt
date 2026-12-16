package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class TetrisRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Devam etmek için Google hesabıyla giriş yapılmalı.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Kullanıcı kimliği uyuşmuyor." }
        val docRef = db.collection("users").document(uid)
        docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(ex, OperationType.GET, docRef.path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeRecentRuns(userId: String): Flow<List<GameRun>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Kullanıcı kimliği uyuşmuyor." }
        val path = "users/$uid/runs"
        db.collection("users").document(uid).collection("runs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(25)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    GameRun::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(ex, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun ensureUserProfile(userId: String, rawDisplayName: String?): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Kullanıcı kimliği uyuşmuyor." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = rawDisplayName?.trim()?.take(60)?.takeIf { it.isNotEmpty() } ?: "Oyuncu"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "bestScore" to 0L,
                    "bestLines" to 0L,
                    "maxLevel" to 1L,
                    "gamesPlayed" to 0L,
                    "totalLines" to 0L,
                    "totalTetrises" to 0L,
                    "totalTSpins" to 0L,
                    "soundEnabled" to true,
                    "hapticsEnabled" to true,
                    "ghostPieceEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordCompletedRun(
        userId: String,
        score: Long,
        lines: Long,
        level: Long,
        tetrises: Long,
        tSpins: Long,
        maxCombo: Long,
        durationSec: Long,
        mode: GameMode,
        currentProfile: UserProfile?,
        fallbackDisplayName: String?,
    ): Result<Unit> {
        var docPath = "users/$userId/runs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Kullanıcı kimliği uyuşmuyor." }
            if (currentProfile == null) {
                ensureUserProfile(uid, fallbackDisplayName).getOrThrow()
            }

            val safeScore = score.coerceIn(0L, 100_000_000L)
            val safeLines = lines.coerceIn(0L, 100_000L)
            val safeLevel = level.coerceIn(1L, 99L)
            val safeTetrises = tetrises.coerceIn(0L, 10_000L)
            val safeTSpins = tSpins.coerceIn(0L, 10_000L)
            val safeCombo = maxCombo.coerceIn(0L, 10_000L)
            val safeDuration = durationSec.coerceIn(0L, 86_400L)

            val runRef = db.collection("users").document(uid).collection("runs").document()
            docPath = runRef.path
            val runPayload = mapOf(
                "userId" to uid,
                "score" to safeScore,
                "lines" to safeLines,
                "level" to safeLevel,
                "tetrises" to safeTetrises,
                "tSpins" to safeTSpins,
                "maxCombo" to safeCombo,
                "durationSec" to safeDuration,
                "mode" to mode.name,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            runRef.set(runPayload).await()

            val profileRef = db.collection("users").document(uid)
            docPath = profileRef.path
            val prev = currentProfile ?: UserProfile(userId = uid)
            val profileUpdate = mapOf(
                "bestScore" to max(prev.bestScore, safeScore).coerceIn(0L, 100_000_000L),
                "bestLines" to max(prev.bestLines, safeLines).coerceIn(0L, 1_000_000L),
                "maxLevel" to max(prev.maxLevel, safeLevel).coerceIn(1L, 99L),
                "gamesPlayed" to (prev.gamesPlayed + 1L).coerceIn(0L, 1_000_000L),
                "totalLines" to (prev.totalLines + safeLines).coerceIn(0L, 10_000_000L),
                "totalTetrises" to (prev.totalTetrises + safeTetrises).coerceIn(0L, 10_000_000L),
                "totalTSpins" to (prev.totalTSpins + safeTSpins).coerceIn(0L, 10_000_000L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            profileRef.update(profileUpdate).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        userId: String,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        ghostPieceEnabled: Boolean,
        fallbackDisplayName: String?,
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Kullanıcı kimliği uyuşmuyor." }
            ensureUserProfile(uid, fallbackDisplayName).getOrThrow()
            db.collection("users").document(uid).update(
                mapOf(
                    "soundEnabled" to soundEnabled,
                    "hapticsEnabled" to hapticsEnabled,
                    "ghostPieceEnabled" to ghostPieceEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRun(userId: String, runId: String): Result<Unit> {
        val docPath = "users/$userId/runs/$runId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Kullanıcı kimliği uyuşmuyor." }
            require(runId.isNotBlank()) { "Run ID boş olamaz." }
            db.collection("users").document(uid).collection("runs").document(runId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
