package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

enum class CloudStorageProvider(val key: String, val label: String) {
    AUTO("auto", "Auto (Recommended)"),
    CLOUDINARY("cloudinary", "Cloudinary"),
    BACKBLAZE_B2("backblaze_b2", "Backblaze B2");

    companion object {
        fun fromKey(raw: String?): CloudStorageProvider {
            val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.key == clean } ?: AUTO
        }
    }
}

data class CloudStorageConfig(
    val cloudinaryCloudName: String = "",
    val cloudinaryApiKey: String = "",
    val cloudinaryApiSecret: String = "",
    val cloudinaryUploadPreset: String = "",
    val backblazeKeyId: String = "",
    val backblazeApplicationKey: String = "",
    val backblazeBucket: String = "",
    val backblazeEndpoint: String = ""
) {
    val isCloudinarySignedReady: Boolean
        get() = cloudinaryCloudName.isNotBlank() &&
            cloudinaryApiKey.isNotBlank() &&
            cloudinaryApiSecret.isNotBlank()

    val isCloudinaryUnsignedReady: Boolean
        get() = cloudinaryCloudName.isNotBlank() &&
            cloudinaryUploadPreset.isNotBlank()

    val isCloudinaryConfigured: Boolean
        get() = isCloudinaryUnsignedReady || isCloudinarySignedReady

    val isBackblazeConfigured: Boolean
        get() = backblazeKeyId.isNotBlank() &&
            backblazeApplicationKey.isNotBlank() &&
            (backblazeBucket.isNotBlank() || backblazeEndpoint.isNotBlank())

    val hasAnyProvider: Boolean
        get() = isCloudinaryConfigured || isBackblazeConfigured

    fun cloudinaryAuthModeLabel(): String = when {
        isCloudinaryUnsignedReady -> "Unsigned preset"
        isCloudinarySignedReady -> "Signed API"
        else -> "Not configured"
    }

    fun resolveProvider(preferred: CloudStorageProvider = CloudStorageProvider.AUTO): CloudStorageProvider? =
        when (preferred) {
            CloudStorageProvider.CLOUDINARY -> if (isCloudinaryConfigured) CloudStorageProvider.CLOUDINARY else null
            CloudStorageProvider.BACKBLAZE_B2 -> if (isBackblazeConfigured) CloudStorageProvider.BACKBLAZE_B2 else null
            CloudStorageProvider.AUTO -> when {
                isCloudinaryConfigured -> CloudStorageProvider.CLOUDINARY
                isBackblazeConfigured -> CloudStorageProvider.BACKBLAZE_B2
                else -> null
            }
        }

    companion object {
        fun fromBuildConfig(): CloudStorageConfig = CloudStorageConfig(
            cloudinaryCloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim(),
            cloudinaryApiKey = BuildConfig.CLOUDINARY_API_KEY.trim(),
            cloudinaryApiSecret = BuildConfig.CLOUDINARY_API_SECRET.trim(),
            cloudinaryUploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim(),
            backblazeKeyId = BuildConfig.BACKBLAZE_B2_KEY_ID.trim(),
            backblazeApplicationKey = BuildConfig.BACKBLAZE_B2_APPLICATION_KEY.trim(),
            backblazeBucket = BuildConfig.BACKBLAZE_B2_BUCKET.trim(),
            backblazeEndpoint = BuildConfig.BACKBLAZE_B2_ENDPOINT.trim()
        )
    }
}

data class MediaUploadProgress(
    val stage: String,
    val progress: Float,
    val uploadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val compressionNote: String = ""
)

sealed interface CloudUploadOutcome {
    data class Uploaded(
        val secureUrl: String,
        val provider: CloudStorageProvider,
        val resourceType: String,
        val bytesUploaded: Long,
        val remoteId: String = "",
        val originalBytes: Long = bytesUploaded
    ) : CloudUploadOutcome

    data class AlreadyRemote(val url: String) : CloudUploadOutcome
    data class NotConfigured(val localUri: String, val message: String) : CloudUploadOutcome
    data class Failed(val message: String, val provider: CloudStorageProvider? = null) : CloudUploadOutcome
}

