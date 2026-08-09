package com.debarshiputatunda.tvpdfdisplay.ui

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.debarshiputatunda.tvpdfdisplay.AppContainer
import com.debarshiputatunda.tvpdfdisplay.core.model.DisplaySettings
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import com.debarshiputatunda.tvpdfdisplay.data.catalog.ImportResult
import com.debarshiputatunda.tvpdfdisplay.data.catalog.PageVisibilityResult
import com.debarshiputatunda.tvpdfdisplay.startup.BootSetupDecision
import com.debarshiputatunda.tvpdfdisplay.startup.HomeRemovalDecision
import com.debarshiputatunda.tvpdfdisplay.startup.SystemLaunchDecision
import com.debarshiputatunda.tvpdfdisplay.startup.SystemLaunchSource
import com.debarshiputatunda.tvpdfdisplay.startup.TvStartupStatus
import com.debarshiputatunda.tvpdfdisplay.startup.decideBootSetup
import com.debarshiputatunda.tvpdfdisplay.startup.decideHomeRemoval
import com.debarshiputatunda.tvpdfdisplay.startup.decideSystemLaunch
import com.debarshiputatunda.tvpdfdisplay.ui.home.HomeAction
import com.debarshiputatunda.tvpdfdisplay.ui.home.HomeUiState
import com.debarshiputatunda.tvpdfdisplay.ui.pages.PageSelectionAction
import com.debarshiputatunda.tvpdfdisplay.ui.playlist.PlaylistAction
import com.debarshiputatunda.tvpdfdisplay.ui.player.PlayerAction
import com.debarshiputatunda.tvpdfdisplay.ui.settings.SettingsAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    PLAYLIST,
    SETTINGS,
    PAGE_SELECTION,
    PLAYER,
}

data class AppUiState(
    val screen: AppScreen = AppScreen.HOME,
    val playlist: List<PlaylistItem> = emptyList(),
    val settings: DisplaySettings = DisplaySettings(),
    val startupMessage: String? = null,
    val importMessages: List<String> = emptyList(),
    val importing: Boolean = false,
    val startupStatus: TvStartupStatus = TvStartupStatus(),
    val startupSetupMessage: String? = null,
    val managedDocumentId: String? = null,
    val pageSelectionMessage: String? = null,
) {
    val home: HomeUiState
        get() = HomeUiState(
            documentCount = playlist.count { it.document.available },
            selectedCount = playlist.count { it.selected && it.document.available },
            isLoading = playlist.isEmpty() && startupMessage == null,
            message = startupMessage,
        )
}

sealed interface StartupEffect {
    data class OpenSystemSettings(val intent: Intent) : StartupEffect
}

