package com.debarshiputatunda.tvpdfdisplay.ui.playlist

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfDocument
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariantOption
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import com.debarshiputatunda.tvpdfdisplay.data.catalog.MoveTarget
import com.debarshiputatunda.tvpdfdisplay.ui.theme.TvPdfDisplayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun row_actions_select_and_move_an_item() {
        val events = mutableListOf<PlaylistAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                PlaylistScreen(playlistUiState(), events::add, onImportUris = {})
            }
        }

        compose.onNodeWithText("Energy and Carbon Policy").performClick()
        compose.onNodeWithText("Move to top").performClick()

        assertEquals(
            PlaylistAction.Move("bundled-energy-carbon", MoveTarget.TOP),
            events.last(),
        )
    }

    @Test
    fun bundled_delete_is_absent_but_imported_delete_requires_confirmation() {
        compose.setContent {
            TvPdfDisplayTheme {
                PlaylistScreen(playlistUiState(withImported = true), {}, onImportUris = {})
            }
        }

        compose.onNodeWithText("ABG Values Handbook").performClick()
        compose.onNodeWithText("Remove imported PDF").assertDoesNotExist()
        compose.onNodeWithText("Imported Notice").performClick()
        compose.onNodeWithText("Remove imported PDF").performClick()
        compose.onNodeWithText("Remove Imported Notice?").assertIsDisplayed()
    }

    @Test
    fun bundled_row_selects_versions_and_opens_page_management() {
        val events = mutableListOf<PlaylistAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                PlaylistScreen(playlistUiState(), events::add, onImportUris = {})
            }
        }

        compose.onNodeWithText("ABG Values Handbook").performClick()
        compose.onNodeWithText("Portrait 9:16 • 1 pages").assertIsDisplayed()
        compose.onNodeWithText("Use Original").performClick()
        assertEquals(
            PlaylistAction.SetVariant("bundled-abg-values", PdfVariant.ORIGINAL),
            events.last(),
        )
        compose.onNodeWithText("Manage pages").performClick()
        assertEquals(PlaylistAction.ManagePages("bundled-abg-values-portrait"), events.last())
    }

    private fun playlistUiState(withImported: Boolean = false): PlaylistUiState {
        val items = mutableListOf(
            PlaylistItem(
                PdfDocument(
                    "bundled-abg-values-portrait",
                    "ABG Values Handbook",
                    PdfSource.BUNDLED,
                    "a.pdf",
                    1,
                    true,
                    familyId = "bundled-abg-values",
                    variant = PdfVariant.PORTRAIT,
                ),
                0,
                true,
                variantOptions = listOf(
                    PdfVariantOption(
                        "bundled-abg-values-portrait",
                        PdfVariant.PORTRAIT,
                        1,
                        true,
                    ),
                    PdfVariantOption(
                        "bundled-abg-values",
                        PdfVariant.ORIGINAL,
                        1,
                        true,
                    ),
                ),
            ),
            PlaylistItem(
                PdfDocument(
                    "bundled-energy-carbon",
                    "Energy and Carbon Policy",
                    PdfSource.BUNDLED,
                    "b.pdf",
                    2,
                    true,
                ),
                1,
                true,
            ),
        )
        if (withImported) {
            items += PlaylistItem(
                PdfDocument(
                    "imported-notice",
                    "Imported Notice",
                    PdfSource.IMPORTED,
                    "notice.pdf",
                    1,
                    true,
                ),
                2,
                true,
            )
        }
        return PlaylistUiState(items = items)
    }
}
