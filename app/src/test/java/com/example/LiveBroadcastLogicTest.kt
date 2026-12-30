package com.example

import com.example.data.LiveViewer
import com.example.data.filterActiveViewers
import com.example.data.formatStreamDuration
import com.example.data.formatViewerCount
import com.example.data.isValidLiveStreamUrl
import com.example.data.normalizeLiveCategory
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class LiveBroadcastLogicTest {

    @Test
    fun streamUrlValidationAllowsEmptyAndHttpsOnly() {
        assertTrue(isValidLiveStreamUrl(""))
        assertTrue(isValidLiveStreamUrl("   "))
        assertTrue(isValidLiveStreamUrl("https://cdn.example.com/live/show.m3u8"))
        assertFalse(isValidLiveStreamUrl("http://cdn.example.com/live/show.m3u8"))
        assertFalse(isValidLiveStreamUrl("rtmp://cdn.example.com/live/key"))
        assertFalse(isValidLiveStreamUrl("https://cdn.example.com/bad url.m3u8"))
    }

    @Test
    fun normalizeCategoryFallsBackToOther() {
        assertEquals("music", normalizeLiveCategory("MUSIC"))
        assertEquals("gaming", normalizeLiveCategory(" gaming "))
        assertEquals("other", normalizeLiveCategory("unknown_cat"))
    }

    @Test
    fun formatViewerCountFormatsThousandsAndMillions() {
        assertEquals("0", formatViewerCount(-3))
        assertEquals("42", formatViewerCount(42))
        assertEquals("1.2K", formatViewerCount(1240))
        assertEquals("2.5M", formatViewerCount(2_500_000))
    }

    @Test
    fun formatStreamDurationFormatsMinutesAndHours() {
        assertEquals("00:00", formatStreamDuration(-5))
        assertEquals("02:09", formatStreamDuration(129))
        assertEquals("1:05:03", formatStreamDuration(3903))
    }

    @Test
    fun filterActiveViewersExcludesStaleHeartbeats() {
        val now = 1_000_000L
        val active = LiveViewer(
            uid = "u1",
            displayName = "Active",
            lastPingAt = Timestamp(Date(now - 30_000L))
        )
        val stale = LiveViewer(
            uid = "u2",
            displayName = "Stale",
            lastPingAt = Timestamp(Date(now - 240_000L))
        )
        val result = filterActiveViewers(listOf(stale, active), nowMillis = now)
        assertEquals(listOf("u1"), result.map { it.uid })
    }
}
