package com.foldcomic.reader.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.foldcomic.reader.data.IssueBadgePolicy
import com.foldcomic.reader.data.LibraryIssue
import com.foldcomic.reader.ui.components.PaperTextureOverlay
import com.foldcomic.reader.ui.theme.BrassGold
import com.foldcomic.reader.ui.theme.CardstockSurface
import com.foldcomic.reader.ui.theme.GalleryCharcoal
import com.foldcomic.reader.ui.theme.HairlineBorder
import com.foldcomic.reader.ui.theme.InkObsidian
import com.foldcomic.reader.ui.theme.PaperCream
import com.foldcomic.reader.ui.theme.PaperMuted

@Composable
fun LibraryOverlay(
    issues: List<LibraryIssue>,
    isUnfoldedInnerScreen: Boolean,
    onOpenIssue: (String) -> Unit,
    onClose: () -> Unit,
) {
    val columns = IssueBadgePolicy.libraryColumnCount(isUnfoldedInnerScreen)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkObsidian.copy(alpha = 0.96f))
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        PaperTextureOverlay(modifier = Modifier.fillMaxSize())
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (columns == 2) 720.dp else 460.dp),
            shape = RoundedCornerShape(20.dp),
            color = GalleryCharcoal,
            border = BorderStroke(1.dp, HairlineBorder),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "BACK ISSUES",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrassGold,
                        )
                        Text(
                            text = "Library",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PaperCream,
                        )
                    }
                    TextButton(onClick = onClose) {
                        Text("Close", color = PaperMuted)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(issues, key = { it.catalog.issueId }) { issue ->
                        LibraryCoverCard(
                            issue = issue,
                            onClick = { onOpenIssue(issue.catalog.issueId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCoverCard(
    issue: LibraryIssue,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Surface(
        onClick = onClick,
        enabled = !issue.isDownloading,
        shape = RoundedCornerShape(16.dp),
        color = CardstockSurface,
        border = BorderStroke(
            1.dp,
            if (issue.isCurrent) BrassGold.copy(alpha = 0.8f) else HairlineBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(InkObsidian),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(issue.coverModel)
                        .crossfade(false)
                        .build(),
                    imageLoader = ComicImageLoader.get(context),
                    contentDescription = "Issue #${issue.catalog.issueNumber} cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (issue.showNewBadge) {
                        LibraryBadge(text = "New", accent = true)
                    }
                    if (issue.showReadCheck) {
                        LibraryBadge(text = "Read", accent = false)
                    }
                }
                if (issue.isCurrent) {
                    LibraryBadge(
                        text = "Now reading",
                        accent = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    )
                }
                if (!issue.isAvailableOffline || issue.isDownloading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(InkObsidian.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (issue.isDownloading) {
                            CircularProgressIndicator(color = BrassGold)
                        } else {
                            LibraryBadge(text = "Download", accent = true)
                        }
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = "ISSUE #${issue.catalog.issueNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrassGold,
                )
                Text(
                    text = issue.catalog.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PaperCream,
                    fontWeight = FontWeight.SemiBold,
                )
                val status = when {
                    issue.isDownloading -> "Downloading…"
                    issue.isCurrent -> "Currently open"
                    issue.isAvailableOffline -> "Available offline"
                    else -> "Tap to download"
                }
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PaperMuted,
                )
            }
        }
    }
}

@Composable
private fun LibraryBadge(
    text: String,
    accent: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = if (accent) BrassGold else GalleryCharcoal.copy(alpha = 0.92f),
        border = if (accent) null else BorderStroke(1.dp, HairlineBorder),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (accent) InkObsidian else PaperCream,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
