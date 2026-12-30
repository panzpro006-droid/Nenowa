package com.example

import com.example.ui.components.isDisplayableMediaUri
import com.example.ui.components.isPlayableAudioUrl
import com.example.ui.components.shouldShowReadMoreFallback
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostMediaLogicTest {

    @Test
    fun displayableMediaUriAcceptsHttpContentAndFileSchemes() {
        assertTrue(isDisplayableMediaUri("https://cdn.example.com/photo.jpg"))
        assertTrue(isDisplayableMediaUri("http://cdn.example.com/video.mp4"))
        assertTrue(isDisplayableMediaUri("content://media/picker/0/image/1"))
        assertTrue(isDisplayableMediaUri("file:///data/user/0/app/files/post_media/a.mp4"))
        assertFalse(isDisplayableMediaUri(""))
        assertFalse(isDisplayableMediaUri("   "))
        assertFalse(isDisplayableMediaUri("not-a-uri"))
    }

    @Test
    fun playableAudioUrlRequiresHttpOrHttps() {
        assertTrue(isPlayableAudioUrl("https://audio.example.com/track.m4a"))
        assertTrue(isPlayableAudioUrl("http://audio.example.com/track.mp3"))
        assertFalse(isPlayableAudioUrl("file:///tmp/track.mp3"))
        assertFalse(isPlayableAudioUrl(""))
    }

    @Test
    fun readMoreFallbackDetectsLongOrMultilineDescriptions() {
        assertFalse(shouldShowReadMoreFallback("Short post caption"))
        assertTrue(shouldShowReadMoreFallback("Line 1\nLine 2\nLine 3"))
        assertTrue(shouldShowReadMoreFallback("A".repeat(120)))
    }
}
