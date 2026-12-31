package com.foldcomic.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueCatalogParserTest {

    @Test
    fun parse_readsEveryIssueAndSortsByNumber() {
        val catalog = IssueCatalogParser.parse(
            """
            {
              "issues": [
                {
                  "issueId": "issue-03",
                  "issueNumber": 3,
                  "title": "THE GLASS MERIDIAN",
                  "summary": "Surreal pages",
                  "coverImageUrl": "https://example.test/issue-03.webp",
                  "bundleZipUrl": "https://example.test/issue-03.zip"
                },
                {
                  "issueId": "issue-01",
                  "issueNumber": 1,
                  "title": "THE FOLDING HORIZON",
                  "summary": "Bundled prototype",
                  "coverImageUrl": "https://example.test/issue-01.webp",
                  "bundleZipUrl": "",
                  "bundled": true
                }
              ]
            }
            """.trimIndent(),
        )

        assertEquals(listOf("issue-01", "issue-03"), catalog.issues.map { it.issueId })
        assertEquals("THE FOLDING HORIZON", catalog.findById("issue-01")?.title)
        assertTrue(catalog.findById("issue-01")?.bundled == true)
        assertEquals("https://example.test/issue-03.zip", catalog.findById("issue-03")?.bundleZipUrl)
    }

    @Test
    fun parse_dropsBlankAndDuplicateEntries() {
        val catalog = IssueCatalogParser.parse(
            """
            {
              "issues": [
                { "issueId": "", "issueNumber": 2, "title": "Missing id" },
                { "issueId": "issue-02", "issueNumber": 2, "title": "IMPERIUM & GRAVITY" },
                { "issueId": "issue-02", "issueNumber": 2, "title": "Duplicate" },
                { "issueId": "issue-04", "issueNumber": 0, "title": "DIOGENES" }
              ]
            }
            """.trimIndent(),
        )

        assertEquals(1, catalog.issues.size)
        assertEquals("issue-02", catalog.issues.single().issueId)
        assertEquals("IMPERIUM & GRAVITY", catalog.issues.single().title)
    }

    @Test
    fun merge_letsRemoteCatalogOverrideBundledFallback() {
        val bundled = IssueCatalogParser.parse(
            """
            { "issues": [
              { "issueId": "issue-01", "issueNumber": 1, "title": "Bundled One", "bundled": true },
              { "issueId": "issue-02", "issueNumber": 2, "title": "Old Two" }
            ] }
            """.trimIndent(),
        )
        val remote = IssueCatalogParser.parse(
            """
            { "issues": [
              { "issueId": "issue-02", "issueNumber": 2, "title": "IMPERIUM & GRAVITY" },
              { "issueId": "issue-04", "issueNumber": 4, "title": "DIOGENES" }
            ] }
            """.trimIndent(),
        )

        val merged = IssueCatalogParser.merge(primary = remote, fallback = bundled)
        assertEquals(listOf("issue-01", "issue-02", "issue-04"), merged.issues.map { it.issueId })
        assertEquals("IMPERIUM & GRAVITY", merged.findById("issue-02")?.title)
        assertFalse(merged.findById("issue-04")?.bundled == true)
    }
}
