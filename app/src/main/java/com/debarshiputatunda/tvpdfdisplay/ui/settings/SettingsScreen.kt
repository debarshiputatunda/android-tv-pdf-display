package com.debarshiputatunda.tvpdfdisplay.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.debarshiputatunda.tvpdfdisplay.core.model.DisplaySettings
import com.debarshiputatunda.tvpdfdisplay.core.model.OrientationMode
import com.debarshiputatunda.tvpdfdisplay.core.model.SlideshowBackground
import com.debarshiputatunda.tvpdfdisplay.startup.TvStartupStatus
import com.debarshiputatunda.tvpdfdisplay.ui.components.TvActionButton
import com.debarshiputatunda.tvpdfdisplay.ui.theme.toComposeColor

data class SettingsUiState(
    val settings: DisplaySettings,
    val startupStatus: TvStartupStatus = TvStartupStatus(),
    val startupSetupMessage: String? = null,
)

sealed interface SettingsAction {
    data class SetDwell(val valueMs: Long) : SettingsAction

    data class SetPageTransition(val valueMs: Int) : SettingsAction

    data class SetPdfTransition(val valueMs: Int) : SettingsAction

    data class SetOrientation(val mode: OrientationMode) : SettingsAction

    data class SetSlideshowBackground(val background: SlideshowBackground) : SettingsAction

    data object RequestBootResume : SettingsAction

    data object DisableBootResume : SettingsAction

    data object EnableHomeLauncher : SettingsAction

    data object OpenHomeSettings : SettingsAction

    data object RemoveHomeLauncher : SettingsAction

    data object OpenAndroidSettings : SettingsAction

    data object Back : SettingsAction
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings-list")
            .padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Text(
                text = "Display settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            TimingStepper(
                title = "Page duration",
                value = "${settings.dwellMs / 1_000} seconds",
                decreaseDescription = "Decrease page duration",
                increaseDescription = "Increase page duration",
                onDecrease = {
                    if (settings.dwellMs > 5_000L) {
                        onAction(SettingsAction.SetDwell(settings.dwellMs - 5_000L))
                    }
                },
                onIncrease = {
                    if (settings.dwellMs < 3_600_000L) {
                        onAction(SettingsAction.SetDwell(settings.dwellMs + 5_000L))
                    }
                },
            )
        }
        item {
            TimingStepper(
                title = "Transition between pages",
                value = "${settings.pageTransitionMs} ms",
                decreaseDescription = "Decrease page transition",
                increaseDescription = "Increase page transition",
                onDecrease = {
                    onAction(SettingsAction.SetPageTransition((settings.pageTransitionMs - 100).coerceAtLeast(0)))
                },
                onIncrease = {
                    onAction(SettingsAction.SetPageTransition((settings.pageTransitionMs + 100).coerceAtMost(5_000)))
                },
            )
        }
        item {
            TimingStepper(
                title = "Transition between PDFs",
                value = "${settings.pdfTransitionMs} ms",
                decreaseDescription = "Decrease PDF transition",
                increaseDescription = "Increase PDF transition",
                onDecrease = {
                    onAction(SettingsAction.SetPdfTransition((settings.pdfTransitionMs - 100).coerceAtLeast(0)))
                },
                onIncrease = {
                    onAction(SettingsAction.SetPdfTransition((settings.pdfTransitionMs + 100).coerceAtMost(5_000)))
                },
            )
        }
        item {
            BackgroundChoiceSection(settings, onAction)
        }
        item {
            Text("Screen orientation", fontWeight = FontWeight.Bold)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrientationChoice("Auto", OrientationMode.AUTO, settings, onAction)
                OrientationChoice(
                    "Portrait clockwise",
                    OrientationMode.PORTRAIT_CLOCKWISE,
                    settings,
                    onAction,
                )
                OrientationChoice(
                    "Portrait counter-clockwise",
                    OrientationMode.PORTRAIT_COUNTER_CLOCKWISE,
                    settings,
                    onAction,
                )
                OrientationChoice("Landscape", OrientationMode.LANDSCAPE, settings, onAction)
            }
        }
        item {
            StartupAndHomeSection(
                state = state,
                onAction = onAction,
            )
        }
        item {
            TvActionButton(
                text = "Return home",
                onClick = { onAction(SettingsAction.Back) },
                primary = true,
            )
        }
    }
}

