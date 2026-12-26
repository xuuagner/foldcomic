package com.foldcomic.reader.ui.reader

import com.foldcomic.reader.data.ReaderPrefsState
import com.foldcomic.reader.model.ComicPage
import com.foldcomic.reader.model.IssueManifest
import com.foldcomic.reader.model.PageMediaType
import com.foldcomic.reader.model.SwipeDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSpreadModelTest {

    private fun sampleManifest(pageCount: Int = 5) = IssueManifest(
        issueId = "issue-01",
        version = 1,
        issueNumber = 1,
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
    fun singlePageMode_startsWithSingleCoverAndEndsWithMenu() {
        val slots = ReaderSpreadModel.buildSlots(
            manifest = sampleManifest(4),
            isSpreadMode = false,
            swipeDirection = SwipeDirection.LTR,
        )
        assertEquals(6, slots.size)
        assertTrue(slots.first() is ReaderSlot.SingleCover)
        assertTrue(slots.last() is ReaderSlot.EndOfIssue)
        assertEquals(1, (slots[1] as ReaderSlot.SinglePage).page.pageNumber)
        assertEquals(4, (slots[4] as ReaderSlot.SinglePage).page.pageNumber)
    }

    @Test
    fun spreadMode_startsWithFaceDownCover_backLeftFrontRight() {
        val slots = ReaderSpreadModel.buildSlots(
            manifest = sampleManifest(4),
            isSpreadMode = true,
            swipeDirection = SwipeDirection.LTR,
        )
        assertEquals(4, slots.size)
        val cover = slots[0] as ReaderSlot.FaceDownCoverSpread
        assertEquals("back.webp", cover.backCoverFile)
        assertEquals("front.webp", cover.frontCoverFile)

        val spread1 = slots[1] as ReaderSlot.TwoPageSpread
        assertEquals(1, spread1.leftPage?.pageNumber)
        assertEquals(2, spread1.rightPage?.pageNumber)

        val spread2 = slots[2] as ReaderSlot.TwoPageSpread
        assertEquals(3, spread2.leftPage?.pageNumber)
        assertEquals(4, spread2.rightPage?.pageNumber)
        assertTrue(slots[3] is ReaderSlot.EndOfIssue)
    }

    @Test
    fun spreadMode_rtlPlacesEarlierPageOnRight() {
        val slots = ReaderSpreadModel.buildSlots(
            manifest = sampleManifest(3),
            isSpreadMode = true,
            swipeDirection = SwipeDirection.RTL,
        )
        val spread1 = slots[1] as ReaderSlot.TwoPageSpread
        assertEquals(2, spread1.leftPage?.pageNumber)
        assertEquals(1, spread1.rightPage?.pageNumber)

        val spread2 = slots[2] as ReaderSlot.TwoPageSpread
        assertEquals(null, spread2.leftPage)
        assertEquals(3, spread2.rightPage?.pageNumber)
    }

    @Test
    fun foldTransition_mapsLogicalPageAccuratelyBetweenModes() {
        val manifest = sampleManifest(6)
        val singleSlots = ReaderSpreadModel.buildSlots(manifest, isSpreadMode = false, SwipeDirection.LTR)
        val spreadSlots = ReaderSpreadModel.buildSlots(manifest, isSpreadMode = true, SwipeDirection.LTR)

        // Page 4 in single mode is slot 4 -> unfolds to spread slot 2 (pages 3 & 4)
        val spreadSlotIndex = ReaderSpreadModel.slotIndexForLogicalPage(4, spreadSlots)
        assertEquals(2, spreadSlotIndex)

        val focusedAfterUnfold = ReaderSpreadModel.focusedPageAfterSettle(
            slot = spreadSlots[spreadSlotIndex],
            previousFocusedPage = 4,
            swipeDirection = SwipeDirection.LTR,
        )
        assertEquals(4, focusedAfterUnfold)

        val singleSlotAfterFold = ReaderSpreadModel.slotIndexForLogicalPage(focusedAfterUnfold, singleSlots)
        assertEquals(4, singleSlotAfterFold)
        assertEquals(4, (singleSlots[singleSlotAfterFold] as ReaderSlot.SinglePage).page.pageNumber)
    }

    @Test
    fun midIssueState_protectsActiveReaderWithoutBlockingCompletedOrFreshReader() {
        val fresh = ReaderPrefsState(lastReadPage = 0, hasReachedEndOnce = false)
        assertFalse(fresh.isMidIssue)

        val reading = ReaderPrefsState(lastReadPage = 3, hasReachedEndOnce = false)
        assertTrue(reading.isMidIssue)

        val finishedAndRestarted = ReaderPrefsState(lastReadPage = 2, hasReachedEndOnce = true)
        assertFalse(finishedAndRestarted.isMidIssue)
    }

    @Test
    fun interactivePhysicsPages_pairCleanlyInSpreads() {
        val manifest = IssueManifest(
            issueId = "issue-02",
            version = 2,
            issueNumber = 2,
            title = "Imperium",
            coverFront = "front.webp",
            coverBack = "back.webp",
            pages = listOf(
                ComicPage(1, "Augustus", PageMediaType.WEBP, file = "p1.webp"),
                ComicPage(2, "Orbit", PageMediaType.INTERACTIVE, scene = "gravity_orbit"),
            ),
        )
        val spreads = ReaderSpreadModel.buildSlots(manifest, isSpreadMode = true, SwipeDirection.LTR)
        val firstSpread = spreads[1] as ReaderSlot.TwoPageSpread
        assertEquals(PageMediaType.WEBP, firstSpread.leftPage?.type)
        assertEquals(PageMediaType.INTERACTIVE, firstSpread.rightPage?.type)
        assertEquals("gravity_orbit", firstSpread.rightPage?.scene)
    }
}
