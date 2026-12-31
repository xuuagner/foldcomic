package com.foldcomic.reader.data

object IssueBadgePolicy {
    fun showNewBadge(issueId: String, openedIssueIds: Set<String>): Boolean =
        issueId.isNotBlank() && issueId !in openedIssueIds

    fun showReadCheck(issueId: String, finishedIssueIds: Set<String>): Boolean =
        issueId.isNotBlank() && issueId in finishedIssueIds

    fun libraryColumnCount(isUnfoldedInnerScreen: Boolean): Int =
        if (isUnfoldedInnerScreen) 2 else 1

    fun pinnedLibraryOrder(
        issueIdsInCatalogOrder: List<String>,
        currentIssueId: String,
    ): List<String> {
        if (currentIssueId.isBlank() || currentIssueId !in issueIdsInCatalogOrder) {
            return issueIdsInCatalogOrder
        }
        return listOf(currentIssueId) + issueIdsInCatalogOrder.filter { it != currentIssueId }
    }
}
