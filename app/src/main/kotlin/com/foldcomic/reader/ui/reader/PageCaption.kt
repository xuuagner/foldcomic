package com.foldcomic.reader.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldcomic.reader.model.ComicPage

val CaptionPanelBackground = Color(0xFF111318)
val CaptionPanelText = Color(0xFFE8E2D6)
val CaptionPanelNote = Color(0xFFC9C0B0)
val CaptionPanelRule = Color(0xFFE8E2D6).copy(alpha = 0.28f)

@Composable
fun CaptionedPageLayout(
    page: ComicPage,
    onTapPage: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!page.hasCaptionBlock) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
        }
        return
    }

    val maxCaptionHeight = (LocalConfiguration.current.screenHeightDp * 0.34f).dp
    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            content()
        }
        PageCaptionPanel(
            caption = page.caption,
            note = page.note,
            onTapPage = onTapPage,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxCaptionHeight),
        )
    }
}

@Composable
fun PageCaptionPanel(
    caption: String,
    note: String,
    onTapPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(CaptionPanelBackground)
            .clickable(onClick = onTapPage),
    ) {
        HorizontalDivider(color = CaptionPanelRule, thickness = 1.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    color = CaptionPanelText,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Normal,
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (note.isNotBlank()) {
                Text(
                    text = note,
                    color = CaptionPanelNote,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
