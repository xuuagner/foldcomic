package com.foldcomic.reader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo

data class HingeBoundsPx(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
}

data class FoldableDisplayState(
    val isUnfoldedSpreadMode: Boolean,
    val hingeWidthDp: Dp,
    val hingeBoundsPx: HingeBoundsPx? = null,
    val isHalfOpened: Boolean = false,
)

@Composable
fun rememberFoldableDisplayState(): FoldableDisplayState {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    var layoutInfo by remember { mutableStateOf<WindowLayoutInfo?>(null) }

    LaunchedEffect(activity) {
        if (activity != null) {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { info -> layoutInfo = info }
        }
    }

    val verticalFold = layoutInfo?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull { it.orientation == FoldingFeature.Orientation.VERTICAL }

    val screenWidthDp = configuration.screenWidthDp
    // Galaxy Z Fold 7 cover screen is ~344-412dp wide; inner screen is ~700-840dp wide.
    // S23 Ultra stays in the same single-page cover-width band.
    val isExpandedWidth = screenWidthDp >= 580
    val isBookOrFlatUnfolded = verticalFold != null || isExpandedWidth

    val hingeBoundsPx = verticalFold?.bounds?.let { bounds ->
        HingeBoundsPx(
            left = bounds.left,
            top = bounds.top,
            right = bounds.right,
            bottom = bounds.bottom,
        )
    }

    val hingeWidthDp = when {
        hingeBoundsPx != null && hingeBoundsPx.width > 0 -> {
            with(density) { hingeBoundsPx.width.toDp() }
                .coerceIn(FoldSpreadLayout.MIN_HINGE_DP.dp, FoldSpreadLayout.MAX_HINGE_DP.dp)
        }
        isBookOrFlatUnfolded -> FoldSpreadLayout.FALLBACK_HINGE_DP.dp
        else -> 0.dp
    }

    return FoldableDisplayState(
        isUnfoldedSpreadMode = isBookOrFlatUnfolded,
        hingeWidthDp = hingeWidthDp,
        hingeBoundsPx = hingeBoundsPx,
        isHalfOpened = verticalFold?.state == FoldingFeature.State.HALF_OPENED,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
