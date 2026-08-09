package com.debarshiputatunda.tvpdfdisplay.data.catalog

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.flow.first

interface PdfUriSource {
    fun displayName(uri: Uri): String

    fun size(uri: Uri): Long?

    fun open(uri: Uri): InputStream
}

class ContentResolverPdfUriSource(
    private val resolver: ContentResolver,
) : PdfUriSource {
    override fun displayName(uri: Uri): String =
        query(uri, OpenableColumns.DISPLAY_NAME)?.takeIf(String::isNotBlank)
            ?: uri.lastPathSegment
            ?: "Imported PDF"

    override fun size(uri: Uri): Long? =
        query(uri, OpenableColumns.SIZE)?.toLongOrNull()?.takeIf { it >= 0L }

    override fun open(uri: Uri): InputStream =
        requireNotNull(resolver.openInputStream(uri)) { "Unable to open $uri" }

    private fun query(uri: Uri, column: String): String? {
        val cursor: Cursor = resolver.query(uri, arrayOf(column), null, null, null) ?: return null
        return cursor.use {
            if (!it.moveToFirst()) return@use null
            val index = it.getColumnIndex(column)
            if (index == -1 || it.isNull(index)) null else it.getString(index)
        }
    }
}

fun interface StorageSpace {
    fun hasSpace(destination: File, incomingBytes: Long): Boolean
}

class AndroidStorageSpace(
    private val safetyMarginBytes: Long = 50L * 1024L * 1024L,
) : StorageSpace {
    override fun hasSpace(destination: File, incomingBytes: Long): Boolean =
        StatFs(destination.absolutePath).availableBytes >= incomingBytes.coerceAtLeast(0L) + safetyMarginBytes
}

enum class ImportFailure {
    NOT_A_PDF,
    ENCRYPTED,
    EMPTY,
    INSUFFICIENT_STORAGE,
    READ_ERROR,
}

sealed interface ImportResult {
    data class Imported(
        val documentId: String,
        val privateFile: File,
    ) : ImportResult

    data class AlreadyPresent(
        val documentId: String,
    ) : ImportResult

    data class Rejected(
        val displayName: String,
        val failure: ImportFailure,
    ) : ImportResult
}

class PdfImporter(
    private val uriSource: PdfUriSource,
    private val destination: File,
    private val catalog: CatalogRepository,
    private val metadataReader: PdfMetadataReader,
    private val storageSpace: StorageSpace = AndroidStorageSpace(),
) {
    suspend fun import(uris: List<Uri>): List<ImportResult> = uris.map { uri -> importOne(uri) }

    suspend fun remove(documentId: String): RemoveResult {
        val result = catalog.removeImported(documentId)
        if (result == RemoveResult.REMOVED) {
            File(destination, "$documentId.pdf").delete()
        }
        return result
    }

    private suspend fun importOne(uri: Uri): ImportResult {
        val displayName = uriSource.displayName(uri)
        if (!destination.exists() && !destination.mkdirs()) {
            return ImportResult.Rejected(displayName, ImportFailure.READ_ERROR)
        }
        val incomingBytes = uriSource.size(uri) ?: 0L
        if (!storageSpace.hasSpace(destination, incomingBytes)) {
            return ImportResult.Rejected(displayName, ImportFailure.INSUFFICIENT_STORAGE)
        }

        val temporary = File(destination, "import-${System.nanoTime()}.tmp")
        return try {
            val sha256 = copyValidatedPdf(uri, temporary)
                ?: return ImportResult.Rejected(displayName, ImportFailure.NOT_A_PDF)
            val existing = catalog.findByHash(sha256)
            if (existing != null) {
                temporary.delete()
                catalog.setSelected(existing.id, true)
                return ImportResult.AlreadyPresent(existing.id)
            }

            val metadata = metadataReader.read(temporary)
            if (metadata.encrypted) {
                temporary.delete()
                return ImportResult.Rejected(displayName, ImportFailure.ENCRYPTED)
            }
            if (metadata.pageCount <= 0) {
                temporary.delete()
                return ImportResult.Rejected(displayName, ImportFailure.EMPTY)
            }

            val documentId = "imported-${sha256.take(24)}"
            val target = File(destination, "$documentId.pdf")
            if (target.exists() && !target.delete()) {
                temporary.delete()
                return ImportResult.Rejected(displayName, ImportFailure.READ_ERROR)
            }
            if (!temporary.renameTo(target)) {
                temporary.delete()
                return ImportResult.Rejected(displayName, ImportFailure.READ_ERROR)
            }

            try {
                val order = catalog.observePlaylist().first().size
                catalog.upsertDocument(
                    record = PdfDocumentRecord(
                        id = documentId,
                        title = displayName.substringBeforeLast('.', displayName),
                        source = PdfSource.IMPORTED,
                        path = target.absolutePath,
                        sha256 = sha256,
                        pageCount = metadata.pageCount,
                        available = true,
                        importedAtEpochMs = System.currentTimeMillis(),
                    ),
                    order = order,
                    selected = true,
                )
            } catch (error: Exception) {
                target.delete()
                throw error
            }
            ImportResult.Imported(documentId, target)
        } catch (_: Exception) {
            temporary.delete()
            ImportResult.Rejected(displayName, ImportFailure.READ_ERROR)
        }
    }

    private fun copyValidatedPdf(uri: Uri, temporary: File): String? {
        val digest = MessageDigest.getInstance("SHA-256")
        uriSource.open(uri).buffered().use { input ->
            val header = ByteArray(PDF_HEADER.size)
            var headerCount = 0
            while (headerCount < header.size) {
                val count = input.read(header, headerCount, header.size - headerCount)
                if (count == -1) break
                headerCount += count
            }
            if (headerCount != header.size || !header.contentEquals(PDF_HEADER)) return null

            FileOutputStream(temporary).use { output ->
                output.write(header)
                digest.update(header)
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                }
                output.fd.sync()
            }
        }
        return digest.digest().toHexString()
    }

    private companion object {
        val PDF_HEADER = "%PDF-".toByteArray(Charsets.US_ASCII)
    }
}
