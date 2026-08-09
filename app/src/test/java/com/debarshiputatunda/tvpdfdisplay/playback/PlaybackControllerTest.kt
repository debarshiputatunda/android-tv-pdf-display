package com.debarshiputatunda.tvpdfdisplay.playback

import android.graphics.Bitmap
import androidx.compose.ui.unit.IntSize
import com.debarshiputatunda.tvpdfdisplay.core.model.DisplaySettings
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfDocument
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackCursor
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import com.debarshiputatunda.tvpdfdisplay.data.settings.PlaybackSnapshot
import com.debarshiputatunda.tvpdfdisplay.data.settings.SettingsRepository
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackControllerTest {
    @Test
    fun pause_and_resume_preserve_remaining_dwell() = runTest {
        val fixture = playbackFixture(testScheduler, backgroundScope, dwellMs = 20_000L)
        fixture.controller.start()
        fixture.clock.advanceBy(7_000L)
        testScheduler.runCurrent()

        fixture.controller.pause()

        assertEquals(
            13_000L,
            (fixture.controller.state.value as PlaybackState.Paused).remainingMs,
        )
        fixture.clock.advanceBy(60_000L)
        fixture.controller.resume()
        fixture.clock.advanceBy(12_999L)
        testScheduler.runCurrent()
        assertEquals(PlaybackCursor("a", 0), fixture.controller.cursor())
        fixture.clock.advanceBy(1L)
        testScheduler.runCurrent()
        assertEquals(PlaybackCursor("a", 1), fixture.controller.cursor())
        fixture.controller.stop()
    }

    @Test
    fun next_uses_page_transition_inside_document_and_pdf_transition_across_documents() = runTest {
        val fixture = playbackFixture(
            testScheduler,
            backgroundScope,
            pageTransitionMs = 600,
            pdfTransitionMs = 900,
        )
        fixture.controller.start()

        fixture.controller.next()
        fixture.controller.next()

        assertEquals(listOf(600, 900), fixture.transitionRecorder.durations)
        fixture.controller.stop()
    }

    @Test
    fun stop_clears_snapshot_while_pause_checkpoints_it() = runTest {
        val fixture = playbackFixture(testScheduler, backgroundScope)
        fixture.controller.start()

        fixture.controller.pause()

        assertNotNull(fixture.settings.savedSnapshot)
        fixture.controller.stop()
        assertNull(fixture.settings.savedSnapshot)
        assertEquals(PlaybackState.Stopped, fixture.controller.state.value)
    }

    @Test
    fun one_unrenderable_page_advances_to_the_next_page() = runTest {
        val renderer = FaultInjectingRenderer(failEveryAttemptFor = setOf("a" to 0))
        val fixture = playbackFixture(testScheduler, backgroundScope, renderer = renderer)

        fixture.controller.start()

        assertEquals(PlaybackCursor("a", 1), fixture.controller.cursor())
        fixture.controller.stop()
    }

    @Test
    fun two_unrenderable_pages_in_one_document_skip_to_the_next_document() = runTest {
        val renderer = FaultInjectingRenderer(
            failEveryAttemptFor = setOf("a" to 0, "a" to 1),
        )
        val fixture = playbackFixture(testScheduler, backgroundScope, renderer = renderer)

        fixture.controller.start()

        assertEquals(PlaybackCursor("b", 0), fixture.controller.cursor())
        fixture.controller.stop()
    }

    @Test
    fun all_unrenderable_documents_yield_a_recoverable_error() = runTest {
        val renderer = FaultInjectingRenderer(
            failEveryAttemptFor = setOf("a" to 0, "a" to 1, "b" to 0),
        )
        val fixture = playbackFixture(testScheduler, backgroundScope, renderer = renderer)

        fixture.controller.start()

        assertTrue(fixture.controller.state.value is PlaybackState.RecoverableError)
        fixture.controller.stop()
    }

    @Test
    fun allocation_pressure_retries_once_at_reduced_resolution() = runTest {
        val renderer = FaultInjectingRenderer(failFullResolutionFor = setOf("a" to 0))
        val fixture = playbackFixture(testScheduler, backgroundScope, renderer = renderer)

        fixture.controller.start()

        assertEquals(listOf(false, true), renderer.calls.take(2).map { it.reducedResolution })
        assertEquals(PlaybackCursor("a", 0), fixture.controller.cursor())
        fixture.controller.stop()
    }

    @Test
    fun memory_trim_retains_the_current_displayed_page() = runTest {
        val fixture = playbackFixture(testScheduler, backgroundScope)
        fixture.controller.start()
        val current = fixture.controller.currentPage.value

        fixture.controller.onTrimMemory()

        assertSame(current, fixture.controller.currentPage.value)
        fixture.controller.stop()
    }

    @Test
    fun start_resumes_a_valid_saved_cursor_with_elapsed_time_deducted() = runTest {
        val fixture = playbackFixture(testScheduler, backgroundScope)
        fixture.settings.saveSnapshot(
            PlaybackSnapshot(
                cursor = PlaybackCursor("b", 0),
                remainingMs = 12_500L,
                checkpointElapsedMs = fixture.clock.nowMs(),
            ),
        )
        fixture.clock.advanceBy(7_000L)

        fixture.controller.start()

        assertEquals(PlaybackCursor("b", 0), fixture.controller.cursor())
        assertEquals(
            5_500L,
            (fixture.controller.state.value as PlaybackState.Playing).remainingMs,
        )
        fixture.controller.stop()
    }

    @Test
    fun saved_hidden_page_resolves_to_the_next_visible_page() = runTest {
        val fixture = playbackFixture(
            testScheduler,
            backgroundScope,
            hiddenPagesA = setOf(0),
        )
        fixture.settings.saveSnapshot(
            PlaybackSnapshot(
                cursor = PlaybackCursor("a", 0),
                remainingMs = 12_500L,
                checkpointElapsedMs = fixture.clock.nowMs(),
            ),
        )

        fixture.controller.start()

        assertEquals(PlaybackCursor("a", 1), fixture.controller.cursor())
        fixture.controller.stop()
    }

    @Test
    fun reconcile_moves_an_active_hidden_page_without_resetting_playback() = runTest {
        val fixture = playbackFixture(testScheduler, backgroundScope)
        fixture.controller.start()
        fixture.playlist.value = fixture.playlist.value.map { item ->
            if (item.document.id == "a") item.copy(hiddenPageIndices = setOf(0)) else item
        }

        fixture.controller.reconcilePlaylist()

        assertEquals(PlaybackCursor("a", 1), fixture.controller.cursor())
        fixture.controller.stop()
    }
}

