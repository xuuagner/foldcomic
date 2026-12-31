package com.foldcomic.reader.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueManifestCaptionTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun parse_oldManifestWithoutCaptions_leavesCaptionAndNoteEmpty() {
        val manifest = json.decodeFromString<IssueManifest>(
            """
            {
              "issueId": "issue-03",
              "version": 3,
              "issueNumber": 3,
              "title": "THE GLASS MERIDIAN",
              "coverFront": "cover_front.webp",
              "coverBack": "cover_back.webp",
              "pages": [
                { "pageNumber": 1, "title": "First Fracture", "type": "webp", "file": "page_01.webp" }
              ]
            }
            """.trimIndent(),
        )

        val page = manifest.pages.single()
        assertEquals("", page.caption)
        assertEquals("", page.note)
        assertFalse(page.hasCaptionBlock)
    }

    @Test
    fun parse_captionedManifest_readsCaptionAndDramatizedNote() {
        val manifest = json.decodeFromString<IssueManifest>(
            """
            {
              "issueId": "issue-04",
              "version": 5,
              "issueNumber": 4,
              "title": "DIOGENES",
              "coverFront": "cover_front.webp",
              "coverBack": "cover_back.webp",
              "pages": [
                {
                  "pageNumber": 3,
                  "title": "A Barrel for a House",
                  "type": "webp",
                  "file": "page_03.webp",
                  "caption": "Tradition places Diogenes in a large ceramic storage jar, a pithos, used here as a visual shorthand for radical simplicity.",
                  "note": "Dramatized historical tradition"
                },
                {
                  "pageNumber": 4,
                  "title": "A Lantern at Noon",
                  "type": "mp4",
                  "file": "page_04.mp4",
                  "caption": "In daylight he carries a lit lantern through the agora, looking for an honest person.",
                  "note": "Dramatized historical anecdote"
                }
              ]
            }
            """.trimIndent(),
        )

        assertEquals(5, manifest.version)
        assertEquals("A Barrel for a House", manifest.pages[0].title)
        assertTrue(manifest.pages[0].caption.contains("pithos"))
        assertEquals("Dramatized historical tradition", manifest.pages[0].note)
        assertTrue(manifest.pages[0].hasCaptionBlock)
        assertEquals(PageMediaType.MP4, manifest.pages[1].type)
        assertEquals("Dramatized historical anecdote", manifest.pages[1].note)
    }
}
