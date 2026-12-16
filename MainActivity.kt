package com.example

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.TetrisRepository
import com.example.data.UiState
import com.example.game.MusicSelection
import com.example.game.SoundEvent
import com.example.ui.TetrisViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.PlayArenaScreen
import com.example.ui.screens.ScoresScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TetraRushTheme
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AppTab {
    PLAY,
    SCORES,
    SETTINGS,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TetraRushTheme {
                AppNavigation()
            }
        }
    }
}

private data class AppBootstrap(
    val db: FirebaseFirestore,
    val prefs: SharedPreferences,
    val musicEnabled: Boolean,
    val musicSelection: MusicSelection,
)

@Composable
fun AppNavigation() {
    val authState by produceState<FirebaseAuth?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { Firebase.auth }
    }
    val auth = authState
    if (auth == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidObsidian),
        )
        return
    }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedAppGate(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
                userEmail = user.email,
            )
        }
    }
}

@Composable
private fun AuthenticatedAppGate(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
) {
    val context = LocalContext.current
    val bootstrap by produceState<AppBootstrap?>(initialValue = null, currentUserId) {
        value = withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val prefs = appContext.getSharedPreferences("tetrarush_prefs", Context.MODE_PRIVATE)
            AppBootstrap(
                db = db,
                prefs = prefs,
                musicEnabled = prefs.getBoolean("music_enabled", true),
                musicSelection = MusicSelection.fromName(prefs.getString("music_selection", null)),
            )
        }
    }

    val ready = bootstrap
    if (ready == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidObsidian),
        )
        return
    }

    AuthenticatedAppContent(
        currentUserId = currentUserId,
        userDisplayName = userDisplayName,
        userEmail = userEmail,
        bootstrap = ready,
    )
}

