package com.foldcomic.reader.data

import com.foldcomic.reader.model.CatalogIssue
import com.foldcomic.reader.model.IssuesCatalog
import kotlinx.serialization.json.Json

object IssueCatalogParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parse(payload: String): IssuesCatalog {
        val catalog = json.decodeFromString<IssuesCatalog>(payload)
        val cleaned = catalog.issues
            .filter { it.issueId.isNotBlank() && it.issueNumber > 0 && it.title.isNotBlank() }
            .distinctBy { it.issueId }
            .sortedBy { it.issueNumber }
        return IssuesCatalog(cleaned)
    }

    fun merge(primary: IssuesCatalog, fallback: IssuesCatalog): IssuesCatalog {
        val byId = linkedMapOf<String, CatalogIssue>()
        fallback.issues.forEach { byId[it.issueId] = it }
        primary.issues.forEach { byId[it.issueId] = it }
        return IssuesCatalog(byId.values.sortedBy { it.issueNumber })
    }
}
