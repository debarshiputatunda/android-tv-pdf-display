package com.debarshiputatunda.tvpdfdisplay.data.catalog

import com.debarshiputatunda.tvpdfdisplay.core.model.PdfDocument
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariantOption
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

interface CatalogRepository {
    fun observePlaylist(): Flow<List<PlaylistItem>>

    suspend fun upsertDocument(record: PdfDocumentRecord, order: Int, selected: Boolean)

    suspend fun setSelected(documentId: String, selected: Boolean)

    suspend fun setVariant(familyId: String, variant: PdfVariant)

    suspend fun setPageVisible(
        documentId: String,
        pageIndex: Int,
        visible: Boolean,
    ): PageVisibilityResult

    suspend fun showAllPages(documentId: String)

    suspend fun reconcileBundledFamilies()

    suspend fun move(documentId: String, target: MoveTarget)

    suspend fun findByHash(sha256: String): PdfDocumentRecord?

    suspend fun markAvailable(documentId: String, available: Boolean)

    suspend fun removeImported(documentId: String): RemoveResult
}

class RoomCatalogRepository(
    private val dao: CatalogDao,
) : CatalogRepository {
    override fun observePlaylist(): Flow<List<PlaylistItem>> =
        combine(
            dao.observePlaylist(),
            dao.observeVariantPreferences(),
            dao.observeExcludedPages(),
        ) { rows, preferences, exclusions ->
            projectLogicalPlaylist(rows, preferences, exclusions)
        }

    override suspend fun upsertDocument(
        record: PdfDocumentRecord,
        order: Int,
        selected: Boolean,
    ) {
        dao.upsertDocumentAndEntry(
            document = record.toEntity(),
            entry =
            PlaylistEntryEntity(
                documentId = record.id,
                orderIndex = order,
                selected = selected,
            ),
        )
    }

    override suspend fun setSelected(documentId: String, selected: Boolean) {
        val document = dao.findById(documentId) ?: return
        val familyId = document.familyId
        if (familyId == null) {
            dao.setSelected(documentId, selected)
            return
        }
        val rows = dao.familyRows(familyId)
        val preference = dao.findVariantPreference(familyId)
        val chosen = rows.firstOrNull { it.document.variant == preference?.preferredVariant }
            ?: rows.firstOrNull { it.document.id == documentId }
            ?: return
        dao.setVariant(familyId, requireNotNull(chosen.document.variant))
        dao.setSelected(chosen.document.id, selected)
    }

    override suspend fun setVariant(familyId: String, variant: PdfVariant) {
        dao.setVariant(familyId, variant)
    }

    override suspend fun setPageVisible(
        documentId: String,
        pageIndex: Int,
        visible: Boolean,
    ): PageVisibilityResult = dao.setPageVisible(documentId, pageIndex, visible)

    override suspend fun showAllPages(documentId: String) {
        dao.clearExcludedPages(documentId)
    }

    override suspend fun reconcileBundledFamilies() {
        val rows = dao.observePlaylist().first()
        rows.asSequence()
            .filter { it.document.source == PdfSource.BUNDLED && it.document.familyId != null }
            .groupBy { requireNotNull(it.document.familyId) }
            .forEach { (familyId, familyRows) ->
                val stored = dao.findVariantPreference(familyId)?.preferredVariant
                val preferred = familyRows.firstOrNull { it.document.variant == stored }
                    ?: familyRows.filter { it.playlistSelected }.minByOrNull { it.playlistOrder }
                    ?: familyRows.firstOrNull { it.document.variant == PdfVariant.PORTRAIT }
                    ?: familyRows.minByOrNull { it.playlistOrder }
                    ?: return@forEach
                dao.setVariant(familyId, requireNotNull(preferred.document.variant))
            }
    }

    override suspend fun move(documentId: String, target: MoveTarget) {
        val items = observePlaylist().first()
        val currentIndex = items.indexOfFirst { item ->
            item.document.id == documentId ||
                item.variantOptions.any { it.documentId == documentId }
        }
        if (currentIndex == -1 || items.size < 2) return
        val destination = when (target) {
            MoveTarget.UP -> (currentIndex - 1).coerceAtLeast(0)
            MoveTarget.DOWN -> (currentIndex + 1).coerceAtMost(items.lastIndex)
            MoveTarget.TOP -> 0
            MoveTarget.BOTTOM -> items.lastIndex
        }
        if (destination == currentIndex) return
        val ids = items.map { it.document.id }.toMutableList()
        ids.add(destination, ids.removeAt(currentIndex))
        dao.rewriteVisibleOrder(ids)
    }

    override suspend fun findByHash(sha256: String): PdfDocumentRecord? =
        dao.findByHash(sha256)?.toRecord()

    override suspend fun markAvailable(documentId: String, available: Boolean) {
        dao.markAvailable(documentId, available)
    }

    override suspend fun removeImported(documentId: String): RemoveResult {
        return dao.deleteImported(documentId)
    }
}

