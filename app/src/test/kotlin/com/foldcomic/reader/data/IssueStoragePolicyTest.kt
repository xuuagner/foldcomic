package com.foldcomic.reader.data

import com.foldcomic.reader.model.CatalogIssue
import com.foldcomic.reader.model.IssuesCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueStoragePolicyTest {

    private val catalog = IssuesCatalog(
        issues = (1..5).map { number ->
            CatalogIssue(
                issueId = "issue-%02d".format(number),
                issueNumber = number,
                title = "Issue $number",
                bundleZipUrl = if (number == 1) "" else "https://example.test/issue-$number.zip",
                bundled = number == 1,
            )
        },
    )

    @Test
    fun newestOfflineIssues_areTheThreeHighestNumbers() {
        assertEquals(3, IssueStoragePolicy.MAX_OFFLINE_ISSUE_PACKS)
        assertEquals(
            setOf("issue-03", "issue-04", "issue-05"),
            IssueStoragePolicy.newestOfflineIssueIds(catalog),
        )
    }

    @Test
    fun eviction_keepsThreeNewestPacksAndNeverDropsTheOpenIssue() {
        val local = setOf("issue-02", "issue-03", "issue-04", "issue-05")
        val evicted = IssueStoragePolicy.packsToEvict(
            localPackIds = local,
            catalog = catalog,
            openIssueId = "issue-02",
        )
        assertEquals(emptySet<String>(), evicted)

        val afterLeavingOpenIssue = IssueStoragePolicy.packsToEvict(
            localPackIds = local,
            catalog = catalog,
            openIssueId = "issue-05",
        )
        assertEquals(setOf("issue-02"), afterLeavingOpenIssue)
    }

    @Test
    fun eviction_doesNotCountOrDeleteTheBundledStarterIssue() {
        val evicted = IssueStoragePolicy.packsToEvict(
            localPackIds = setOf("issue-01", "issue-02", "issue-03", "issue-04"),
            catalog = catalog,
            openIssueId = "issue-04",
        )
        assertEquals(setOf("issue-02"), evicted)
        assertTrue(IssueStoragePolicy.isBundled("issue-01", catalog))
        assertFalse(IssueStoragePolicy.isBundled("issue-02", catalog))
    }

    @Test
    fun missingNewestPacks_skipsBundledIssueAndAlreadyLocalPacks() {
        val missing = IssueStoragePolicy.missingNewestPacks(
            localPackIds = setOf("issue-04"),
            catalog = catalog.copy(issues = catalog.issues.take(4)),
        )
        assertEquals(listOf("issue-03", "issue-02"), missing.map { it.issueId })
    }

    @Test
    fun fiveIssueCatalog_keepsIssuesThreeThroughFiveAndPrefetchesTheMissingOnes() {
        assertEquals(
            setOf("issue-03", "issue-04", "issue-05"),
            IssueStoragePolicy.newestOfflineIssueIds(catalog),
        )
        val missing = IssueStoragePolicy.missingNewestPacks(
            localPackIds = setOf("issue-04"),
            catalog = catalog,
        )
        assertEquals(listOf("issue-05", "issue-03"), missing.map { it.issueId })

        val evicted = IssueStoragePolicy.packsToEvict(
            localPackIds = setOf("issue-02", "issue-03", "issue-04", "issue-05"),
            catalog = catalog,
            openIssueId = "issue-05",
        )
        assertEquals(setOf("issue-02"), evicted)
    }
}
