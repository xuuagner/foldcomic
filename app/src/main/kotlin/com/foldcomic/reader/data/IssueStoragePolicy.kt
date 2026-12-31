package com.foldcomic.reader.data

import com.foldcomic.reader.model.CatalogIssue
import com.foldcomic.reader.model.IssuesCatalog

/**
 * Hybrid offline policy for downloaded issue packs.
 * Change [MAX_OFFLINE_ISSUE_PACKS] to keep more or fewer newest issues on device.
 * The bundled starter issue is always available and does not consume a pack slot.
 */
object IssueStoragePolicy {
    const val MAX_OFFLINE_ISSUE_PACKS = 3
    const val BUNDLED_ISSUE_ID = "issue-01"

    fun newestOfflineIssueIds(
        catalog: IssuesCatalog,
        limit: Int = MAX_OFFLINE_ISSUE_PACKS,
    ): Set<String> {
        return catalog.newest(limit).map { it.issueId }.toSet()
    }

    fun isBundled(issue: CatalogIssue): Boolean =
        issue.bundled || issue.issueId == BUNDLED_ISSUE_ID

    fun isBundled(issueId: String, catalog: IssuesCatalog): Boolean {
        val listed = catalog.findById(issueId)
        return issueId == BUNDLED_ISSUE_ID || listed?.let(::isBundled) == true
    }

    /**
     * Packs that should be deleted so local storage stays at [limit] newest issues.
     * The currently open issue is never evicted, even if that temporarily keeps an extra pack.
     */
    fun packsToEvict(
        localPackIds: Set<String>,
        catalog: IssuesCatalog,
        openIssueId: String?,
        limit: Int = MAX_OFFLINE_ISSUE_PACKS,
    ): Set<String> {
        val keepNewest = newestOfflineIssueIds(catalog, limit)
        return localPackIds.filter { packId ->
            packId != openIssueId &&
                packId != BUNDLED_ISSUE_ID &&
                packId !in keepNewest
        }.toSet()
    }

    fun missingNewestPacks(
        localPackIds: Set<String>,
        catalog: IssuesCatalog,
        limit: Int = MAX_OFFLINE_ISSUE_PACKS,
    ): List<CatalogIssue> {
        return catalog.newest(limit).filter { issue ->
            !isBundled(issue) && issue.issueId !in localPackIds && issue.bundleZipUrl.isNotBlank()
        }
    }
}
