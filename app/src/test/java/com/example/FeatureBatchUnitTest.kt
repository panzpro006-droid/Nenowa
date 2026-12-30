package com.example

import com.example.auth.friendlyGoogleAuthErrorCode
import com.example.auth.isProfileComplete
import com.example.auth.isValidOtpCode
import com.example.auth.normalizeE164Phone
import com.example.auth.suggestUsername
import com.example.data.ADMIN_ASSIGNABLE_ROLES
import com.example.data.ChatMessage
import com.example.data.DRAWER_PRIMARY_ROUTES
import com.example.data.PUBLIC_NAV_ROUTES
import com.example.data.STORY_TTL_MS
import com.example.data.canViewStory
import com.example.data.computeSampleSize
import com.example.data.computeSavingsPercent
import com.example.data.computeStoryRemainingMs
import com.example.data.extractMentions
import com.example.data.formatBytes
import com.example.data.formatCompactCount
import com.example.data.formatDurationMillis
import com.example.data.formatDurationSeconds
import com.example.data.formatPriceWithUnit
import com.example.data.formatStoryBadge
import com.example.data.formatStoryCountdown
import com.example.data.MOBIPAY_MAX_AMOUNT_UGX
import com.example.data.MOBIPAY_MIN_AMOUNT_UGX
import com.example.data.MobiPayConfig
import com.example.data.TestCallbackStatus
import com.example.data.buildMobiPayTestReference
import com.example.data.buildSimulatedCallbackPayload
import com.example.data.detectUgandanCarrier
import com.example.data.isDisplayableRoleBadgePublicly
import com.example.data.isValidMobiPayBaseUrl
import com.example.data.maskApiKeyPresence
import com.example.data.missingFields
import com.example.data.normalizeStoryPrivacy
import com.example.data.normalizeUgandaMomoPhone
import com.example.data.roleDisplayLabel
import com.example.data.shouldResizeDimensions
import com.example.data.validateMobiPayAmount
import com.example.ui.components.POST_AUDIENCE_OPTIONS
import com.example.ui.components.appendHashtagToText
import com.example.ui.screens.extractUrlsFromMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureBatchUnitTest {

    @Test
    fun computeSampleSize_scalesPowersOfTwoSafely() {
        assertEquals(1, computeSampleSize(0, 0, 1440))
        assertEquals(1, computeSampleSize(1200, 900, 1440))
        assertEquals(1, computeSampleSize(2000, 1500, 1440))
        assertEquals(2, computeSampleSize(3200, 2400, 1440))
        assertEquals(4, computeSampleSize(6000, 4000, 1440))
    }

    @Test
    fun computeSavingsPercent_handlesEdgeCasesAndRounding() {
        assertEquals(0, computeSavingsPercent(0L, 0L))
        assertEquals(0, computeSavingsPercent(1000L, 1200L))
        assertEquals(0, computeSavingsPercent(1000L, 1000L))
        assertEquals(50, computeSavingsPercent(2000L, 1000L))
        assertEquals(99, computeSavingsPercent(10000L, 1L))
    }

    @Test
    fun shouldResizeDimensions_checksEitherAxis() {
        assertFalse(shouldResizeDimensions(1440, 1080, 1440))
        assertTrue(shouldResizeDimensions(1441, 1080, 1440))
        assertTrue(shouldResizeDimensions(1080, 1920, 1440))
    }

    @Test
    fun formatBytes_formatsReadableUnits() {
        assertEquals("0 B", formatBytes(0L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("2 KB", formatBytes(2048L))
        assertEquals("1.5 MB", formatBytes(1536L * 1024L))
    }

    @Test
    fun storyCountdown_computesRemainingAndFormats() {
        val now = 1_700_000_000_000L
        assertEquals(3_600_000L, computeStoryRemainingMs(now + 3_600_000L, now, now))
        assertEquals(STORY_TTL_MS - 60_000L, computeStoryRemainingMs(null, now - 60_000L, now))
        assertEquals(0L, computeStoryRemainingMs(now - 5_000L, now - STORY_TTL_MS, now))

        assertEquals("Expired", formatStoryCountdown(0L))
        assertEquals("2h 05m 09s left", formatStoryCountdown((2 * 3600 + 5 * 60 + 9) * 1000L))
        assertEquals("4m 30s left", formatStoryCountdown((4 * 60 + 30) * 1000L))
        assertEquals("15s left", formatStoryCountdown(15_000L))

        assertEquals("Expired", formatStoryBadge(0L))
        assertEquals("3h", formatStoryBadge(3 * 3600_000L + 10_000L))
        assertEquals("12m", formatStoryBadge(12 * 60_000L))
        assertEquals("<1m", formatStoryBadge(25_000L))
    }

    @Test
    fun phoneAuthHelpers_normalizeE164AndValidateOtp() {
        assertEquals("+256771234567", normalizeE164Phone("+256", "0771 234 567"))
        assertEquals("+256771234567", normalizeE164Phone("256", "771234567"))
        assertEquals("+14155550199", normalizeE164Phone("+256", "+1 (415) 555-0199"))
        assertNull(normalizeE164Phone("+256", "123"))

        assertTrue(isValidOtpCode("123456"))
        assertTrue(isValidOtpCode(" 004921 "))
        assertFalse(isValidOtpCode("12345"))
        assertFalse(isValidOtpCode("12345a"))
    }

    @Test
    fun extractUrlsFromMessages_filtersUnsafeDeletedAndViewOnce() {
        val messages = listOf(
            ChatMessage(id = "1", text = "Check https://nenowa.app/live."),
            ChatMessage(id = "2", text = "Unsafe javascript:alert(1)"),
            ChatMessage(id = "3", text = "Deleted https://example.com/gone", deleted = true),
            ChatMessage(id = "4", text = "Secret https://example.com/once", viewOnce = true),
            ChatMessage(
                id = "5",
                text = "Preview",
                linkPreview = mapOf("url" to "https://example.org/docs")
            )
        )
        val extracted = extractUrlsFromMessages(messages)
        assertEquals(2, extracted.size)
        assertEquals("https://example.org/docs", extracted[0].second)
        assertEquals("https://nenowa.app/live", extracted[1].second)
    }

    @Test
    fun extractMentions_normalizesDeduplicatesAndSkipsShortTokens() {
        val mentions = extractMentions("Big shoutout to @Nenowa.Official, @creator_1, @x and @nenowa.official!")
        assertEquals(listOf("nenowa.official", "creator_1"), mentions)
    }

    @Test
    fun drawerPrimaryRoutes_containsExpectedThirteenRoutesInOrder() {
        assertEquals(13, DRAWER_PRIMARY_ROUTES.size)
        val expected = listOf(
            "home" to "Home",
            "discover" to "Discover",
            "media" to "Media",
            "marketplace" to "Marketplace",
            "opportunities" to "Jobs",
            "agriculture" to "Agriculture",
            "communities" to "Communities",
            "messages" to "Messages",
            "wallet" to "Wallet",
            "notifications" to "Notifications",
            "profile" to "Profile",
            "settings" to "Settings",
            "help" to "Help and Support"
        )
        assertEquals(expected, DRAWER_PRIMARY_ROUTES)

        val publicRouteIds = PUBLIC_NAV_ROUTES.map { it.first }.toSet()
        assertTrue(DRAWER_PRIMARY_ROUTES.all { it.first in publicRouteIds })
    }

    @Test
    fun composerHelpers_appendHashtagDeduplicatesAndRespectsAudienceOptions() {
        assertEquals("#nenowa", appendHashtagToText("", "Nenowa"))
        assertEquals("Hello world #creators", appendHashtagToText("Hello world", "#Creators"))
        assertEquals("Hello #creators", appendHashtagToText("Hello #creators", "creators"))
        assertEquals("abc", appendHashtagToText("abc", "toolong", maxLen = 8))

        assertEquals(
            listOf("public", "followers", "private"),
            POST_AUDIENCE_OPTIONS.map { it.id }
        )
    }

    @Test
    fun storyPrivacyHelpers_disallowPublicAndRestrictToFollowersOrOwner() {
        assertEquals("followers", normalizeStoryPrivacy("public"))
        assertEquals("followers", normalizeStoryPrivacy(null))
        assertEquals("followers", normalizeStoryPrivacy("unknown"))
        assertEquals("followers", normalizeStoryPrivacy("followers"))
        assertEquals("private", normalizeStoryPrivacy("private"))

        val following = setOf("creator_a")
        // Owner can see own followers or private or legacy public
        assertTrue(canViewStory("me", "followers", "me", following))
        assertTrue(canViewStory("me", "private", "me", following))
        // Follower can see followers-only story
        assertTrue(canViewStory("creator_a", "followers", "me", following))
        // Follower CANNOT see private or legacy public story
        assertFalse(canViewStory("creator_a", "private", "me", following))
        assertFalse(canViewStory("creator_a", "public", "me", following))
        // Non-follower CANNOT see followers-only story
        assertFalse(canViewStory("stranger_b", "followers", "me", following))
        assertFalse(canViewStory("creator_a", "followers", "", following))
    }

    @Test
    fun googleAuthHelpers_suggestUsernameValidateProfileAndMapErrors() {
        assertEquals("janedoe", suggestUsername("Jane Doe!", "jane@example.com", "abc12345"))
        assertEquals("panzpro", suggestUsername("", "panzpro@gmail.com", "abc12345"))
        assertEquals("userabc123", suggestUsername("!", null, "abc12345"))

        assertTrue(isProfileComplete("Jane Doe", "jane_doe"))
        assertFalse(isProfileComplete("", "jane_doe"))
        assertFalse(isProfileComplete("Jane", "a"))

        assertTrue(
            friendlyGoogleAuthErrorCode("ERROR_USER_DISABLED", "")
                .contains("disabled", ignoreCase = true)
        )
        assertTrue(
            friendlyGoogleAuthErrorCode("ERROR_USER_TOKEN_EXPIRED", "")
                .contains("expired", ignoreCase = true)
        )
        assertTrue(
            friendlyGoogleAuthErrorCode("", "A network error has occurred")
                .contains("internet", ignoreCase = true)
        )
    }

    @Test
    fun platformHelpers_formatDurationsPricesAndHidePublicRoles() {
        assertEquals("0:00", formatDurationSeconds(-5L))
        assertEquals("0:09", formatDurationSeconds(9L))
        assertEquals("2:05", formatDurationSeconds(125L))
        assertEquals("1:30", formatDurationMillis(90_500L))

        assertEquals("Negotiable", formatPriceWithUnit(null))
        assertEquals("Free", formatPriceWithUnit(0L))
        assertTrue(formatPriceWithUnit(50_000L, "kg").endsWith("/ kg"))
        assertFalse(formatPriceWithUnit(50_000L).contains("/"))

        assertFalse(isDisplayableRoleBadgePublicly("user"))
        assertFalse(isDisplayableRoleBadgePublicly("admin"))
        assertFalse(isDisplayableRoleBadgePublicly("super_admin"))

        assertEquals("Super Admin", roleDisplayLabel("super_admin"))
        assertEquals("Community Admin", roleDisplayLabel("community_admin"))
        assertEquals("Field Agent", roleDisplayLabel("field_agent"))
        assertTrue(ADMIN_ASSIGNABLE_ROLES.any { it.first == "user" })
        assertTrue(ADMIN_ASSIGNABLE_ROLES.any { it.first == "admin" })
        assertTrue(ADMIN_ASSIGNABLE_ROLES.any { it.first == "super_admin" })

        assertEquals("0", formatCompactCount(0L))
        assertEquals("742", formatCompactCount(742L))
        assertEquals("1.2K", formatCompactCount(1_200L))
        assertEquals("12.5K", formatCompactCount(12_500L))
        assertEquals("2M", formatCompactCount(2_000_000L))
        assertEquals("1.5M", formatCompactCount(1_500_000L))
    }

    @Test
    fun mobiPayHelpers_validateUrlsPhonesCarriersAndAmounts() {
        assertTrue(isValidMobiPayBaseUrl("https://api.mobipay.ug"))
        assertFalse(isValidMobiPayBaseUrl("http://api.mobipay.ug"))
        assertFalse(isValidMobiPayBaseUrl("https://localhost:8443"))
        assertFalse(isValidMobiPayBaseUrl("https://127.0.0.1"))
        assertFalse(isValidMobiPayBaseUrl("https://10.0.2.2"))
        assertFalse(isValidMobiPayBaseUrl("https://169.254.169.254"))
        assertFalse(isValidMobiPayBaseUrl(""))

        assertEquals("256771234567", normalizeUgandaMomoPhone("0771 234 567"))
        assertEquals("256701234567", normalizeUgandaMomoPhone("+256 701 234 567"))
        assertEquals("256781234567", normalizeUgandaMomoPhone("781234567"))
        assertNull(normalizeUgandaMomoPhone("0414123456"))
        assertNull(normalizeUgandaMomoPhone("12345"))

        assertEquals("MTN MoMo", detectUgandanCarrier("256771234567"))
        assertEquals("MTN MoMo", detectUgandanCarrier("256781234567"))
        assertEquals("Airtel Money", detectUgandanCarrier("256701234567"))
        assertEquals("Airtel Money", detectUgandanCarrier("256751234567"))
        assertEquals("Mobile Money", detectUgandanCarrier(null))

        assertTrue(validateMobiPayAmount(MOBIPAY_MIN_AMOUNT_UGX - 1L) != null)
        assertNull(validateMobiPayAmount(MOBIPAY_MIN_AMOUNT_UGX))
        assertNull(validateMobiPayAmount(MOBIPAY_MAX_AMOUNT_UGX))
        assertTrue(validateMobiPayAmount(MOBIPAY_MAX_AMOUNT_UGX + 1L) != null)

        val emptyConfig = MobiPayConfig(baseUrl = "", apiKey = "", merchantId = "")
        assertFalse(emptyConfig.isConfigured)
        assertEquals(
            listOf("MOBIPAY_API_BASE_URL", "MOBIPAY_API_KEY", "MOBIPAY_MERCHANT_ID"),
            emptyConfig.missingFields()
        )
        val validConfig = MobiPayConfig(
            baseUrl = "https://api.mobipay.ug",
            apiKey = "test_key",
            merchantId = "m_123"
        )
        assertTrue(validConfig.isConfigured)
        assertTrue(validConfig.missingFields().isEmpty())

        assertEquals("TEST-NEN-ABCD1234", buildMobiPayTestReference("ab-cd-1234-ef"))
        assertEquals("TEST-NEN-XY000000", buildMobiPayTestReference("xy"))
        assertEquals("Not configured in Secrets", maskApiKeyPresence(""))
        assertEquals("Configured (masked)", maskApiKeyPresence("short"))
        assertEquals("Configured (••••9876)", maskApiKeyPresence("sample_test_token_9876"))

        val payload = buildSimulatedCallbackPayload(
            reference = "TEST-NEN-ABCD1234",
            normalizedPhone = "256771234567",
            amountUGX = 10_000L,
            status = TestCallbackStatus.SUCCESS
        )
        assertTrue(payload.contains("\"mode\": \"simulation\""))
        assertTrue(payload.contains("\"status\": \"completed\""))
        assertTrue(payload.contains("\"currency\": \"UGX\""))
        assertTrue(payload.contains("MTN MoMo"))
    }
}
