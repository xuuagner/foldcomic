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
    val dismissedPromptVersion: Int = 0,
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
        val DISMISSED_PROMPT_VERSION = intPreferencesKey("dismissed_prompt_version")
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

        ReaderPrefsState(
            hasChosenSwipeDirection = prefs[Keys.HAS_CHOSEN_SWIPE] ?: false,
            swipeDirection = direction,
            autoplayVideo = prefs[Keys.AUTOPLAY_VIDEO] ?: true,
            lastReadPage = prefs[Keys.LAST_READ_PAGE] ?: 0,
            bookmarkedPage = bookmark,
            unlockedPages = unlocked + 1,
            hasReachedEndOnce = prefs[Keys.HAS_REACHED_END_ONCE] ?: false,
            activeIssueVersion = prefs[Keys.ACTIVE_ISSUE_VERSION] ?: 1,
            dismissedPromptVersion = prefs[Keys.DISMISSED_PROMPT_VERSION] ?: 0,
        )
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
            }
        }
    }

    suspend fun setOnCover() {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.LAST_READ_PAGE] = 0
        }
    }

    suspend fun markReachedEnd() {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.HAS_REACHED_END_ONCE] = true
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

    suspend fun applyNewIssueVersion(newVersion: Int) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ISSUE_VERSION] = newVersion
            prefs[Keys.LAST_READ_PAGE] = 0
            prefs.remove(Keys.BOOKMARKED_PAGE)
            prefs[Keys.UNLOCKED_PAGES] = setOf("1")
            prefs[Keys.HAS_REACHED_END_ONCE] = false
            prefs[Keys.DISMISSED_PROMPT_VERSION] = 0
        }
    }
}
