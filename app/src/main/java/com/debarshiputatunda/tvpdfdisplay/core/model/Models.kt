package com.debarshiputatunda.tvpdfdisplay.core.model

enum class PdfSource {
    BUNDLED,
    IMPORTED,
}

enum class OrientationMode {
    AUTO,
    PORTRAIT_CLOCKWISE,
    PORTRAIT_COUNTER_CLOCKWISE,
    LANDSCAPE,
}

enum class PdfVariant {
    PORTRAIT,
    ORIGINAL,
}

enum class SlideshowBackground {
    WHITE,
    BLACK,
    DARK_GRAY,
    LIGHT_GRAY,
    ACCENT_ORANGE,
    ACCENT_RED,
}

data class PdfDocument(
    val id: String,
    val title: String,
    val source: PdfSource,
    val path: String,
    val pageCount: Int,
    val available: Boolean,
    val familyId: String? = null,
    val variant: PdfVariant? = null,
)

data class PdfVariantOption(
    val documentId: String,
    val variant: PdfVariant,
    val pageCount: Int,
    val available: Boolean,
    val hiddenPageIndices: Set<Int> = emptySet(),
)

data class PlaylistItem(
    val document: PdfDocument,
    val order: Int,
    val selected: Boolean,
    val hiddenPageIndices: Set<Int> = emptySet(),
    val variantOptions: List<PdfVariantOption> = emptyList(),
)

data class PlaybackCursor(
    val documentId: String,
    val pageIndex: Int,
)

data class DisplaySettings(
    val dwellMs: Long = 20_000L,
    val pageTransitionMs: Int = 600,
    val pdfTransitionMs: Int = 900,
    val orientation: OrientationMode = OrientationMode.AUTO,
    val slideshowBackground: SlideshowBackground = SlideshowBackground.WHITE,
    val bootResume: Boolean = false,
) {
    fun validated(): DisplaySettings = copy(
        dwellMs = dwellMs.coerceIn(MIN_PAGE_DURATION_MS, MAX_PAGE_DURATION_MS),
        pageTransitionMs = pageTransitionMs.coerceIn(MIN_TRANSITION_MS, MAX_TRANSITION_MS),
        pdfTransitionMs = pdfTransitionMs.coerceIn(MIN_TRANSITION_MS, MAX_TRANSITION_MS),
    )

    private companion object {
        const val MIN_PAGE_DURATION_MS = 5_000L
        const val MAX_PAGE_DURATION_MS = 3_600_000L
        const val MIN_TRANSITION_MS = 0
        const val MAX_TRANSITION_MS = 5_000
    }
}

sealed interface PlaybackState {
    data object Stopped : PlaybackState

    data class Loading(
        val cursor: PlaybackCursor,
    ) : PlaybackState

    data class Playing(
        val cursor: PlaybackCursor,
        val remainingMs: Long,
    ) : PlaybackState

    data class Paused(
        val cursor: PlaybackCursor,
        val remainingMs: Long,
    ) : PlaybackState

    data class RecoverableError(
        val message: String,
    ) : PlaybackState
}
