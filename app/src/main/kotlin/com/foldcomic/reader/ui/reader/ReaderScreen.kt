package com.foldcomic.reader.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foldcomic.reader.data.LoadedIssue
import com.foldcomic.reader.model.PageMediaType
import com.foldcomic.reader.model.SwipeDirection
import com.foldcomic.reader.ui.components.PaperTextureOverlay
import com.foldcomic.reader.ui.theme.BrassGold
import com.foldcomic.reader.ui.theme.GalleryCharcoal
import com.foldcomic.reader.ui.theme.HairlineBorder
import com.foldcomic.reader.ui.theme.InkObsidian
import com.foldcomic.reader.ui.theme.PaperCream
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private enum class ActiveModal {
    NONE,
    CONTENTS,
    CREDITS,
    SETTINGS,
    LIBRARY,
}

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val foldableState = rememberFoldableDisplayState()

    val loadedIssue = uiState.loadedIssue
    if (uiState.isLoading || loadedIssue == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InkObsidian),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = BrassGold)
        }
        return
    }

    val prefs = uiState.prefs
    val slots = remember(
        loadedIssue.manifest,
        foldableState.isUnfoldedSpreadMode,
        prefs.swipeDirection,
    ) {
        ReaderSpreadModel.buildSlots(
            manifest = loadedIssue.manifest,
            isSpreadMode = foldableState.isUnfoldedSpreadMode,
            swipeDirection = prefs.swipeDirection,
        )
    }

    var currentLogicalPage by rememberSaveable(loadedIssue.manifest.issueId) {
        mutableIntStateOf(prefs.lastReadPage)
    }

    val initialSlotIndex = remember(loadedIssue.manifest.issueId) {
        ReaderSpreadModel.slotIndexForLogicalPage(prefs.lastReadPage, slots)
    }

    val scope = rememberCoroutineScope()
    var tapBarVisible by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf(ActiveModal.NONE) }

    val pagerState = key(loadedIssue.manifest.issueId) {
        rememberPagerState(
            initialPage = initialSlotIndex,
            pageCount = { slots.size },
        )
    }

    LaunchedEffect(loadedIssue.manifest.issueId) {
        currentLogicalPage = prefs.lastReadPage
        val targetSlot = ReaderSpreadModel.slotIndexForLogicalPage(prefs.lastReadPage, slots)
        if (pagerState.currentPage != targetSlot) {
            pagerState.scrollToPage(targetSlot)
        }
        activeModal = ActiveModal.NONE
        tapBarVisible = false
        menuExpanded = false
    }

    var settledSpreadMode by remember { mutableStateOf(foldableState.isUnfoldedSpreadMode) }
    val isFoldTransition = settledSpreadMode != foldableState.isUnfoldedSpreadMode
    val pendingFoldAlign = remember { mutableStateOf(false) }

    fun toggleReaderControls() {
        tapBarVisible = !tapBarVisible
        if (!tapBarVisible) menuExpanded = false
    }

    // Keep exact logical page aligned when folding/unfolding Z Fold 7 or toggling swipe direction
    LaunchedEffect(slots) {
        pendingFoldAlign.value = true
        val targetSlot = ReaderSpreadModel.slotIndexForLogicalPage(currentLogicalPage, slots)
        if (pagerState.currentPage != targetSlot) {
            pagerState.scrollToPage(targetSlot)
        }
        settledSpreadMode = foldableState.isUnfoldedSpreadMode
        pendingFoldAlign.value = false
    }

    // Track settled page for auto-resume, progressive Contents unlocking, and End-of-Issue unlock
    LaunchedEffect(pagerState, slots, prefs.swipeDirection) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settledIndex ->
                val slot = slots.getOrNull(settledIndex) ?: return@collect
                if (pendingFoldAlign.value) {
                    val expected = ReaderSpreadModel.slotIndexForLogicalPage(currentLogicalPage, slots)
                    if (settledIndex != expected) return@collect
                }
                currentLogicalPage = ReaderSpreadModel.focusedPageAfterSettle(
                    slot = slot,
                    previousFocusedPage = currentLogicalPage,
                    swipeDirection = prefs.swipeDirection,
                )
                tapBarVisible = false
                menuExpanded = false
                viewModel.onSlotSettled(slot, currentLogicalPage)
            }
    }

    // Auto-clear transient status banners
    LaunchedEffect(uiState.statusBanner) {
        if (uiState.statusBanner != null) {
            delay(3200)
            viewModel.clearStatusBanner()
        }
    }

    val currentSlot = slots.getOrNull(pagerState.currentPage)
    val isCurrentPageBookmarked = when (currentSlot) {
        is ReaderSlot.SinglePage -> prefs.bookmarkedPage == currentSlot.page.pageNumber
        is ReaderSlot.TwoPageSpread -> prefs.bookmarkedPage in currentSlot.pageNumbers
        else -> false
    }
    val canBookmarkCurrentSlot = currentSlot is ReaderSlot.SinglePage || currentSlot is ReaderSlot.TwoPageSpread

    val density = LocalDensity.current.density

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkObsidian),
    ) {
        PaperTextureOverlay(modifier = Modifier.fillMaxSize())

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            reverseLayout = prefs.swipeDirection == SwipeDirection.RTL,
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            val slot = slots[pageIndex]
            val pageOffset = (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
            val isSettledActive = MediaMotionPolicy.shouldRunMotion(
                isPageSettledOnScreen = pagerState.settledPage == pageIndex,
                isPagerScrolling = pagerState.isScrollInProgress,
                isFoldTransition = isFoldTransition,
            )

            val modifier = Modifier
                .fillMaxSize()
                .bookFlipTransform(
                    pageIndex = pageIndex,
                    currentPage = pagerState.currentPage,
                    pageOffset = pageOffset,
                    isSpreadMode = foldableState.isUnfoldedSpreadMode,
                    isRtl = prefs.swipeDirection == SwipeDirection.RTL,
                    density = density,
                )

            Box(modifier = modifier) {
                when (slot) {
                    is ReaderSlot.SingleCover -> {
                        MediaPageView(
                            uri = loadedIssue.resolveMediaUri(slot.coverFile),
                            mediaType = PageMediaType.WEBP,
                            contentDescription = "Front Cover",
                            isActive = isSettledActive,
                            autoplayVideo = prefs.autoplayVideo,
                            onTapPage = { toggleReaderControls() },
                        )
                    }

                    is ReaderSlot.FaceDownCoverSpread -> {
                        FaceDownCoverSpreadView(
                            loadedIssue = loadedIssue,
                            backCoverFile = slot.backCoverFile,
                            frontCoverFile = slot.frontCoverFile,
                            hingeWidthDp = foldableState.hingeWidthDp,
                            hingeBoundsPx = foldableState.hingeBoundsPx,
                            isActive = isSettledActive,
                            onTapPage = { toggleReaderControls() },
                        )
                    }

                    is ReaderSlot.SinglePage -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (slot.page.type == PageMediaType.INTERACTIVE) {
                                CaptionedPageLayout(
                                    page = slot.page,
                                    onTapPage = { toggleReaderControls() },
                                ) {
                                    InteractivePhysicsPanel(
                                        scene = slot.page.scene,
                                        title = slot.page.title,
                                        isActive = isSettledActive,
                                        onTapMargin = { toggleReaderControls() },
                                        controlsVisible = tapBarVisible,
                                    )
                                }
                            } else {
                                MediaPageView(
                                    uri = loadedIssue.resolveMediaUri(slot.page.file),
                                    mediaType = slot.page.type,
                                    contentDescription = slot.page.title,
                                    isActive = isSettledActive,
                                    autoplayVideo = prefs.autoplayVideo,
                                    onTapPage = { toggleReaderControls() },
                                    caption = slot.page.caption,
                                    note = slot.page.note,
                                )
                            }
                            if (slot.page.pageNumber == 1 && tapBarVisible) {
                                FirstPageContentsBadge(
                                    onClick = { activeModal = ActiveModal.CONTENTS },
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .safeDrawingPadding()
                                        .padding(start = 40.dp, bottom = 18.dp),
                                )
                            }
                        }
                    }

                    is ReaderSlot.TwoPageSpread -> {
                        TwoPageSpreadView(
                            loadedIssue = loadedIssue,
                            slot = slot,
                            hingeWidthDp = foldableState.hingeWidthDp,
                            hingeBoundsPx = foldableState.hingeBoundsPx,
                            isActive = isSettledActive,
                            autoplayVideo = prefs.autoplayVideo,
                            controlsVisible = tapBarVisible,
                            onTapPage = { toggleReaderControls() },
                            onOpenContents = { activeModal = ActiveModal.CONTENTS },
                        )
                    }

                    ReaderSlot.EndOfIssue -> {
                        EndOfIssueMenuScreen(
                            manifest = loadedIssue.manifest,
                            pendingUpdate = uiState.pendingUpdate,
                            onOpenContents = { activeModal = ActiveModal.CONTENTS },
                            onRestartIssue = {
                                viewModel.restartIssue()
                                scope.launch {
                                    pagerState.animateScrollToPage(0)
                                }
                            },
                            onOpenCredits = { activeModal = ActiveModal.CREDITS },
                            onOpenSettings = { activeModal = ActiveModal.SETTINGS },
                            onOpenLibrary = {
                                viewModel.refreshLibrary()
                                activeModal = ActiveModal.LIBRARY
                            },
                            onApplyPendingUpdate = { viewModel.applyPendingUpdateNow() },
                        )
                    }
                }
            }
        }

        if (currentSlot !is ReaderSlot.EndOfIssue && activeModal == ActiveModal.NONE) {
            PageTurnEdgeOverlay(
                isRtl = prefs.swipeDirection == SwipeDirection.RTL,
                onTurnBy = { delta ->
                    val target = (pagerState.currentPage + delta).coerceIn(0, slots.lastIndex)
                    if (target != pagerState.currentPage) {
                        scope.launch { pagerState.animateScrollToPage(target) }
                    }
                },
                onTap = { toggleReaderControls() },
            )
        }

        // Tap-to-reveal menu icon (hidden during pure swipe reading and EndOfIssue screen)
        if (currentSlot !is ReaderSlot.EndOfIssue) {
            TapMenuOverlay(
                visible = tapBarVisible,
                menuExpanded = menuExpanded,
                canBookmarkCurrentPage = canBookmarkCurrentSlot,
                isCurrentPageBookmarked = isCurrentPageBookmarked,
                bookmarkedPage = prefs.bookmarkedPage,
                onToggleMenuExpanded = { menuExpanded = !menuExpanded },
                onOpenContents = {
                    menuExpanded = false
                    tapBarVisible = false
                    activeModal = ActiveModal.CONTENTS
                },
                onToggleBookmark = {
                    if (currentSlot != null) {
                        viewModel.toggleBookmarkForSlot(currentSlot)
                    }
                },
                onJumpToBookmark = { pinnedPage ->
                    menuExpanded = false
                    tapBarVisible = false
                    val targetSlot = ReaderSpreadModel.slotIndexForLogicalPage(pinnedPage, slots)
                    scope.launch { pagerState.animateScrollToPage(targetSlot) }
                },
            )
        }

        // Subtle mid-issue update notification that never wipes the active issue
        val pending = uiState.pendingUpdate
        if (pending != null &&
            prefs.isMidIssue &&
            prefs.dismissedPromptVersion != pending.version &&
            activeModal == ActiveModal.NONE &&
            currentSlot !is ReaderSlot.EndOfIssue
        ) {
            MidIssueUpdatePrompt(
                remoteIndex = pending,
                onUpdateNow = { viewModel.applyPendingUpdateNow() },
                onDismiss = { viewModel.dismissUpdatePrompt() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // Transient status pill
        AnimatedVisibility(
            visible = uiState.statusBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = GalleryCharcoal.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.6f)),
            ) {
                Text(
                    text = uiState.statusBanner.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PaperCream,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }

        // Modals: Contents, Credits, Settings
        when (activeModal) {
            ActiveModal.CONTENTS -> {
                ContentsOverlay(
                    manifest = loadedIssue.manifest,
                    unlockedPages = prefs.unlockedPages,
                    bookmarkedPage = prefs.bookmarkedPage,
                    hasReachedEndOnce = prefs.hasReachedEndOnce,
                    onSelectPage = { pageNum ->
                        activeModal = ActiveModal.NONE
                        val targetSlot = ReaderSpreadModel.slotIndexForLogicalPage(pageNum, slots)
                        scope.launch { pagerState.animateScrollToPage(targetSlot) }
                    },
                    onSelectCover = {
                        activeModal = ActiveModal.NONE
                        scope.launch { pagerState.animateScrollToPage(0) }
                    },
                    onJumpToEndMenu = {
                        activeModal = ActiveModal.NONE
                        scope.launch { pagerState.animateScrollToPage(slots.lastIndex) }
                    },
                    onClose = { activeModal = ActiveModal.NONE },
                )
            }

            ActiveModal.CREDITS -> {
                CreditsOverlay(
                    manifest = loadedIssue.manifest,
                    onClose = { activeModal = ActiveModal.NONE },
                )
            }

            ActiveModal.SETTINGS -> {
                SettingsOverlay(
                    swipeDirection = prefs.swipeDirection,
                    autoplayVideo = prefs.autoplayVideo,
                    isUpdating = uiState.isUpdating,
                    statusBanner = uiState.statusBanner,
                    onToggleSwipeDirection = { viewModel.setSwipeDirection(it) },
                    onToggleAutoplayVideo = { viewModel.setAutoplayVideo(it) },
                    onCheckUpdate = { viewModel.checkForUpdateManually() },
                    onClose = { activeModal = ActiveModal.NONE },
                )
            }

            ActiveModal.LIBRARY -> {
                LibraryOverlay(
                    issues = uiState.libraryIssues,
                    isUnfoldedInnerScreen = foldableState.isUnfoldedSpreadMode,
                    onOpenIssue = { issueId ->
                        if (issueId == loadedIssue.manifest.issueId) {
                            activeModal = ActiveModal.NONE
                        } else {
                            viewModel.openLibraryIssue(issueId)
                        }
                    },
                    onClose = { activeModal = ActiveModal.NONE },
                )
            }

            ActiveModal.NONE -> Unit
        }

        // First-launch swipe direction prompt
        if (!prefs.hasChosenSwipeDirection) {
            FirstLaunchSwipeOnboarding(
                onChooseDirection = { dir -> viewModel.chooseInitialSwipeDirection(dir) },
            )
        }
    }
}