private const val MAX_UPLOAD_BYTES = 100L * 1024L * 1024L // 100 MB mobile upload safety cap
private const val STREAM_CHUNK_BYTES = 32 * 1024

fun isRemoteHttpUrl(raw: String): Boolean {
    val clean = raw.trim()
    return clean.startsWith("https://", ignoreCase = true) ||
        clean.startsWith("http://", ignoreCase = true)
}

fun isLocalMediaUri(raw: String): Boolean {
    val clean = raw.trim()
    return clean.startsWith("file://", ignoreCase = true) ||
        clean.startsWith("content://", ignoreCase = true)
}

fun sha1Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
}

fun computeCloudinarySignature(params: Map<String, String>, apiSecret: String): String {
    val toSign = params.entries
        .filter { it.value.isNotEmpty() }
        .sortedBy { it.key }
        .joinToString("&") { "${it.key}=${it.value}" } + apiSecret
    return sha1Hex(toSign.toByteArray(StandardCharsets.UTF_8))
}

fun buildCloudinaryUploadUrl(cloudName: String, resourceType: String): String {
    val safeType = when (resourceType.lowercase(Locale.US)) {
        "image" -> "image"
        "video" -> "video"
        "raw" -> "raw"
        else -> "auto"
    }
    return "https://api.cloudinary.com/v1_1/${cloudName.trim()}/$safeType/upload"
}

fun sanitizeStoragePath(folder: String, fileName: String): String {
    val cleanFolder = folder.trim()
        .replace("\\", "/")
        .split("/")
        .map { it.replace(Regex("[^a-zA-Z0-9_-]"), "") }
        .filter { it.isNotBlank() }
        .joinToString("/")
    val cleanFile = fileName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank {
        "media_${UUID.randomUUID()}"
    }
    return if (cleanFolder.isEmpty()) cleanFile else "$cleanFolder/$cleanFile"
}

fun encodeB2FileName(objectKey: String): String =
    objectKey.split("/").joinToString("/") { segment ->
        URLEncoder.encode(segment, StandardCharsets.UTF_8.name()).replace("+", "%20")
    }

fun buildBackblazePublicUrl(
    downloadUrl: String,
    bucketName: String,
    objectKey: String,
    customEndpoint: String = ""
): String {
    val encodedKey = encodeB2FileName(objectKey)
    val cleanEndpoint = customEndpoint.trim().trimEnd('/')
    if (cleanEndpoint.startsWith("https://", ignoreCase = true) ||
        cleanEndpoint.startsWith("http://", ignoreCase = true)
    ) {
        val isS3Endpoint = cleanEndpoint.contains(".backblazeb2.com", ignoreCase = true) &&
            cleanEndpoint.contains("s3.", ignoreCase = true)
        return if (isS3Endpoint && bucketName.isNotBlank()) {
            "$cleanEndpoint/${bucketName.trim()}/$encodedKey"
        } else {
            "$cleanEndpoint/$encodedKey"
        }
    }
    val base = downloadUrl.trim().trimEnd('/')
    return "$base/file/${bucketName.trim()}/$encodedKey"
}

fun inferMediaMimeAndExt(rawMime: String?, resourceType: String): Pair<String, String> {
    val mime = rawMime?.trim()?.lowercase(Locale.US).orEmpty()
    return when {
        mime.contains("png") -> "image/png" to "png"
        mime.contains("webp") -> "image/webp" to "webp"
        mime.contains("gif") -> "image/gif" to "gif"
        mime.contains("jpeg") || mime.contains("jpg") -> "image/jpeg" to "jpg"
        mime.contains("webm") && resourceType == "video" -> "video/webm" to "webm"
        mime.contains("quicktime") || mime.contains("mov") -> "video/quicktime" to "mov"
        mime.contains("mp4") -> "video/mp4" to "mp4"
        mime.contains("mpeg") || mime.contains("mp3") -> "audio/mpeg" to "mp3"
        mime.contains("wav") -> "audio/wav" to "wav"
        resourceType == "video" -> "video/mp4" to "mp4"
        resourceType == "music" || resourceType == "audio" -> "audio/mpeg" to "mp3"
        else -> "image/jpeg" to "jpg"
    }
}

