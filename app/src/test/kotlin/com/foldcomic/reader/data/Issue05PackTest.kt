package com.foldcomic.reader.data

import com.foldcomic.reader.model.IssueManifest
import com.foldcomic.reader.model.PageMediaType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class Issue05PackTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun issue05Pack_parsesWithAppManifestModelAndContainsEveryAsset() {
        val zipFile = repoFile("issues/issue-05.zip")
        assertTrue("issues/issue-05.zip should be published", zipFile.isFile)

        ZipFile(zipFile).use { zip ->
            val manifestEntry = zip.getEntry("issue.json")
            requireNotNull(manifestEntry) { "issue-05.zip is missing issue.json" }
            val manifest = zip.getInputStream(manifestEntry).bufferedReader().use { reader ->
                json.decodeFromString<IssueManifest>(reader.readText())
            }

            assertEquals("issue-05", manifest.issueId)
            assertEquals(6, manifest.version)
            assertEquals(5, manifest.issueNumber)
            assertEquals("PLATO AND SOCRATES", manifest.title)
            assertEquals(14, manifest.pages.size)
            assertTrue(zip.getEntry(manifest.coverFront) != null)
            assertTrue(zip.getEntry(manifest.coverBack) != null)

            manifest.pages.forEach { page ->
                assertTrue("page ${page.pageNumber} is missing a caption", page.caption.isNotBlank())
                if (page.type == PageMediaType.INTERACTIVE) {
                    assertTrue(page.scene.isNotBlank())
                } else {
                    assertTrue("missing ${page.file}", zip.getEntry(page.file) != null)
                }
            }
            assertEquals(PageMediaType.MP4, manifest.pages.first { it.pageNumber == 7 }.type)
            assertEquals(PageMediaType.MP4, manifest.pages.first { it.pageNumber == 9 }.type)
            assertEquals(PageMediaType.MP4, manifest.pages.first { it.pageNumber == 12 }.type)
        }
    }

    @Test
    fun catalog_listsIssue05WithCoverAndBundleUrls() {
        val catalog = IssueCatalogParser.parse(repoFile("issues-index.json").readText())
        val issue = catalog.findById("issue-05")
        requireNotNull(issue)
        assertEquals(5, issue.issueNumber)
        assertEquals("PLATO AND SOCRATES", issue.title)
        assertEquals(
            "https://raw.githubusercontent.com/xuuagner/foldcomic/main/issues/covers/issue-05.webp",
            issue.coverImageUrl,
        )
        assertEquals(
            "https://raw.githubusercontent.com/xuuagner/foldcomic/main/issues/issue-05.zip",
            issue.bundleZipUrl,
        )
        assertEquals(
            setOf("issue-03", "issue-04", "issue-05"),
            IssueStoragePolicy.newestOfflineIssueIds(catalog),
        )
    }

    private fun repoFile(relative: String): File {
        val starts = listOf(File("."), File(".."), File("../.."))
        return starts
            .map { File(it, relative) }
            .firstOrNull { it.isFile }
            ?: error("Could not find $relative from ${File(".").canonicalPath}")
    }
}