@Composable
private fun FaceDownCoverSpreadView(
    loadedIssue: LoadedIssue,
    backCoverFile: String,
    frontCoverFile: String,
    hingeWidthDp: Dp,
    hingeBoundsPx: HingeBoundsPx?,
    isActive: Boolean,
    onTapPage: () -> Unit,
) {
    SpreadHingeRow(
        hingeWidthDp = hingeWidthDp,
        hingeBoundsPx = hingeBoundsPx,
        left = {
            MediaPageView(
                uri = loadedIssue.resolveMediaUri(backCoverFile),
                mediaType = PageMediaType.WEBP,
                contentDescription = "Back Cover",
                isActive = isActive,
                autoplayVideo = false,
                onTapPage = onTapPage,
                innerEnd = FoldSpreadLayout.INNER_CAPTION_INSET_DP.dp,
            )
        },
        right = {
            MediaPageView(
                uri = loadedIssue.resolveMediaUri(frontCoverFile),
                mediaType = PageMediaType.WEBP,
                contentDescription = "Front Cover",
                isActive = isActive,
                autoplayVideo = false,
                onTapPage = onTapPage,
                innerStart = FoldSpreadLayout.INNER_CAPTION_INSET_DP.dp,
            )
        },
    )
}

@Composable
private fun TwoPageSpreadView(
    loadedIssue: LoadedIssue,
    slot: ReaderSlot.TwoPageSpread,
    hingeWidthDp: Dp,
    hingeBoundsPx: HingeBoundsPx?,
    isActive: Boolean,
    autoplayVideo: Boolean,
    controlsVisible: Boolean,
    onTapPage: () -> Unit,
    onOpenContents: () -> Unit,
) {
    val innerInset = FoldSpreadLayout.INNER_CAPTION_INSET_DP.dp
    SpreadHingeRow(
        hingeWidthDp = hingeWidthDp,
        hingeBoundsPx = hingeBoundsPx,
        left = {
            val left = slot.leftPage
            if (left != null) {
                SpreadPageContent(
                    loadedIssue = loadedIssue,
                    page = left,
                    isActive = isActive,
                    autoplayVideo = autoplayVideo,
                    controlsVisible = controlsVisible,
                    innerEnd = innerInset,
                    onTapPage = onTapPage,
                )
                if (left.pageNumber == 1 && controlsVisible) {
                    FirstPageContentsBadge(
                        onClick = onOpenContents,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .safeDrawingPadding()
                            .padding(start = 40.dp, bottom = 16.dp),
                    )
                }
            }
        },
        right = {
            val right = slot.rightPage
            if (right != null) {
                SpreadPageContent(
                    loadedIssue = loadedIssue,
                    page = right,
                    isActive = isActive,
                    autoplayVideo = autoplayVideo,
                    controlsVisible = controlsVisible,
                    innerStart = innerInset,
                    onTapPage = onTapPage,
                )
                if (right.pageNumber == 1 && controlsVisible) {
                    FirstPageContentsBadge(
                        onClick = onOpenContents,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .safeDrawingPadding()
                            .padding(end = 40.dp, bottom = 16.dp),
                    )
                }
            }
        },
    )
}

