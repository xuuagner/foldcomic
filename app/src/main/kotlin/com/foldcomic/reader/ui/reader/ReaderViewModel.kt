package com.foldcomic.reader.ui.reader

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foldcomic.reader.data.IssueRepository
import com.foldcomic.reader.data.LoadedIssue
import com.foldcomic.reader.data.ReaderPreferences
import com.foldcomic.reader.data.ReaderPrefsState
import com.foldcomic.reader.data.UpdateCheckResult
import com.foldcomic.reader.model.RemoteIssueIndex
import com.foldcomic.reader.model.SwipeDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val isLoading: Boolean = true,
    val loadedIssue: LoadedIssue? = null,
    val prefs: ReaderPrefsState = ReaderPrefsState(),
    val pendingUpdate: RemoteIssueIndex? = null,
    val isUpdating: Boolean = false,
    val statusBanner: String? = null,
)

class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = ReaderPreferences(application)
    private val repository = IssueRepository(application)

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.state.collect { prefs ->
                _uiState.update { it.copy(prefs = prefs) }
            }
        }
        viewModelScope.launch {
            initializeIssueAndCheckUpdates()
        }
    }

    private suspend fun initializeIssueAndCheckUpdates() {
        val activeIssue = repository.loadActiveIssue()
        val initialPrefs = preferences.state.first()
        _uiState.update {
            it.copy(
                isLoading = false,
                loadedIssue = activeIssue,
                prefs = initialPrefs,
            )
        }

        // Auto-check on launch without disrupting an active mid-issue reader
        when (val result = repository.checkForUpdate(activeIssue.manifest.version)) {
            is UpdateCheckResult.UpdateAvailable -> {
                if (!initialPrefs.isMidIssue) {
                    applyRemoteUpdate(result.index, bannerOnSuccess = "Updated to Issue #${result.index.issueNumber}")
                } else {
                    _uiState.update { it.copy(pendingUpdate = result.index) }
                }
            }
            else -> Unit
        }
    }

    fun chooseInitialSwipeDirection(direction: SwipeDirection) {
        viewModelScope.launch {
            preferences.setInitialSwipeDirection(direction)
        }
    }

    fun setSwipeDirection(direction: SwipeDirection) {
        viewModelScope.launch {
            preferences.setSwipeDirection(direction)
        }
    }

    fun setAutoplayVideo(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoplayVideo(enabled)
        }
    }

    fun onSlotSettled(slot: ReaderSlot, focusedPage: Int) {
        val totalPages = _uiState.value.loadedIssue?.manifest?.pages?.size ?: return
        viewModelScope.launch {
            when (slot) {
                is ReaderSlot.SingleCover, is ReaderSlot.FaceDownCoverSpread -> {
                    preferences.setOnCover()
                }
                is ReaderSlot.SinglePage -> {
                    preferences.recordPagesViewed(
                        pages = listOf(slot.page.pageNumber),
                        totalPages = totalPages,
                        focusedPage = focusedPage,
                    )
                }
                is ReaderSlot.TwoPageSpread -> {
                    preferences.recordPagesViewed(
                        pages = slot.pageNumbers,
                        totalPages = totalPages,
                        focusedPage = focusedPage,
                    )
                }
                ReaderSlot.EndOfIssue -> {
                    preferences.markReachedEnd()
                }
            }
        }
    }

    fun toggleBookmarkForSlot(slot: ReaderSlot) {
        val pageToPin = when (slot) {
            is ReaderSlot.SinglePage -> slot.page.pageNumber
            is ReaderSlot.TwoPageSpread -> slot.pageNumbers.minOrNull()
            else -> null
        } ?: return

        viewModelScope.launch {
            preferences.toggleBookmark(pageToPin)
        }
    }

    fun restartIssue() {
        viewModelScope.launch {
            preferences.resetCurrentPositionToCover()
        }
    }

    fun dismissUpdatePrompt() {
        val pending = _uiState.value.pendingUpdate ?: return
        viewModelScope.launch {
            preferences.dismissUpdatePrompt(pending.version)
        }
    }

    fun checkForUpdateManually() {
        val currentVersion = _uiState.value.loadedIssue?.manifest?.version ?: 1
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, statusBanner = null) }
            when (val result = repository.checkForUpdate(currentVersion)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update { it.copy(isUpdating = false, pendingUpdate = result.index) }
                    applyRemoteUpdate(result.index, bannerOnSuccess = "Installed Issue #${result.index.issueNumber}")
                }
                UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(isUpdating = false, statusBanner = "You have the latest issue")
                    }
                }
                is UpdateCheckResult.Failed -> {
                    _uiState.update {
                        it.copy(isUpdating = false, statusBanner = "Update check failed: ${result.reason}")
                    }
                }
            }
        }
    }

    fun applyPendingUpdateNow() {
        val pending = _uiState.value.pendingUpdate ?: return
        viewModelScope.launch {
            applyRemoteUpdate(pending, bannerOnSuccess = "Updated to Issue #${pending.issueNumber}")
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private suspend fun applyRemoteUpdate(remoteIndex: RemoteIssueIndex, bannerOnSuccess: String) {
        _uiState.update { it.copy(isUpdating = true) }
        repository.downloadAndInstallUpdate(remoteIndex)
            .onSuccess { newLoaded ->
                preferences.applyNewIssueVersion(newLoaded.manifest.version)
                _uiState.update {
                    it.copy(
                        loadedIssue = newLoaded,
                        pendingUpdate = null,
                        isUpdating = false,
                        statusBanner = bannerOnSuccess,
                    )
                }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(
                        isUpdating = false,
                        statusBanner = "Update failed: ${err.message ?: "unknown error"}",
                    )
                }
            }
    }
}
