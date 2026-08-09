package com.debarshiputatunda.tvpdfdisplay.data.catalog

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfSource
import com.debarshiputatunda.tvpdfdisplay.core.model.PdfVariant

@Entity(
    tableName = "pdf_documents",
    indices = [Index(value = ["sha256"], unique = true)],
)
data class PdfDocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val source: PdfSource,
    val path: String,
    val sha256: String,
    val pageCount: Int,
    val available: Boolean,
    val importedAtEpochMs: Long,
    val familyId: String? = null,
    val variant: PdfVariant? = null,
)

@Entity(tableName = "pdf_variant_preferences")
data class PdfVariantPreferenceEntity(
    @PrimaryKey val familyId: String,
    val preferredVariant: PdfVariant,
)

@Entity(
    tableName = "excluded_pages",
    primaryKeys = ["documentId", "pageIndex"],
    foreignKeys = [
        ForeignKey(
            entity = PdfDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("documentId")],
)
data class ExcludedPageEntity(
    val documentId: String,
    val pageIndex: Int,
)

@Entity(
    tableName = "playlist_entries",
    foreignKeys = [
        ForeignKey(
            entity = PdfDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["orderIndex"], unique = true)],
)
data class PlaylistEntryEntity(
    @PrimaryKey val documentId: String,
    val orderIndex: Int,
    val selected: Boolean,
)

data class PlaylistRow(
    @Embedded val document: PdfDocumentEntity,
    val playlistOrder: Int,
    val playlistSelected: Boolean,
)

data class PdfDocumentRecord(
    val id: String,
    val title: String,
    val source: PdfSource,
    val path: String,
    val sha256: String,
    val pageCount: Int,
    val available: Boolean,
    val importedAtEpochMs: Long = 0,
    val familyId: String? = null,
    val variant: PdfVariant? = null,
)

enum class MoveTarget {
    UP,
    DOWN,
    TOP,
    BOTTOM,
}

enum class RemoveResult {
    REMOVED,
    NOT_FOUND,
    BUNDLED_PROTECTED,
}

enum class PageVisibilityResult {
    UPDATED,
    NOT_FOUND,
    INVALID_PAGE,
    LAST_VISIBLE_PAGE,
}
