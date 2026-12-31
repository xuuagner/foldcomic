package com.foldcomic.reader.ui.reader

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foldcomic.reader.data.IssueRepository
import com.foldcomic.reader.data.IssueStoragePolicy
import com.foldcomic.reader.data.LibraryIssue
import com.foldcomic.reader.data.LoadedIssue
import com.foldcomic.reader.data.ReaderPreferences
import com.foldcomic.reader.data.ReaderPrefsState
import com.foldcomic.reader.data.UpdateCheckResult
import com.foldcomic.reader.model.IssuesCatalog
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
    val catalog: IssuesCatalog = IssuesCatalog(),
    val libraryIssues: List<LibraryIssue> = emptyList(),
    val downloadingIssueId: String? = null,
)

class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = ReaderPreferences(application)
    private val repository = IssueRepository(application)

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.state.collect { prefs ->
                _uiState.update { current ->
                    current.copy(
                        prefs = prefs,
                        libraryIssues = repository.buildLibraryIssues(
                            catalog = current.catalog,
                            currentIssueId = current.loadedIssue?.manifest?.issueId ?: prefs.activeIssueId,
                            openedIssueIds = prefs.openedIssueIds,
                            finishedIssueIds = prefs.finishedIssueIds,
                            downloadingIssueId = current.downloadingIssueId,
                        ),
                    )
                }
            }
        }
        viewModelScope.launch {
            initializeIssueAndCheckUpdates()
        }
    }

    private suspend fun initializeIssueAndCheckUpdates() {
        preferences.migrateLibraryFlagsIfNeeded()
        repository.migrateLegacyStorage()
        val initialPrefs = preferences.state.first()
        val catalog = repository.loadCatalog()
        val activeIssue = repository.loadActiveIssue(initialPrefs.activeIssueId)
        preferences.markIssueOpened(activeIssue.manifest.issueId)
        publishLibrary(catalog, activeIssue, initialPrefs, downloadingIssueId = null)
        _uiState.update {
            it.copy(
                isLoading = false,
                loadedIssue = activeIssue,
                prefs = initialPrefs,
                catalog = catalog,
            )
        }

        repository.ensureNewestPacksOffline(catalog, activeIssue.manifest.issueId)
            .onFailure { error ->
                _uiState.update {
                    it.copy(statusBanner = "Issue download failed: ${error.message ?: "unknown error"}")
                }
            }
        refreshLibrary()

        // Compare against the newest installed issue so opening a back issue
        // does not look like the app is missing the latest release.
        when (val result = repository.checkForUpdate(repository.newestKnownVersion())) {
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
        val issue = _uiState.value.loadedIssue ?: return
        val totalPages = issue.manifest.pages.size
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
                        issueId = issue.manifest.issueId,
                    )
                }
                is ReaderSlot.TwoPageSpread -> {
                    preferences.recordPagesViewed(
                        pages = slot.pageNumbers,
                        totalPages = totalPages,
                        focusedPage = focusedPage,
                        issueId = issue.manifest.issueId,
                    )
                }
                ReaderSlot.EndOfIssue -> {
                    preferences.markReachedEnd(issue.manifest.issueId)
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
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, statusBanner = null) }
            when (val result = repository.checkForUpdate(repository.newestKnownVersion())) {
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

    fun refreshLibrary() {
        viewModelScope.launch {
            val catalog = repository.loadCatalog()
            val prefs = preferences.state.first()
            val loaded = _uiState.value.loadedIssue
            _uiState.update { it.copy(catalog = catalog) }
            publishLibrary(catalog, loaded, prefs, _uiState.value.downloadingIssueId)
            repository.ensureNewestPacksOffline(catalog, loaded?.manifest?.issueId)
                .onFailure { error ->
                    _uiState.update {
                        it.copy(statusBanner = "Issue download failed: ${error.message ?: "unknown error"}")
                    }
                }
            publishLibrary(
                catalog = catalog,
                loaded = _uiState.value.loadedIssue,
                prefs = preferences.state.first(),
                downloadingIssueId = _uiState.value.downloadingIssueId,
            )
        }
    }

    fun openLibraryIssue(issueId: String) {
        viewModelScope.launch {
            val catalog = _uiState.value.catalog.takeIf { it.issues.isNotEmpty() } ?: repository.loadCatalog()
            val listed = catalog.findById(issueId)
            val currentId = _uiState.value.loadedIssue?.manifest?.issueId
            if (issueId == currentId) {
                _uiState.update { it.copy(statusBanner = "Already reading Issue #${listed?.issueNumber ?: ""}".trim()) }
                return@launch
            }

            var loaded = repository.loadIssue(issueId)
            if (loaded == null) {
                val zipUrl = listed?.bundleZipUrl.orEmpty()
                if (listed == null || IssueStoragePolicy.isBundled(listed) || zipUrl.isBlank()) {
                    if (IssueStoragePolicy.isBundled(issueId, catalog)) {
                        loaded = repository.loadBundledIssue()
                    } else {
                        _uiState.update { it.copy(statusBanner = "This issue is not available to download") }
                        return@launch
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            downloadingIssueId = issueId,
                            statusBanner = "Downloading Issue #${listed.issueNumber}…",
                        )
                    }
                    publishLibrary(catalog, _uiState.value.loadedIssue, preferences.state.first(), issueId)
                    val result = repository.downloadAndInstallPack(issueId, zipUrl)
                    _uiState.update { it.copy(downloadingIssueId = null) }
                    loaded = result.getOrElse { error ->
                        _uiState.update {
                            it.copy(statusBanner = "Download failed: ${error.message ?: "unknown error"}")
                        }
                        publishLibrary(catalog, _uiState.value.loadedIssue, preferences.state.first(), null)
                        return@launch
                    }
                }
            }

            val opened = checkNotNull(loaded)
            val prefs = preferences.state.first()
            preferences.applyOpenedIssue(
                issueId = opened.manifest.issueId,
                version = opened.manifest.version,
                finished = opened.manifest.issueId in prefs.finishedIssueIds,
            )
            repository.evictSurplusPacks(catalog, opened.manifest.issueId)
            val refreshedPrefs = preferences.state.first()
            _uiState.update {
                it.copy(
                    loadedIssue = opened,
                    pendingUpdate = it.pendingUpdate?.takeIf { update -> update.version > opened.manifest.version },
                    statusBanner = "Opened Issue #${opened.manifest.issueNumber}",
                    downloadingIssueId = null,
                )
            }
            publishLibrary(catalog, opened, refreshedPrefs, null)
        }
    }

    private suspend fun applyRemoteUpdate(remoteIndex: RemoteIssueIndex, bannerOnSuccess: String) {
        _uiState.update { it.copy(isUpdating = true) }
        repository.downloadAndInstallUpdate(remoteIndex)
            .onSuccess { newLoaded ->
                preferences.applyNewIssueVersion(newLoaded.manifest.version, newLoaded.manifest.issueId)
                val catalog = repository.loadCatalog()
                repository.ensureNewestPacksOffline(catalog, newLoaded.manifest.issueId)
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(statusBanner = "Issue download failed: ${error.message ?: "unknown error"}")
                        }
                    }
                val prefs = preferences.state.first()
                _uiState.update {
                    it.copy(
                        loadedIssue = newLoaded,
                        pendingUpdate = null,
                        isUpdating = false,
                        statusBanner = bannerOnSuccess,
                        catalog = catalog,
                    )
                }
                publishLibrary(catalog, newLoaded, prefs, null)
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

    private fun publishLibrary(
        catalog: IssuesCatalog,
        loaded: LoadedIssue?,
        prefs: ReaderPrefsState,
        downloadingIssueId: String?,
    ) {
        _uiState.update {
            it.copy(
                catalog = catalog,
                libraryIssues = repository.buildLibraryIssues(
                    catalog = catalog,
                    currentIssueId = loaded?.manifest?.issueId ?: prefs.activeIssueId,
                    openedIssueIds = prefs.openedIssueIds,
                    finishedIssueIds = prefs.finishedIssueIds,
                    downloadingIssueId = downloadingIssueId,
                ),
            )
        }
    }
}
