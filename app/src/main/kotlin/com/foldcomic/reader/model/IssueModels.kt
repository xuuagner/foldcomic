package com.foldcomic.reader.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class PageMediaType {
    @SerialName("webp") WEBP,
    @SerialName("png") PNG,
    @SerialName("jpg") JPG,
    @SerialName("gif") GIF,
    @SerialName("mp4") MP4,
    @SerialName("interactive") INTERACTIVE,
}

@Serializable
enum class SwipeDirection {
    @SerialName("ltr") LTR,
    @SerialName("rtl") RTL,
}

@Serializable
data class CreditEntry(
    val role: String,
    val name: String,
)

@Serializable
data class ComicPage(
    val pageNumber: Int,
    val title: String,
    val type: PageMediaType,
    val file: String = "",
    val scene: String = "",
    val caption: String = "",
    val note: String = "",
) {
    val hasCaptionBlock: Boolean
        get() = caption.isNotBlank() || note.isNotBlank()
}

@Serializable
data class IssueManifest(
    val issueId: String,
    val version: Int,
    val issueNumber: Int,
    val title: String,
    val subtitle: String = "",
    val coverFront: String,
    val coverBack: String,
    val credits: List<CreditEntry> = emptyList(),
    val pages: List<ComicPage> = emptyList(),
)

@Serializable
data class RemoteIssueIndex(
    val version: Int,
    val issueId: String,
    val issueNumber: Int,
    val title: String,
    val summary: String = "",
    val bundleZipUrl: String,
)

@Serializable
data class CatalogIssue(
    val issueId: String,
    val issueNumber: Int,
    val title: String,
    val summary: String = "",
    val coverImageUrl: String = "",
    val bundleZipUrl: String = "",
    val bundled: Boolean = false,
)

@Serializable
data class IssuesCatalog(
    val issues: List<CatalogIssue> = emptyList(),
) {
    fun sortedByIssueNumber(): List<CatalogIssue> = issues.sortedBy { it.issueNumber }

    fun findById(issueId: String): CatalogIssue? = issues.firstOrNull { it.issueId == issueId }

    fun newest(limit: Int): List<CatalogIssue> =
        issues.sortedByDescending { it.issueNumber }.take(limit.coerceAtLeast(0))
}