object CloudMediaUploader {

    suspend fun uploadMediaUri(
        context: Context,
        sourceUriString: String,
        folder: String,
        resourceType: String,
        config: CloudStorageConfig = CloudStorageConfig.fromBuildConfig(),
        preferredProvider: CloudStorageProvider = CloudStorageProvider.AUTO,
        skipCompression: Boolean = false,
        onProgress: (Float) -> Unit = {},
        onDetailedProgress: (MediaUploadProgress) -> Unit = {}
    ): CloudUploadOutcome = withContext(Dispatchers.IO) {
        val clean = sourceUriString.trim()
        if (clean.isEmpty()) {
            return@withContext CloudUploadOutcome.AlreadyRemote("")
        }
        if (isRemoteHttpUrl(clean)) {
            return@withContext CloudUploadOutcome.AlreadyRemote(clean)
        }
        if (!isLocalMediaUri(clean)) {
            return@withContext CloudUploadOutcome.Failed("Unsupported media address.")
        }

        val provider = config.resolveProvider(preferredProvider)
            ?: return@withContext CloudUploadOutcome.NotConfigured(
                localUri = clean,
                message = when (preferredProvider) {
                    CloudStorageProvider.CLOUDINARY -> "Cloud storage is not configured."
                    CloudStorageProvider.BACKBLAZE_B2 -> "Cloud storage is not configured."
                    CloudStorageProvider.AUTO -> "Cloud storage is not configured."
                }
            )

        val uri = Uri.parse(clean)
        val rawMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val (rawMimeType, rawExt) = inferMediaMimeAndExt(rawMime, resourceType)
        val isImage = rawMimeType.startsWith("image/") || resourceType == "photo" || resourceType == "image"
        val isVideo = rawMimeType.startsWith("video/") || resourceType == "video"

        val callContext = currentCoroutineContext()
        var tempFile: File? = null
        var compressedTempFile: File? = null
        try {
            val sourceFile: File = if (clean.startsWith("file://", ignoreCase = true) && uri.path != null) {
                File(uri.path!!).also {
                    if (!it.exists() || !it.isFile) {
                        return@withContext CloudUploadOutcome.Failed("Selected file is no longer available on this device.", provider)
                    }
                }
            } else {
                val cacheDir = File(context.cacheDir, "upload_tmp").apply { mkdirs() }
                val dest = File(cacheDir, "up_${UUID.randomUUID()}.$rawExt")
                val input = context.contentResolver.openInputStream(uri)
                    ?: return@withContext CloudUploadOutcome.Failed("Could not open selected media file.", provider)
                input.use { src ->
                    dest.outputStream().use { out -> src.copyTo(out) }
                }
                tempFile = dest
                dest
            }

            callContext.ensureActive()

            val originalBytes = sourceFile.length()
            if (originalBytes <= 0L) {
                return@withContext CloudUploadOutcome.Failed("Selected file is empty.", provider)
            }

            var compressionNote = ""
            val compression: CompressionResult = if (!skipCompression && isImage) {
                onProgress(0.03f)
                onDetailedProgress(MediaUploadProgress("Compressing image", 0.03f, 0L, originalBytes))
                val maxEdge = if (folder.contains("group_icons")) 512 else 1440
                MediaCompressor.compressImageIfNeeded(
                    context = context,
                    sourceFile = sourceFile,
                    sourceMime = rawMimeType,
                    sourceExt = rawExt,
                    maxDimPx = maxEdge,
                    quality = 82
                )
            } else if (!skipCompression && isVideo) {
                onProgress(0.02f)
                onDetailedProgress(MediaUploadProgress("Compressing video", 0.02f, 0L, originalBytes))
                MediaCompressor.compressVideoIfNeeded(
                    context = context,
                    sourceFile = sourceFile,
                    sourceMime = rawMimeType,
                    sourceExt = rawExt,
                    targetHeightPx = 720,
                    onProgress = { cp ->
                        val scaled = (cp * 0.22f).coerceIn(0.02f, 0.22f)
                        onProgress(scaled)
                        onDetailedProgress(
                            MediaUploadProgress(
                                stage = "Compressing video",
                                progress = scaled,
                                uploadedBytes = (originalBytes * cp).toLong(),
                                totalBytes = originalBytes
                            )
                        )
                    }
                )
            } else {
                CompressionResult(
                    file = sourceFile,
                    isTemporaryFile = false,
                    originalBytes = originalBytes,
                    finalBytes = originalBytes,
                    mimeType = rawMimeType,
                    extension = rawExt,
                    wasCompressed = false
                )
            }

            callContext.ensureActive()
            if (compression.isTemporaryFile) compressedTempFile = compression.file
            if (compression.wasCompressed && compression.savingsPercent >= 5) {
                compressionNote = "Saved ${compression.savingsPercent}%"
            }

            val fileToUpload = compression.file
            val mimeType = compression.mimeType
            val ext = compression.extension
            val cloudinaryType = when {
                mimeType.startsWith("video/") || resourceType == "video" -> "video"
                mimeType.startsWith("audio/") || resourceType == "music" || resourceType == "audio" -> "video"
                mimeType.startsWith("image/") || resourceType == "photo" || resourceType == "image" -> "image"
                else -> "auto"
            }

            val totalBytes = fileToUpload.length()
            if (totalBytes <= 0L) {
                return@withContext CloudUploadOutcome.Failed("Selected file is empty.", provider)
            }
            if (totalBytes > MAX_UPLOAD_BYTES) {
                return@withContext CloudUploadOutcome.Failed(
                    "File exceeds the 100 MB mobile upload limit. Trim or compress it and try again.",
                    provider
                )
            }

            val uploadBaseProgress = if (!skipCompression && isVideo) 0.22f else 0.05f
            val mapProgress: (Float, Long, Long) -> Unit = { p, sent, total ->
                val combined = (uploadBaseProgress + p * (1f - uploadBaseProgress)).coerceIn(0f, 1f)
                onProgress(combined)
                onDetailedProgress(
                    MediaUploadProgress(
                        stage = "Uploading to ${provider.label}",
                        progress = combined,
                        uploadedBytes = sent,
                        totalBytes = total,
                        compressionNote = compressionNote
                    )
                )
            }

            val safeFileName = "nenowa_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext"
            val objectKey = sanitizeStoragePath(folder, safeFileName)
            val checkActive = { callContext.ensureActive() }

            val result = when (provider) {
                CloudStorageProvider.CLOUDINARY -> uploadToCloudinary(
                    file = fileToUpload,
                    fileName = safeFileName,
                    folder = sanitizeStoragePath(folder, "").trimEnd('/'),
                    mimeType = mimeType,
                    cloudinaryResourceType = cloudinaryType,
                    originalBytes = originalBytes,
                    config = config,
                    checkActive = checkActive,
                    onProgress = mapProgress
                )
                CloudStorageProvider.BACKBLAZE_B2 -> uploadToBackblazeB2(
                    file = fileToUpload,
                    objectKey = objectKey,
                    mimeType = mimeType,
                    resourceType = cloudinaryType,
                    originalBytes = originalBytes,
                    config = config,
                    checkActive = checkActive,
                    onProgress = mapProgress
                )
                CloudStorageProvider.AUTO -> CloudUploadOutcome.Failed("No cloud storage provider selected.")
            }

            // Automatic fallback in AUTO mode when primary fails and secondary is configured
            if (result is CloudUploadOutcome.Failed && preferredProvider == CloudStorageProvider.AUTO) {
                callContext.ensureActive()
                val fallback = if (provider == CloudStorageProvider.CLOUDINARY && config.isBackblazeConfigured) {
                    CloudStorageProvider.BACKBLAZE_B2
                } else if (provider == CloudStorageProvider.BACKBLAZE_B2 && config.isCloudinaryConfigured) {
                    CloudStorageProvider.CLOUDINARY
                } else null
                if (fallback != null) {
                    val fallbackProgress: (Float, Long, Long) -> Unit = { p, sent, total ->
                        onProgress(p)
                        onDetailedProgress(
                            MediaUploadProgress(
                                stage = "Uploading to ${fallback.label}",
                                progress = p,
                                uploadedBytes = sent,
                                totalBytes = total,
                                compressionNote = compressionNote
                            )
                        )
                    }
                    return@withContext when (fallback) {
                        CloudStorageProvider.CLOUDINARY -> uploadToCloudinary(
                            file = fileToUpload,
                            fileName = safeFileName,
                            folder = sanitizeStoragePath(folder, "").trimEnd('/'),
                            mimeType = mimeType,
                            cloudinaryResourceType = cloudinaryType,
                            originalBytes = originalBytes,
                            config = config,
                            checkActive = checkActive,
                            onProgress = fallbackProgress
                        )
                        CloudStorageProvider.BACKBLAZE_B2 -> uploadToBackblazeB2(
                            file = fileToUpload,
                            objectKey = objectKey,
                            mimeType = mimeType,
                            resourceType = cloudinaryType,
                            originalBytes = originalBytes,
                            config = config,
                            checkActive = checkActive,
                            onProgress = fallbackProgress
                        )
                        CloudStorageProvider.AUTO -> result
                    }
                }
            }

            result
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            CloudUploadOutcome.Failed(
                message = e.message?.takeIf { it.isNotBlank() } ?: "Cloud upload failed. Check your connection and try again.",
                provider = provider
            )
        } finally {
            compressedTempFile?.delete()
            tempFile?.delete()
        }
    }

