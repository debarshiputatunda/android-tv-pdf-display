package com.debarshiputatunda.tvpdfdisplay.data.catalog

import android.net.Uri
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PdfImporterTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var catalog: RecordingCatalogRepository
    private lateinit var privateDirectory: File

    @Test
    fun valid_import_is_hashed_copied_and_selected() = runTest {
        val source = tempPdf("notice.pdf", "%PDF-1.4\nfixture")

        val result = importer(PdfMetadata(3, encrypted = false)).import(listOf(Uri.fromFile(source)))
        val imported = result.single() as ImportResult.Imported

        assertTrue(imported.privateFile.exists())
        assertEquals(3, catalog.record(imported.documentId).pageCount)
    }

    @Test
    fun duplicate_hash_selects_existing_without_copying_again() = runTest {
        val source = tempPdf("same.pdf", "%PDF-1.4\nsame")
        val importer = importer()
        importer.import(listOf(Uri.fromFile(source)))

        val second = importer.import(listOf(Uri.fromFile(source))).single()

        assertTrue(second is ImportResult.AlreadyPresent)
        assertEquals(1, privateDirectory.listFiles { file -> file.extension == "pdf" }!!.size)
    }

    @Test
    fun non_pdf_encrypted_and_zero_page_files_are_rejected() = runTest {
        assertEquals(
            ImportFailure.NOT_A_PDF,
            rejected("plain.txt", "hello", PdfMetadata(0, encrypted = false)),
        )
        assertEquals(
            ImportFailure.ENCRYPTED,
            rejected("locked.pdf", "%PDF-", PdfMetadata(1, encrypted = true)),
        )
        assertEquals(
            ImportFailure.EMPTY,
            rejected("empty.pdf", "%PDF-", PdfMetadata(0, encrypted = false)),
        )
    }

    private fun importer(metadata: PdfMetadata = PdfMetadata(1, encrypted = false)): PdfImporter {
        catalog = if (::catalog.isInitialized) catalog else RecordingCatalogRepository()
        privateDirectory = if (::privateDirectory.isInitialized) {
            privateDirectory
        } else {
            temporaryFolder.newFolder("private-pdfs")
        }
        return PdfImporter(
            uriSource = FilePdfUriSource(),
            destination = privateDirectory,
            catalog = catalog,
            metadataReader = FakePdfMetadataReader(metadata),
            storageSpace = StorageSpace { _, _ -> true },
        )
    }

    private fun tempPdf(name: String, contents: String): File =
        temporaryFolder.newFile(name).apply { writeText(contents) }

    private suspend fun rejected(
        name: String,
        contents: String,
        metadata: PdfMetadata,
    ): ImportFailure {
        val result = importer(metadata).import(listOf(Uri.fromFile(tempPdf(name, contents)))).single()
        return (result as ImportResult.Rejected).failure
    }
}
