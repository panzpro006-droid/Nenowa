package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class OnlineSound(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val previewUrl: String,
    val artworkUrl: String = "",
    val durationMs: Long = 30_000L,
    val genre: String = ""
) {
    val displayTitle: String
        get() = if (artist.isNotBlank()) "$title — $artist" else title

    val formattedDuration: String
        get() {
            val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
            val mins = totalSeconds / 60L
            val secs = totalSeconds % 60L
            return String.format(Locale.US, "%d:%02d", mins, secs)
        }
}

val SOUND_CATEGORIES = listOf(
    "Trending" to "afrobeats hits 2025",
    "Afrobeats" to "afrobeats",
    "Amapiano" to "amapiano",
    "Hip-Hop" to "hip hop viral",
    "Pop" to "pop hits",
    "Lo-Fi" to "lofi chill beats",
    "Dance" to "dance electronic"
)

class SoundRepository {

    suspend fun searchSounds(query: String, limit: Int = 25): Result<List<OnlineSound>> =
        withContext(Dispatchers.IO) {
            try {
                val cleanQuery = query.trim().ifBlank { "afrobeats hits" }
                val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
                val endpoint =
                    "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=${limit.coerceIn(5, 40)}"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "NENOWA-Android/1.0")
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        return@withContext Result.failure(
                            IllegalStateException("Sound service returned HTTP $code")
                        )
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val results = json.optJSONArray("results")
                    val list = mutableListOf<OnlineSound>()
                    if (results != null) {
                        for (i in 0 until results.length()) {
                            val item = results.optJSONObject(i) ?: continue
                            val previewUrl = item.optString("previewUrl", "").trim()
                            if (!previewUrl.startsWith("https://")) continue
                            val trackId = item.optLong("trackId", 0L)
                            val title = item.optString("trackName", "").trim()
                            if (title.isBlank()) continue
                            val artist = item.optString("artistName", "").trim()
                            val album = item.optString("collectionName", "").trim()
                            val artRaw = item.optString("artworkUrl100", "").trim()
                            val artworkUrl = if (artRaw.startsWith("https://")) {
                                artRaw.replace("100x100bb", "200x200bb")
                            } else {
                                ""
                            }
                            val durationMs = item.optLong("trackTimeMillis", 30_000L)
                            val genre = item.optString("primaryGenreName", "").trim()
                            list += OnlineSound(
                                id = if (trackId > 0L) "itunes_$trackId" else "sound_$i",
                                title = title.take(90),
                                artist = artist.take(60),
                                album = album.take(90),
                                previewUrl = previewUrl.take(600),
                                artworkUrl = artworkUrl.take(500),
                                durationMs = if (durationMs > 0L) durationMs else 30_000L,
                                genre = genre.take(40)
                            )
                        }
                    }
                    Result.success(list)
                } finally {
                    conn.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