private fun projectLogicalPlaylist(
    rows: List<PlaylistRow>,
    preferences: List<PdfVariantPreferenceEntity>,
    exclusions: List<ExcludedPageEntity>,
): List<PlaylistItem> {
    val preferenceByFamily = preferences.associateBy { it.familyId }
    val hiddenByDocument = exclusions.groupBy(ExcludedPageEntity::documentId)
        .mapValues { (_, pages) -> pages.map(ExcludedPageEntity::pageIndex).toSet() }
    val imported = rows.filter { it.document.familyId == null }.map { row ->
        row.toDomain(hiddenByDocument[row.document.id].orEmpty())
    }
    val bundled = rows.filter { it.document.familyId != null }
        .groupBy { requireNotNull(it.document.familyId) }
        .mapNotNull { (familyId, familyRows) ->
            val preferredVariant = preferenceByFamily[familyId]?.preferredVariant
            val preferred = familyRows.firstOrNull { it.document.variant == preferredVariant }
                ?: familyRows.filter { it.playlistSelected }.minByOrNull { it.playlistOrder }
                ?: familyRows.firstOrNull { it.document.variant == PdfVariant.PORTRAIT }
                ?: familyRows.minByOrNull { it.playlistOrder }
                ?: return@mapNotNull null
            preferred.toDomain(hiddenByDocument[preferred.document.id].orEmpty()).copy(
                document = preferred.toDocument().copy(title = preferred.document.title.logicalTitle()),
                selected = familyRows.any { it.playlistSelected },
                variantOptions = familyRows.mapNotNull { row ->
                    row.document.variant?.let { variant ->
                        PdfVariantOption(
                            documentId = row.document.id,
                            variant = variant,
                            pageCount = row.document.pageCount,
                            available = row.document.available,
                            hiddenPageIndices = hiddenByDocument[row.document.id].orEmpty(),
                        )
                    }
                }.sortedBy { it.variant.ordinal },
            )
        }
    return (bundled + imported).sortedBy(PlaylistItem::order)
}

private fun PlaylistRow.toDomain(hiddenPages: Set<Int> = emptySet()): PlaylistItem = PlaylistItem(
    document = toDocument(),
    order = playlistOrder,
    selected = playlistSelected,
    hiddenPageIndices = hiddenPages,
)

private fun PlaylistRow.toDocument(): PdfDocument = PdfDocument(
        id = document.id,
        title = document.title,
        source = document.source,
        path = document.path,
        pageCount = document.pageCount,
        available = document.available,
        familyId = document.familyId,
        variant = document.variant,
)

private fun String.logicalTitle(): String =
    removeSuffix(" - Portrait 9:16").removeSuffix(" - Original")

private fun PdfDocumentRecord.toEntity(): PdfDocumentEntity = PdfDocumentEntity(
    id = id,
    title = title,
    source = source,
    path = path,
    sha256 = sha256,
    pageCount = pageCount,
    available = available,
    importedAtEpochMs = importedAtEpochMs,
    familyId = familyId,
    variant = variant,
)

private fun PdfDocumentEntity.toRecord(): PdfDocumentRecord = PdfDocumentRecord(
    id = id,
    title = title,
    source = source,
    path = path,
    sha256 = sha256,
    pageCount = pageCount,
    available = available,
    importedAtEpochMs = importedAtEpochMs,
    familyId = familyId,
    variant = variant,
)
