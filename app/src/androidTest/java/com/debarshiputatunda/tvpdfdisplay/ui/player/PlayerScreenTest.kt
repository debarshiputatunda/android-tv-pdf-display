package com.debarshiputatunda.tvpdfdisplay.ui.player

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackCursor
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackState
import com.debarshiputatunda.tvpdfdisplay.core.model.SlideshowBackground
import com.debarshiputatunda.tvpdfdisplay.ui.theme.TvPdfDisplayTheme
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun overlay_auto_hides_after_remote_feedback() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TvPdfDisplayTheme {
                PlayerScreen(playerUiState(), onAction = {})
            }
        }

        compose.onNodeWithTag("player-overlay").assertDoesNotExist()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.onNodeWithTag("player-overlay").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(5_001L)
        compose.onNodeWithTag("player-overlay").assertDoesNotExist()
    }

    @Test
    fun back_dialog_exposes_continue_pause_home_and_stop_reset() {
        compose.setContent {
            TvPdfDisplayTheme {
                PlayerScreen(playerUiState(), onAction = {})
            }
        }

        compose.onRoot().performKeyInput { pressKey(Key.Back) }
        compose.onNodeWithText("Continue slideshow").assertIsDisplayed()
        compose.onNodeWithText("Pause and return home").assertIsDisplayed()
        compose.onNodeWithText("Stop and reset").assertIsDisplayed()
    }

    @Test
    fun android_back_dispatcher_opens_exit_dialog_instead_of_finishing_activity() {
        compose.setContent {
            TvPdfDisplayTheme {
                PlayerScreen(playerUiState(), onAction = {})
            }
        }
        compose.waitForIdle()

        compose.runOnIdle {
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }

        compose.onNodeWithText("Leave slideshow?").assertIsDisplayed()
    }

    @Test
    fun exit_actions_are_stacked_vertically_for_portrait_displays() {
        compose.setContent {
            TvPdfDisplayTheme {
                PlayerScreen(playerUiState(), onAction = {})
            }
        }

        compose.onRoot().performKeyInput { pressKey(Key.Back) }

        val continueTop = compose.onNodeWithText("Continue slideshow")
            .fetchSemanticsNode().boundsInRoot.top
        val pauseTop = compose.onNodeWithText("Pause and return home")
            .fetchSemanticsNode().boundsInRoot.top
        val stopTop = compose.onNodeWithText("Stop and reset")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue("Continue should be above Pause", continueTop < pauseTop)
        assertTrue("Pause should be above Stop", pauseTop < stopTop)
    }

    @Test
    fun selected_background_fills_the_player_viewport() {
        compose.setContent {
            TvPdfDisplayTheme {
                PlayerScreen(
                    playerUiState().copy(
                        slideshowBackground = SlideshowBackground.ACCENT_RED,
                    ),
                    onAction = {},
                )
            }
        }

        val image = compose.onNodeWithTag("player-root").captureToImage()
        val corner = image.toPixelMap()[0, 0]
        assertEquals(Color(0xFF9D2235).toArgb(), corner.toArgb())
    }

    private fun playerUiState(): PlayerUiState = PlayerUiState(
        playbackState = PlaybackState.Playing(PlaybackCursor("a", 0), 20_000L),
        renderedPage = null,
        documentTitle = "Safety Notice",
        slideshowBackground = SlideshowBackground.WHITE,
    )
}
