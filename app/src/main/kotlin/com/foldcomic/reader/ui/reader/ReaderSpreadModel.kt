package com.foldcomic.reader.ui.reader

import com.foldcomic.reader.model.ComicPage
import com.foldcomic.reader.model.IssueManifest
import com.foldcomic.reader.model.SwipeDirection

sealed interface ReaderSlot {
    data class SingleCover(val coverFile: String) : ReaderSlot

    data class FaceDownCoverSpread(
        val backCoverFile: String,
        val frontCoverFile: String,
    ) : ReaderSlot

    data class SinglePage(val page: ComicPage) : ReaderSlot

    data class TwoPageSpread(
        val leftPage: ComicPage?,
        val rightPage: ComicPage?,
    ) : ReaderSlot {
        val pageNumbers: List<Int>
            get() = listOfNotNull(leftPage?.pageNumber, rightPage?.pageNumber)
    }

    data object EndOfIssue : ReaderSlot
}

object ReaderSpreadModel {

    /**
     * Builds the ordered list of reader slots starting from Cover (slot 0),
     * followed by interior page(s), and ending with the End-of-Issue Menu slot.
     */
    fun buildSlots(
        manifest: IssueManifest,
        isSpreadMode: Boolean,
        swipeDirection: SwipeDirection,
    ): List<ReaderSlot> {
        val slots = mutableListOf<ReaderSlot>()
        if (isSpreadMode) {
            slots += ReaderSlot.FaceDownCoverSpread(
                backCoverFile = manifest.coverBack,
                frontCoverFile = manifest.coverFront,
            )
            val orderedPages = manifest.pages.sortedBy { it.pageNumber }
            var i = 0
            while (i < orderedPages.size) {
                val first = orderedPages[i]
                val second = orderedPages.getOrNull(i + 1)
                slots += when (swipeDirection) {
                    SwipeDirection.LTR -> ReaderSlot.TwoPageSpread(leftPage = first, rightPage = second)
                    SwipeDirection.RTL -> ReaderSlot.TwoPageSpread(leftPage = second, rightPage = first)
                }
                i += 2
            }
        } else {
            slots += ReaderSlot.SingleCover(coverFile = manifest.coverFront)
            manifest.pages
                .sortedBy { it.pageNumber }
                .forEach { page ->
                    slots += ReaderSlot.SinglePage(page)
                }
        }
        slots += ReaderSlot.EndOfIssue
        return slots
    }

    /**
     * Maps a logical position (0 = Cover, 1..N = pageNumber, >N = EndOfIssue)
     * to the matching slot index in [slots].
     */
    fun slotIndexForLogicalPage(
        logicalPage: Int,
        slots: List<ReaderSlot>,
    ): Int {
        if (slots.isEmpty()) return 0
        if (logicalPage <= 0) return 0
        val endSlotIndex = slots.indexOfLast { it is ReaderSlot.EndOfIssue }.takeIf { it >= 0 } ?: slots.lastIndex
        val match = slots.indexOfFirst { slot ->
            when (slot) {
                is ReaderSlot.SinglePage -> slot.page.pageNumber == logicalPage
                is ReaderSlot.TwoPageSpread ->
                    slot.leftPage?.pageNumber == logicalPage || slot.rightPage?.pageNumber == logicalPage
                else -> false
            }
        }
        return if (match >= 0) match else endSlotIndex
    }

    /**
     * Returns the primary logical page represented by [slot] (0 for cover,
     * smallest pageNumber for spread, Int.MAX_VALUE for EndOfIssue).
     */
    fun logicalPageForSlot(slot: ReaderSlot): Int {
        return when (slot) {
            is ReaderSlot.SingleCover, is ReaderSlot.FaceDownCoverSpread -> 0
            is ReaderSlot.SinglePage -> slot.page.pageNumber
            is ReaderSlot.TwoPageSpread -> slot.pageNumbers.minOrNull() ?: 0
            ReaderSlot.EndOfIssue -> Int.MAX_VALUE
        }
    }

    /**
     * Keeps the exact page the reader was on when folding or unfolding.
     * If [previousFocusedPage] still belongs to [slot], it is preserved;
     * otherwise the first page of the slot in reading order is used.
     */
    fun focusedPageAfterSettle(
        slot: ReaderSlot,
        previousFocusedPage: Int,
        swipeDirection: SwipeDirection,
    ): Int {
        if (slot.containsLogicalPage(previousFocusedPage)) {
            return previousFocusedPage
        }
        return slot.readingOrderPrimaryPage(swipeDirection)
    }
}
