package com.debarshiputatunda.tvpdfdisplay.playback

import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackSoakTest {
    @Test
    fun five_thousand_transitions_keep_rendered_page_ownership_bounded() = runTest {
        val renderer = CountingPdfPageRenderer()
        val fixture = playbackFixture(testScheduler, backgroundScope, renderer = renderer)
        fixture.controller.start()

        repeat(5_000) {
            fixture.controller.next()
        }

        assertTrue(renderer.maxOpenPages <= 2)
        assertTrue(renderer.currentOpenPages <= 2)
        fixture.controller.stop()
        assertEquals(0, renderer.currentOpenPages)
    }
}