@Composable
private fun SpreadPageContent(
    loadedIssue: LoadedIssue,
    page: com.foldcomic.reader.model.ComicPage,
    isActive: Boolean,
    autoplayVideo: Boolean,
    controlsVisible: Boolean,
    onTapPage: () -> Unit,
    innerStart: Dp = 0.dp,
    innerEnd: Dp = 0.dp,
) {
    if (page.type == PageMediaType.INTERACTIVE) {
        CaptionedPageLayout(
            page = page,
            onTapPage = onTapPage,
        ) {
            InteractivePhysicsPanel(
                scene = page.scene,
                title = page.title,
                isActive = isActive,
                onTapMargin = onTapPage,
                innerStart = innerStart,
                innerEnd = innerEnd,
                controlsVisible = controlsVisible,
            )
        }
    } else {
        MediaPageView(
            uri = loadedIssue.resolveMediaUri(page.file),
            mediaType = page.type,
            contentDescription = page.title,
            isActive = isActive,
            autoplayVideo = autoplayVideo,
            onTapPage = onTapPage,
            innerStart = innerStart,
            innerEnd = innerEnd,
            caption = page.caption,
            note = page.note,
        )
    }
}

@Composable
private fun SpreadHingeRow(
    hingeWidthDp: Dp,
    hingeBoundsPx: HingeBoundsPx?,
    left: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
    right: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    var containerWindowLeftPx by remember { mutableIntStateOf(0) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                containerWindowLeftPx = coordinates.boundsInWindow().left.roundToInt()
            },
    ) {
        val fallbackHingePx = with(density) {
            (if (hingeWidthDp > 0.dp) hingeWidthDp else FoldSpreadLayout.FALLBACK_HINGE_DP.dp).roundToPx()
        }
        val panes = FoldSpreadLayout.computePanes(
            totalWidthPx = constraints.maxWidth,
            containerWindowLeftPx = containerWindowLeftPx,
            hingeLeftWindowPx = hingeBoundsPx?.left,
            hingeRightWindowPx = hingeBoundsPx?.right,
            fallbackHingePx = fallbackHingePx,
        )
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(with(density) { panes.leftWidthPx.toDp() })
                    .fillMaxHeight(),
            ) {
                left()
            }
            SpineHingeGutter(width = with(density) { panes.hingeWidthPx.toDp() })
            Box(
                modifier = Modifier
                    .width(with(density) { panes.rightWidthPx.toDp() })
                    .fillMaxHeight(),
            ) {
                right()
            }
        }
    }
}

