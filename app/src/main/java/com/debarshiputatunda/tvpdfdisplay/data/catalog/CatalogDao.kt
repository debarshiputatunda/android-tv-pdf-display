package com.debarshiputatunda.tvpdfdisplay.data.catalog

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant

@Dao
abstract class CatalogDao {
    @Query(
        """
        SELECT d.*, p.orderIndex AS playlistOrder, p.selected AS playlistSelected
        FROM pdf_documents AS d
        INNER JOIN playlist_entries AS p ON p.documentId = d.id
        ORDER BY p.orderIndex ASC
        """,
    )
    abstract fun observePlaylist(): Flow<List<PlaylistRow>>

    @Query("SELECT * FROM pdf_variant_preferences")
    abstract fun observeVariantPreferences(): Flow<List<PdfVariantPreferenceEntity>>

    @Query("SELECT * FROM excluded_pages")
    abstract fun observeExcludedPages(): Flow<List<ExcludedPageEntity>>

    @Upsert
    abstract suspend fun upsertDocument(document: PdfDocumentEntity)

    @Upsert
    abstract suspend fun upsertPlaylistEntry(entry: PlaylistEntryEntity)

    @Upsert
    abstract suspend fun upsertVariantPreference(preference: PdfVariantPreferenceEntity)

    @Upsert
    protected abstract suspend fun upsertExcludedPage(exclusion: ExcludedPageEntity)

    @Transaction
    open suspend fun upsertDocumentAndEntry(
        document: PdfDocumentEntity,
        entry: PlaylistEntryEntity,
    ) {
        upsertDocument(document)
        upsertPlaylistEntry(entry)
    }

    @Query("UPDATE playlist_entries SET selected = :selected WHERE documentId = :documentId")
    abstract suspend fun setSelected(documentId: String, selected: Boolean): Int

    @Query(
        "UPDATE playlist_entries SET selected = 0 WHERE documentId IN " +
            "(SELECT id FROM pdf_documents WHERE familyId = :familyId)",
    )
    protected abstract suspend fun clearFamilySelection(familyId: String): Int

    @Query("SELECT documentId FROM playlist_entries ORDER BY orderIndex ASC")
    abstract suspend fun orderedDocumentIds(): List<String>

    @Query("UPDATE playlist_entries SET orderIndex = :orderIndex WHERE documentId = :documentId")
    protected abstract suspend fun updateOrder(documentId: String, orderIndex: Int)

    @Query("SELECT orderIndex FROM playlist_entries WHERE documentId = :documentId")
    protected abstract suspend fun orderOf(documentId: String): Int?

    @Query(
        "SELECT d.*, p.orderIndex AS playlistOrder, p.selected AS playlistSelected " +
            "FROM pdf_documents d INNER JOIN playlist_entries p ON p.documentId = d.id " +
            "WHERE d.familyId = :familyId ORDER BY p.orderIndex",
    )
    abstract suspend fun familyRows(familyId: String): List<PlaylistRow>

    @Query("SELECT * FROM pdf_variant_preferences WHERE familyId = :familyId LIMIT 1")
    abstract suspend fun findVariantPreference(familyId: String): PdfVariantPreferenceEntity?

    @Query("SELECT * FROM pdf_documents WHERE sha256 = :sha256 LIMIT 1")
    abstract suspend fun findByHash(sha256: String): PdfDocumentEntity?

    @Query("SELECT * FROM pdf_documents WHERE id = :documentId LIMIT 1")
    abstract suspend fun findById(documentId: String): PdfDocumentEntity?

    @Query("UPDATE pdf_documents SET available = :available WHERE id = :documentId")
    abstract suspend fun markAvailable(documentId: String, available: Boolean): Int

    @Query("DELETE FROM pdf_documents WHERE id = :documentId")
    abstract suspend fun deleteDocument(documentId: String): Int

    @Query("SELECT COUNT(*) FROM excluded_pages WHERE documentId = :documentId")
    protected abstract suspend fun excludedPageCount(documentId: String): Int

    @Query(
        "SELECT EXISTS(SELECT 1 FROM excluded_pages " +
            "WHERE documentId = :documentId AND pageIndex = :pageIndex)",
    )
    protected abstract suspend fun isPageExcluded(documentId: String, pageIndex: Int): Boolean

