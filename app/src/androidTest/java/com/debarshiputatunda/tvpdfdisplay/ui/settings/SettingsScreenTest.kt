package com.debarshiputatunda.tvpdfdisplay.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.debarshiputatunda.tvpdfdisplay.core.model.DisplaySettings
import com.debarshiputatunda.tvpdfdisplay.core.model.SlideshowBackground
import com.debarshiputatunda.tvpdfdisplay.startup.TvStartupStatus
import com.debarshiputatunda.tvpdfdisplay.ui.theme.TvPdfDisplayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun timing_steppers_respect_ranges_and_show_units() {
        val events = mutableListOf<SettingsAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                SettingsScreen(SettingsUiState(DisplaySettings(dwellMs = 5_000L)), events::add)
            }
        }

        compose.onNodeWithContentDescription("Decrease page duration").performClick()
        assertTrue(events.isEmpty())
        compose.onNodeWithContentDescription("Increase page duration").performClick()
        assertEquals(SettingsAction.SetDwell(10_000L), events.single())
        compose.onNodeWithText("5 seconds").assertIsDisplayed()
    }

    @Test
    fun startup_controls_report_permission_required_and_emit_setup_action() {
        val actions = mutableListOf<SettingsAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                SettingsScreen(
                    SettingsUiState(
                        settings = DisplaySettings(bootResume = false),
                        startupStatus = TvStartupStatus(
                            overlayGranted = false,
                            overlaySettingsAvailable = true,
                        ),
                    ),
                    actions::add,
                )
            }
        }

        compose.onNodeWithTag("settings-list").performScrollToIndex(5)
        compose.onNodeWithText("Permission required").assertIsDisplayed()
        compose.onNodeWithText("Allow launch after boot").performClick()
        assertEquals(SettingsAction.RequestBootResume, actions.single())
    }

    @Test
    fun home_launcher_is_not_offered_before_administrator_opt_in() {
        val actions = mutableListOf<SettingsAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                SettingsScreen(
                    SettingsUiState(
                        settings = DisplaySettings(),
                        startupStatus = TvStartupStatus(homeAliasEnabled = false),
                    ),
                    actions::add,
                )
            }
        }

        compose.onNodeWithTag("settings-list").performScrollToIndex(5)
        compose.onNodeWithText("Not offered").assertIsDisplayed()
        compose.onNodeWithText("Use as TV Home launcher").performClick()
        assertEquals(SettingsAction.EnableHomeLauncher, actions.single())
    }

    @Test
    fun enabled_home_launcher_can_be_selected_or_removed() {
        val actions = mutableListOf<SettingsAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                SettingsScreen(
                    SettingsUiState(
                        settings = DisplaySettings(),
                        startupStatus = TvStartupStatus(
                            homeAliasEnabled = true,
                            isDefaultHome = false,
                            homeSettingsAvailable = true,
                        ),
                    ),
                    actions::add,
                )
            }
        }

        compose.onNodeWithTag("settings-list").performScrollToIndex(5)
        compose.onNodeWithText("Available but not selected").assertIsDisplayed()
        compose.onNodeWithText("Remove Home launcher option").assertIsDisplayed()
        compose.onNodeWithText("Choose Home app").performClick()
        assertEquals(SettingsAction.OpenHomeSettings, actions.single())
    }

    @Test
    fun selected_home_launcher_requires_changing_home_before_removal() {
        val actions = mutableListOf<SettingsAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                SettingsScreen(
                    SettingsUiState(
                        settings = DisplaySettings(),
                        startupStatus = TvStartupStatus(
                            homeAliasEnabled = true,
                            isDefaultHome = true,
                            homeSettingsAvailable = true,
                        ),
                    ),
                    actions::add,
                )
            }
        }

        compose.onNodeWithTag("settings-list").performScrollToIndex(5)
        compose.onNodeWithText("Selected as Home").assertIsDisplayed()
        compose.onAllNodesWithText("Remove Home launcher option").assertCountEquals(0)
        compose.onNodeWithText("Change TV Home app").performClick()
        assertEquals(SettingsAction.OpenHomeSettings, actions.single())
    }

    @Test
    fun background_palette_shows_all_presets_and_emits_selection() {
        val actions = mutableListOf<SettingsAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                SettingsScreen(SettingsUiState(DisplaySettings()), actions::add)
            }
        }

        compose.onNodeWithTag("settings-list").performScrollToIndex(4)
        compose.onNodeWithText("Slideshow background").assertIsDisplayed()
        compose.onNodeWithText("White").assertIsDisplayed()
        compose.onNodeWithText("Black").assertIsDisplayed()
        compose.onNodeWithText("Dark Gray").assertIsDisplayed()
        compose.onNodeWithText("Light Gray").assertIsDisplayed()
        compose.onNodeWithText("Accent Orange").assertIsDisplayed()
        compose.onNodeWithText("Accent Red").performClick()
        assertEquals(
            SettingsAction.SetSlideshowBackground(SlideshowBackground.ACCENT_RED),
            actions.single(),
        )
    }
}
