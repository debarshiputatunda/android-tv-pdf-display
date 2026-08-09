package com.debarshiputatunda.tvpdfdisplay.ui.pages

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfDocument
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import com.debarshiputatunda.tvpdfdisplay.ui.theme.TvPdfDisplayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PageSelectionScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun numbered_page_grid_toggles_pages_and_exposes_show_all_and_done() {
        val actions = mutableListOf<PageSelectionAction>()
        compose.setContent {
            TvPdfDisplayTheme {
                PageSelectionScreen(
                    state = PageSelectionUiState(item = item()),
                    onAction = actions::add,
                )
            }
        }

        compose.onNodeWithText("2 of 3 pages shown").assertIsDisplayed()
        compose.onNodeWithText("Page 2\nHidden").performClick()
        assertEquals(PageSelectionAction.TogglePage(1), actions.last())
        compose.onNodeWithText("Show all pages").performClick()
        assertEquals(PageSelectionAction.ShowAllPages, actions.last())
        compose.onNodeWithText("Done").performClick()
        assertEquals(PageSelectionAction.Done, actions.last())
    }

    private fun item() = PlaylistItem(
        document = PdfDocument("policy", "Policy", PdfSource.IMPORTED, "policy.pdf", 3, true),
        order = 0,
        selected = true,
        hiddenPageIndices = setOf(1),
    )
}
