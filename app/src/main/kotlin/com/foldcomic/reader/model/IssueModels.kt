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
)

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
