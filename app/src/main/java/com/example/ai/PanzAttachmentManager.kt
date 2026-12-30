package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

const val PANZ_MAX_ATTACHMENT_BYTES = 18L * 1024L * 1024L // Safe ceiling below 20MB inline media limit

sealed interface AttachmentReadResult {
    data class Success(val payload: PanzAttachmentPayload) : AttachmentReadResult
    data class Error(val message: String) : AttachmentReadResult
}

object PanzAttachmentManager {

    suspend fun readUri(context: Context, uri: Uri): AttachmentReadResult = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)?.lowercase().orEmpty().ifBlank { "application/octet-stream" }
            var displayName = "attachment"
            var reportedSize = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) reportedSize = cursor.getLong(sizeIdx)
                }
            }

            if (reportedSize > PANZ_MAX_ATTACHMENT_BYTES) {
                return@withContext AttachmentReadResult.Error(
                    "File is too large (${reportedSize / (1024 * 1024)} MB). Please choose a file under 18 MB."
                )
            }

            val lowerName = displayName.lowercase()
            val kind = when {
                mimeType.startsWith("image/") -> "image"
                mimeType == "application/pdf" || lowerName.endsWith(".pdf") -> "pdf"
                mimeType.startsWith("text/") || lowerName.endsWith(".txt") || lowerName.endsWith(".md") ||
                    lowerName.endsWith(".csv") || lowerName.endsWith(".json") -> "text"
                mimeType.startsWith("audio/") || lowerName.endsWith(".mp3") || lowerName.endsWith(".m4a") ||
                    lowerName.endsWith(".wav") -> "audio"
                mimeType.startsWith("video/") || lowerName.endsWith(".mp4") || lowerName.endsWith(".mov") -> "video"
                lowerName.endsWith(".doc") || lowerName.endsWith(".docx") -> {
                    return@withContext AttachmentReadResult.Error(
                        "Legacy .doc/.docx binary files are not supported directly yet. Please export to PDF or TXT and try again."
                    )
                }
                else -> {
                    return@withContext AttachmentReadResult.Error(
                        "Unsupported file format ($mimeType). Supported: images, PDF, TXT/MD/CSV/JSON, audio, and short MP4 video."
                    )
                }
            }

            val rawBytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > PANZ_MAX_ATTACHMENT_BYTES) {
                        return@withContext AttachmentReadResult.Error(
                            "File exceeds the 18 MB inline analysis limit."
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext AttachmentReadResult.Error("Couldn't read the selected file.")

            when (kind) {
                "text" -> {
                    val text = rawBytes.toString(Charsets.UTF_8).take(14_000)
                    AttachmentReadResult.Success(
                        PanzAttachmentPayload(
                            uriString = uri.toString(),
                            name = displayName,
                            mimeType = if (mimeType == "application/octet-stream") "text/plain" else mimeType,
                            kind = "text",
                            sizeBytes = rawBytes.size.toLong(),
                            textContent = text
                        )
                    )
                }
                "image" -> {
                    val compressed = compressImageBytes(rawBytes)
                    AttachmentReadResult.Success(
                        PanzAttachmentPayload(
                            uriString = uri.toString(),
                            name = displayName,
                            mimeType = "image/jpeg",
                            kind = "image",
                            sizeBytes = compressed.size.toLong(),
                            bytes = compressed
                        )
                    )
                }
                else -> {
                    AttachmentReadResult.Success(
                        PanzAttachmentPayload(
                            uriString = uri.toString(),
                            name = displayName,
                            mimeType = mimeType,
                            kind = kind,
                            sizeBytes = rawBytes.size.toLong(),
                            bytes = rawBytes
                        )
                    )
                }
            }
        } catch (e: Exception) {
            AttachmentReadResult.Error(e.localizedMessage ?: "Failed to attach file.")
        }
    }

    fun decodeBitmap(bytes: ByteArray?, maxDim: Int = 1280): Bitmap? {
        if (bytes == null || bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest / sample > maxDim * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        return scaleBitmap(bmp, maxDim)
    }

    private fun compressImageBytes(raw: ByteArray, maxDim: Int = 1440): ByteArray {
        val bmp = decodeBitmap(raw, maxDim) ?: return raw
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
        return out.toByteArray()
    }

    private fun scaleBitmap(bmp: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(bmp.width, bmp.height)
        if (longest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * ratio).toInt().coerceAtLeast(1),
            (bmp.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
