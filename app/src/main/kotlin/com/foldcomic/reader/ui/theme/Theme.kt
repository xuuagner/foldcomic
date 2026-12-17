package com.foldcomic.reader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ReaderColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = InkObsidian,
    secondary = EditorialCrimson,
    onSecondary = PaperCream,
    background = InkObsidian,
    onBackground = PaperCream,
    surface = GalleryCharcoal,
    onSurface = PaperCream,
    surfaceVariant = CardstockSurface,
    onSurfaceVariant = PaperMuted,
    outline = HairlineBorder,
)

@Composable
fun FoldComicTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ReaderColorScheme,
        typography = Typography,
        content = content,
    )
}
