package com.debarshiputatunda.tvpdfdisplay.playback

import com.debarshiputatunda.tvpdfdisplay.core.model.PlaybackCursor
import com.debarshiputatunda.tvpdfdisplay.core.model.PlaylistItem

object PlaylistNavigator {
    fun first(items: List<PlaylistItem>): PlaybackCursor? =
        eligibleItems(items).firstOrNull()?.let { item ->
            PlaybackCursor(item.document.id, visiblePages(item).first())
        }

    fun resolve(
        items: List<PlaylistItem>,
        cursor: PlaybackCursor,
    ): PlaybackCursor? {
        val eligible = eligibleItems(items)
        val active = eligible.firstOrNull { it.document.id == cursor.documentId }
        if (active != null) {
            val pages = visiblePages(active)
            val page = when {
                cursor.pageIndex in pages -> cursor.pageIndex
                else -> pages.firstOrNull { it > cursor.pageIndex } ?: pages.last()
            }
            return PlaybackCursor(active.document.id, page)
        }
        val changedVariant = eligible.firstOrNull { item ->
            item.variantOptions.any { it.documentId == cursor.documentId }
        }
        if (changedVariant != null) {
            return PlaybackCursor(changedVariant.document.id, visiblePages(changedVariant).first())
        }
        return first(eligible)
    }

    fun next(
        items: List<PlaylistItem>,
        cursor: PlaybackCursor,
    ): PlaybackCursor? {
        val eligible = eligibleItems(items)
        if (eligible.isEmpty()) return null
        val currentIndex = eligible.indexOfFirst { it.document.id == cursor.documentId }
        if (currentIndex == -1) return first(eligible)

        val current = eligible[currentIndex]
        visiblePages(current).firstOrNull { it > cursor.pageIndex }?.let { page ->
            return PlaybackCursor(current.document.id, page)
        }
        val next = eligible[(currentIndex + 1) % eligible.size]
        return PlaybackCursor(next.document.id, visiblePages(next).first())
    }

    fun previous(
        items: List<PlaylistItem>,
        cursor: PlaybackCursor,
    ): PlaybackCursor? {
        val eligible = eligibleItems(items)
        if (eligible.isEmpty()) return null
        val currentIndex = eligible.indexOfFirst { it.document.id == cursor.documentId }
        if (currentIndex == -1) {
            val last = eligible.last()
            return PlaybackCursor(last.document.id, visiblePages(last).last())
        }

        val current = eligible[currentIndex]
        visiblePages(current).lastOrNull { it < cursor.pageIndex }?.let { page ->
            return PlaybackCursor(current.document.id, page)
        }
        val previous = eligible[(currentIndex - 1 + eligible.size) % eligible.size]
        return PlaybackCursor(previous.document.id, visiblePages(previous).last())
    }

    fun visiblePages(item: PlaylistItem): List<Int> =
        (0 until item.document.pageCount).filterNot(item.hiddenPageIndices::contains)

    private fun eligibleItems(items: List<PlaylistItem>): List<PlaylistItem> =
        items.asSequence()
            .filter {
                it.selected &&
                    it.document.available &&
                    it.document.pageCount > 0 &&
                    visiblePages(it).isNotEmpty()
            }
            .sortedBy { it.order }
            .toList()
}
