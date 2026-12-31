package com.foldcomic.reader.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.foldcomic.reader.model.SwipeDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerDataStore by preferencesDataStore(name = "comic_reader_prefs")

data class ReaderPrefsState(
    val hasChosenSwipeDirection: Boolean = false,
    val swipeDirection: SwipeDirection = SwipeDirection.LTR,
    val autoplayVideo: Boolean = true,
    val lastReadPage: Int = 0,
    val bookmarkedPage: Int? = null,
    val unlockedPages: Set<Int> = setOf(1),
    val hasReachedEndOnce: Boolean = false,
    val activeIssueVersion: Int = 1,
    val activeIssueId: String = IssueStoragePolicy.BUNDLED_ISSUE_ID,
    val dismissedPromptVersion: Int = 0,
    val openedIssueIds: Set<String> = emptySet(),
    val finishedIssueIds: Set<String> = emptySet(),
) {
    /** True only when the reader has moved into the issue and has not yet finished it. */
    val isMidIssue: Boolean
        get() = lastReadPage >= 1 && !hasReachedEndOnce
}

class ReaderPreferences(private val context: Context) {

    private object Keys {
        val HAS_CHOSEN_SWIPE = booleanPreferencesKey("has_chosen_swipe")
        val SWIPE_DIRECTION = stringPreferencesKey("swipe_direction")
        val AUTOPLAY_VIDEO = booleanPreferencesKey("autoplay_video")
        val LAST_READ_PAGE = intPreferencesKey("last_read_page")
        val BOOKMARKED_PAGE = intPreferencesKey("bookmarked_page")
        val UNLOCKED_PAGES = stringSetPreferencesKey("unlocked_pages")
        val HAS_REACHED_END_ONCE = booleanPreferencesKey("has_reached_end_once")
        val ACTIVE_ISSUE_VERSION = intPreferencesKey("active_issue_version")
        val ACTIVE_ISSUE_ID = stringPreferencesKey("active_issue_id")
        val DISMISSED_PROMPT_VERSION = intPreferencesKey("dismissed_prompt_version")
        val OPENED_ISSUE_IDS = stringSetPreferencesKey("opened_issue_ids")
        val FINISHED_ISSUE_IDS = stringSetPreferencesKey("finished_issue_ids")
        val LIBRARY_FLAGS_MIGRATED = booleanPreferencesKey("library_flags_migrated")
    }

    val state: Flow<ReaderPrefsState> = context.readerDataStore.data.map { prefs ->
        val unlocked = prefs[Keys.UNLOCKED_PAGES]
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?.ifEmpty { setOf(1) }
            ?: setOf(1)

        val bookmark = prefs[Keys.BOOKMARKED_PAGE]?.takeIf { it >= 0 }

        val direction = when (prefs[Keys.SWIPE_DIRECTION]) {
            SwipeDirection.RTL.name -> SwipeDirection.RTL
            else -> SwipeDirection.LTR
        }

        val version = prefs[Keys.ACTIVE_ISSUE_VERSION] ?: 1
        val storedIssueId = prefs[Keys.ACTIVE_ISSUE_ID]
        val activeIssueId = storedIssueId?.takeIf { it.isNotBlank() } ?: issueIdForVersion(version)

        ReaderPrefsState(
            hasChosenSwipeDirection = prefs[Keys.HAS_CHOSEN_SWIPE] ?: false,
            swipeDirection = direction,
            autoplayVideo = prefs[Keys.AUTOPLAY_VIDEO] ?: true,
            lastReadPage = prefs[Keys.LAST_READ_PAGE] ?: 0,
            bookmarkedPage = bookmark,
            unlockedPages = unlocked + 1,
            hasReachedEndOnce = prefs[Keys.HAS_REACHED_END_ONCE] ?: false,
            activeIssueVersion = version,
            activeIssueId = activeIssueId,
            dismissedPromptVersion = prefs[Keys.DISMISSED_PROMPT_VERSION] ?: 0,
            openedIssueIds = prefs[Keys.OPENED_ISSUE_IDS].orEmpty(),
            finishedIssueIds = prefs[Keys.FINISHED_ISSUE_IDS].orEmpty(),
        )
    }

    suspend fun migrateLibraryFlagsIfNeeded() {
        context.readerDataStore.edit { prefs ->
            if (prefs[Keys.LIBRARY_FLAGS_MIGRATED] == true) return@edit
            val version = prefs[Keys.ACTIVE_ISSUE_VERSION] ?: 1
            val issueId = prefs[Keys.ACTIVE_ISSUE_ID]?.takeIf { it.isNotBlank() } ?: issueIdForVersion(version)
            prefs[Keys.ACTIVE_ISSUE_ID] = issueId
            val opened = prefs[Keys.OPENED_ISSUE_IDS].orEmpty().toMutableSet()
            opened += issueId
            prefs[Keys.OPENED_ISSUE_IDS] = opened
            if (prefs[Keys.HAS_REACHED_END_ONCE] == true) {
                val finished = prefs[Keys.FINISHED_ISSUE_IDS].orEmpty().toMutableSet()
                finished += issueId
                prefs[Keys.FINISHED_ISSUE_IDS] = finished
            }
            prefs[Keys.LIBRARY_FLAGS_MIGRATED] = true
        }
    }

