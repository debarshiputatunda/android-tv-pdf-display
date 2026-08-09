package com.debarshiputatunda.tvpdfdisplay.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.debarshiputatunda.tvpdfdisplay.ui.theme.TvPdfDisplayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun start_has_initial_focus_and_actions_follow_vertical_dpad_order() {
        compose.setContent {
            TvPdfDisplayTheme {
                HomeScreen(HomeUiState.ready(documentCount = 12), onAction = {})
            }
        }

        compose.onNodeWithText("Start slideshow").assertIsFocused()
        compose.onNodeWithText("Start slideshow").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        compose.onNodeWithText("Manage playlist").assertIsFocused()
        compose.onNodeWithText("Manage playlist").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        compose.onNodeWithText("Display settings").assertIsFocused()
    }

    @Test
    fun empty_playlist_disables_start_and_focuses_select_pdfs() {
        compose.setContent {
            TvPdfDisplayTheme {
                HomeScreen(HomeUiState.empty(), onAction = {})
            }
        }

        compose.onNodeWithText("Start slideshow").assertIsNotEnabled()
        compose.onNodeWithText("Select PDFs").assertIsFocused()
    }
}
