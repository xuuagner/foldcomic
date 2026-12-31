package com.foldcomic.reader.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foldcomic.reader.model.IssueManifest
import com.foldcomic.reader.model.RemoteIssueIndex
import com.foldcomic.reader.model.SwipeDirection
import com.foldcomic.reader.ui.components.BookmarkPinIcon
import com.foldcomic.reader.ui.components.LockSmallIcon
import com.foldcomic.reader.ui.components.MenuDotsIcon
import com.foldcomic.reader.ui.components.PaperTextureOverlay
import com.foldcomic.reader.ui.theme.BrassGold
import com.foldcomic.reader.ui.theme.CardstockSurface
import com.foldcomic.reader.ui.theme.EditorialCrimson
import com.foldcomic.reader.ui.theme.GalleryCharcoal
import com.foldcomic.reader.ui.theme.HairlineBorder
import com.foldcomic.reader.ui.theme.InkObsidian
import com.foldcomic.reader.ui.theme.PaperCream
import com.foldcomic.reader.ui.theme.PaperMuted

@Composable
fun FirstLaunchSwipeOnboarding(
    onChooseDirection: (SwipeDirection) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkObsidian.copy(alpha = 0.94f))
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        PaperTextureOverlay(modifier = Modifier.fillMaxSize())
        Surface(
            modifier = Modifier.widthIn(max = 420.dp),
            shape = RoundedCornerShape(20.dp),
            color = GalleryCharcoal,
            border = BorderStroke(1.dp, HairlineBorder),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "READING DIRECTION",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrassGold,
                )
                Text(
                    text = "How do you turn pages?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PaperCream,
                )
                Text(
                    text = "Choose your preferred swipe direction. You can change this anytime in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PaperMuted,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { onChooseDirection(SwipeDirection.LTR) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrassGold,
                        contentColor = InkObsidian,
                    ),
                ) {
                    Text("Left to Right (Western)", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { onChooseDirection(SwipeDirection.RTL) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PaperCream),
                ) {
                    Text("Right to Left (Manga)")
                }
            }
        }
    }
}

@Composable
fun TapMenuOverlay(
    visible: Boolean,
    menuExpanded: Boolean,
    canBookmarkCurrentPage: Boolean,
    isCurrentPageBookmarked: Boolean,
    bookmarkedPage: Int?,
    onToggleMenuExpanded: () -> Unit,
    onOpenContents: () -> Unit,
    onToggleBookmark: () -> Unit,
    onJumpToBookmark: (Int) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = onToggleMenuExpanded,
                    shape = CircleShape,
                    color = GalleryCharcoal.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        MenuDotsIcon(tint = PaperCream, size = 20.dp)
                    }
                }

                AnimatedVisibility(visible = menuExpanded) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = GalleryCharcoal.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.width(210.dp),
                    ) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenContents() }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Contents",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PaperCream,
                                )
                            }

                            if (canBookmarkCurrentPage) {
                                HorizontalDivider(color = HairlineBorder)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleBookmark() }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (isCurrentPageBookmarked) "Bookmarked" else "Bookmark",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isCurrentPageBookmarked) BrassGold else PaperCream,
                                    )
                                    BookmarkPinIcon(
                                        filled = isCurrentPageBookmarked,
                                        tint = if (isCurrentPageBookmarked) BrassGold else PaperCream,
                                        size = 18.dp,
                                    )
                                }
                            }

                            if (bookmarkedPage != null && !isCurrentPageBookmarked) {
                                HorizontalDivider(color = HairlineBorder)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpToBookmark(bookmarkedPage) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Jump to Pin (p.$bookmarkedPage)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BrassGold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContentsOverlay(
    manifest: IssueManifest,
    unlockedPages: Set<Int>,
    bookmarkedPage: Int?,
    hasReachedEndOnce: Boolean,
    onSelectPage: (Int) -> Unit,
    onSelectCover: () -> Unit,
    onJumpToEndMenu: () -> Unit,
    onClose: () -> Unit,
) {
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
                .widthIn(max = 560.dp),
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
                            text = "ISSUE #${manifest.issueNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrassGold,
                        )
                        Text(
                            text = "Contents",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PaperCream,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasReachedEndOnce) {
                            TextButton(onClick = onJumpToEndMenu) {
                                Text("Issue Menu", color = BrassGold)
                            }
                        }
                        TextButton(onClick = onClose) {
                            Text("Close", color = PaperMuted)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = HairlineBorder)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCover() }
                                .padding(vertical = 14.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Cover",
                                style = MaterialTheme.typography.titleMedium,
                                color = PaperCream,
                            )
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrassGold,
                            )
                        }
                        HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                    }

                    items(manifest.pages.sortedBy { it.pageNumber }, key = { it.pageNumber }) { page ->
                        val isUnlocked = page.pageNumber in unlockedPages
                        val isBookmarked = bookmarkedPage == page.pageNumber
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isUnlocked) 1f else 0.45f)
                                .clickable(enabled = isUnlocked) { onSelectPage(page.pageNumber) }
                                .padding(vertical = 14.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Page ${page.pageNumber} — ${page.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PaperCream,
                                )
                                if (!isUnlocked) {
                                    Text(
                                        text = "Swipe through issue to unlock",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PaperMuted,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (isBookmarked) {
                                    BookmarkPinIcon(filled = true, tint = BrassGold, size = 16.dp)
                                }
                                if (!isUnlocked) {
                                    LockSmallIcon(tint = PaperMuted, size = 16.dp)
                                }
                            }
                        }
                        HorizontalDivider(color = HairlineBorder.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
fun EndOfIssueMenuScreen(
    manifest: IssueManifest,
    pendingUpdate: RemoteIssueIndex?,
    onOpenContents: () -> Unit,
    onRestartIssue: () -> Unit,
    onOpenCredits: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onApplyPendingUpdate: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkObsidian)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        PaperTextureOverlay(modifier = Modifier.fillMaxSize())
        Surface(
            modifier = Modifier.widthIn(max = 460.dp),
            shape = RoundedCornerShape(22.dp),
            color = GalleryCharcoal,
            border = BorderStroke(1.dp, HairlineBorder),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "END OF ISSUE #${manifest.issueNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrassGold,
                )
                Text(
                    text = manifest.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = PaperCream,
                )
                if (manifest.subtitle.isNotBlank()) {
                    Text(
                        text = manifest.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PaperMuted,
                    )
                }

                if (pendingUpdate != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardstockSurface,
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Issue #${pendingUpdate.issueNumber} Released",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BrassGold,
                                )
                                Text(
                                    text = pendingUpdate.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PaperMuted,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onApplyPendingUpdate,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrassGold,
                                    contentColor = InkObsidian,
                                ),
                            ) {
                                Text("Update")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                EndMenuActionRow(label = "Contents", accent = true, onClick = onOpenContents)
                EndMenuActionRow(label = "Restart", onClick = onRestartIssue)
                EndMenuActionRow(label = "Credits", onClick = onOpenCredits)
                EndMenuActionRow(label = "Settings", onClick = onOpenSettings)
                EndMenuActionRow(label = "Library", onClick = onOpenLibrary)
            }
        }
    }
}