    private fun uploadToCloudinary(
        file: File,
        fileName: String,
        folder: String,
        mimeType: String,
        cloudinaryResourceType: String,
        originalBytes: Long,
        config: CloudStorageConfig,
        checkActive: () -> Unit,
        onProgress: (Float, Long, Long) -> Unit
    ): CloudUploadOutcome {
        val boundary = "----NenowaBoundary${UUID.randomUUID().toString().replace("-", "")}"
        val endpoint = buildCloudinaryUploadUrl(config.cloudinaryCloudName, cloudinaryResourceType)
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            useCaches = false
            connectTimeout = 25_000
            readTimeout = 120_000
            setChunkedStreamingMode(STREAM_CHUNK_BYTES)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }

        val fields = linkedMapOf<String, String>()
        if (folder.isNotBlank()) fields["folder"] = folder

        if (config.isCloudinaryUnsignedReady) {
            fields["upload_preset"] = config.cloudinaryUploadPreset
        } else {
            val timestamp = (System.currentTimeMillis() / 1000L).toString()
            val signParams = linkedMapOf("timestamp" to timestamp)
            if (folder.isNotBlank()) signParams["folder"] = folder
            val signature = computeCloudinarySignature(signParams, config.cloudinaryApiSecret)
            fields["api_key"] = config.cloudinaryApiKey
            fields["timestamp"] = timestamp
            fields["signature"] = signature
        }

