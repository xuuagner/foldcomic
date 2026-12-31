package com.foldcomic.reader.data

import android.content.Context
import android.net.Uri
import com.foldcomic.reader.model.CatalogIssue
import com.foldcomic.reader.model.IssueManifest
import com.foldcomic.reader.model.IssuesCatalog
import com.foldcomic.reader.model.PageMediaType
import com.foldcomic.reader.model.RemoteIssueIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val index: RemoteIssueIndex) : UpdateCheckResult
    data class Failed(val reason: String) : UpdateCheckResult
}

data class LoadedIssue(
    val manifest: IssueManifest,
    val baseDir: File?, // null => bundled inside assets/bundled_issue
) {
    fun resolveMediaUri(fileName: String): Uri {
        return if (baseDir != null) {
            Uri.fromFile(File(baseDir, fileName))
        } else {
            Uri.parse("file:///android_asset/bundled_issue/$fileName")
        }
    }
}

data class LibraryIssue(
    val catalog: CatalogIssue,
    val isCurrent: Boolean,
    val isAvailableOffline: Boolean,
    val isDownloading: Boolean,
    val showNewBadge: Boolean,
    val showReadCheck: Boolean,
    val coverModel: String,
)

class IssueRepository(
    private val context: Context,
    private val remoteIndexUrl: String = DEFAULT_REMOTE_INDEX_URL,
    private val remoteCatalogUrl: String = DEFAULT_REMOTE_CATALOG_URL,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val issuesRoot: File
        get() = File(context.filesDir, "issues")

    private val packsRoot: File
        get() = File(issuesRoot, "packs")

    private val legacyCurrentDir: File
        get() = File(issuesRoot, "current")

    private val downloadCoordinator = IssuePackDownloadCoordinator()

    suspend fun migrateLegacyStorage() = withContext(Dispatchers.IO) {
        packsRoot.mkdirs()
        val legacyManifest = File(legacyCurrentDir, "issue.json")
        if (legacyManifest.exists()) {
            runCatching {
                val manifest = json.decodeFromString<IssueManifest>(legacyManifest.readText())
                val dest = packDir(manifest.issueId)
                if (dest.exists()) dest.deleteRecursively()
                if (!legacyCurrentDir.renameTo(dest)) {
                    legacyCurrentDir.copyRecursively(dest, overwrite = true)
                    legacyCurrentDir.deleteRecursively()
                }
            }
        }
        File(issuesRoot, "previous").deleteRecursively()
        clearStagingFiles()
    }

    suspend fun loadBundledIssue(): LoadedIssue = withContext(Dispatchers.IO) {
        LoadedIssue(manifest = readBundledManifest(), baseDir = null)
    }

    suspend fun loadIssue(issueId: String): LoadedIssue? = withContext(Dispatchers.IO) {
        if (issueId == IssueStoragePolicy.BUNDLED_ISSUE_ID) {
            return@withContext loadBundledIssue()
        }
        val dir = packDir(issueId)
        val manifestFile = File(dir, "issue.json")
        if (!manifestFile.exists()) return@withContext null
        runCatching {
            val manifest = json.decodeFromString<IssueManifest>(manifestFile.readText())
            LoadedIssue(manifest = manifest, baseDir = dir)
        }.getOrNull()
    }

    suspend fun loadActiveIssue(preferredIssueId: String?): LoadedIssue = withContext(Dispatchers.IO) {
        migrateLegacyStorage()
        preferredIssueId?.let { loadIssue(it) }?.let { return@withContext it }

        val newestLocal = localPackIds()
            .mapNotNull { id -> loadIssue(id)?.let { id to it } }
            .maxByOrNull { it.second.manifest.issueNumber }
            ?.second
        newestLocal ?: loadBundledIssue()
    }

    suspend fun newestKnownVersion(): Int = withContext(Dispatchers.IO) {
        val bundledVersion = readBundledManifest().version
        val localVersions = localPackIds().mapNotNull { issueId ->
            loadIssue(issueId)?.manifest?.version
        }
        (localVersions + bundledVersion).maxOrNull() ?: bundledVersion
    }

    suspend fun loadCatalog(): IssuesCatalog = withContext(Dispatchers.IO) {
        val bundled = readBundledCatalog()
        if (remoteCatalogUrl.isBlank() || remoteCatalogUrl.contains("YOUR_GITHUB_USER")) {
            return@withContext bundled
        }
        val remote = runCatching {
            IssueCatalogParser.parse(httpGetString(remoteCatalogUrl))
        }.getOrNull()
        if (remote == null || remote.issues.isEmpty()) bundled else IssueCatalogParser.merge(remote, bundled)
    }

    suspend fun checkForUpdate(currentVersion: Int): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (remoteIndexUrl.isBlank() || remoteIndexUrl.contains("YOUR_GITHUB_USER")) {
            return@withContext UpdateCheckResult.UpToDate
        }
        runCatching {
            val payload = httpGetString(remoteIndexUrl)
            val remoteIndex = json.decodeFromString<RemoteIssueIndex>(payload)
            if (remoteIndex.version > currentVersion) {
                UpdateCheckResult.UpdateAvailable(remoteIndex)
            } else {
                UpdateCheckResult.UpToDate
            }
        }.getOrElse { error ->
            UpdateCheckResult.Failed(error.message ?: "Unable to check for updates")
        }
    }

    suspend fun downloadAndInstallUpdate(remoteIndex: RemoteIssueIndex): Result<LoadedIssue> =
        downloadAndInstallPack(
            issueId = remoteIndex.issueId,
            bundleZipUrl = remoteIndex.bundleZipUrl,
            reuseExisting = false,
        )

    suspend fun downloadAndInstallPack(
        issueId: String,
        bundleZipUrl: String,
        reuseExisting: Boolean = true,
    ): Result<LoadedIssue> = withContext(Dispatchers.IO) {
        runCatching {
            val lockedId = issueId.ifBlank { "unknown-issue" }
            downloadCoordinator.withIssueLock(lockedId) {
                if (reuseExisting && issueId.isNotBlank()) {
                    loadInstalledPack(issueId)?.let { return@withIssueLock it }
                }
                require(bundleZipUrl.isNotBlank()) { "Issue $issueId has no download URL" }
                issuesRoot.mkdirs()
                packsRoot.mkdirs()
                val stagingZip = File(issuesRoot, IssuePackDownloadCoordinator.stagingZipName(lockedId))
                val stagingDir = File(issuesRoot, IssuePackDownloadCoordinator.stagingDirName(lockedId))
                if (stagingDir.exists()) stagingDir.deleteRecursively()
                stagingDir.mkdirs()
                if (stagingZip.exists()) stagingZip.delete()

                try {
                    downloadFile(bundleZipUrl, stagingZip)
                    unzipSafely(stagingZip, stagingDir)

                    val manifest = validatePack(stagingDir)
                    require(manifest.issueId == issueId || issueId.isBlank()) {
                        "Downloaded pack id ${manifest.issueId} did not match $issueId"
                    }

                    val dest = packDir(manifest.issueId)
                    if (dest.exists()) dest.deleteRecursively()
                    if (!stagingDir.renameTo(dest)) {
                        stagingDir.copyRecursively(dest, overwrite = true)
                    }
                    LoadedIssue(manifest = manifest, baseDir = dest)
                } finally {
                    stagingZip.delete()
                    if (stagingDir.exists()) stagingDir.deleteRecursively()
                }
            }
        }
    }

    suspend fun ensureNewestPacksOffline(catalog: IssuesCatalog, openIssueId: String?): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                var firstError: Throwable? = null
                IssueStoragePolicy.missingNewestPacks(localPackIds(), catalog).forEach { issue ->
                    downloadAndInstallPack(issue.issueId, issue.bundleZipUrl)
                        .onFailure { error ->
                            if (firstError == null) firstError = error
                        }
                }
                evictSurplusPacks(catalog, openIssueId)
                firstError?.let { throw it }
                Unit
            }
        }

    suspend fun evictSurplusPacks(catalog: IssuesCatalog, openIssueId: String?) =
        withContext(Dispatchers.IO) {
            val evict = IssueStoragePolicy.packsToEvict(
                localPackIds = localPackIds(),
                catalog = catalog,
                openIssueId = openIssueId,
            )
            evict.forEach { packDir(it).deleteRecursively() }
        }

    fun localPackIds(): Set<String> {
        val dirs = packsRoot.listFiles()?.filter { it.isDirectory && File(it, "issue.json").exists() }.orEmpty()
        return dirs.map { it.name }.toSet()
    }

    fun isAvailableOffline(issueId: String, catalog: IssuesCatalog): Boolean {
        if (IssueStoragePolicy.isBundled(issueId, catalog)) return true
        return File(packDir(issueId), "issue.json").exists()
    }

    fun resolveCoverModel(issue: CatalogIssue, catalog: IssuesCatalog): String {
        if (IssueStoragePolicy.isBundled(issue)) {
            return "file:///android_asset/bundled_issue/cover_front.webp"
        }
        val localCover = File(packDir(issue.issueId), "cover_front.webp")
        if (localCover.exists()) {
            return Uri.fromFile(localCover).toString()
        }
        val bundledCover = "library_covers/${issue.issueId}.webp"
        val hasBundledCover = runCatching {
            context.assets.open(bundledCover).close()
            true
        }.getOrDefault(false)
        if (hasBundledCover) {
            return "file:///android_asset/$bundledCover"
        }
        return issue.coverImageUrl
    }

    fun buildLibraryIssues(
        catalog: IssuesCatalog,
        currentIssueId: String,
        openedIssueIds: Set<String>,
        finishedIssueIds: Set<String>,
        downloadingIssueId: String?,
    ): List<LibraryIssue> {
        val orderedIds = IssueBadgePolicy.pinnedLibraryOrder(
            issueIdsInCatalogOrder = catalog.sortedByIssueNumber().map { it.issueId },
            currentIssueId = currentIssueId,
        )
        return orderedIds.mapNotNull { issueId ->
            val issue = catalog.findById(issueId) ?: return@mapNotNull null
            LibraryIssue(
                catalog = issue,
                isCurrent = issue.issueId == currentIssueId,
                isAvailableOffline = isAvailableOffline(issue.issueId, catalog),
                isDownloading = downloadingIssueId == issue.issueId,
                showNewBadge = IssueBadgePolicy.showNewBadge(issue.issueId, openedIssueIds),
                showReadCheck = IssueBadgePolicy.showReadCheck(issue.issueId, finishedIssueIds),
                coverModel = resolveCoverModel(issue, catalog),
            )
        }
    }

    private fun packDir(issueId: String): File = File(packsRoot, issueId)

    private fun loadInstalledPack(issueId: String): LoadedIssue? {
        if (issueId == IssueStoragePolicy.BUNDLED_ISSUE_ID) {
            return LoadedIssue(manifest = readBundledManifest(), baseDir = null)
        }
        val dir = packDir(issueId)
        val manifestFile = File(dir, "issue.json")
        if (!manifestFile.exists()) return null
        return runCatching {
            val manifest = json.decodeFromString<IssueManifest>(manifestFile.readText())
            LoadedIssue(manifest = manifest, baseDir = dir)
        }.getOrNull()
    }

    private fun clearStagingFiles() {
        File(issuesRoot, "staging").deleteRecursively()
        File(issuesRoot, "staging.zip").delete()
        issuesRoot.listFiles()
            ?.filter { file ->
                file.name.startsWith("staging-")
            }
            ?.forEach { file ->
                if (file.isDirectory) file.deleteRecursively() else file.delete()
            }
    }

    private fun validatePack(dir: File): IssueManifest {
        val manifestFile = File(dir, "issue.json")
        require(manifestFile.exists()) { "Downloaded issue pack is missing issue.json" }
        val manifest = json.decodeFromString<IssueManifest>(manifestFile.readText())
        require(File(dir, manifest.coverFront).exists()) { "Missing coverFront asset" }
        require(File(dir, manifest.coverBack).exists()) { "Missing coverBack asset" }
        manifest.pages.forEach { page ->
            if (page.type == PageMediaType.INTERACTIVE) {
                require(page.scene.isNotBlank()) { "Interactive page ${page.pageNumber} missing scene" }
            } else {
                require(File(dir, page.file).exists()) { "Missing page asset: ${page.file}" }
            }
        }
        return manifest
    }

    private fun readBundledManifest(): IssueManifest {
        val raw = context.assets.open("bundled_issue/issue.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(raw)
    }

    private fun readBundledCatalog(): IssuesCatalog {
        val raw = context.assets.open("issues-index.json").bufferedReader().use { it.readText() }
        return IssueCatalogParser.parse(raw)
    }

    private fun httpGetString(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 8_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            require(code in 200..299) { "HTTP $code" }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFile(urlString: String, target: File) {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = PACK_CONNECT_TIMEOUT_MS
            readTimeout = PACK_READ_TIMEOUT_MS
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            require(code in 200..299) { "HTTP $code downloading bundle" }
            conn.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun unzipSafely(zipFile: File, destDir: File) {
        val canonicalDest = destDir.canonicalPath
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                require(outFile.canonicalPath.startsWith(canonicalDest + File.separator)) {
                    "Blocked unsafe zip entry: ${entry.name}"
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { output ->
                        zis.copyTo(output)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    companion object {
        const val DEFAULT_REMOTE_INDEX_URL =
            "https://raw.githubusercontent.com/xuuagner/foldcomic/main/latest-issue.json"
        const val DEFAULT_REMOTE_CATALOG_URL =
            "https://raw.githubusercontent.com/xuuagner/foldcomic/main/issues-index.json"
        const val PACK_CONNECT_TIMEOUT_MS = 20_000
        const val PACK_READ_TIMEOUT_MS = 120_000
    }
}