    suspend fun setInitialSwipeDirection(direction: SwipeDirection) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.HAS_CHOSEN_SWIPE] = true
            prefs[Keys.SWIPE_DIRECTION] = direction.name
        }
    }

    suspend fun setSwipeDirection(direction: SwipeDirection) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.SWIPE_DIRECTION] = direction.name
        }
    }

    suspend fun setAutoplayVideo(enabled: Boolean) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.AUTOPLAY_VIDEO] = enabled
        }
    }

    suspend fun recordPagesViewed(
        pages: Collection<Int>,
        totalPages: Int,
        focusedPage: Int? = null,
        issueId: String,
    ) {
        if (pages.isEmpty()) return
        context.readerDataStore.edit { prefs ->
            val currentUnlocked = prefs[Keys.UNLOCKED_PAGES]
                ?.mapNotNull { it.toIntOrNull() }
                ?.toMutableSet()
                ?: mutableSetOf(1)
            currentUnlocked.add(1)
            val validPages = pages.filter { it in 1..totalPages }
            currentUnlocked.addAll(validPages)
            prefs[Keys.UNLOCKED_PAGES] = currentUnlocked.map { it.toString() }.toSet()

            val primary = focusedPage?.takeIf { it in validPages } ?: validPages.minOrNull() ?: 0
            prefs[Keys.LAST_READ_PAGE] = primary
            if (validPages.any { it >= totalPages }) {
                prefs[Keys.HAS_REACHED_END_ONCE] = true
                markFinishedLocked(prefs, issueId)
            }
        }
    }

    suspend fun setOnCover() {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.LAST_READ_PAGE] = 0
        }
    }

    suspend fun markReachedEnd(issueId: String) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.HAS_REACHED_END_ONCE] = true
            markFinishedLocked(prefs, issueId)
        }
    }

    suspend fun toggleBookmark(pageNumber: Int) {
        context.readerDataStore.edit { prefs ->
            val existing = prefs[Keys.BOOKMARKED_PAGE]
            if (existing == pageNumber) {
                prefs.remove(Keys.BOOKMARKED_PAGE)
            } else {
                prefs[Keys.BOOKMARKED_PAGE] = pageNumber
            }
        }
    }

    suspend fun resetCurrentPositionToCover() {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.LAST_READ_PAGE] = 0
        }
    }

    suspend fun dismissUpdatePrompt(version: Int) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_PROMPT_VERSION] = version
        }
    }

    suspend fun markIssueOpened(issueId: String) {
        context.readerDataStore.edit { prefs ->
            val opened = prefs[Keys.OPENED_ISSUE_IDS].orEmpty().toMutableSet()
            opened += issueId
            prefs[Keys.OPENED_ISSUE_IDS] = opened
        }
    }

    suspend fun applyOpenedIssue(issueId: String, version: Int, finished: Boolean) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ISSUE_ID] = issueId
            prefs[Keys.ACTIVE_ISSUE_VERSION] = version
            prefs[Keys.LAST_READ_PAGE] = 0
            prefs.remove(Keys.BOOKMARKED_PAGE)
            prefs[Keys.UNLOCKED_PAGES] = setOf("1")
            prefs[Keys.HAS_REACHED_END_ONCE] = finished
            prefs[Keys.DISMISSED_PROMPT_VERSION] = 0
            val opened = prefs[Keys.OPENED_ISSUE_IDS].orEmpty().toMutableSet()
            opened += issueId
            prefs[Keys.OPENED_ISSUE_IDS] = opened
        }
    }

    suspend fun applyNewIssueVersion(newVersion: Int, issueId: String) {
        applyOpenedIssue(issueId = issueId, version = newVersion, finished = false)
    }

    private fun markFinishedLocked(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        issueId: String,
    ) {
        val finished = prefs[Keys.FINISHED_ISSUE_IDS].orEmpty().toMutableSet()
        finished += issueId
        prefs[Keys.FINISHED_ISSUE_IDS] = finished
        val opened = prefs[Keys.OPENED_ISSUE_IDS].orEmpty().toMutableSet()
        opened += issueId
        prefs[Keys.OPENED_ISSUE_IDS] = opened
    }

    companion object {
        fun issueIdForVersion(version: Int): String = "issue-%02d".format(version.coerceAtLeast(1))
    }
}
