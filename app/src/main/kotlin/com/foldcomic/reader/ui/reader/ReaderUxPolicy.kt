package com.foldcomic.reader.ui.reader

import com.foldcomic.reader.model.SwipeDirection
import kotlin.math.abs

/**
 * Pure layout and gesture rules for foldable reading. Kept free of Android
 * UI types so unit tests can lock the Z Fold 7 / S23 Ultra behavior.
 */
object FoldSpreadLayout {
    const val INNER_CAPTION_INSET_DP = 18f
    const val FALLBACK_HINGE_DP = 14f
    const val MIN_HINGE_DP = 8f
    const val MAX_HINGE_DP = 36f

    data class SpreadPanes(
        val leftWidthPx: Int,
        val hingeWidthPx: Int,
        val rightWidthPx: Int,
    ) {
        val totalWidthPx: Int get() = leftWidthPx + hingeWidthPx + rightWidthPx
    }

    /**
     * Places the hinge in the gutter between pages. A page never crosses the
     * crease: the left pane ends at the hinge start and the right pane begins
     * at the hinge end.
     */
    fun computePanes(
        totalWidthPx: Int,
        containerWindowLeftPx: Int,
        hingeLeftWindowPx: Int?,
        hingeRightWindowPx: Int?,
        fallbackHingePx: Int,
    ): SpreadPanes {
        val safeTotal = totalWidthPx.coerceAtLeast(2)
        val fallback = fallbackHingePx.coerceIn(1, (safeTotal / 5).coerceAtLeast(1))

        if (hingeLeftWindowPx != null && hingeRightWindowPx != null) {
            var localLeft = (hingeLeftWindowPx - containerWindowLeftPx).coerceIn(0, safeTotal)
            var localRight = (hingeRightWindowPx - containerWindowLeftPx).coerceIn(0, safeTotal)
            if (localRight < localLeft) {
                val swap = localLeft
                localLeft = localRight
                localRight = swap
            }
            if (localRight == localLeft) {
                val half = fallback / 2
                localLeft = (localLeft - half).coerceAtLeast(0)
                localRight = (localLeft + fallback).coerceAtMost(safeTotal)
            }
            val left = localLeft
            val hinge = (localRight - localLeft).coerceAtLeast(1)
            val right = (safeTotal - localRight).coerceAtLeast(0)
            if (left > 0 && right > 0 && left + hinge + right == safeTotal) {
                return SpreadPanes(left, hinge, right)
            }
        }

        val remaining = (safeTotal - fallback).coerceAtLeast(2)
        val left = remaining / 2
        val right = remaining - left
        return SpreadPanes(leftWidthPx = left, hingeWidthPx = fallback, rightWidthPx = right)
    }
}

object PageTurnStrips {
    const val EDGE_WIDTH_DP = 32f
    const val TURN_DRAG_THRESHOLD_DP = 36f

    fun isInTurnStrip(x: Float, width: Float, edgeWidth: Float): Boolean {
        if (width <= 0f || edgeWidth <= 0f) return false
        return x <= edgeWidth || x >= width - edgeWidth
    }

    /**
     * @return +1 to advance, -1 to go back, 0 if the drag is too small.
     */
    fun turnDelta(dragX: Float, thresholdPx: Float, isRtl: Boolean): Int {
        if (abs(dragX) < thresholdPx) return 0
        val advancing = if (isRtl) dragX > 0f else dragX < 0f
        return if (advancing) 1 else -1
    }
}

object MediaMotionPolicy {
    fun shouldRunMotion(
        isPageSettledOnScreen: Boolean,
        isPagerScrolling: Boolean,
        isFoldTransition: Boolean,
    ): Boolean = isPageSettledOnScreen && !isPagerScrolling && !isFoldTransition
}

fun ReaderSlot.containsLogicalPage(logicalPage: Int): Boolean {
    return when (this) {
        is ReaderSlot.SingleCover, is ReaderSlot.FaceDownCoverSpread -> logicalPage <= 0
        is ReaderSlot.SinglePage -> page.pageNumber == logicalPage
        is ReaderSlot.TwoPageSpread -> logicalPage in pageNumbers
        ReaderSlot.EndOfIssue -> logicalPage == Int.MAX_VALUE
    }
}

fun ReaderSlot.readingOrderPrimaryPage(swipeDirection: SwipeDirection): Int {
    return when (this) {
        is ReaderSlot.SingleCover, is ReaderSlot.FaceDownCoverSpread -> 0
        is ReaderSlot.SinglePage -> page.pageNumber
        is ReaderSlot.TwoPageSpread -> when (swipeDirection) {
            SwipeDirection.LTR -> leftPage?.pageNumber ?: rightPage?.pageNumber ?: 0
            SwipeDirection.RTL -> rightPage?.pageNumber ?: leftPage?.pageNumber ?: 0
        }
        ReaderSlot.EndOfIssue -> Int.MAX_VALUE
    }
}
