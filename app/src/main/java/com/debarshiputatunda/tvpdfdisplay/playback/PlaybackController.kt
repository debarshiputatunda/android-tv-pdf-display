package com.debarshiputatunda.tvpdfdisplay.playback

import androidx.compose.ui.unit.IntSize
import com.debarshiputatunda.tvpdfdisplay.core.model.DisplaySettings
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackCursor
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import com.debarshiputatunda.tvpdfdisplay.data.settings.PlaybackSnapshot
import com.debarshiputatunda.tvpdfdisplay.data.settings.SettingsRepository
import java.io.Closeable
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PlaybackController(
    private val playlist: Flow<List<PlaylistItem>>,
    private val settingsRepository: SettingsRepository,
    private val renderer: PdfPageRenderer,
    private val clock: MonotonicClock = SystemMonotonicClock,
    private val transition: PageTransition = DelayedPageTransition,
    private val viewport: StateFlow<IntSize>,
    parentScope: CoroutineScope,
) : Closeable {
    private val scope = CoroutineScope(
        parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]),
    )
    private val commandMutex = Mutex()
    private val mutableState = MutableStateFlow<PlaybackState>(PlaybackState.Stopped)
    private val mutableCurrentPage = MutableStateFlow<RenderedPage?>(null)
    private var timerJob: Job? = null
    private var deadlineMs = 0L

    val state: StateFlow<PlaybackState> = mutableState.asStateFlow()
    val currentPage: StateFlow<RenderedPage?> = mutableCurrentPage.asStateFlow()

    suspend fun start(resumeSavedSnapshot: Boolean = true) {
        commandMutex.withLock {
            cancelTimer()
            closeCurrentPage()
            val items = playlist.first()
            val settings = settingsRepository.settings.first()
            val saved = settingsRepository.snapshot.first().takeIf { resumeSavedSnapshot }
            val cursor = saved?.cursor?.let { PlaylistNavigator.resolve(items, it) }
                ?: PlaylistNavigator.first(items)
            if (cursor == null) {
                mutableState.value = PlaybackState.RecoverableError(
                    "Select at least one available PDF to start the slideshow.",
                )
                return
            }
            val remainingMs = saved
                ?.takeIf { it.cursor == cursor }
                ?.remainingAfter(clock.nowMs())
                ?: settings.dwellMs
            displayFrom(
                items = items,
                requested = cursor,
                remainingMs = remainingMs,
                animateFrom = null,
                settings = settings,
            )
        }
    }

    suspend fun pause() {
        commandMutex.withLock {
            val playing = mutableState.value as? PlaybackState.Playing ?: return
            val remainingMs = (deadlineMs - clock.nowMs()).coerceAtLeast(0L)
            cancelTimer()
            mutableState.value = PlaybackState.Paused(playing.cursor, remainingMs)
            settingsRepository.saveSnapshot(
                PlaybackSnapshot(playing.cursor, remainingMs, clock.nowMs()),
            )
        }
    }

    suspend fun resume() {
        commandMutex.withLock {
            val paused = mutableState.value as? PlaybackState.Paused ?: return
            val items = playlist.first()
            val resolved = PlaylistNavigator.resolve(items, paused.cursor) ?: run {
                mutableState.value = PlaybackState.RecoverableError("No selected PDFs are available.")
                return
            }
            if (resolved == paused.cursor) {
                beginDwell(paused.cursor, paused.remainingMs)
                checkpoint(paused.cursor, paused.remainingMs)
            } else {
                displayFrom(
                    items,
                    resolved,
                    paused.remainingMs,
                    animateFrom = null,
                    settings = settingsRepository.settings.first(),
                )
            }
        }
    }

    suspend fun reconcilePlaylist() {
        commandMutex.withLock {
            val cursor = activeCursor() ?: return
            val items = playlist.first()
            val resolved = PlaylistNavigator.resolve(items, cursor) ?: run {
                cancelTimer()
                mutableState.value = PlaybackState.RecoverableError("No selected PDFs are available.")
                return
            }
            if (resolved == cursor) return
            val wasPaused = mutableState.value is PlaybackState.Paused
            val remaining = when (val current = mutableState.value) {
                is PlaybackState.Playing -> (deadlineMs - clock.nowMs()).coerceAtLeast(0L)
                is PlaybackState.Paused -> current.remainingMs
                else -> settingsRepository.settings.first().dwellMs
            }
            cancelTimer()
            displayFrom(
                items,
                resolved,
                remaining,
                animateFrom = null,
                settings = settingsRepository.settings.first(),
            )
            if (wasPaused) {
                cancelTimer()
                mutableState.value = PlaybackState.Paused(resolved, remaining)
                checkpoint(resolved, remaining)
            }
        }
    }

    suspend fun next() {
        commandMutex.withLock {
            val cursor = activeCursor() ?: return
            cancelTimer()
            val items = playlist.first()
            val requested = PlaylistNavigator.next(items, cursor) ?: run {
                mutableState.value = PlaybackState.RecoverableError("No selected PDFs are available.")
                return
            }
            val settings = settingsRepository.settings.first()
            displayFrom(
                items = items,
                requested = requested,
                remainingMs = settings.dwellMs,
                animateFrom = cursor,
                settings = settings,
            )
        }
    }

    suspend fun previous() {
        commandMutex.withLock {
            val cursor = activeCursor() ?: return
            cancelTimer()
            val items = playlist.first()
            val requested = PlaylistNavigator.previous(items, cursor) ?: run {
                mutableState.value = PlaybackState.RecoverableError("No selected PDFs are available.")
                return
            }
            val settings = settingsRepository.settings.first()
            displayFrom(
                items = items,
                requested = requested,
                remainingMs = settings.dwellMs,
                animateFrom = cursor,
                settings = settings,
            )
        }
    }

    suspend fun stop() {
        commandMutex.withLock {
            cancelTimer()
            closeCurrentPage()
            mutableState.value = PlaybackState.Stopped
            settingsRepository.clearSnapshot()
        }
    }

    fun onTrimMemory() {
        // No prefetched bitmap is retained by this controller. The displayed page remains visible.
    }

    override fun close() {
        timerJob?.cancel()
        timerJob = null
        closeCurrentPage()
        mutableState.value = PlaybackState.Stopped
        scope.cancel()
    }

    private suspend fun displayFrom(
        items: List<PlaylistItem>,
        requested: PlaybackCursor,
        remainingMs: Long,
        animateFrom: PlaybackCursor?,
        settings: DisplaySettings,
    ) {
        mutableState.value = PlaybackState.Loading(requested)
        val rendered = renderFirstReachable(items, requested)
        if (rendered == null) {
            mutableState.value = PlaybackState.RecoverableError(
                "None of the selected PDFs could be rendered. Check the files and try again.",
            )
            return
        }
        val (cursor, page) = rendered
        val duration = animateFrom?.let { from ->
            if (from.documentId == cursor.documentId) {
                settings.pageTransitionMs
            } else {
                settings.pdfTransitionMs
            }
        } ?: 0
        if (duration > 0) transition.run(duration)

        val previousPage = mutableCurrentPage.value
        mutableCurrentPage.value = page
        previousPage?.close()
        beginDwell(cursor, remainingMs)
        checkpoint(cursor, remainingMs)
    }

    private suspend fun renderFirstReachable(
        items: List<PlaylistItem>,
        requested: PlaybackCursor,
    ): Pair<PlaybackCursor, RenderedPage>? {
        val eligible = items.filter { item ->
            item.selected &&
                item.document.available &&
                PlaylistNavigator.visiblePages(item).isNotEmpty()
        }
        if (eligible.isEmpty()) return null
        val maximumAttempts = eligible.sumOf { PlaylistNavigator.visiblePages(it).size } + eligible.size
        val failuresByDocument = mutableMapOf<String, Int>()
        var cursor = PlaylistNavigator.resolve(eligible, requested) ?: return null
        repeat(maximumAttempts) {
            val item = eligible.find { it.document.id == cursor.documentId }
                ?: return@repeat
            val page = renderWithRetry(File(item.document.path), cursor.pageIndex)
            if (page != null) return cursor to page

            val failures = (failuresByDocument[cursor.documentId] ?: 0) + 1
            failuresByDocument[cursor.documentId] = failures
            cursor = if (failures >= MAX_FAILURES_PER_DOCUMENT) {
                PlaylistNavigator.next(
                    eligible,
                    PlaybackCursor(
                        item.document.id,
                        PlaylistNavigator.visiblePages(item).last(),
                    ),
                ) ?: return null
            } else {
                PlaylistNavigator.next(eligible, cursor) ?: return null
            }
        }
        return null
    }

    private suspend fun renderWithRetry(file: File, pageIndex: Int): RenderedPage? = try {
        renderer.render(file, pageIndex, viewport.value, reducedResolution = false)
    } catch (error: Throwable) {
        if (error is CancellationException) throw error
        if (error is Error && error !is OutOfMemoryError) throw error
        try {
            renderer.render(file, pageIndex, viewport.value, reducedResolution = true)
        } catch (retryError: Throwable) {
            if (retryError is CancellationException) throw retryError
            if (retryError is Error && retryError !is OutOfMemoryError) throw retryError
            null
        }
    }

    private fun beginDwell(cursor: PlaybackCursor, remainingMs: Long) {
        val safeRemaining = remainingMs.coerceAtLeast(0L)
        deadlineMs = clock.nowMs() + safeRemaining
        mutableState.value = PlaybackState.Playing(cursor, safeRemaining)
        timerJob = scope.launch {
            clock.delayMs(safeRemaining)
            commandMutex.withLock {
                val playing = mutableState.value as? PlaybackState.Playing
                if (playing?.cursor != cursor || clock.nowMs() < deadlineMs) return@withLock
                timerJob = null
                val items = playlist.first()
                val next = PlaylistNavigator.next(items, cursor) ?: run {
                    mutableState.value = PlaybackState.RecoverableError("No selected PDFs are available.")
                    return@withLock
                }
                val settings = settingsRepository.settings.first()
                displayFrom(items, next, settings.dwellMs, cursor, settings)
            }
        }
    }

    private suspend fun checkpoint(cursor: PlaybackCursor, remainingMs: Long) {
        settingsRepository.saveSnapshot(
            PlaybackSnapshot(cursor, remainingMs.coerceAtLeast(0L), clock.nowMs()),
        )
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun closeCurrentPage() {
        mutableCurrentPage.value?.close()
        mutableCurrentPage.value = null
    }

    private fun activeCursor(): PlaybackCursor? = when (val current = mutableState.value) {
        is PlaybackState.Loading -> current.cursor
        is PlaybackState.Playing -> current.cursor
        is PlaybackState.Paused -> current.cursor
        else -> null
    }

    private fun PlaybackSnapshot.remainingAfter(nowMs: Long): Long {
        val elapsed = if (nowMs >= checkpointElapsedMs) nowMs - checkpointElapsedMs else 0L
        return (remainingMs - elapsed).coerceAtLeast(0L)
    }

    private companion object {
        const val MAX_FAILURES_PER_DOCUMENT = 2
    }
}
