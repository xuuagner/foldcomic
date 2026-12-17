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

data class FoldableDisplayState(
    val isUnfoldedSpreadMode: Boolean,
    val hingeWidthDp: Dp,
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
    val isExpandedWidth = screenWidthDp >= 580
    val isBookOrFlatUnfolded = verticalFold != null || isExpandedWidth

    val hingeWidthDp = if (verticalFold != null && verticalFold.bounds.width() > 0) {
        with(density) { verticalFold.bounds.width().toDp() }.coerceIn(8.dp, 36.dp)
    } else if (isBookOrFlatUnfolded) {
        14.dp
    } else {
        0.dp
    }

    return FoldableDisplayState(
        isUnfoldedSpreadMode = isBookOrFlatUnfolded,
        hingeWidthDp = hingeWidthDp,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
