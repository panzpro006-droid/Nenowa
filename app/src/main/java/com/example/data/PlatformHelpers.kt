package com.example.data

import java.util.Locale

val ADMIN_ASSIGNABLE_ROLES: List<Pair<String, String>> = listOf(
    "user" to "User",
    "creator" to "Creator",
    "artist" to "Artist",
    "business" to "Business",
    "employer" to "Employer",
    "community_admin" to "Community Admin",
    "moderator" to "Moderator",
    "admin" to "Admin",
    "super_admin" to "Super Admin"
)

val AGRICULTURE_PRICE_UNITS: List<String> = listOf(
    "kg", "bag", "litre", "piece", "animal", "acre", "service"
)

val MARKETPLACE_SUBCATEGORIES: List<String> = listOf(
    "All", "Electronics", "Audio & Gear", "Fashion", "Digital Assets", "Home", "Services"
)

val AGRICULTURE_SUBCATEGORIES: List<String> = listOf(
    "All", "Produce", "Livestock", "Seeds & Inputs", "Equipment", "Farm Services"
)

val JOB_TYPES: List<String> = listOf(
    "Full-time", "Part-time", "Contract", "Gig", "Internship", "Grant"
)

fun formatDurationSeconds(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatDurationMillis(millis: Long): String = formatDurationSeconds(millis / 1000L)

fun formatPriceWithUnit(priceUGX: Long?, priceUnit: String = ""): String {
    val amount = priceUGX ?: return "Negotiable"
    if (amount <= 0L) return "Free"
    val base = formatUGX(amount)
    val unit = priceUnit.trim()
    return if (unit.isNotEmpty()) "$base / $unit" else base
}

fun isDisplayableRoleBadgePublicly(@Suppress("UNUSED_PARAMETER") role: String): Boolean = false

fun roleDisplayLabel(role: String): String {
    return ADMIN_ASSIGNABLE_ROLES.firstOrNull { it.first == role }?.second
        ?: role.split("_")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
}

fun formatCompactCount(count: Long): String {
    val safe = count.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000L -> {
            val value = safe / 1_000_000.0
            if (safe % 1_000_000L < 100_000L) String.format(Locale.US, "%.0fM", value)
            else String.format(Locale.US, "%.1fM", value)
        }
        safe >= 1_000L -> {
            val value = safe / 1_000.0
            if (safe % 1_000L < 100L) String.format(Locale.US, "%.0fK", value)
            else String.format(Locale.US, "%.1fK", value)
        }
        else -> safe.toString()
    }
}
