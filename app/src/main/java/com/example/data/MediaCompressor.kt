package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressionResult(
    val file: File,
    val isTemporaryFile: Boolean,
    val originalBytes: Long,
    val finalBytes: Long,
    val mimeType: String,
    val extension: String,
    val wasCompressed: Boolean
) {
    val savingsPercent: Int
        get() = computeSavingsPercent(originalBytes, finalBytes)
}

fun computeSampleSize(width: Int, height: Int, maxDimPx: Int): Int {
    if (width <= 0 || height <= 0 || maxDimPx <= 0) return 1
    var inSampleSize = 1
    val largest = max(width, height)
    while (largest / (inSampleSize * 2) >= maxDimPx) {
        inSampleSize *= 2
    }
    return inSampleSize
}

fun computeSavingsPercent(originalBytes: Long, finalBytes: Long): Int {
    if (originalBytes <= 0L || finalBytes >= originalBytes) return 0
    return (((originalBytes - finalBytes).toDouble() / originalBytes.toDouble()) * 100.0)
        .roundToInt()
        .coerceIn(0, 99)
}

fun shouldResizeDimensions(width: Int, height: Int, maxDimPx: Int): Boolean {
    return width > maxDimPx || height > maxDimPx
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

object MediaCompressor {

    /**
     * Compresses raster images (JPEG/PNG/WebP) with EXIF rotation correction
     * and max-dimension downscaling. Skips GIFs and files that are already smaller.
     */
    suspend fun compressImageIfNeeded(
        context: Context,
        sourceFile: File,
        sourceMime: String,
        sourceExt: String,
        maxDimPx: Int = 1440,
        quality: Int = 82
    ): CompressionResult = withContext(Dispatchers.IO) {
        val originalBytes = sourceFile.length()
        val mime = sourceMime.lowercase(Locale.US)
        if (mime.contains("gif") || originalBytes <= 90L * 1024L) {
            return@withContext CompressionResult(
                file = sourceFile,
                isTemporaryFile = false,
                originalBytes = originalBytes,
                finalBytes = originalBytes,
                mimeType = sourceMime,
                extension = sourceExt,
                wasCompressed = false
            )
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return@withContext CompressionResult(
                file = sourceFile,
                isTemporaryFile = false,
                originalBytes = originalBytes,
                finalBytes = originalBytes,
                mimeType = sourceMime,
                extension = sourceExt,
                wasCompressed = false
            )
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap: Bitmap? = null
        var rotated: Bitmap? = null
        var scaled: Bitmap? = null
        var tempOut: File? = null
        try {
            bitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
                ?: return@withContext CompressionResult(
                    file = sourceFile,
                    isTemporaryFile = false,
                    originalBytes = originalBytes,
                    finalBytes = originalBytes,
                    mimeType = sourceMime,
                    extension = sourceExt,
                    wasCompressed = false
                )

            val rotationDegrees = readExifRotationDegrees(sourceFile.absolutePath)
            val working = if (rotationDegrees != 0f) {
                val m = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true).also {
                    rotated = it
                }
            } else {
                bitmap
            }

            val finalBitmap = if (shouldResizeDimensions(working.width, working.height, maxDimPx)) {
                val scale = maxDimPx.toFloat() / max(working.width, working.height).toFloat()
                val targetW = (working.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (working.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(working, targetW, targetH, true).also {
                    scaled = it
                }
            } else {
                working
            }

            val keepPng = mime.contains("png") && finalBitmap.hasAlpha()
            val outExt = if (keepPng) "png" else "jpg"
            val outMime = if (keepPng) "image/png" else "image/jpeg"
            val format = if (keepPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG

            val cacheDir = File(context.cacheDir, "compressed_tmp").apply { mkdirs() }
            val dest = File(cacheDir, "img_${UUID.randomUUID()}.$outExt")
            tempOut = dest
            FileOutputStream(dest).use { out ->
                finalBitmap.compress(format, if (keepPng) 100 else quality.coerceIn(55, 95), out)
            }

            val outBytes = dest.length()
            if (outBytes in 1L until originalBytes) {
                CompressionResult(
                    file = dest,
                    isTemporaryFile = true,
                    originalBytes = originalBytes,
                    finalBytes = outBytes,
                    mimeType = outMime,
                    extension = outExt,
                    wasCompressed = true
                )
            } else {
                dest.delete()
                CompressionResult(
                    file = sourceFile,
                    isTemporaryFile = false,
                    originalBytes = originalBytes,
                    finalBytes = originalBytes,
                    mimeType = sourceMime,
                    extension = sourceExt,
                    wasCompressed = false
                )
            }
        } catch (_: OutOfMemoryError) {
            tempOut?.delete()
            CompressionResult(
                file = sourceFile,
                isTemporaryFile = false,
                originalBytes = originalBytes,
                finalBytes = originalBytes,
                mimeType = sourceMime,
                extension = sourceExt,
                wasCompressed = false
            )
        } catch (_: Exception) {
            tempOut?.delete()
            CompressionResult(
                file = sourceFile,
                isTemporaryFile = false,
                originalBytes = originalBytes,
                finalBytes = originalBytes,
                mimeType = sourceMime,
                extension = sourceExt,
                wasCompressed = false
            )
        } finally {
            if (scaled != null && scaled !== bitmap && scaled !== rotated) scaled?.recycle()
            if (rotated != null && rotated !== bitmap) rotated?.recycle()
            bitmap?.recycle()
        }
    }

    /**
     * Compresses large videos to H.264/AAC MP4 (capped at 720p) using Media3 Transformer.
     * Gracefully falls back to the original file if transcoding fails or doesn't save space.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    suspend fun compressVideoIfNeeded(
        context: Context,
        sourceFile: File,
        sourceMime: String,
        sourceExt: String,
        targetHeightPx: Int = 720,
        onProgress: (Float) -> Unit = {}
    ): CompressionResult {
        val originalBytes = sourceFile.length()
        if (originalBytes <= 2L * 1024L * 1024L) {
            return CompressionResult(
                file = sourceFile,
                isTemporaryFile = false,
                originalBytes = originalBytes,
                finalBytes = originalBytes,
                mimeType = sourceMime,
                extension = sourceExt,
                wasCompressed = false
            )
        }

        val videoHeight = withContext(Dispatchers.IO) { readVideoHeight(sourceFile) }
        val shouldScale = videoHeight > targetHeightPx

        val cacheDir = File(context.cacheDir, "compressed_tmp").apply { mkdirs() }
        val outputFile = File(cacheDir, "vid_${UUID.randomUUID()}.mp4")

        val transcodeSucceeded = withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val handler = Handler(Looper.getMainLooper())
                var progressRunnable: Runnable? = null
                var finished = false

                val transformer = try {
                    Transformer.Builder(context.applicationContext)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (finished) return
                                finished = true
                                progressRunnable?.let { handler.removeCallbacks(it) }
                                onProgress(1f)
                                if (cont.isActive) cont.resume(true)
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (finished) return
                                finished = true
                                progressRunnable?.let { handler.removeCallbacks(it) }
                                if (cont.isActive) cont.resume(false)
                            }
                        })
                        .build()
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(false)
                    return@suspendCancellableCoroutine
                }

                val mediaItem = MediaItem.fromUri(Uri.fromFile(sourceFile))
                val editedItem = EditedMediaItem.Builder(mediaItem).apply {
                    if (shouldScale) {
                        setEffects(
                            Effects(
                                emptyList(),
                                listOf(Presentation.createForHeight(targetHeightPx))
                            )
                        )
                    }
                }.build()

                val holder = ProgressHolder()
                progressRunnable = object : Runnable {
                    override fun run() {
                        if (finished || !cont.isActive) return
                        runCatching {
                            val state = transformer.getProgress(holder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                            }
                        }
                        handler.postDelayed(this, 220L)
                    }
                }

                cont.invokeOnCancellation {
                    finished = true
                    handler.post {
                        progressRunnable?.let { handler.removeCallbacks(it) }
                        runCatching { transformer.cancel() }
                        runCatching { outputFile.delete() }
                    }
                }

                try {
                    transformer.start(editedItem, outputFile.absolutePath)
                    handler.post(progressRunnable!!)
                } catch (_: Exception) {
                    finished = true
                    progressRunnable?.let { handler.removeCallbacks(it) }
                    if (cont.isActive) cont.resume(false)
                }
            }
        }

        val finalBytes = outputFile.length()
        return if (transcodeSucceeded && finalBytes in 1L until originalBytes) {
            CompressionResult(
                file = outputFile,
                isTemporaryFile = true,
                originalBytes = originalBytes,
                finalBytes = finalBytes,
                mimeType = "video/mp4",
                extension = "mp4",
                wasCompressed = true
            )
        } else {
            runCatching { outputFile.delete() }
            CompressionResult(
                file = sourceFile,
                isTemporaryFile = false,
                originalBytes = originalBytes,
                finalBytes = originalBytes,
                mimeType = sourceMime,
                extension = sourceExt,
                wasCompressed = false
            )
        }
    }

    private fun readExifRotationDegrees(path: String): Float = runCatching {
        when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)

    private fun readVideoHeight(file: File): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        } catch (_: Exception) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }
}
