package com.foldcomic.reader.data

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class IssuePackDownloadCoordinatorTest {

    @Test
    fun stagingPaths_areUniquePerIssue() {
        assertEquals("staging-issue-02.zip", IssuePackDownloadCoordinator.stagingZipName("issue-02"))
        assertEquals("staging-issue-04", IssuePackDownloadCoordinator.stagingDirName("issue-04"))
        assertNotEquals(
            IssuePackDownloadCoordinator.stagingZipName("issue-02"),
            IssuePackDownloadCoordinator.stagingZipName("issue-04"),
        )
        assertNotEquals(
            IssuePackDownloadCoordinator.stagingDirName("issue-02"),
            IssuePackDownloadCoordinator.stagingDirName("issue-04"),
        )
    }

    @Test
    fun sameIssueDownloads_waitInsteadOfOverlapping() = runBlocking {
        val coordinator = IssuePackDownloadCoordinator()
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)

        val first = async {
            coordinator.withIssueLock("issue-04") {
                val now = inFlight.incrementAndGet()
                maxInFlight.updateAndGet { current -> maxOf(current, now) }
                delay(80)
                inFlight.decrementAndGet()
                "first"
            }
        }
        val second = async {
            coordinator.withIssueLock("issue-04") {
                val now = inFlight.incrementAndGet()
                maxInFlight.updateAndGet { current -> maxOf(current, now) }
                delay(10)
                inFlight.decrementAndGet()
                "second"
            }
        }

        assertEquals(setOf("first", "second"), setOf(first.await(), second.await()))
        assertEquals(1, maxInFlight.get())
    }

    @Test
    fun differentIssueDownloads_canUseSeparateStagingFilesAtOnce() = runBlocking {
        val coordinator = IssuePackDownloadCoordinator()
        val root = kotlin.io.path.createTempDirectory("issue-staging-").toFile()
        try {
            val first = async {
                coordinator.withIssueLock("issue-02") {
                    writeStaging(root, "issue-02", "pack-two")
                }
            }
            val second = async {
                coordinator.withIssueLock("issue-04") {
                    writeStaging(root, "issue-04", "pack-four")
                }
            }

            assertEquals("pack-two", first.await())
            assertEquals("pack-four", second.await())
        } finally {
            root.deleteRecursively()
        }
    }

    private suspend fun writeStaging(root: File, issueId: String, payload: String): String {
        val zip = File(root, IssuePackDownloadCoordinator.stagingZipName(issueId))
        val dir = File(root, IssuePackDownloadCoordinator.stagingDirName(issueId))
        dir.mkdirs()
        zip.writeText(payload)
        delay(40)
        assertEquals(payload, zip.readText())
        File(dir, "issue.json").writeText(payload)
        return File(dir, "issue.json").readText()
    }
}
