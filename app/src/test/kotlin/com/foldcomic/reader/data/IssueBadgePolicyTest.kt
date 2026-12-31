package com.foldcomic.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueBadgePolicyTest {

    @Test
    fun newBadge_showsOnlyWhenTheIssueHasNeverBeenOpened() {
        val opened = setOf("issue-01", "issue-04")
        assertTrue(IssueBadgePolicy.showNewBadge("issue-02", opened))
        assertFalse(IssueBadgePolicy.showNewBadge("issue-04", opened))
        assertFalse(IssueBadgePolicy.showNewBadge("", opened))
    }

    @Test
    fun readCheck_showsOnlyAfterTheEndMenuWasReached() {
        val finished = setOf("issue-01", "issue-03")
        assertTrue(IssueBadgePolicy.showReadCheck("issue-03", finished))
        assertFalse(IssueBadgePolicy.showReadCheck("issue-02", finished))
    }

    @Test
    fun libraryColumns_areTwoOnTheInnerScreenAndOneOnTheCoverScreen() {
        assertEquals(2, IssueBadgePolicy.libraryColumnCount(isUnfoldedInnerScreen = true))
        assertEquals(1, IssueBadgePolicy.libraryColumnCount(isUnfoldedInnerScreen = false))
    }

    @Test
    fun libraryOrder_pinsTheCurrentIssueAboveTheRest() {
        val ordered = IssueBadgePolicy.pinnedLibraryOrder(
            issueIdsInCatalogOrder = listOf("issue-01", "issue-02", "issue-03", "issue-04"),
            currentIssueId = "issue-04",
        )
        assertEquals(listOf("issue-04", "issue-01", "issue-02", "issue-03"), ordered)
    }

    @Test
    fun fiveIssueLibrary_marksUnopenedIssueFiveAsNewAndPinsItWhenCurrent() {
        val opened = setOf("issue-01", "issue-04")
        assertTrue(IssueBadgePolicy.showNewBadge("issue-05", opened))
        assertFalse(IssueBadgePolicy.showNewBadge("issue-04", opened))

        val ordered = IssueBadgePolicy.pinnedLibraryOrder(
            issueIdsInCatalogOrder = listOf("issue-01", "issue-02", "issue-03", "issue-04", "issue-05"),
            currentIssueId = "issue-05",
        )
        assertEquals(
            listOf("issue-05", "issue-01", "issue-02", "issue-03", "issue-04"),
            ordered,
        )
    }
}
