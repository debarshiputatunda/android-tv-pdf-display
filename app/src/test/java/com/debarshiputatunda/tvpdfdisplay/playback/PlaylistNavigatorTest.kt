package com.debarshiputatunda.tvpdfdisplay.playback

import com.debarshiputatunda.tvpdfdisplay.core.model.PdfDocument
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariantOption
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackCursor
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistNavigatorTest {
    private val selected = listOf(
        PlaylistItem(
            document = PdfDocument("a", "A", PdfSource.BUNDLED, "a.pdf", 2, true),
            order = 0,
            selected = true,
        ),
        PlaylistItem(
            document = PdfDocument("b", "B", PdfSource.IMPORTED, "b.pdf", 1, true),
            order = 1,
            selected = true,
        ),
    )

    @Test
    fun next_advances_to_the_next_page_in_the_same_document() {
        assertEquals(
            PlaybackCursor("a", 1),
            PlaylistNavigator.next(selected, PlaybackCursor("a", 0)),
        )
    }

    @Test
    fun next_advances_to_the_next_document_after_the_final_page() {
        assertEquals(
            PlaybackCursor("b", 0),
            PlaylistNavigator.next(selected, PlaybackCursor("a", 1)),
        )
    }

    @Test
    fun next_loops_to_the_first_document_after_the_final_document() {
        assertEquals(
            PlaybackCursor("a", 0),
            PlaylistNavigator.next(selected, PlaybackCursor("b", 0)),
        )
    }

    @Test
    fun previous_wraps_to_the_last_page_of_the_final_document() {
        assertEquals(
            PlaybackCursor("b", 0),
            PlaylistNavigator.previous(selected, PlaybackCursor("a", 0)),
        )
    }

    @Test
    fun unavailable_and_deselected_documents_are_not_eligible() {
        val ineligible = selected.mapIndexed { index, item ->
            if (index == 0) {
                item.copy(selected = false)
            } else {
                item.copy(document = item.document.copy(available = false))
            }
        }

        assertNull(PlaylistNavigator.first(ineligible))
    }

    @Test
    fun navigation_skips_hidden_pages_in_both_directions() {
        val items = selected.mapIndexed { index, item ->
            if (index == 0) {
                item.copy(
                    document = item.document.copy(pageCount = 4),
                    hiddenPageIndices = setOf(1, 2),
                )
            } else {
                item
            }
        }

        assertEquals(PlaybackCursor("a", 3), PlaylistNavigator.next(items, PlaybackCursor("a", 0)))
        assertEquals(PlaybackCursor("a", 0), PlaylistNavigator.previous(items, PlaybackCursor("a", 3)))
    }

    @Test
    fun first_and_resolve_choose_visible_pages_and_preferred_variant() {
        val portrait = selected.first().copy(
            document = selected.first().document.copy(
                id = "policy-portrait",
                familyId = "policy",
                variant = PdfVariant.PORTRAIT,
            ),
            hiddenPageIndices = setOf(0),
            variantOptions = listOf(
                PdfVariantOption("policy-portrait", PdfVariant.PORTRAIT, 2, true),
                PdfVariantOption("policy", PdfVariant.ORIGINAL, 2, true),
            ),
        )
        val items = listOf(portrait, selected.last())

        assertEquals(PlaybackCursor("policy-portrait", 1), PlaylistNavigator.first(items))
        assertEquals(
            PlaybackCursor("policy-portrait", 1),
            PlaylistNavigator.resolve(items, PlaybackCursor("policy", 0)),
        )
    }
}
