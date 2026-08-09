package com.debarshiputatunda.tvpdfdisplay.data.catalog

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RoomCatalogRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomCatalogRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = RoomCatalogRepository(db.catalogDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun reorder_and_selection_survive_a_fresh_repository() = runTest {
        repository.upsertDocument(
            PdfDocumentRecord("a", "A", PdfSource.BUNDLED, "a.pdf", "ha", 2, true),
            order = 0,
            selected = true,
        )
        repository.upsertDocument(
            PdfDocumentRecord("b", "B", PdfSource.IMPORTED, "b.pdf", "hb", 1, true),
            order = 1,
            selected = true,
        )
        repository.move("b", MoveTarget.TOP)
        repository.setSelected("a", false)

        val items = RoomCatalogRepository(db.catalogDao()).observePlaylist().first()

        assertEquals(listOf("b", "a"), items.map { it.document.id })
        assertFalse(items.single { it.document.id == "a" }.selected)
    }

    @Test
    fun bundled_documents_cannot_be_removed() = runTest {
        repository.upsertDocument(
            PdfDocumentRecord("a", "A", PdfSource.BUNDLED, "a.pdf", "ha", 1, true),
            order = 0,
            selected = true,
        )

        assertEquals(RemoveResult.BUNDLED_PROTECTED, repository.removeImported("a"))
    }

    @Test
    fun bundled_variants_are_one_logical_item_and_switch_atomically() = runTest {
        seedPolicyPair()

        val before = repository.observePlaylist().first().single()
        assertEquals("policy-portrait", before.document.id)
        assertEquals(2, before.variantOptions.size)
        assertTrue(before.selected)

        repository.setVariant("policy", PdfVariant.ORIGINAL)

        val after = repository.observePlaylist().first().single()
        assertEquals("policy", after.document.id)
        assertEquals(PdfVariant.ORIGINAL, after.document.variant)
        assertEquals(before.order, after.order)
        assertTrue(after.selected)
    }

    @Test
    fun page_exclusions_are_independent_and_last_page_is_protected() = runTest {
        seedPolicyPair()

        assertEquals(
            PageVisibilityResult.UPDATED,
            repository.setPageVisible("policy-portrait", pageIndex = 1, visible = false),
        )
        assertEquals(
            setOf(1),
            repository.observePlaylist().first().single().hiddenPageIndices,
        )
        repository.setVariant("policy", PdfVariant.ORIGINAL)
        assertTrue(repository.observePlaylist().first().single().hiddenPageIndices.isEmpty())

        assertEquals(
            PageVisibilityResult.UPDATED,
            repository.setPageVisible("policy", pageIndex = 0, visible = false),
        )
        assertEquals(
            PageVisibilityResult.LAST_VISIBLE_PAGE,
            repository.setPageVisible("policy", pageIndex = 1, visible = false),
        )
        repository.showAllPages("policy")
        assertTrue(repository.observePlaylist().first().single().hiddenPageIndices.isEmpty())
    }

    @Test
    fun imported_documents_remain_independent_logical_items() = runTest {
        seedPolicyPair()
        repository.upsertDocument(
            PdfDocumentRecord("import", "Import", PdfSource.IMPORTED, "i.pdf", "hi", 3, true),
            order = 2,
            selected = true,
        )

        val items = repository.observePlaylist().first()

        assertEquals(listOf("policy-portrait", "import"), items.map { it.document.id })
        assertTrue(items.last().variantOptions.isEmpty())
    }

    private suspend fun seedPolicyPair() {
        repository.upsertDocument(
            PdfDocumentRecord(
                id = "policy-portrait",
                title = "Policy - Portrait 9:16",
                source = PdfSource.BUNDLED,
                path = "portrait.pdf",
                sha256 = "portrait-hash",
                pageCount = 2,
                available = true,
                familyId = "policy",
                variant = PdfVariant.PORTRAIT,
            ),
            order = 0,
            selected = true,
        )
        repository.upsertDocument(
            PdfDocumentRecord(
                id = "policy",
                title = "Policy - Original",
                source = PdfSource.BUNDLED,
                path = "original.pdf",
                sha256 = "original-hash",
                pageCount = 2,
                available = true,
                familyId = "policy",
                variant = PdfVariant.ORIGINAL,
            ),
            order = 1,
            selected = false,
        )
    }
}