internal data class PlaybackFixture(
    val controller: PlaybackController,
    val clock: FakeMonotonicClock,
    val settings: FakeSettingsRepository,
    val transitionRecorder: TransitionRecorder,
    val renderer: CountingPdfPageRenderer,
    val playlist: MutableStateFlow<List<PlaylistItem>>,
)

internal fun playbackFixture(
    scheduler: TestCoroutineScheduler,
    scope: kotlinx.coroutines.CoroutineScope,
    dwellMs: Long = 20_000L,
    pageTransitionMs: Int = 600,
    pdfTransitionMs: Int = 900,
    renderer: CountingPdfPageRenderer = CountingPdfPageRenderer(),
    hiddenPagesA: Set<Int> = emptySet(),
): PlaybackFixture {
    val playlist = MutableStateFlow(
        listOf(
            PlaylistItem(
                PdfDocument("a", "A", PdfSource.BUNDLED, "/tmp/a.pdf", 2, true),
                0,
                true,
                hiddenPageIndices = hiddenPagesA,
            ),
            PlaylistItem(PdfDocument("b", "B", PdfSource.IMPORTED, "/tmp/b.pdf", 1, true), 1, true),
        ),
    )
    val settings = FakeSettingsRepository(
        DisplaySettings(
            dwellMs = dwellMs,
            pageTransitionMs = pageTransitionMs,
            pdfTransitionMs = pdfTransitionMs,
        ),
    )
    val clock = FakeMonotonicClock(scheduler)
    val transitions = TransitionRecorder()
    return PlaybackFixture(
        controller = PlaybackController(
            playlist = playlist,
            settingsRepository = settings,
            renderer = renderer,
            clock = clock,
            transition = transitions,
            viewport = MutableStateFlow(IntSize(1080, 1920)),
            parentScope = scope,
        ),
        clock = clock,
        settings = settings,
        transitionRecorder = transitions,
        renderer = renderer,
        playlist = playlist,
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class FakeMonotonicClock(
    private val scheduler: TestCoroutineScheduler,
) : MonotonicClock {
    override fun nowMs(): Long = scheduler.currentTime

    override suspend fun delayMs(durationMs: Long) {
        kotlinx.coroutines.delay(durationMs)
    }

    fun advanceBy(durationMs: Long) {
        scheduler.advanceTimeBy(durationMs)
    }
}

internal class FakeSettingsRepository(
    initial: DisplaySettings,
) : SettingsRepository {
    private val settingsState = MutableStateFlow(initial)
    private val snapshotState = MutableStateFlow<PlaybackSnapshot?>(null)
    var savedSnapshot: PlaybackSnapshot? = null
        private set

    override val settings: Flow<DisplaySettings> = settingsState
    override val snapshot: Flow<PlaybackSnapshot?> = snapshotState

    override suspend fun updateSettings(settings: DisplaySettings) {
        settingsState.value = settings
    }

    override suspend fun saveSnapshot(snapshot: PlaybackSnapshot) {
        savedSnapshot = snapshot
        snapshotState.value = snapshot
    }

    override suspend fun clearSnapshot() {
        savedSnapshot = null
        snapshotState.value = null
    }
}

internal class TransitionRecorder : PageTransition {
    val durations = mutableListOf<Int>()

    override suspend fun run(durationMs: Int) {
        durations += durationMs
    }
}

internal open class CountingPdfPageRenderer : PdfPageRenderer {
    var currentOpenPages = 0
        private set
    var maxOpenPages = 0
        private set

    override suspend fun render(
        file: File,
        pageIndex: Int,
        viewport: IntSize,
        reducedResolution: Boolean,
    ): RenderedPage {
        currentOpenPages += 1
        maxOpenPages = maxOf(maxOpenPages, currentOpenPages)
        return RenderedPage(
            bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888),
            pageCount = if (file.nameWithoutExtension == "a") 2 else 1,
            pageIndex = pageIndex,
            onClose = { currentOpenPages -= 1 },
        )
    }
}

internal data class RenderCall(
    val documentId: String,
    val pageIndex: Int,
    val reducedResolution: Boolean,
)

internal class FaultInjectingRenderer(
    private val failEveryAttemptFor: Set<Pair<String, Int>> = emptySet(),
    private val failFullResolutionFor: Set<Pair<String, Int>> = emptySet(),
) : CountingPdfPageRenderer() {
    val calls = mutableListOf<RenderCall>()

    override suspend fun render(
        file: File,
        pageIndex: Int,
        viewport: IntSize,
        reducedResolution: Boolean,
    ): RenderedPage {
        val documentId = file.nameWithoutExtension
        calls += RenderCall(documentId, pageIndex, reducedResolution)
        val key = documentId to pageIndex
        if (key in failEveryAttemptFor || (!reducedResolution && key in failFullResolutionFor)) {
            throw OutOfMemoryError("Injected render failure")
        }
        return super.render(file, pageIndex, viewport, reducedResolution)
    }
}

internal fun PlaybackController.cursor(): PlaybackCursor? = when (val current = state.value) {
    is PlaybackState.Loading -> current.cursor
    is PlaybackState.Playing -> current.cursor
    is PlaybackState.Paused -> current.cursor
    else -> null
}
