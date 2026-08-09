package com.debarshiputatunda.tvpdfdisplay.data.catalog

import android.net.Uri
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfDocument
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

data class RecordedUpsert(
    val record: PdfDocumentRecord,
    val order: Int,
    val selected: Boolean,
)

class RecordingCatalogRepository : CatalogRepository {
    val upserts = mutableListOf<RecordedUpsert>()
    val uniqueDocuments = linkedMapOf<String, PdfDocumentRecord>()
    private val playlist = MutableStateFlow<List<PlaylistItem>>(emptyList())

    override fun observePlaylist(): Flow<List<PlaylistItem>> = playlist

    override suspend fun upsertDocument(
        record: PdfDocumentRecord,
        order: Int,
        selected: Boolean,
    ) {
        upserts += RecordedUpsert(record, order, selected)
        uniqueDocuments[record.id] = record
        val items = playlist.value.associateBy { it.document.id }.toMutableMap()
        items[record.id] = PlaylistItem(
            document = PdfDocument(
                record.id,
                record.title,
                record.source,
                record.path,
                record.pageCount,
                record.available,
                record.familyId,
                record.variant,
            ),
            order = order,
            selected = selected,
        )
        playlist.value = items.values.sortedBy { it.order }
    }

    override suspend fun setSelected(documentId: String, selected: Boolean) {
        playlist.value = playlist.value.map { item ->
            if (item.document.id == documentId) item.copy(selected = selected) else item
        }
    }

    override suspend fun setVariant(familyId: String, variant: PdfVariant) = Unit

    override suspend fun setPageVisible(
        documentId: String,
        pageIndex: Int,
        visible: Boolean,
    ): PageVisibilityResult = PageVisibilityResult.UPDATED

    override suspend fun showAllPages(documentId: String) = Unit

    override suspend fun reconcileBundledFamilies() = Unit

    override suspend fun move(documentId: String, target: MoveTarget) = Unit

    override suspend fun findByHash(sha256: String): PdfDocumentRecord? =
        uniqueDocuments.values.find { it.sha256 == sha256 }

    override suspend fun markAvailable(documentId: String, available: Boolean) = Unit

    override suspend fun removeImported(documentId: String): RemoveResult {
        val record = uniqueDocuments[documentId] ?: return RemoveResult.NOT_FOUND
        if (record.source == PdfSource.BUNDLED) return RemoveResult.BUNDLED_PROTECTED
        uniqueDocuments.remove(documentId)
        playlist.value = playlist.value.filterNot { it.document.id == documentId }
        return RemoveResult.REMOVED
    }

    fun record(documentId: String): PdfDocumentRecord = requireNotNull(uniqueDocuments[documentId])
}

class MapAssetSource(
    private val files: Map<String, ByteArray>,
) : AssetSource {
    override fun open(path: String): InputStream =
        requireNotNull(files[path]) { "Missing fixture asset $path" }.inputStream()
}

class FakePdfMetadataReader(
    private val metadata: PdfMetadata = PdfMetadata(pageCount = 2, encrypted = false),
) : PdfMetadataReader {
    override suspend fun read(file: File): PdfMetadata = metadata
}

class FilePdfUriSource : PdfUriSource {
    override fun displayName(uri: Uri): String = requireNotNull(uri.lastPathSegment)

    override fun size(uri: Uri): Long = requireNotNull(uri.path).let(::File).length()

    override fun open(uri: Uri): InputStream = requireNotNull(uri.path).let(::File).inputStream()
}

fun validTwentyFourAssetMap(): Map<String, ByteArray> {
    val entries = (0 until 24).map { index ->
        val number = index % 12 + 1
        val portrait = index < 12
        val variant = if (portrait) "portrait" else "original"
        val selectedByDefault = portrait
        """{"id":"bundled-$variant-$number","familyId":"bundled-family-$number","title":"Policy $number - ${variant.replaceFirstChar(Char::uppercase)}","asset":"pdfs/$variant-$number.pdf","order":$index,"variant":"$variant","selectedByDefault":$selectedByDefault}"""
    }
    return buildMap {
        put("bundled_pdfs.json", "[${entries.joinToString(",")}]".toByteArray())
        listOf("portrait", "original").forEach { variant ->
            (1..12).forEach { number ->
                put(
                    "pdfs/$variant-$number.pdf",
                    "%PDF-1.4\nfixture-$variant-$number".toByteArray(),
                )
            }
        }
    }
}
