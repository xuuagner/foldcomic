package com.foldcomic.reader.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Gives every issue its own staging files and serializes work for the same issue.
 * Different issues may download at the same time; a second request for an issue
 * that is already downloading waits and then reuses the finished pack.
 */
class IssuePackDownloadCoordinator {
    private val mutexes = ConcurrentHashMap<String, Mutex>()

    suspend fun <T> withIssueLock(issueId: String, block: suspend () -> T): T {
        val mutex = mutexes.getOrPut(sanitize(issueId)) { Mutex() }
        return mutex.withLock { block() }
    }

    companion object {
        fun sanitize(issueId: String): String {
            val cleaned = issueId.trim()
            require(cleaned.matches(ISSUE_ID_PATTERN)) { "Unsupported issue id: $issueId" }
            return cleaned
        }

        fun stagingZipName(issueId: String): String = "staging-${sanitize(issueId)}.zip"

        fun stagingDirName(issueId: String): String = "staging-${sanitize(issueId)}"

        private val ISSUE_ID_PATTERN = Regex("[A-Za-z0-9._-]+")
    }
}