@Composable
private fun AuthenticatedAppContent(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    bootstrap: AppBootstrap,
) {
    val viewModel: TetrisViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                TetrisViewModel(
                    repository = TetrisRepository(bootstrap.db),
                    currentUserId = currentUserId,
                    fallbackDisplayName = userDisplayName,
                    initialMusicEnabled = bootstrap.musicEnabled,
                    initialMusicSelection = bootstrap.musicSelection,
                    onSaveMusicPrefs = { enabled, selection ->
                        bootstrap.prefs.edit()
                            .putBoolean("music_enabled", enabled)
                            .putString("music_selection", selection.name)
                            .apply()
                    },
                )
            }
        },
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { lazy { CredentialManager.create(context) } }
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val runsState by viewModel.runsState.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val selectedStartLevel by viewModel.selectedStartLevel.collectAsStateWithLifecycle()
    val musicEnabled by viewModel.musicEnabled.collectAsStateWithLifecycle()
    val musicSelection by viewModel.musicSelection.collectAsStateWithLifecycle()
    val currentMusicTrack by viewModel.currentMusicTrack.collectAsStateWithLifecycle()
    val previewingTrack by viewModel.previewingTrack.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.PLAY) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Auto-pause active game and stop music preview when app goes to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.stopPreview()
                viewModel.pauseGame()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.hapticTrigger.collect { event ->
            when (event) {
                SoundEvent.HARD_DROP,
                SoundEvent.TETRIS,
                SoundEvent.T_SPIN,
                SoundEvent.VICTORY -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                SoundEvent.LINE_CLEAR,
                SoundEvent.ROTATE,
                SoundEvent.HOLD -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                else -> Unit
            }
        }
    }

    LaunchedEffect(errorBanner) {
        val msg = errorBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissError()
        }
    }

    if (currentTab != AppTab.PLAY) {
        BackHandler { currentTab = AppTab.PLAY }
    }

    val profile = (profileState as? UiState.Success)?.data
    val bestScore = profile?.bestScore ?: 0L
    val showGhost = profile?.ghostPieceEnabled ?: true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = VoidObsidian,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = DeepNavySurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        NavigationBarItem(
                            selected = currentTab == AppTab.PLAY,
                            onClick = {
                                viewModel.stopPreview()
                                currentTab = AppTab.PLAY
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.PLAY) Icons.Filled.Gamepad else Icons.Outlined.Gamepad,
                                    contentDescription = stringResource(R.string.nav_play),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_play)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NeonCyan,
                                selectedTextColor = NeonCyan,
                                indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                            modifier = Modifier.testTag("nav_play"),
                        )
                        NavigationBarItem(
                            selected = currentTab == AppTab.SCORES,
                            onClick = {
                                viewModel.stopPreview()
                                viewModel.pauseGame()
                                currentTab = AppTab.SCORES
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.SCORES) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents,
                                    contentDescription = stringResource(R.string.nav_scores),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_scores)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NeonCyan,
                                selectedTextColor = NeonCyan,
                                indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                            modifier = Modifier.testTag("nav_scores"),
                        )
                        NavigationBarItem(
                            selected = currentTab == AppTab.SETTINGS,
                            onClick = {
                                viewModel.pauseGame()
                                currentTab = AppTab.SETTINGS
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.nav_settings),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NeonCyan,
                                selectedTextColor = NeonCyan,
                                indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                            modifier = Modifier.testTag("nav_settings"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = DeepNavySurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        NavigationRailItem(
                            selected = currentTab == AppTab.PLAY,
                            onClick = {
                                viewModel.stopPreview()
                                currentTab = AppTab.PLAY
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.PLAY) Icons.Filled.Gamepad else Icons.Outlined.Gamepad,
                                    contentDescription = stringResource(R.string.nav_play),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_play)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = NeonCyan,
                                selectedTextColor = NeonCyan,
                                indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                        )
                        NavigationRailItem(
                            selected = currentTab == AppTab.SCORES,
                            onClick = {
                                viewModel.stopPreview()
                                viewModel.pauseGame()
                                currentTab = AppTab.SCORES
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.SCORES) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents,
                                    contentDescription = stringResource(R.string.nav_scores),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_scores)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = NeonCyan,
                                selectedTextColor = NeonCyan,
                                indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                        )
                        NavigationRailItem(
                            selected = currentTab == AppTab.SETTINGS,
                            onClick = {
                                viewModel.pauseGame()
                                currentTab = AppTab.SETTINGS
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.nav_settings),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = NeonCyan,
                                selectedTextColor = NeonCyan,
                                indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AppTab.PLAY -> PlayArenaScreen(
                            snapshot = gameState,
                            bestScore = bestScore,
                            showGhostPiece = showGhost,
                            musicEnabled = musicEnabled,
                            musicSelection = musicSelection,
                            currentMusicTrack = currentMusicTrack,
                            selectedMode = selectedMode,
                            selectedStartLevel = selectedStartLevel,
                            onSelectMode = viewModel::selectMode,
                            onSelectStartLevel = viewModel::selectStartLevel,
                            onToggleMusic = viewModel::setMusicEnabled,
                            onSelectMusic = viewModel::selectMusic,
                            onSkipMusicTrack = viewModel::skipMusicTrack,
                            onStartGame = viewModel::startNewGame,
                            onPause = viewModel::pauseGame,
                            onResume = viewModel::resumeGame,
                            onReturnToModeSelect = viewModel::returnToModeSelect,
                            onMoveLeft = viewModel::moveLeft,
                            onMoveRight = viewModel::moveRight,
                            onRotateCW = viewModel::rotateCW,
                            onRotateCCW = viewModel::rotateCCW,
                            onSoftDrop = viewModel::softDrop,
                            onHardDrop = viewModel::hardDrop,
                            onHold = viewModel::holdPiece,
                        )
                        AppTab.SCORES -> ScoresScreen(
                            profileState = profileState,
                            runsState = runsState,
                            onDeleteRun = viewModel::deleteRun,
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            profile = profile,
                            userEmail = userEmail,
                            musicEnabled = musicEnabled,
                            musicSelection = musicSelection,
                            previewingTrack = previewingTrack,
                            onToggleMusic = viewModel::setMusicEnabled,
                            onSelectMusic = viewModel::selectMusic,
                            onTogglePreviewTrack = viewModel::togglePreviewTrack,
                            onTogglePreferences = viewModel::updatePreferences,
                            onSignOut = {
                                viewModel.stopPreview()
                                viewModel.pauseGame()
                                signOut(credentialManager.value, scope)
                            },
                        )
                    }
                }
            }
        }
    }
}
