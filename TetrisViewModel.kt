package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameMode
import com.example.data.GameRun
import com.example.data.TetrisRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.game.BackgroundMusicPlayer
import com.example.game.GameSnapshot
import com.example.game.MusicSelection
import com.example.game.MusicTrack
import com.example.game.PlayStatus
import com.example.game.SoundEffects
import com.example.game.SoundEvent
import com.example.game.TetrisEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TetrisViewModel(
    private val repository: TetrisRepository,
    private val currentUserId: String,
    private val fallbackDisplayName: String?,
    initialMusicEnabled: Boolean = true,
    initialMusicSelection: MusicSelection = MusicSelection.AUTO_ALL,
    private val onSaveMusicPrefs: (enabled: Boolean, selection: MusicSelection) -> Unit = { _, _ -> },
) : ViewModel() {

    private val engine = TetrisEngine()
    private val soundEffects = SoundEffects()
    private val backgroundMusic = BackgroundMusicPlayer().apply {
        setSelection(initialMusicSelection)
    }
    private var gameLoopJob: Job? = null
    private var runRecorded = false

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user profile", rootError)
            emit(UiState.Error(rootError.message ?: "Profil yüklenemedi"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val runsState: StateFlow<UiState<List<GameRun>>> = repository.observeRecentRuns(currentUserId)
        .map<List<GameRun>, UiState<List<GameRun>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing game runs", rootError)
            emit(UiState.Error(rootError.message ?: "Skor geçmişi yüklenemedi"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val _gameState = MutableStateFlow(engine.snapshot())
    val gameState: StateFlow<GameSnapshot> = _gameState.asStateFlow()

    private val _hapticTrigger = MutableSharedFlow<SoundEvent>(extraBufferCapacity = 16)
    val hapticTrigger: SharedFlow<SoundEvent> = _hapticTrigger.asSharedFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.MARATHON)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _selectedStartLevel = MutableStateFlow(1)
    val selectedStartLevel: StateFlow<Int> = _selectedStartLevel.asStateFlow()

    private val _musicEnabled = MutableStateFlow(initialMusicEnabled)
    val musicEnabled: StateFlow<Boolean> = _musicEnabled.asStateFlow()

    private val _musicSelection = MutableStateFlow(initialMusicSelection)
    val musicSelection: StateFlow<MusicSelection> = _musicSelection.asStateFlow()

    val currentMusicTrack: StateFlow<MusicTrack> = backgroundMusic.currentTrack

    private val _previewingTrack = MutableStateFlow<MusicTrack?>(null)
    val previewingTrack: StateFlow<MusicTrack?> = _previewingTrack.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfile(currentUserId, fallbackDisplayName)
            result.onFailure { e ->
                _errorBanner.value = e.localizedMessage ?: "Profil oluşturulamadı"
            }
        }
    }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? UiState.Success)?.data

    private fun isSoundOn(): Boolean = currentProfile()?.soundEnabled ?: true
    private fun isHapticsOn(): Boolean = currentProfile()?.hapticsEnabled ?: true
    fun isGhostOn(): Boolean = currentProfile()?.ghostPieceEnabled ?: true

    fun selectMode(mode: GameMode) {
        _selectedMode.value = mode
        engine.setModeSelection(mode, _selectedStartLevel.value)
        _gameState.value = engine.snapshot()
    }

    fun selectStartLevel(level: Int) {
        val clamped = level.coerceIn(1, 10)
        _selectedStartLevel.value = clamped
        engine.setModeSelection(_selectedMode.value, clamped)
        _gameState.value = engine.snapshot()
    }

    fun startNewGame() {
        runRecorded = false
        _previewingTrack.value = null
        backgroundMusic.stopAndReset()
        _gameState.value = engine.startNewGame(_selectedMode.value, _selectedStartLevel.value)
        launchGameLoop()
        syncMusicPlayback()
    }

    fun pauseGame() {
        if (_gameState.value.status == PlayStatus.PLAYING) {
            gameLoopJob?.cancel()
            _gameState.value = engine.pause()
            syncMusicPlayback()
        }
    }

    fun resumeGame() {
        if (_gameState.value.status == PlayStatus.PAUSED) {
            _previewingTrack.value = null
            _gameState.value = engine.resume()
            launchGameLoop()
            syncMusicPlayback()
        }
    }

    fun returnToModeSelect() {
        gameLoopJob?.cancel()
        _gameState.value = engine.returnToModeSelect()
        syncMusicPlayback()
    }

    fun setMusicEnabled(enabled: Boolean) {
        _musicEnabled.value = enabled
        if (!enabled) {
            _previewingTrack.value = null
        }
        onSaveMusicPrefs(enabled, _musicSelection.value)
        syncMusicPlayback()
    }

    fun selectMusic(selection: MusicSelection) {
        _musicSelection.value = selection
        backgroundMusic.setSelection(selection)
        onSaveMusicPrefs(_musicEnabled.value, selection)
    }

    fun skipMusicTrack() {
        backgroundMusic.skipToNextTrack()
        if (_musicSelection.value != MusicSelection.AUTO_ALL) {
            val nextSelection = when (backgroundMusic.currentTrack.value) {
                MusicTrack.STARLIGHT_NOSTALGIA -> MusicSelection.STARLIGHT_NOSTALGIA
                MusicTrack.NEON_HORIZON -> MusicSelection.NEON_HORIZON
                MusicTrack.PULSE_MATRIX -> MusicSelection.PULSE_MATRIX
                MusicTrack.COSMIC_DRIFT -> MusicSelection.COSMIC_DRIFT
            }
            _musicSelection.value = nextSelection
            backgroundMusic.setSelection(nextSelection)
            onSaveMusicPrefs(_musicEnabled.value, nextSelection)
        }
    }

    fun togglePreviewTrack(track: MusicTrack) {
        if (_previewingTrack.value == track) {
            _previewingTrack.value = null
            syncMusicPlayback()
        } else {
            _previewingTrack.value = track
            backgroundMusic.start(previewTrack = track)
        }
    }

    fun stopPreview() {
        if (_previewingTrack.value != null) {
            _previewingTrack.value = null
            syncMusicPlayback()
        }
    }

    private fun syncMusicPlayback() {
        if (_previewingTrack.value != null) return
        val status = _gameState.value.status
        when {
            !_musicEnabled.value -> backgroundMusic.pause()
            status == PlayStatus.PLAYING -> backgroundMusic.start()
            status == PlayStatus.PAUSED -> backgroundMusic.pause()
            else -> backgroundMusic.stopAndReset()
        }
    }

    fun moveLeft() {
        val (snap, ev) = engine.moveHorizontal(-1)
        _gameState.value = snap
        emitEvent(ev)
    }

    fun moveRight() {
        val (snap, ev) = engine.moveHorizontal(1)
        _gameState.value = snap
        emitEvent(ev)
    }

    fun rotateCW() {
        val (snap, ev) = engine.rotate(clockwise = true)
        _gameState.value = snap
        emitEvent(ev)
    }

    fun rotateCCW() {
        val (snap, ev) = engine.rotate(clockwise = false)
        _gameState.value = snap
        emitEvent(ev)
    }

    fun softDrop() {
        val (snap, ev) = engine.softDropStep()
        _gameState.value = snap
        emitEvent(ev)
    }

    fun hardDrop() {
        val (snap, events) = engine.hardDrop()
        handlePostStepSnapshot(snap, events)
    }

    fun holdPiece() {
        val (snap, ev) = engine.hold()
        _gameState.value = snap
        emitEvent(ev)
    }

    fun updatePreferences(
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        ghostPieceEnabled: Boolean,
    ) {
        viewModelScope.launch {
            val result = repository.updatePreferences(
                userId = currentUserId,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                ghostPieceEnabled = ghostPieceEnabled,
                fallbackDisplayName = fallbackDisplayName,
            )
            result.onFailure { e ->
                _errorBanner.value = e.localizedMessage ?: "Ayarlar kaydedilemedi"
            }
        }
    }

    fun deleteRun(runId: String) {
        viewModelScope.launch {
            val result = repository.deleteRun(currentUserId, runId)
            result.onFailure { e ->
                _errorBanner.value = e.localizedMessage ?: "Kayıt silinemedi"
            }
        }
    }

    fun dismissError() {
        _errorBanner.value = null
    }

    private fun launchGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            var lastTickTime = System.currentTimeMillis()
            var gravityAccumulator = 0L
            while (_gameState.value.status == PlayStatus.PLAYING) {
                delay(16L)
                val now = System.currentTimeMillis()
                val delta = (now - lastTickTime).coerceIn(1L, 80L)
                lastTickTime = now

                gravityAccumulator += delta
                val gravityStep = engine.gravityIntervalMs()
                val shouldDrop = gravityAccumulator >= gravityStep
                if (shouldDrop) {
                    gravityAccumulator %= gravityStep
                }

                val (snap, events) = engine.tick(delta, shouldDrop)
                handlePostStepSnapshot(snap, events)
            }
        }
    }

    private fun handlePostStepSnapshot(snap: GameSnapshot, events: List<SoundEvent>) {
        val finished = snap.status == PlayStatus.GAME_OVER || snap.status == PlayStatus.VICTORY
        if (finished && !runRecorded) {
            runRecorded = true
            gameLoopJob?.cancel()
            val profile = currentProfile()
            val isNewBest = snap.score > (profile?.bestScore ?: 0L)
            if (isNewBest && snap.score > 0L) {
                engine.markNewRecord()
            }
            _gameState.value = engine.snapshot()
            syncMusicPlayback()
            recordRunToCloud(_gameState.value, profile)
        } else {
            _gameState.value = snap
        }
        events.forEach { emitEvent(it) }
    }

    private fun emitEvent(event: SoundEvent?) {
        if (event == null) return
        soundEffects.play(event, isSoundOn())
        if (isHapticsOn()) {
            _hapticTrigger.tryEmit(event)
        }
    }

    private fun recordRunToCloud(snap: GameSnapshot, profile: UserProfile?) {
        if (snap.score <= 0L && snap.lines <= 0L) return
        viewModelScope.launch {
            val result = repository.recordCompletedRun(
                userId = currentUserId,
                score = snap.score,
                lines = snap.lines,
                level = snap.level.toLong(),
                tetrises = snap.tetrises,
                tSpins = snap.tSpins,
                maxCombo = snap.maxCombo.toLong(),
                durationSec = (snap.elapsedMs / 1000L).coerceAtLeast(1L),
                mode = snap.mode,
                currentProfile = profile,
                fallbackDisplayName = fallbackDisplayName,
            )
            result.onFailure { e ->
                _errorBanner.value = e.localizedMessage ?: "Skor buluta kaydedilemedi"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        gameLoopJob?.cancel()
        backgroundMusic.release()
        soundEffects.release()
    }

    private companion object {
        const val TAG = "TetrisViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
