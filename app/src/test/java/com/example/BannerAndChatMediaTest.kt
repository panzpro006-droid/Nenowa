package com.example

import com.example.data.DEFAULT_HERO_BANNER
import com.example.data.parseHeroBanner
import com.example.data.resolveConversationPhotoUrl
import com.example.data.resolveSenderPhotoUrl
import com.example.data.serializeHeroBanner
import com.example.ui.components.isDisplayableMediaUri
import com.example.ui.components.isLocalDeviceMediaUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BannerAndChatMediaTest {

    @Test
    fun heroBanner_roundTripsHttpsAndLocalFileUris() {
        val localConfig = DEFAULT_HERO_BANNER.copy(
            badge = "LIVE UPDATE",
            title = "Admin Banner",
            subtitle = "Custom uploaded hero image",
            imageUrl = "file:///data/user/0/com.aistudio.nenowa.kxmpzr/files/hero_banners/hero_123.jpg",
            enabled = true
        )
        val json = serializeHeroBanner(localConfig)
        val parsedLocal = parseHeroBanner(mapOf("hero_banner" to json))
        assertEquals(localConfig.imageUrl, parsedLocal.imageUrl)
        assertEquals("LIVE UPDATE", parsedLocal.badge)
        assertEquals("Admin Banner", parsedLocal.title)
        assertTrue(parsedLocal.enabled)

        val remoteConfig = localConfig.copy(imageUrl = "https://cdn.example.com/banner.jpg")
        val parsedRemote = parseHeroBanner(mapOf("hero_banner" to serializeHeroBanner(remoteConfig)))
        assertEquals("https://cdn.example.com/banner.jpg", parsedRemote.imageUrl)
    }

    @Test
    fun displayableAndLocalMediaUriChecks() {
        assertTrue(isDisplayableMediaUri("https://cdn.example.com/hero.png"))
        assertTrue(isDisplayableMediaUri("http://cdn.example.com/hero.png"))
        assertTrue(isDisplayableMediaUri("file:///data/user/0/app/files/hero.jpg"))
        assertTrue(isDisplayableMediaUri("content://media/picker/0/item/42"))
        assertFalse(isDisplayableMediaUri(""))
        assertFalse(isDisplayableMediaUri("javascript:alert(1)"))

        assertTrue(isLocalDeviceMediaUri("file:///data/files/group_icons/g1.jpg"))
        assertTrue(isLocalDeviceMediaUri("content://media/picker/1"))
        assertFalse(isLocalDeviceMediaUri("https://cdn.example.com/g1.jpg"))
        assertFalse(isLocalDeviceMediaUri(""))
    }

    @Test
    fun resolveConversationPhotoUrl_respectsGroupAndLiveDmPriority() {
        assertEquals(
            "https://cdn.example.com/group.jpg",
            resolveConversationPhotoUrl(
                conversationPhotoUrl = "https://cdn.example.com/group.jpg",
                isGroup = true,
                otherUserPhotoUrl = "https://cdn.example.com/user.jpg",
                metaPhotoUrl = "https://cdn.example.com/meta.jpg"
            )
        )
        assertEquals(
            "",
            resolveConversationPhotoUrl(
                conversationPhotoUrl = "   ",
                isGroup = true,
                otherUserPhotoUrl = "https://cdn.example.com/user.jpg",
                metaPhotoUrl = "https://cdn.example.com/meta.jpg"
            )
        )
        assertEquals(
            "https://cdn.example.com/live_user.jpg",
            resolveConversationPhotoUrl(
                conversationPhotoUrl = "https://cdn.example.com/conv.jpg",
                isGroup = false,
                otherUserPhotoUrl = "https://cdn.example.com/live_user.jpg",
                metaPhotoUrl = "https://cdn.example.com/stale_meta.jpg"
            )
        )
        assertEquals(
            "https://cdn.example.com/stale_meta.jpg",
            resolveConversationPhotoUrl(
                conversationPhotoUrl = "https://cdn.example.com/conv.jpg",
                isGroup = false,
                otherUserPhotoUrl = "",
                metaPhotoUrl = "https://cdn.example.com/stale_meta.jpg"
            )
        )
        assertEquals(
            "https://cdn.example.com/conv.jpg",
            resolveConversationPhotoUrl(
                conversationPhotoUrl = "https://cdn.example.com/conv.jpg",
                isGroup = false,
                otherUserPhotoUrl = null,
                metaPhotoUrl = ""
            )
        )
    }

    @Test
    fun resolveSenderPhotoUrl_prefersLiveProfilePhoto() {
        assertEquals(
            "https://cdn.example.com/new.jpg",
            resolveSenderPhotoUrl(
                liveUserPhotoUrl = "https://cdn.example.com/new.jpg",
                messageSenderPhotoUrl = "https://cdn.example.com/old.jpg"
            )
        )
        assertEquals(
            "https://cdn.example.com/old.jpg",
            resolveSenderPhotoUrl(
                liveUserPhotoUrl = "  ",
                messageSenderPhotoUrl = "https://cdn.example.com/old.jpg"
            )
        )
    }
}
