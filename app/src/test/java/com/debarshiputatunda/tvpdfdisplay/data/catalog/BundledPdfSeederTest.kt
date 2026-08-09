package com.debarshiputatunda.tvpdfdisplay.data.catalog

import java.nio.file.Files
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BundledPdfSeederTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun standalone_bundled_entry_seeds_selected_without_variant_metadata() = runTest {
        val catalog = RecordingCatalogRepository()
        val assets = MapAssetSource(
            mapOf(
                "bundled_pdfs.json" to """[
                  {"id":"setup-guide","title":"Android TV PDF Display Setup Guide",
                   "asset":"pdfs/android_tv_pdf_display_setup_guide.pdf",
                   "order":0,"selectedByDefault":true}
                ]""".trimIndent().toByteArray(),
                "pdfs/android_tv_pdf_display_setup_guide.pdf" to "valid".toByteArray(),
            ),
        )

        BundledPdfSeeder(
            assets = assets,
            destination = temporaryFolder.newFolder("standalone"),
            catalog = catalog,
            metadataReader = FakePdfMetadataReader(),
        ).seed()

        val guide = catalog.record("setup-guide")
        assertEquals(null, guide.familyId)
        assertEquals(null, guide.variant)
        assertTrue(catalog.observePlaylist().first().single().selected)
    }

    @Test
    fun interrupted_seed_is_replaced_atomically_and_order_is_preserved() = runTest {
        val destination = temporaryFolder.newFolder("bundled")
        Files.write(destination.toPath().resolve("bundled-1.tmp"), "partial".toByteArray())
        val catalog = RecordingCatalogRepository()
        val assets = MapAssetSource(validTwentyFourAssetMap())

        BundledPdfSeeder(
            assets = assets,
            destination = destination,
            catalog = catalog,
            metadataReader = FakePdfMetadataReader(PdfMetadata(pageCount = 2, encrypted = false)),
        ).seed()

        assertFalse(Files.exists(destination.toPath().resolve("bundled-1.tmp")))
        assertEquals((0..23).toList(), catalog.upserts.map { it.order })
        assertTrue(catalog.upserts.take(12).all { it.selected })
        assertTrue(catalog.upserts.drop(12).none { it.selected })
    }

    @Test
    fun second_seed_does_not_duplicate_catalog_entries() = runTest {
        val catalog = RecordingCatalogRepository()
        val seeder = BundledPdfSeeder(
            assets = MapAssetSource(validTwentyFourAssetMap()),
            destination = temporaryFolder.newFolder("second-seed"),
            catalog = catalog,
            metadataReader = FakePdfMetadataReader(),
        )

        seeder.seed()
        seeder.seed()

        assertEquals(24, catalog.uniqueDocuments.size)
    }

    @Test
    fun bundled_pairs_receive_shared_family_and_distinct_variant_metadata() = runTest {
        val catalog = RecordingCatalogRepository()
        BundledPdfSeeder(
            assets = MapAssetSource(validTwentyFourAssetMap()),
            destination = temporaryFolder.newFolder("variant-metadata"),
            catalog = catalog,
            metadataReader = FakePdfMetadataReader(),
        ).seed()

        val portrait = catalog.record("bundled-portrait-1")
        val original = catalog.record("bundled-original-1")
        assertEquals("bundled-family-1", portrait.familyId)
        assertEquals("bundled-family-1", original.familyId)
        assertEquals(PdfVariant.PORTRAIT, portrait.variant)
        assertEquals(PdfVariant.ORIGINAL, original.variant)
    }

    @Test
    fun upgrade_preserves_known_order_and_selection_and_appends_new_variants_unselected() = runTest {
        val catalog = RecordingCatalogRepository()
        (1..12).forEach { number ->
            catalog.upsertDocument(
                record = PdfDocumentRecord(
                    id = "bundled-original-$number",
                    title = "Policy $number",
                    source = PdfSource.BUNDLED,
                    path = "old-$number.pdf",
                    sha256 = "old-$number",
                    pageCount = 1,
                    available = true,
                ),
                order = 12 - number,
                selected = number % 2 == 0,
            )
        }
        catalog.upsertDocument(
            record = PdfDocumentRecord(
                id = "imported-existing",
                title = "Imported",
                source = PdfSource.IMPORTED,
                path = "imported.pdf",
                sha256 = "imported",
                pageCount = 1,
                available = true,
            ),
            order = 12,
            selected = true,
        )
        val before = catalog.observePlaylist().first().associateBy { it.document.id }

        BundledPdfSeeder(
            assets = MapAssetSource(validTwentyFourAssetMap()),
            destination = temporaryFolder.newFolder("upgrade-seed"),
            catalog = catalog,
            metadataReader = FakePdfMetadataReader(),
        ).seed()

        val after = catalog.observePlaylist().first().associateBy { it.document.id }
        before.forEach { (id, previous) ->
            assertEquals(previous.order, after.getValue(id).order)
            assertEquals(previous.selected, after.getValue(id).selected)
        }
        val portraits = (1..12).map { after.getValue("bundled-portrait-$it") }
        assertEquals((13..24).toList(), portraits.map { it.order })
        assertTrue(portraits.none { it.selected })
    }
}
