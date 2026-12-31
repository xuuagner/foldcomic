package com.foldcomic.reader.ui.reader

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.foldcomic.reader.model.PageMediaType
import com.foldcomic.reader.ui.components.PlayTriangleIcon
import com.foldcomic.reader.ui.theme.InkObsidian
import com.foldcomic.reader.ui.theme.PaperCream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ComicImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(context.applicationContext)
                .components {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(ImageDecoderDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .crossfade(false)
                .build()
                .also { instance = it }
        }
    }
}

/**
 * Shared page frame for stills, GIFs, MP4, and physics so media never jumps size.
 */
@Composable
fun ComicPageFrame(
    onTapPage: () -> Unit,
    modifier: Modifier = Modifier,
    innerStart: Dp = 0.dp,
    innerEnd: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(InkObsidian)
            .padding(start = innerStart, end = innerEnd)
            .pointerInput(onTapPage) {
                detectTapGestures(onTap = { onTapPage() })
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun MediaPageView(
    uri: Uri,
    mediaType: PageMediaType,
    contentDescription: String,
    isActive: Boolean,
    autoplayVideo: Boolean,
    onTapPage: () -> Unit,
    modifier: Modifier = Modifier,
    innerStart: Dp = 0.dp,
    innerEnd: Dp = 0.dp,
    caption: String = "",
    note: String = "",
) {
    val page = com.foldcomic.reader.model.ComicPage(
        pageNumber = 0,
        title = contentDescription,
        type = mediaType,
        caption = caption,
        note = note,
    )
    CaptionedPageLayout(
        page = page,
        onTapPage = onTapPage,
        modifier = modifier,
    ) {
    ComicPageFrame(
        onTapPage = onTapPage,
        innerStart = innerStart,
        innerEnd = innerEnd,
    ) {
        when (mediaType) {
            PageMediaType.MP4 -> ComicVideoPanel(
                uri = uri,
                isActive = isActive,
                autoplayVideo = autoplayVideo,
                onTapPage = onTapPage,
            )
            PageMediaType.GIF -> ComicGifPanel(
                uri = uri,
                contentDescription = contentDescription,
                isActive = isActive,
            )
            else -> ComicStillPanel(
                uri = uri,
                contentDescription = contentDescription,
            )
        }
    }
    }
}

@Composable
private fun ComicStillPanel(
    uri: Uri,
    contentDescription: String,
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { ComicImageLoader.get(context) }
    val request = remember(uri) {
        ImageRequest.Builder(context)
            .data(uri)
            .build()
    }
    AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun ComicGifPanel(
    uri: Uri,
    contentDescription: String,
    isActive: Boolean,
) {
    val context = LocalContext.current
    var firstFrame by remember(uri) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uri) {
        firstFrame = withContext(Dispatchers.IO) {
            MediaFirstFrame.loadStill(context, uri)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val still = firstFrame
        if (still != null) {
            Image(
                bitmap = still,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (isActive) {
            val imageLoader = remember(context) { ComicImageLoader.get(context) }
            val request = remember(uri) {
                ImageRequest.Builder(context)
                    .data(uri)
                    .build()
            }
            AsyncImage(
                model = request,
                imageLoader = imageLoader,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ComicVideoPanel(
    uri: Uri,
    isActive: Boolean,
    autoplayVideo: Boolean,
    onTapPage: () -> Unit,
) {
    val context = LocalContext.current
    var poster by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    var firstFrameRendered by remember(uri) { mutableStateOf(false) }
    var isPlaying by remember(uri) { mutableStateOf(false) }

    LaunchedEffect(uri) {
        poster = withContext(Dispatchers.IO) {
            MediaFirstFrame.loadVideoPoster(context, uri)
        }
    }

    val exoPlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            volume = 0f
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
            exoPlayer.release()
        }
    }

    LaunchedEffect(isActive, autoplayVideo) {
        if (isActive) {
            exoPlayer.volume = 0f
            exoPlayer.seekTo(0L)
            exoPlayer.playWhenReady = autoplayVideo
        } else {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(onTapPage) {
                detectTapGestures(onTap = { onTapPage() })
            },
        contentAlignment = Alignment.Center,
    ) {
        val still = poster
        if (still != null && (!firstFrameRendered || !isActive)) {
            Image(
                bitmap = still,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setKeepContentOnPlayerReset(true)
                    player = exoPlayer
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.alpha = if (firstFrameRendered && isActive) 1f else 0f
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isActive && !isPlaying && !autoplayVideo) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(InkObsidian.copy(alpha = 0.72f))
                    .clickable {
                        if (exoPlayer.playbackState == Player.STATE_ENDED) {
                            exoPlayer.seekTo(0L)
                        }
                        exoPlayer.volume = 0f
                        exoPlayer.playWhenReady = true
                        exoPlayer.play()
                    },
                contentAlignment = Alignment.Center,
            ) {
                PlayTriangleIcon(tint = PaperCream, size = 30.dp)
            }
        }
    }
}
