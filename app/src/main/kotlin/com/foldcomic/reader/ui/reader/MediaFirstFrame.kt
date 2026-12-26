package com.foldcomic.reader.ui.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

internal object MediaFirstFrame {
    fun loadStill(context: Context, uri: Uri): ImageBitmap? {
        return runCatching {
            decodeBitmap(context, uri)?.asImageBitmap()
        }.getOrNull()
    }

    fun loadVideoPoster(context: Context, uri: Uri): ImageBitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            setRetrieverSource(context, retriever, uri)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            frame?.asImageBitmap()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = imageDecoderSource(context, uri) ?: return decodeWithBitmapFactory(context, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        }
        return decodeWithBitmapFactory(context, uri)
    }

    private fun imageDecoderSource(context: Context, uri: Uri): ImageDecoder.Source? {
        val assetPath = uri.bundledAssetPath()
        if (assetPath != null) {
            return ImageDecoder.createSource(context.assets, assetPath)
        }
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            return ImageDecoder.createSource(File(path))
        }
        return ImageDecoder.createSource(context.contentResolver, uri)
    }

    private fun decodeWithBitmapFactory(context: Context, uri: Uri): Bitmap? {
        val assetPath = uri.bundledAssetPath()
        if (assetPath != null) {
            context.assets.open(assetPath).use { return BitmapFactory.decodeStream(it) }
        }
        if (uri.scheme == "file") {
            return BitmapFactory.decodeFile(uri.path)
        }
        context.contentResolver.openInputStream(uri)?.use { return BitmapFactory.decodeStream(it) }
        return null
    }

    private fun setRetrieverSource(context: Context, retriever: MediaMetadataRetriever, uri: Uri) {
        val assetPath = uri.bundledAssetPath()
        if (assetPath != null) {
            context.assets.openFd(assetPath).use { fd ->
                retriever.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            return
        }
        if (uri.scheme == "file") {
            retriever.setDataSource(uri.path)
            return
        }
        retriever.setDataSource(context, uri)
    }
}

internal fun Uri.bundledAssetPath(): String? {
    val path = path ?: return null
    if (scheme == "file" && path.startsWith("/android_asset/")) {
        return path.removePrefix("/android_asset/")
    }
    return null
}