@Composable
private fun EndMenuActionRow(
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (accent) BrassGold else CardstockSurface,
        border = if (accent) null else BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (accent) InkObsidian else PaperCream,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 15.dp),
        )
    }
}

@Composable
fun CreditsOverlay(
    manifest: IssueManifest,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkObsidian.copy(alpha = 0.96f))
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 460.dp),
            shape = RoundedCornerShape(20.dp),
            color = GalleryCharcoal,
            border = BorderStroke(1.dp, HairlineBorder),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Credits",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PaperCream,
                    )
                    TextButton(onClick = onClose) {
                        Text("Close", color = PaperMuted)
                    }
                }
                HorizontalDivider(color = HairlineBorder)
                manifest.credits.forEach { credit ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(credit.role, style = MaterialTheme.typography.bodyMedium, color = PaperMuted)
                        Text(credit.name, style = MaterialTheme.typography.bodyLarge, color = PaperCream)
                    }
                }
                HorizontalDivider(color = HairlineBorder)
                Text(
                    text = "Issue #${manifest.issueNumber} • v${manifest.version}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrassGold,
                )
            }
        }
    }
}

@Composable
fun SettingsOverlay(
    swipeDirection: SwipeDirection,
    autoplayVideo: Boolean,
    isUpdating: Boolean,
    statusBanner: String?,
    onToggleSwipeDirection: (SwipeDirection) -> Unit,
    onToggleAutoplayVideo: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkObsidian.copy(alpha = 0.96f))
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 460.dp),
            shape = RoundedCornerShape(20.dp),
            color = GalleryCharcoal,
            border = BorderStroke(1.dp, HairlineBorder),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PaperCream,
                    )
                    TextButton(onClick = onClose) {
                        Text("Close", color = PaperMuted)
                    }
                }
                HorizontalDivider(color = HairlineBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Swipe Direction", style = MaterialTheme.typography.titleMedium, color = PaperCream)
                        Text(
                            text = if (swipeDirection == SwipeDirection.LTR) "Left to Right" else "Right to Left",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PaperMuted,
                        )
                    }
                    Switch(
                        checked = swipeDirection == SwipeDirection.RTL,
                        onCheckedChange = { isRtl ->
                            onToggleSwipeDirection(if (isRtl) SwipeDirection.RTL else SwipeDirection.LTR)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = InkObsidian, checkedTrackColor = BrassGold),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Autoplay Video", style = MaterialTheme.typography.titleMedium, color = PaperCream)
                        Text(
                            text = "Play MP4 panels once on page turn",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PaperMuted,
                        )
                    }
                    Switch(
                        checked = autoplayVideo,
                        onCheckedChange = onToggleAutoplayVideo,
                        colors = SwitchDefaults.colors(checkedThumbColor = InkObsidian, checkedTrackColor = BrassGold),
                    )
                }

                HorizontalDivider(color = HairlineBorder)

                Button(
                    onClick = onCheckUpdate,
                    enabled = !isUpdating,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrassGold,
                        contentColor = InkObsidian,
                    ),
                ) {
                    Text(if (isUpdating) "Checking for Update..." else "Update Issue")
                }

                if (statusBanner != null) {
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrassGold,
                    )
                }
            }
        }
    }
}

@Composable
fun MidIssueUpdatePrompt(
    remoteIndex: RemoteIssueIndex,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .safeDrawingPadding()
            .padding(16.dp)
            .widthIn(max = 460.dp),
        shape = RoundedCornerShape(16.dp),
        color = GalleryCharcoal.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, EditorialCrimson.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Issue #${remoteIndex.issueNumber} is out",
                    style = MaterialTheme.typography.titleMedium,
                    color = PaperCream,
                )
                Text(
                    text = "Finish reading this issue or update now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PaperMuted,
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Later", color = PaperMuted)
            }
            Button(
                onClick = onUpdateNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrassGold,
                    contentColor = InkObsidian,
                ),
            ) {
                Text("Update")
            }
        }
    }
}
