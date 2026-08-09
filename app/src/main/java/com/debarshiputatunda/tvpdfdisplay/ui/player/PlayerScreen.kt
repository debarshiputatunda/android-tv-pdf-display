package com.debarshiputatunda.tvpdfdisplay.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState
import com.debarshiputatunda.tvpdfdisplay.core.model.SlideshowBackground
import com.debarshiputatunda.tvpdfdisplay.playback.RenderedPage
import com.debarshiputatunda.tvpdfdisplay.ui.components.TvActionButton
import com.debarshiputatunda.tvpdfdisplay.ui.theme.PlayerBackground
import com.debarshiputatunda.tvpdfdisplay.ui.theme.toComposeColor
import kotlinx.coroutines.delay

data class PlayerUiState(
    val playbackState: PlaybackState,
    val renderedPage: RenderedPage?,
    val documentTitle: String,
    val slideshowBackground: SlideshowBackground,
)

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    onAction: (PlayerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rootFocus = remember { FocusRequester() }
    val paused = state.playbackState is PlaybackState.Paused
    var overlayVisible by remember { mutableStateOf(paused) }
    var exitDialogVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    LaunchedEffect(paused) {
        if (paused) overlayVisible = true
    }
    LaunchedEffect(overlayVisible, paused) {
        if (overlayVisible && !paused) {
            delay(OVERLAY_TIMEOUT_MS)
            overlayVisible = false
        }
    }
    BackHandler(enabled = !exitDialogVisible) {
        exitDialogVisible = true
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(state.slideshowBackground.toComposeColor())
            .testTag("player-root")
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val action = PlayerKeyHandler.action(
                    event.key.nativeKeyCode,
                    overlayVisible,
                ) ?: return@onPreviewKeyEvent false
                when (action) {
                    PlayerAction.ShowOverlay -> overlayVisible = true
                    PlayerAction.OpenExitDialog -> exitDialogVisible = true
                    else -> {
                        overlayVisible = true
                        onAction(action)
                    }
                }
                true
            },
        contentAlignment = Alignment.Center,
    ) {
        val page = state.renderedPage
        if (page != null && !page.bitmap.isRecycled) {
            Image(
                bitmap = page.bitmap.asImageBitmap(),
                contentDescription = "PDF page ${page.pageIndex + 1}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(PlayerBackground.copy(alpha = 0.94f))
                    .padding(24.dp),
            ) {
                if (state.playbackState is PlaybackState.RecoverableError) {
                    Text(
                        text = state.playbackState.message,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    CircularProgressIndicator()
                    Text(
                        text = "Loading PDF…",
                        modifier = Modifier.padding(top = 12.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }

        if (overlayVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(PlayerBackground.copy(alpha = 0.92f))
                    .padding(20.dp)
                    .testTag("player-overlay"),
            ) {
                Text(
                    text = state.documentTitle,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                )
                val cursor = when (val playback = state.playbackState) {
                    is PlaybackState.Loading -> playback.cursor
                    is PlaybackState.Playing -> playback.cursor
                    is PlaybackState.Paused -> playback.cursor
                    else -> null
                }
                Text(
                    text = cursor?.let { "Page ${it.pageIndex + 1}" } ?: "Playback status",
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(onClick = { onAction(PlayerAction.Previous) }, Modifier.weight(1f)) {
                        Text("Previous")
                    }
                    Button(onClick = { onAction(PlayerAction.TogglePause) }, Modifier.weight(1f)) {
                        Text(if (paused) "Resume" else "Pause")
                    }
                    Button(onClick = { onAction(PlayerAction.Next) }, Modifier.weight(1f)) {
                        Text("Next")
                    }
                    Button(onClick = { exitDialogVisible = true }, Modifier.weight(1f)) {
                        Text("Exit")
                    }
                }
            }
        }
    }

    if (exitDialogVisible) {
        ExitSlideshowDialog(
            onContinue = { exitDialogVisible = false },
            onPauseHome = {
                onAction(PlayerAction.PauseHome)
                exitDialogVisible = false
            },
            onStopReset = {
                onAction(PlayerAction.StopReset)
                exitDialogVisible = false
            },
        )
    }
}

@Composable
private fun ExitSlideshowDialog(
    onContinue: () -> Unit,
    onPauseHome: () -> Unit,
    onStopReset: () -> Unit,
) {
    val continueFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        continueFocus.requestFocus()
    }

    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 440.dp)
                .testTag("exit-dialog"),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Leave slideshow?",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Choose whether playback should continue, pause, or reset.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TvActionButton(
                    text = "Continue slideshow",
                    onClick = onContinue,
                    primary = true,
                    modifier = Modifier.focusRequester(continueFocus),
                )
                TvActionButton(
                    text = "Pause and return home",
                    onClick = onPauseHome,
                )
                TvActionButton(
                    text = "Stop and reset",
                    onClick = onStopReset,
                )
            }
        }
    }
}

private const val OVERLAY_TIMEOUT_MS = 5_000L
