package com.debarshiputatunda.tvpdfdisplay

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.debarshiputatunda.tvpdfdisplay.ui.AppScreen
import com.debarshiputatunda.tvpdfdisplay.ui.AppViewModel
import com.debarshiputatunda.tvpdfdisplay.ui.components.TvActionButton
import com.debarshiputatunda.tvpdfdisplay.ui.home.HomeScreen
import com.debarshiputatunda.tvpdfdisplay.ui.orientation.OrientationPolicy
import com.debarshiputatunda.tvpdfdisplay.ui.orientation.RotatedDisplaySurface
import com.debarshiputatunda.tvpdfdisplay.ui.pages.PageSelectionScreen
import com.debarshiputatunda.tvpdfdisplay.ui.pages.PageSelectionUiState
import com.debarshiputatunda.tvpdfdisplay.ui.playlist.PlaylistScreen
import com.debarshiputatunda.tvpdfdisplay.ui.playlist.PlaylistUiState
import com.debarshiputatunda.tvpdfdisplay.ui.player.PlayerScreen
import com.debarshiputatunda.tvpdfdisplay.ui.player.PlayerUiState
import com.debarshiputatunda.tvpdfdisplay.ui.settings.SettingsScreen
import com.debarshiputatunda.tvpdfdisplay.ui.settings.SettingsUiState
import com.debarshiputatunda.tvpdfdisplay.ui.theme.TvPdfDisplayTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TvPdfDisplayApp(viewModel: AppViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.container.playbackController.state.collectAsStateWithLifecycle()
    val renderedPage by viewModel.container.playbackController.currentPage.collectAsStateWithLifecycle()
    val activity = LocalActivity.current ?: return
    val recoveryScope = rememberCoroutineScope()
    var recoveryJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(state.screen) {
        val insets = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (state.screen == AppScreen.PLAYER) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insets.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insets.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (state.screen == AppScreen.PLAYER) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                insets.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    TvPdfDisplayTheme {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (event.key != Key.Back) return@onPreviewKeyEvent false
                    when (event.type) {
                        KeyEventType.KeyDown -> if (recoveryJob == null) {
                            recoveryJob = recoveryScope.launch {
                                delay(ORIENTATION_RECOVERY_HOLD_MS)
                                viewModel.recoverOrientation()
                                recoveryJob = null
                            }
                        }
                        KeyEventType.KeyUp -> {
                            recoveryJob?.cancel()
                            recoveryJob = null
                        }
                    }
                    false
                },
        ) {
            val widthPx = constraints.maxWidth
            val heightPx = constraints.maxHeight
            @Suppress("DEPRECATION")
            val rotation = activity.windowManager.defaultDisplay.rotation
            val decision = OrientationPolicy.decide(
                state.settings.orientation,
                widthPx,
                heightPx,
                rotation,
            )
            SideEffect {
                if (activity.requestedOrientation != decision.requestedOrientation) {
                    activity.requestedOrientation = decision.requestedOrientation
                }
                viewModel.container.viewport.value = if (decision.swapConstraints) {
                    androidx.compose.ui.unit.IntSize(heightPx, widthPx)
                } else {
                    androidx.compose.ui.unit.IntSize(widthPx, heightPx)
                }
            }
            RotatedDisplaySurface(
                degrees = decision.fallbackDegrees,
                swapConstraints = decision.swapConstraints,
                modifier = Modifier.fillMaxSize(),
            ) {
                when (state.screen) {
                    AppScreen.HOME -> HomeScreen(state.home, viewModel::onHomeAction)
                    AppScreen.PLAYLIST -> PlaylistScreen(
                        state = PlaylistUiState(
                            items = state.playlist,
                            importMessages = state.importMessages,
                            importing = state.importing,
                        ),
                        onAction = viewModel::onPlaylistAction,
                        onImportUris = viewModel::importPdfs,
                    )
                    AppScreen.SETTINGS -> SettingsScreen(
                        state = SettingsUiState(
                            settings = state.settings,
                            startupStatus = state.startupStatus,
                            startupSetupMessage = state.startupSetupMessage,
                        ),
                        onAction = viewModel::onSettingsAction,
                    )
                    AppScreen.PAGE_SELECTION -> PageSelectionScreen(
                        state = PageSelectionUiState(
                            item = state.playlist.firstOrNull {
                                it.document.id == state.managedDocumentId
                            },
                            message = state.pageSelectionMessage,
                        ),
                        onAction = viewModel::onPageSelectionAction,
                    )
                    AppScreen.PLAYER -> {
                        val cursor = when (val playback = playbackState) {
                            is com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState.Loading -> playback.cursor
                            is com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState.Playing -> playback.cursor
                            is com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState.Paused -> playback.cursor
                            else -> null
                        }
                        PlayerScreen(
                            state = PlayerUiState(
                                playbackState = playbackState,
                                renderedPage = renderedPage,
                                documentTitle = state.playlist
                                    .find { it.document.id == cursor?.documentId }
                                    ?.document
                                    ?.title
                                    ?: "PDF slideshow",
                                slideshowBackground = state.settings.slideshowBackground,
                            ),
                            onAction = viewModel::onPlayerAction,
                        )
                    }
                }
            }
        }
    }
}

private const val ORIENTATION_RECOVERY_HOLD_MS = 5_000L

@Composable
private fun PlaceholderScreen(title: String, onHome: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        TvActionButton(
            text = "Return home",
            onClick = onHome,
            modifier = Modifier.padding(top = 24.dp),
        )
    }
}