class AppViewModel(
    val container: AppContainer,
) : ViewModel() {
    private val screen = MutableStateFlow(AppScreen.HOME)
    private val startupMessage = MutableStateFlow<String?>(null)
    private val importMessages = MutableStateFlow<List<String>>(emptyList())
    private val importing = MutableStateFlow(false)
    private val startupStatus = MutableStateFlow(container.tvStartupController.status())
    private val startupSetupMessage = MutableStateFlow<String?>(null)
    private val managedDocumentId = MutableStateFlow<String?>(null)
    private val pageSelectionMessage = MutableStateFlow<String?>(null)
    private val mutableStartupEffects = MutableSharedFlow<StartupEffect>(extraBufferCapacity = 1)
    private var overlayPermissionRequestPending = false
    private var systemLaunchJob: Job? = null

    val startupEffects: SharedFlow<StartupEffect> = mutableStartupEffects.asSharedFlow()

    private val baseState = combine(
        screen,
        container.catalogRepository.observePlaylist(),
        container.settingsRepository.settings,
        startupMessage,
        startupStatus,
    ) { currentScreen, playlist, settings, message, currentStartupStatus ->
        AppUiState(
            screen = currentScreen,
            playlist = playlist,
            settings = settings,
            startupMessage = message,
            startupStatus = currentStartupStatus,
        )
    }

    private val pageManagementState = combine(
        managedDocumentId,
        pageSelectionMessage,
    ) { documentId, message -> documentId to message }

    val uiState: StateFlow<AppUiState> = combine(
        baseState,
        importMessages,
        importing,
        startupSetupMessage,
        pageManagementState,
    ) { base, messages, isImporting, setupMessage, pageManagement ->
        base.copy(
            importMessages = messages,
            importing = isImporting,
            startupSetupMessage = setupMessage,
            managedDocumentId = pageManagement.first,
            pageSelectionMessage = pageManagement.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppUiState(),
    )

    fun onHomeAction(action: HomeAction) {
        when (action) {
            HomeAction.START -> viewModelScope.launch {
                container.playbackController.start()
                screen.value = AppScreen.PLAYER
            }
            HomeAction.MANAGE_PLAYLIST,
            HomeAction.SELECT_PDFS,
            -> screen.value = AppScreen.PLAYLIST
            HomeAction.DISPLAY_SETTINGS -> screen.value = AppScreen.SETTINGS
        }
    }

    fun showHome() {
        screen.value = AppScreen.HOME
    }

    fun recoverOrientation() {
        viewModelScope.launch {
            val current = container.settingsRepository.settings.first()
            container.settingsRepository.updateSettings(
                current.copy(orientation = com.debarshiputatunda.tvpdfdisplay.core.model.OrientationMode.AUTO),
            )
        }
    }

    fun onPlaylistAction(action: PlaylistAction) {
        when (action) {
            is PlaylistAction.Toggle -> viewModelScope.launch {
                container.catalogRepository.setSelected(action.documentId, action.selected)
            }
            is PlaylistAction.Move -> viewModelScope.launch {
                container.catalogRepository.move(action.documentId, action.target)
            }
            is PlaylistAction.SetVariant -> viewModelScope.launch {
                container.catalogRepository.setVariant(action.familyId, action.variant)
                container.playbackController.reconcilePlaylist()
            }
            is PlaylistAction.ManagePages -> {
                managedDocumentId.value = action.documentId
                pageSelectionMessage.value = null
                screen.value = AppScreen.PAGE_SELECTION
            }
            is PlaylistAction.ConfirmRemove -> viewModelScope.launch {
                container.pdfImporter.remove(action.documentId)
            }
            PlaylistAction.DismissImportResults -> importMessages.value = emptyList()
            PlaylistAction.Back -> showHome()
        }
    }

    fun onPageSelectionAction(action: PageSelectionAction) {
        when (action) {
            is PageSelectionAction.TogglePage -> viewModelScope.launch {
                val documentId = managedDocumentId.value ?: return@launch
                val item = container.catalogRepository.observePlaylist().first()
                    .firstOrNull { it.document.id == documentId } ?: return@launch
                val visible = action.pageIndex in item.hiddenPageIndices
                when (
                    container.catalogRepository.setPageVisible(
                        documentId,
                        action.pageIndex,
                        visible,
                    )
                ) {
                    PageVisibilityResult.UPDATED -> {
                        pageSelectionMessage.value = null
                        container.playbackController.reconcilePlaylist()
                    }
                    PageVisibilityResult.LAST_VISIBLE_PAGE -> {
                        pageSelectionMessage.value = "At least one page must remain shown"
                    }
                    PageVisibilityResult.INVALID_PAGE -> {
                        pageSelectionMessage.value = "That page is no longer available"
                    }
                    PageVisibilityResult.NOT_FOUND -> {
                        pageSelectionMessage.value = "The PDF is no longer available"
                    }
                }
            }
            PageSelectionAction.ShowAllPages -> viewModelScope.launch {
                val documentId = managedDocumentId.value ?: return@launch
                container.catalogRepository.showAllPages(documentId)
                pageSelectionMessage.value = null
                container.playbackController.reconcilePlaylist()
            }
            PageSelectionAction.Done -> {
                pageSelectionMessage.value = null
                screen.value = AppScreen.PLAYLIST
            }
        }
    }

    fun importPdfs(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importing.value = true
            importMessages.value = container.pdfImporter.import(uris).map { result ->
                when (result) {
                    is ImportResult.Imported -> "Imported: ${result.privateFile.name}"
                    is ImportResult.AlreadyPresent -> "Already in playlist: ${result.documentId}"
                    is ImportResult.Rejected -> "Rejected ${result.displayName}: ${result.failure.name.lowercase().replace('_', ' ')}"
                }
            }
            importing.value = false
        }
    }

    fun onSettingsAction(action: SettingsAction) {
        when (action) {
            is SettingsAction.SetDwell,
            is SettingsAction.SetPageTransition,
            is SettingsAction.SetPdfTransition,
            is SettingsAction.SetOrientation,
            is SettingsAction.SetSlideshowBackground,
            -> updateDisplaySettings(action)
            SettingsAction.RequestBootResume -> requestBootResumePermission()
            SettingsAction.DisableBootResume -> disableBootResume()
            SettingsAction.EnableHomeLauncher -> enableHomeLauncherOption()
            SettingsAction.OpenHomeSettings -> openHomeSettings()
            SettingsAction.RemoveHomeLauncher -> removeHomeLauncherOption()
            SettingsAction.OpenAndroidSettings -> openAndroidSettings()
            SettingsAction.Back -> showHome()
        }
    }

    fun refreshStartupStatus() {
        val refreshed = container.tvStartupController.status()
        startupStatus.value = refreshed
        if (!overlayPermissionRequestPending) return

        overlayPermissionRequestPending = false
        if (refreshed.overlayGranted) {
            updateBootResume(enabled = true, message = "Launch after boot enabled")
        } else {
            updateBootResume(enabled = false, message = "Permission was not granted")
        }
    }

    fun requestBootResumePermission() {
        val refreshed = container.tvStartupController.status()
        startupStatus.value = refreshed
        when (
            decideBootSetup(
                overlayGranted = refreshed.overlayGranted,
                settingsAvailable = refreshed.overlaySettingsAvailable,
            )
        ) {
            BootSetupDecision.EnableBootResume ->
                updateBootResume(enabled = true, message = "Launch after boot enabled")
            BootSetupDecision.OpenOverlaySettings -> {
                val intent = container.tvStartupController.overlayPermissionSettingsIntent()
                if (intent == null) {
                    startupSetupMessage.value = "Display over other apps settings are unavailable"
                } else {
                    overlayPermissionRequestPending = true
                    startupSetupMessage.value = null
                    mutableStartupEffects.tryEmit(StartupEffect.OpenSystemSettings(intent))
                }
            }
            BootSetupDecision.PermissionSettingsUnavailable -> {
                startupSetupMessage.value = "Display over other apps settings are unavailable"
            }
        }
    }

    fun disableBootResume() {
        overlayPermissionRequestPending = false
        updateBootResume(enabled = false, message = "Launch after boot disabled")
    }

    fun enableHomeLauncherOption() {
        val result = container.tvStartupController.setHomeAliasEnabled(true)
        if (result.isFailure) {
            startupSetupMessage.value = "Could not enable the TV Home launcher option"
            refreshStartupStatus()
            return
        }

        refreshStartupStatus()
        val intent = container.tvStartupController.homeSettingsIntent()
        if (intent == null) {
            startupSetupMessage.value = "TV Home app settings are unavailable"
        } else {
            startupSetupMessage.value = null
            mutableStartupEffects.tryEmit(StartupEffect.OpenSystemSettings(intent))
        }
    }

    fun openHomeSettings() {
        val intent = container.tvStartupController.homeSettingsIntent()
        if (intent == null) {
            startupSetupMessage.value = "TV Home app settings are unavailable"
        } else {
            startupSetupMessage.value = null
            mutableStartupEffects.tryEmit(StartupEffect.OpenSystemSettings(intent))
        }
    }

    fun removeHomeLauncherOption() {
        val refreshed = container.tvStartupController.status()
        startupStatus.value = refreshed
        when (decideHomeRemoval(refreshed.isDefaultHome)) {
            HomeRemovalDecision.SelectAnotherHomeFirst -> {
                startupSetupMessage.value =
                    "Choose the original TV Home app before removing this option"
            }
            HomeRemovalDecision.DisableAlias -> {
                val result = container.tvStartupController.setHomeAliasEnabled(false)
                startupSetupMessage.value = if (result.isSuccess) {
                    "TV Home launcher option removed"
                } else {
                    "Could not remove the TV Home launcher option"
                }
                refreshStartupStatus()
            }
        }
    }

    fun openAndroidSettings() {
        mutableStartupEffects.tryEmit(
            StartupEffect.OpenSystemSettings(
                container.tvStartupController.androidSettingsIntent(),
            ),
        )
    }

    fun handleSystemLaunch(source: SystemLaunchSource) {
        if (source == SystemLaunchSource.Normal) {
            startupMessage.value = null
            showHome()
            return
        }
        if (screen.value == AppScreen.PLAYER || systemLaunchJob?.isActive == true) return

        systemLaunchJob = viewModelScope.launch {
            val selectedCount = container.catalogRepository
                .observePlaylist()
                .first()
                .count { it.selected && it.document.available }
            when (decideSystemLaunch(source, selectedCount)) {
                SystemLaunchDecision.ShowHome -> showHome()
                SystemLaunchDecision.ShowEmptyHome -> {
                    startupMessage.value = "Select at least one available PDF"
                    showHome()
                }
                SystemLaunchDecision.StartSlideshow -> {
                    startupMessage.value = null
                    container.playbackController.start()
                    screen.value = AppScreen.PLAYER
                }
            }
        }
    }

    private fun updateDisplaySettings(action: SettingsAction) {
        viewModelScope.launch {
            val current = container.settingsRepository.settings.first()
            val updated = when (action) {
                is SettingsAction.SetDwell -> current.copy(dwellMs = action.valueMs)
                is SettingsAction.SetPageTransition -> current.copy(pageTransitionMs = action.valueMs)
                is SettingsAction.SetPdfTransition -> current.copy(pdfTransitionMs = action.valueMs)
                is SettingsAction.SetOrientation -> current.copy(orientation = action.mode)
                is SettingsAction.SetSlideshowBackground ->
                    current.copy(slideshowBackground = action.background)
                else -> current
            }
            container.settingsRepository.updateSettings(updated)
        }
    }

    private fun updateBootResume(enabled: Boolean, message: String) {
        viewModelScope.launch {
            val current = container.settingsRepository.settings.first()
            container.settingsRepository.updateSettings(current.copy(bootResume = enabled))
            startupSetupMessage.value = message
        }
    }

    fun onPlayerAction(action: PlayerAction) {
        viewModelScope.launch {
            when (action) {
                PlayerAction.Previous -> container.playbackController.previous()
                PlayerAction.Next -> container.playbackController.next()
                PlayerAction.TogglePause -> when (container.playbackController.state.value) {
                    is com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState.Playing ->
                        container.playbackController.pause()
                    is com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState.Paused ->
                        container.playbackController.resume()
                    else -> Unit
                }
                PlayerAction.PauseHome -> {
                    container.playbackController.pause()
                    screen.value = AppScreen.HOME
                }
                PlayerAction.StopReset -> {
                    container.playbackController.stop()
                    screen.value = AppScreen.HOME
                }
                PlayerAction.ShowOverlay,
                PlayerAction.OpenExitDialog,
                PlayerAction.Continue,
                -> Unit
            }
        }
    }

    class Factory(
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppViewModel(container) as T
    }
}
