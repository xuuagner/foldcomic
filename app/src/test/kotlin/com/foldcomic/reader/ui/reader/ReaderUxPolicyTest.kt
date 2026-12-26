package com.foldcomic.reader.ui.reader

import com.foldcomic.reader.model.ComicPage
import com.foldcomic.reader.model.IssueManifest
import com.foldcomic.reader.model.PageMediaType
import com.foldcomic.reader.model.SwipeDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderUxPolicyTest {

    private fun sampleManifest(pageCount: Int = 6) = IssueManifest(
        issueId = "issue-03",
        version = 3,
        issueNumber = 3,
        title = "Sample",
        coverFront = "front.webp",
        coverBack = "back.webp",
        pages = (1..pageCount).map { n ->
            ComicPage(
                pageNumber = n,
                title = "Page $n",
                type = PageMediaType.WEBP,
                file = "p$n.webp",
            )
        },
    )

    @Test
    fun foldUnfold_preservesExactPageFour() {
        val manifest = sampleManifest()
        val singleSlots = ReaderSpreadModel.buildSlots(manifest, isSpreadMode = false, SwipeDirection.LTR)
        val spreadSlots = ReaderSpreadModel.buildSlots(manifest, isSpreadMode = true, SwipeDirection.LTR)

        val unfoldedSlot = spreadSlots[ReaderSpreadModel.slotIndexForLogicalPage(4, spreadSlots)]
        val focused = ReaderSpreadModel.focusedPageAfterSettle(unfoldedSlot, 4, SwipeDirection.LTR)
        assertEquals(4, focused)

        val foldedSlot = singleSlots[ReaderSpreadModel.slotIndexForLogicalPage(focused, singleSlots)]
        assertEquals(4, ReaderSpreadModel.focusedPageAfterSettle(foldedSlot, focused, SwipeDirection.LTR))
    }

    @Test
    fun swipingToANewSpread_usesReadingOrderPrimaryPage() {
        val spreadSlots = ReaderSpreadModel.buildSlots(sampleManifest(), isSpreadMode = true, SwipeDirection.LTR)
        val nextSpread = spreadSlots[3] as ReaderSlot.TwoPageSpread
        assertEquals(5, nextSpread.leftPage?.pageNumber)
        assertEquals(
            5,
            ReaderSpreadModel.focusedPageAfterSettle(nextSpread, previousFocusedPage = 4, SwipeDirection.LTR),
        )
    }

    @Test
    fun rtlSpread_keepsFocusedPageWhenItStillBelongsToTheSlot() {
        val spreadSlots = ReaderSpreadModel.buildSlots(sampleManifest(5), isSpreadMode = true, SwipeDirection.RTL)
        val firstSpread = spreadSlots[1]
        assertEquals(1, ReaderSpreadModel.focusedPageAfterSettle(firstSpread, 1, SwipeDirection.RTL))
        assertEquals(2, ReaderSpreadModel.focusedPageAfterSettle(firstSpread, 2, SwipeDirection.RTL))
    }

    @Test
    fun hingePanes_keepEachPageOnItsOwnSideOfTheCrease() {
        val panes = FoldSpreadLayout.computePanes(
            totalWidthPx = 2000,
            containerWindowLeftPx = 0,
            hingeLeftWindowPx = 980,
            hingeRightWindowPx = 1020,
            fallbackHingePx = 28,
        )
        assertEquals(980, panes.leftWidthPx)
        assertEquals(40, panes.hingeWidthPx)
        assertEquals(980, panes.rightWidthPx)
        assertEquals(2000, panes.totalWidthPx)
    }

    @Test
    fun hingePanes_expandZeroWidthCreaseWithoutCrossingPages() {
        val panes = FoldSpreadLayout.computePanes(
            totalWidthPx = 1800,
            containerWindowLeftPx = 0,
            hingeLeftWindowPx = 900,
            hingeRightWindowPx = 900,
            fallbackHingePx = 24,
        )
        assertTrue(panes.leftWidthPx > 0)
        assertTrue(panes.rightWidthPx > 0)
        assertEquals(24, panes.hingeWidthPx)
        assertEquals(1800, panes.totalWidthPx)
        assertTrue(panes.leftWidthPx + panes.hingeWidthPx <= 1800)
    }

    @Test
    fun hingePanes_fallBackToCenteredGutterWhenBoundsAreMissing() {
        val panes = FoldSpreadLayout.computePanes(
            totalWidthPx = 1600,
            containerWindowLeftPx = 0,
            hingeLeftWindowPx = null,
            hingeRightWindowPx = null,
            fallbackHingePx = 20,
        )
        assertEquals(20, panes.hingeWidthPx)
        assertEquals(panes.leftWidthPx, panes.rightWidthPx)
        assertEquals(1600, panes.totalWidthPx)
    }

    @Test
    fun pageTurnStrips_reserveNarrowEdgesAndIgnoreCenterDrags() {
        assertTrue(PageTurnStrips.isInTurnStrip(10f, 400f, 32f))
        assertTrue(PageTurnStrips.isInTurnStrip(390f, 400f, 32f))
        assertFalse(PageTurnStrips.isInTurnStrip(200f, 400f, 32f))
        assertEquals(1, PageTurnStrips.turnDelta(dragX = -80f, thresholdPx = 36f, isRtl = false))
        assertEquals(-1, PageTurnStrips.turnDelta(dragX = 80f, thresholdPx = 36f, isRtl = false))
        assertEquals(0, PageTurnStrips.turnDelta(dragX = -10f, thresholdPx = 36f, isRtl = false))
        assertEquals(1, PageTurnStrips.turnDelta(dragX = 80f, thresholdPx = 36f, isRtl = true))
    }

    @Test
    fun motion_runsOnlyWhileThePageIsSettledOnScreen() {
        assertTrue(MediaMotionPolicy.shouldRunMotion(true, isPagerScrolling = false, isFoldTransition = false))
        assertFalse(MediaMotionPolicy.shouldRunMotion(true, isPagerScrolling = true, isFoldTransition = false))
        assertFalse(MediaMotionPolicy.shouldRunMotion(true, isPagerScrolling = false, isFoldTransition = true))
        assertFalse(MediaMotionPolicy.shouldRunMotion(false, isPagerScrolling = false, isFoldTransition = false))
    }
}