@Composable
private fun SpineHingeGutter(width: Dp) {
    Spacer(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.55f),
                        InkObsidian,
                        Color.Black.copy(alpha = 0.55f),
                    ),
                ),
            ),
    )
}

@Composable
private fun FirstPageContentsBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = GalleryCharcoal.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.55f)),
    ) {
        Text(
            text = "Contents",
            style = MaterialTheme.typography.labelMedium,
            color = BrassGold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/**
 * Applies a 3D book-flip / rolling animation between the unfolded face-down cover (slot 0)
 * and the open interior spread (slot 1), while keeping normal page swipes crisp.
 */
private fun Modifier.bookFlipTransform(
    pageIndex: Int,
    currentPage: Int,
    pageOffset: Float,
    isSpreadMode: Boolean,
    isRtl: Boolean,
    density: Float,
): Modifier {
    if (!isSpreadMode || (pageIndex > 1 && currentPage > 1)) return this

    val directionSign = if (isRtl) -1f else 1f

    return this.graphicsLayer {
        cameraDistance = 26f * density
        transformOrigin = TransformOrigin(0.5f, 0.5f)
        when {
            pageIndex == 0 && pageOffset >= 0f -> {
                val p = pageOffset.coerceIn(0f, 1f)
                rotationY = directionSign * p * -105f
                val lift = 1f - 0.08f * sin(p * PI).toFloat()
                scaleX = lift
                scaleY = lift
                alpha = (1f - p * 1.1f).coerceIn(0f, 1f)
            }
            pageIndex == 1 && pageOffset <= 0f -> {
                val p = (-pageOffset).coerceIn(0f, 1f)
                rotationY = directionSign * p * 85f
                val lift = 1f - 0.06f * sin(p * PI).toFloat()
                scaleX = lift
                scaleY = lift
                alpha = (1f - p * 0.9f).coerceIn(0f, 1f)
            }
        }
    }
}
