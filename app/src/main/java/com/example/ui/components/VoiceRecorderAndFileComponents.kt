package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.formatBytes
import com.example.data.formatDurationMillis
import com.example.data.formatDurationSeconds
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

data class PickedFileMeta(
    val localUri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val messageType: String
)

suspend fun copyPickedFileToInternal(
    context: Context,
    sourceUri: Uri
): Result<PickedFileMeta> = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val mime = resolver.getType(sourceUri).orEmpty().ifBlank { "application/octet-stream" }
        var name = "Attachment"
        var size = 0L
        resolver.query(sourceUri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !c.isNull(nameIdx)) name = c.getString(nameIdx)
                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
            }
        }
        val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifBlank { "file" }
        val dir = File(context.filesDir, "chat_files").apply { mkdirs() }
        val dest = File(dir, "${System.currentTimeMillis()}_$safeName")
        val input = resolver.openInputStream(sourceUri) ?: error("Unable to open selected file")
        input.use { stream ->
            dest.outputStream().use { out -> stream.copyTo(out) }
        }
        val finalSize = if (size > 0L) size else dest.length()
        val msgType = when {
            mime.startsWith("video/", ignoreCase = true) -> "video"
            mime.startsWith("image/", ignoreCase = true) -> "image"
            mime.startsWith("audio/", ignoreCase = true) -> "voice"
            else -> "file"
        }
        PickedFileMeta(
            localUri = Uri.fromFile(dest).toString(),
            displayName = name,
            mimeType = mime,
            sizeBytes = finalSize,
            messageType = msgType
        )
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(): Result<Unit> = runCatching {
        cancel()
        val dir = File(context.filesDir, "chat_voice").apply { mkdirs() }
        val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(64_000)
            setAudioSamplingRate(44_100)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        currentFile = file
        startedAtMs = System.currentTimeMillis()
    }

    fun stopAndBuild(): Result<Pair<File, Double>> = runCatching {
        val rec = recorder ?: error("No active recording")
        val file = currentFile ?: error("Missing recording file")
        val elapsedSec = ((System.currentTimeMillis() - startedAtMs).coerceAtLeast(500L)) / 1000.0
        recorder = null
        currentFile = null
        try {
            rec.stop()
        } finally {
            rec.release()
        }
        file to elapsedSec
    }

    fun cancel() {
        val rec = recorder
        val file = currentFile
        recorder = null
        currentFile = null
        if (rec != null) {
            try { rec.stop() } catch (_: Exception) {}
            try { rec.release() } catch (_: Exception) {}
        }
        if (file != null && file.exists()) {
            runCatching { file.delete() }
        }
    }
}

@Composable
fun VoiceRecordingBar(
    elapsedSeconds: Long,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    val extras = LocalNenowaColors.current
    Surface(
        color = extras.card,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("voice_record_cancel_button")
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Discard voice note", tint = NenowaRose)
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(NenowaRose)
            )
            Icon(Icons.Filled.Mic, contentDescription = null, tint = NenowaPinkHighlight, modifier = Modifier.size(18.dp))
            Text(
                text = "Recording ${formatDurationSeconds(elapsedSeconds)}",
                style = MaterialTheme.typography.titleSmall,
                color = extras.text,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onSend,
                shape = CircleShape,
                color = NenowaPinkHighlight,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_record_send_button")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send voice message", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun VoiceMessageBubbleContent(
    mediaUrl: String,
    mediaName: String,
    durationSeconds: Double,
    mine: Boolean
) {
    val extras = LocalNenowaColors.current
    val fg = if (mine) Color.White else extras.text
    val subFg = if (mine) Color.White.copy(alpha = 0.78f) else extras.dim
    var isPlaying by remember(mediaUrl) { mutableStateOf(false) }
    var progressMs by remember(mediaUrl) { mutableLongStateOf(0L) }
    var totalMs by remember(mediaUrl) { mutableLongStateOf((durationSeconds * 1000.0).toLong().coerceAtLeast(0L)) }
    var player by remember(mediaUrl) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(mediaUrl) {
        onDispose {
            try { player?.stop() } catch (_: Exception) {}
            try { player?.release() } catch (_: Exception) {}
            player = null
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying && player != null) {
            progressMs = runCatching { player?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
            delay(200L)
        }
    }

    val togglePlay: () -> Unit = {
        val current = player
        if (current != null && isPlaying) {
            runCatching { current.pause() }
            isPlaying = false
        } else if (current != null) {
            runCatching { current.start() }
            isPlaying = true
        } else if (mediaUrl.isNotBlank()) {
            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    setDataSource(mediaUrl)
                    setOnPreparedListener { ready ->
                        totalMs = ready.duration.toLong().coerceAtLeast(totalMs)
                        ready.start()
                        isPlaying = true
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        progressMs = 0L
                    }
                    setOnErrorListener { _, _, _ ->
                        isPlaying = false
                        true
                    }
                    prepareAsync()
                }
                player = mp
            }
        }
    }

    Row(
        modifier = Modifier
            .widthIn(min = 190.dp, max = 250.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            onClick = togglePlay,
            shape = CircleShape,
            color = if (mine) Color.White.copy(alpha = 0.22f) else NenowaPinkHighlight.copy(alpha = 0.16f),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("voice_bubble_play")
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause voice message" else "Play voice message",
                    tint = if (mine) Color.White else NenowaPinkHighlight,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val pct = if (totalMs > 0L) (progressMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { pct },
                color = if (mine) Color.White else NenowaPinkHighlight,
                trackColor = if (mine) Color.White.copy(alpha = 0.28f) else extras.line,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = mediaName.ifBlank { "Voice message" },
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatDurationMillis(if (isPlaying || progressMs > 0L) progressMs else totalMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = subFg
                )
            }
        }
    }
}

@Composable
fun FileMessageBubbleContent(
    mediaName: String,
    mediaSize: Long,
    mediaMime: String,
    isVideo: Boolean,
    mine: Boolean,
    onOpen: () -> Unit
) {
    val extras = LocalNenowaColors.current
    val fg = if (mine) Color.White else extras.text
    val subFg = if (mine) Color.White.copy(alpha = 0.78f) else extras.dim
    val icon = when {
        isVideo -> Icons.Filled.VideoFile
        mediaMime.startsWith("audio/", ignoreCase = true) -> Icons.Filled.AudioFile
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = if (mine) 0.2f else 0.08f),
        border = BorderStroke(1.dp, if (mine) Color.White.copy(alpha = 0.22f) else extras.line),
        modifier = Modifier
            .widthIn(min = 180.dp, max = 250.dp)
            .clickable { onOpen() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (mine) Color.White else NenowaPinkHighlight, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mediaName.ifBlank { if (isVideo) "Video file" else "Document" },
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (mediaSize > 0L) append(formatBytes(mediaSize))
                        if (mediaMime.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(mediaMime.substringAfter("/").uppercase().take(12))
                        }
                    }.ifBlank { if (isVideo) "VIDEO" else "FILE" },
                    style = MaterialTheme.typography.labelSmall,
                    color = subFg,
                    maxLines = 1
                )
            }
            Icon(Icons.Filled.OpenInNew, contentDescription = "Open attachment", tint = subFg, modifier = Modifier.size(16.dp))
        }
    }
}