        return try {
            DataOutputStream(BufferedOutputStream(conn.outputStream, STREAM_CHUNK_BYTES)).use { out ->
                fields.forEach { (key, value) ->
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$key\"\r\n\r\n")
                    out.write(value.toByteArray(StandardCharsets.UTF_8))
                    out.writeBytes("\r\n")
                }

                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")

                val totalBytes = file.length().coerceAtLeast(1L)
                var uploaded = 0L
                val buffer = ByteArray(STREAM_CHUNK_BYTES)
                BufferedInputStream(FileInputStream(file), STREAM_CHUNK_BYTES).use { input ->
                    while (true) {
                        checkActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        uploaded += read
                        onProgress((uploaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.98f), uploaded, totalBytes)
                    }
                }
                checkActive()
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }

            val code = conn.responseCode
            val body = readResponseBody(conn, code)
            if (code in 200..299) {
                val json = JSONObject(body)
                val secureUrl = json.optString("secure_url").trim()
                    .ifBlank { json.optString("url").trim() }
                if (secureUrl.isBlank()) {
                    CloudUploadOutcome.Failed("Cloudinary did not return a media URL.", CloudStorageProvider.CLOUDINARY)
                } else {
                    val totalLen = file.length()
                    onProgress(1f, totalLen, totalLen)
                    CloudUploadOutcome.Uploaded(
                        secureUrl = secureUrl,
                        provider = CloudStorageProvider.CLOUDINARY,
                        resourceType = json.optString("resource_type", cloudinaryResourceType),
                        bytesUploaded = totalLen,
                        remoteId = json.optString("public_id"),
                        originalBytes = originalBytes
                    )
                }
            } else {
                val errMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                CloudUploadOutcome.Failed(
                    message = errMsg.ifBlank { "Cloudinary upload failed (HTTP $code)." },
                    provider = CloudStorageProvider.CLOUDINARY
                )
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun uploadToBackblazeB2(
        file: File,
        objectKey: String,
        mimeType: String,
        resourceType: String,
        originalBytes: Long,
        config: CloudStorageConfig,
        checkActive: () -> Unit,
        onProgress: (Float, Long, Long) -> Unit
    ): CloudUploadOutcome {
        // Step 1: Authorize account
        val basicAuth = Base64.encodeToString(
            "${config.backblazeKeyId}:${config.backblazeApplicationKey}".toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )
        val authConn = (URL("https://api.backblazeb2.com/b2api/v2/b2_authorize_account").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Basic $basicAuth")
        }
        val authJson = try {
            val code = authConn.responseCode
            val body = readResponseBody(authConn, code)
            if (code !in 200..299) {
                return CloudUploadOutcome.Failed(
                    message = parseB2Error(body, "Backblaze B2 auth failed (HTTP $code)."),
                    provider = CloudStorageProvider.BACKBLAZE_B2
                )
            }
            JSONObject(body)
        } finally {
            authConn.disconnect()
        }

        val apiUrl = authJson.getString("apiUrl").trimEnd('/')
        val accountAuthToken = authJson.getString("authorizationToken")
        val downloadUrl = authJson.optString("downloadUrl")
        val accountId = authJson.optString("accountId")
        val allowed = authJson.optJSONObject("allowed")
        var bucketId = allowed?.optString("bucketId").orEmpty()
        var bucketName = allowed?.optString("bucketName").orEmpty()
            .ifBlank { config.backblazeBucket }

        // Step 2: Lookup bucketId if key is not scoped to a single bucket
        if (bucketId.isBlank()) {
            if (accountId.isBlank()) {
                return CloudUploadOutcome.Failed("Backblaze B2 account ID missing.", CloudStorageProvider.BACKBLAZE_B2)
            }
            val listPayload = JSONObject().apply {
                put("accountId", accountId)
                if (bucketName.isNotBlank()) put("bucketName", bucketName)
            }.toString()
            val listResp = postJson("$apiUrl/b2api/v2/b2_list_buckets", accountAuthToken, listPayload)
            if (listResp.first !in 200..299) {
                return CloudUploadOutcome.Failed(
                    message = parseB2Error(listResp.second, "Failed to locate Backblaze B2 bucket."),
                    provider = CloudStorageProvider.BACKBLAZE_B2
                )
            }
            val buckets = JSONObject(listResp.second).optJSONArray("buckets")
            if (buckets == null || buckets.length() == 0) {
                return CloudUploadOutcome.Failed(
                    message = "Backblaze B2 bucket '${bucketName.ifBlank { "default" }}' not found.",
                    provider = CloudStorageProvider.BACKBLAZE_B2
                )
            }
            val match = (0 until buckets.length())
                .map { buckets.getJSONObject(it) }
                .firstOrNull { bucketName.isBlank() || it.optString("bucketName") == bucketName }
                ?: buckets.getJSONObject(0)
            bucketId = match.getString("bucketId")
            bucketName = match.optString("bucketName", bucketName)
        }

        // Step 3: Get upload URL & token
        val getUploadResp = postJson(
            url = "$apiUrl/b2api/v2/b2_get_upload_url",
            authToken = accountAuthToken,
            jsonBody = JSONObject().put("bucketId", bucketId).toString()
        )
        if (getUploadResp.first !in 200..299) {
            return CloudUploadOutcome.Failed(
                message = parseB2Error(getUploadResp.second, "Could not obtain Backblaze B2 upload URL."),
                provider = CloudStorageProvider.BACKBLAZE_B2
            )
        }
        val uploadJson = JSONObject(getUploadResp.second)
        val uploadUrl = uploadJson.getString("uploadUrl")
        val uploadToken = uploadJson.getString("authorizationToken")

        // Step 4: Compute SHA-1 in streaming pass (constant memory)
        val sha1 = computeFileSha1Hex(file)
        val totalBytes = file.length()
        val encodedName = encodeB2FileName(objectKey)

        // Step 5: Upload file bytes
        val uploadConn = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            useCaches = false
            connectTimeout = 25_000
            readTimeout = 180_000
            setFixedLengthStreamingMode(totalBytes)
            setRequestProperty("Authorization", uploadToken)
            setRequestProperty("X-Bz-File-Name", encodedName)
            setRequestProperty("Content-Type", mimeType)
            setRequestProperty("X-Bz-Content-Sha1", sha1)
        }

        return try {
            BufferedOutputStream(uploadConn.outputStream, STREAM_CHUNK_BYTES).use { out ->
                val buffer = ByteArray(STREAM_CHUNK_BYTES)
                var uploaded = 0L
                BufferedInputStream(FileInputStream(file), STREAM_CHUNK_BYTES).use { input ->
                    while (true) {
                        checkActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        uploaded += read
                        onProgress((uploaded.toFloat() / totalBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 0.98f), uploaded, totalBytes)
                    }
                }
                checkActive()
                out.flush()
            }
            val code = uploadConn.responseCode
            val body = readResponseBody(uploadConn, code)
            if (code in 200..299) {
                val resJson = JSONObject(body)
                val uploadedName = resJson.optString("fileName", objectKey)
                val publicUrl = buildBackblazePublicUrl(
                    downloadUrl = downloadUrl,
                    bucketName = bucketName,
                    objectKey = uploadedName,
                    customEndpoint = config.backblazeEndpoint
                )
                onProgress(1f, totalBytes, totalBytes)
                CloudUploadOutcome.Uploaded(
                    secureUrl = publicUrl,
                    provider = CloudStorageProvider.BACKBLAZE_B2,
                    resourceType = resourceType,
                    bytesUploaded = totalBytes,
                    remoteId = resJson.optString("fileId"),
                    originalBytes = originalBytes
                )
            } else {
                CloudUploadOutcome.Failed(
                    message = parseB2Error(body, "Backblaze B2 upload failed (HTTP $code)."),
                    provider = CloudStorageProvider.BACKBLAZE_B2
                )
            }
        } finally {
            uploadConn.disconnect()
        }
    }

    private fun postJson(url: String, authToken: String, jsonBody: String): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 25_000
            setRequestProperty("Authorization", authToken)
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        return try {
            conn.outputStream.use { it.write(jsonBody.toByteArray(StandardCharsets.UTF_8)) }
            val code = conn.responseCode
            code to readResponseBody(conn, code)
        } finally {
            conn.disconnect()
        }
    }

    private fun computeFileSha1Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        DigestInputStream(BufferedInputStream(FileInputStream(file), STREAM_CHUNK_BYTES), md).use { input ->
            val buf = ByteArray(STREAM_CHUNK_BYTES)
            while (input.read(buf) > 0) {
                // Consume stream to update digest
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun readResponseBody(conn: HttpURLConnection, statusCode: Int): String {
        val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    private fun parseB2Error(body: String, fallback: String): String =
        runCatching { JSONObject(body).optString("message").ifBlank { fallback } }.getOrDefault(fallback)
}
