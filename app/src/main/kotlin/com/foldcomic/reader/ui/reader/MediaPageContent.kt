package com.foldcomic.reader.ui.reader

import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.foldcomic.reader.model.PageMediaType
import com.foldcomic.reader.ui.components.PlayTriangleIcon
import com.foldcomic.reader.ui.theme.InkObsidian
import com.foldcomic.reader.ui.theme.PaperCream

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

@Composable
fun MediaPageView(
    uri: Uri,
    mediaType: PageMediaType,
    contentDescription: String,
    isActive: Boolean,
    autoplayVideo: Boolean,
    onTapPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(onTapPage) {
                detectTapGestures(onTap = { onTapPage() })
            },
        contentAlignment = Alignment.Center,
    ) {
        if (mediaType == PageMediaType.MP4) {
            ComicVideoPanel(
                uri = uri,
                isActive = isActive,
                autoplayVideo = autoplayVideo,
            )
        } else {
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
    }
}

@Composable
private fun ComicVideoPanel(
    uri: Uri,
    isActive: Boolean,
    autoplayVideo: Boolean,
) {
    val context = LocalContext.current
    var videoAspectRatio by remember(uri) { mutableFloatStateOf(0.72f) }
    var isPlaying by remember(uri) { mutableStateOf(false) }

    val exoPlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoAspectRatio = videoSize.width.toFloat() / videoSize.height.toFloat()
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isActive, autoplayVideo) {
        if (isActive) {
            exoPlayer.seekTo(0L)
            exoPlayer.playWhenReady = autoplayVideo
        } else {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    exoPlayer.setVideoTextureView(tv)
                }
            },
            update = { tv ->
                exoPlayer.setVideoTextureView(tv)
            },
            modifier = Modifier.aspectRatio(videoAspectRatio.coerceIn(0.4f, 2.2f)),
        )

        if (!isPlaying && !autoplayVideo) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(InkObsidian.copy(alpha = 0.72f))
                    .clickable {
                        if (exoPlayer.playbackState == Player.STATE_ENDED) {
                            exoPlayer.seekTo(0L)
                        }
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