@Composable
private fun BackgroundChoiceSection(
    settings: DisplaySettings,
    onAction: (SettingsAction) -> Unit,
) {
    Text("Slideshow background", fontWeight = FontWeight.Bold)
    Text(
        "Fills unused space around fitted PDF pages.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SlideshowBackground.entries.forEach { background ->
            val label = when (background) {
                SlideshowBackground.WHITE -> "White"
                SlideshowBackground.BLACK -> "Black"
                SlideshowBackground.DARK_GRAY -> "Dark Gray"
                SlideshowBackground.LIGHT_GRAY -> "Light Gray"
                SlideshowBackground.ACCENT_ORANGE -> "Accent Orange"
                SlideshowBackground.ACCENT_RED -> "Accent Red"
            }
            Button(
                onClick = { onAction(SettingsAction.SetSlideshowBackground(background)) },
                enabled = settings.slideshowBackground != background,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    Modifier
                        .size(22.dp)
                        .background(background.toComposeColor()),
                )
                Text(label, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

@Composable
private fun StartupAndHomeSection(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
) {
    val settings = state.settings
    val status = state.startupStatus
    val bootEnabled = settings.bootResume && status.overlayGranted
    val bootStatus = when {
        bootEnabled -> "Enabled"
        !status.overlayGranted -> "Permission required"
        else -> "Disabled"
    }
    val homeStatus = when {
        status.isDefaultHome -> "Selected as Home"
        status.homeAliasEnabled -> "Available but not selected"
        else -> "Not offered"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Startup and Home",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text("Launch after boot", fontWeight = FontWeight.SemiBold)
        Text(
            text = bootStatus,
            color = if (bootEnabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        TvActionButton(
            text = if (bootEnabled) {
                "Disable launch after boot"
            } else {
                "Allow launch after boot"
            },
            onClick = {
                onAction(
                    if (bootEnabled) {
                        SettingsAction.DisableBootResume
                    } else {
                        SettingsAction.RequestBootResume
                    },
                )
            },
        )

        Text(
            text = "TV Home launcher",
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(homeStatus, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = "Selecting TV PDF Display as Home changes what the remote Home button opens.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when {
            !status.homeAliasEnabled -> TvActionButton(
                text = "Use as TV Home launcher",
                onClick = { onAction(SettingsAction.EnableHomeLauncher) },
            )
            status.isDefaultHome -> TvActionButton(
                text = "Change TV Home app",
                onClick = { onAction(SettingsAction.OpenHomeSettings) },
            )
            else -> {
                TvActionButton(
                    text = "Choose Home app",
                    onClick = { onAction(SettingsAction.OpenHomeSettings) },
                )
                TvActionButton(
                    text = "Remove Home launcher option",
                    onClick = { onAction(SettingsAction.RemoveHomeLauncher) },
                )
            }
        }

        TvActionButton(
            text = "Open Android TV settings",
            onClick = { onAction(SettingsAction.OpenAndroidSettings) },
        )

        state.startupSetupMessage?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun TimingStepper(
    title: String,
    value: String,
    decreaseDescription: String,
    increaseDescription: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Text(title, fontWeight = FontWeight.Bold)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = onDecrease,
            modifier = Modifier.semantics { contentDescription = decreaseDescription },
        ) { Text("−", style = MaterialTheme.typography.headlineMedium) }
        Text(value, style = MaterialTheme.typography.titleLarge)
        IconButton(
            onClick = onIncrease,
            modifier = Modifier.semantics { contentDescription = increaseDescription },
        ) { Text("+", style = MaterialTheme.typography.headlineMedium) }
    }
}

@Composable
private fun OrientationChoice(
    label: String,
    mode: OrientationMode,
    settings: DisplaySettings,
    onAction: (SettingsAction) -> Unit,
) {
    Button(
        onClick = { onAction(SettingsAction.SetOrientation(mode)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = settings.orientation != mode,
    ) { Text(label) }
}