    @Query("DELETE FROM excluded_pages WHERE documentId = :documentId AND pageIndex = :pageIndex")
    protected abstract suspend fun deleteExcludedPage(documentId: String, pageIndex: Int): Int

    @Query("DELETE FROM excluded_pages WHERE documentId = :documentId")
    abstract suspend fun clearExcludedPages(documentId: String): Int

    @Transaction
    open suspend fun setVariant(familyId: String, variant: PdfVariant) {
        val rows = familyRows(familyId)
        val chosen = rows.firstOrNull { it.document.variant == variant } ?: return
        val preference = findVariantPreference(familyId)
        val current = rows.firstOrNull { it.document.variant == preference?.preferredVariant }
            ?: rows.filter { it.playlistSelected }.minByOrNull { it.playlistOrder }
            ?: rows.firstOrNull { it.document.variant == PdfVariant.PORTRAIT }
            ?: rows.firstOrNull()
            ?: return
        val selected = rows.any { it.playlistSelected }
        if (current.document.id != chosen.document.id) {
            updateOrder(current.document.id, TEMPORARY_ORDER)
            updateOrder(chosen.document.id, current.playlistOrder)
            updateOrder(current.document.id, chosen.playlistOrder)
        }
        clearFamilySelection(familyId)
        if (selected) setSelected(chosen.document.id, true)
        upsertVariantPreference(PdfVariantPreferenceEntity(familyId, variant))
    }

    @Transaction
    open suspend fun setPageVisible(
        documentId: String,
        pageIndex: Int,
        visible: Boolean,
    ): PageVisibilityResult {
        val document = findById(documentId) ?: return PageVisibilityResult.NOT_FOUND
        if (pageIndex !in 0 until document.pageCount) return PageVisibilityResult.INVALID_PAGE
        val excluded = isPageExcluded(documentId, pageIndex)
        if (visible) {
            if (excluded) deleteExcludedPage(documentId, pageIndex)
            return PageVisibilityResult.UPDATED
        }
        if (excluded) return PageVisibilityResult.UPDATED
        if (document.pageCount - excludedPageCount(documentId) <= 1) {
            return PageVisibilityResult.LAST_VISIBLE_PAGE
        }
        upsertExcludedPage(ExcludedPageEntity(documentId, pageIndex))
        return PageVisibilityResult.UPDATED
    }

    @Transaction
    open suspend fun move(documentId: String, target: MoveTarget) {
        val ids = orderedDocumentIds().toMutableList()
        val currentIndex = ids.indexOf(documentId)
        if (currentIndex == -1 || ids.size < 2) return

        val destination = when (target) {
            MoveTarget.UP -> (currentIndex - 1).coerceAtLeast(0)
            MoveTarget.DOWN -> (currentIndex + 1).coerceAtMost(ids.lastIndex)
            MoveTarget.TOP -> 0
            MoveTarget.BOTTOM -> ids.lastIndex
        }
        if (destination == currentIndex) return

        ids.removeAt(currentIndex)
        ids.add(destination, documentId)
        rewriteOrder(ids)
    }

    @Transaction
    open suspend fun rewriteVisibleOrder(documentIds: List<String>) {
        val orders = documentIds.mapNotNull { orderOf(it) }.sorted()
        if (orders.size != documentIds.size) return
        documentIds.forEachIndexed { index, id -> updateOrder(id, TEMPORARY_ORDER - index) }
        documentIds.forEachIndexed { index, id -> updateOrder(id, orders[index]) }
    }

    @Transaction
    open suspend fun deleteImported(documentId: String): RemoveResult {
        val document = findById(documentId) ?: return RemoveResult.NOT_FOUND
        if (document.source == com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource.BUNDLED) {
            return RemoveResult.BUNDLED_PROTECTED
        }

        deleteDocument(documentId)
        rewriteOrder(orderedDocumentIds())
        return RemoveResult.REMOVED
    }

    private suspend fun rewriteOrder(documentIds: List<String>) {
        documentIds.forEachIndexed { index, id ->
            updateOrder(id, -index - 1)
        }
        documentIds.forEachIndexed { index, id ->
            updateOrder(id, index)
        }
    }

    private companion object {
        const val TEMPORARY_ORDER = -1_000_000
    }
}
