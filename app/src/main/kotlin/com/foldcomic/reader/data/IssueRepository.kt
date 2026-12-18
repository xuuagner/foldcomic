package com.foldcomic.reader.data

import android.content.Context
import android.net.Uri
import com.foldcomic.reader.model.IssueManifest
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

class IssueRepository(
    private val context: Context,
    private val remoteIndexUrl: String = DEFAULT_REMOTE_INDEX_URL,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val issuesRoot: File
        get() = File(context.filesDir, "issues")

    private val currentIssueDir: File
        get() = File(issuesRoot, "current")

    suspend fun loadActiveIssue(): LoadedIssue = withContext(Dispatchers.IO) {
        val bundled = readBundledManifest()
        val downloadedManifestFile = File(currentIssueDir, "issue.json")
        if (downloadedManifestFile.exists()) {
            runCatching {
                val downloaded = json.decodeFromString<IssueManifest>(downloadedManifestFile.readText())
                if (downloaded.version >= bundled.version) {
                    return@withContext LoadedIssue(manifest = downloaded, baseDir = currentIssueDir)
                }
            }
        }
        LoadedIssue(manifest = bundled, baseDir = null)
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
        withContext(Dispatchers.IO) {
            runCatching {
                issuesRoot.mkdirs()
                val stagingZip = File(issuesRoot, "staging.zip")
                val stagingDir = File(issuesRoot, "staging")
                if (stagingDir.exists()) stagingDir.deleteRecursively()
                stagingDir.mkdirs()

                downloadFile(remoteIndex.bundleZipUrl, stagingZip)
                unzipSafely(stagingZip, stagingDir)
                stagingZip.delete()

                val manifestFile = File(stagingDir, "issue.json")
                require(manifestFile.exists()) { "Downloaded issue pack is missing issue.json" }
                val manifest = json.decodeFromString<IssueManifest>(manifestFile.readText())
                require(File(stagingDir, manifest.coverFront).exists()) { "Missing coverFront asset" }
                require(File(stagingDir, manifest.coverBack).exists()) { "Missing coverBack asset" }
                manifest.pages.forEach { page ->
                    if (page.type == PageMediaType.INTERACTIVE) {
                        require(page.scene.isNotBlank()) { "Interactive page ${page.pageNumber} missing scene" }
                    } else {
                        require(File(stagingDir, page.file).exists()) { "Missing page asset: ${page.file}" }
                    }
                }

                // Swap atomically: delete old downloaded issue only after staging is verified
                val backupDir = File(issuesRoot, "previous")
                if (backupDir.exists()) backupDir.deleteRecursively()
                if (currentIssueDir.exists()) {
                    currentIssueDir.renameTo(backupDir)
                }
                if (!stagingDir.renameTo(currentIssueDir)) {
                    if (backupDir.exists()) backupDir.renameTo(currentIssueDir)
                    error("Failed to activate downloaded issue")
                }
                if (backupDir.exists()) backupDir.deleteRecursively()

                LoadedIssue(manifest = manifest, baseDir = currentIssueDir)
            }
        }

    private fun readBundledManifest(): IssueManifest {
        val raw = context.assets.open("bundled_issue/issue.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(raw)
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
            connectTimeout = 8_000
            readTimeout = 20_000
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
    }
}
