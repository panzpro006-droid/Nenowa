package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class NenowaExtraColors(
    val bg: Color = NenowaLightBg,
    val navBg: Color = NenowaLightCard,
    val card: Color = NenowaLightCard,
    val cardHover: Color = NenowaLightCardHover,
    val line: Color = NenowaLightLine,
    val text: Color = NenowaLightText,
    val dim: Color = NenowaLightDim,
    val accent: Color = NenowaLightAccent,
    val isAdminMode: Boolean = false,
    val isDark: Boolean = false
)

val LocalNenowaColors = staticCompositionLocalOf { NenowaExtraColors() }

private val StandardDarkColorScheme = darkColorScheme(
    primary = NenowaAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF263951),
    onPrimaryContainer = NenowaAccent,
    secondary = NenowaEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1F3828),
    onSecondaryContainer = Color(0xFFB5F0C5),
    tertiary = NenowaIndigo,
    onTertiary = Color.White,
    background = NenowaBg,
    onBackground = NenowaText,
    surface = NenowaCard,
    onSurface = NenowaText,
    surfaceVariant = NenowaCardHover,
    onSurfaceVariant = NenowaDim,
    outline = NenowaLine,
    outlineVariant = Color(0xFF3A3B3C),
    error = NenowaRose,
    onError = Color.White,
    surfaceContainerLowest = NenowaBg,
    surfaceContainerLow = NenowaNavBg,
    surfaceContainer = NenowaCard,
    surfaceContainerHigh = NenowaCardHover,
    surfaceContainerHighest = NenowaSurfaceElevated
)

private val StandardLightColorScheme = lightColorScheme(
    primary = NenowaLightAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F3FF),
    onPrimaryContainer = NenowaLightAccent,
    secondary = NenowaEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4F6E9),
    onSecondaryContainer = Color(0xFF1B5E2E),
    tertiary = NenowaIndigo,
    onTertiary = Color.White,
    background = NenowaLightBg,
    onBackground = NenowaLightText,
    surface = NenowaLightCard,
    onSurface = NenowaLightText,
    surfaceVariant = NenowaLightCardHover,
    onSurfaceVariant = NenowaLightDim,
    outline = NenowaLightLine,
    outlineVariant = Color(0xFFE4E6EB),
    error = NenowaBadgeRed,
    onError = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = NenowaLightBg,
    surfaceContainer = NenowaLightCard,
    surfaceContainerHigh = NenowaLightCardHover,
    surfaceContainerHighest = Color(0xFFD8DADF)
)

private val AdminDarkColorScheme = darkColorScheme(
    primary = AdminAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFD0E4FF),
    secondary = NenowaEmerald,
    onSecondary = Color.White,
    background = AdminBg,
    onBackground = AdminText,
    surface = AdminCard,
    onSurface = AdminText,
    surfaceVariant = AdminCardHover,
    onSurfaceVariant = AdminDim,
    outline = AdminLine,
    outlineVariant = Color(0xFF283446),
    error = NenowaRose,
    onError = Color.White,
    surfaceContainerLowest = AdminBg,
    surfaceContainerLow = AdminCard,
    surfaceContainer = AdminCard,
    surfaceContainerHigh = AdminCardHover,
    surfaceContainerHighest = Color(0xFF334155)
)

private val AdminLightColorScheme = lightColorScheme(
    primary = AdminLightAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F3FF),
    onPrimaryContainer = AdminLightAccent,
    secondary = NenowaEmerald,
    onSecondary = Color.White,
    background = AdminLightBg,
    onBackground = AdminLightText,
    surface = AdminLightCard,
    onSurface = AdminLightText,
    surfaceVariant = AdminLightCardHover,
    onSurfaceVariant = AdminLightDim,
    outline = AdminLightLine,
    outlineVariant = Color(0xFFE4E6EB),
    error = NenowaBadgeRed,
    onError = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = AdminLightBg,
    surfaceContainer = AdminLightCard,
    surfaceContainerHigh = AdminLightCardHover,
    surfaceContainerHighest = Color(0xFFD8DADF)
)

private val NenowaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun NenowaTheme(
    adminMode: Boolean = false,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        adminMode && darkTheme -> AdminDarkColorScheme
        adminMode && !darkTheme -> AdminLightColorScheme
        darkTheme -> StandardDarkColorScheme
        else -> StandardLightColorScheme
    }
    val extras = when {
        adminMode && darkTheme -> NenowaExtraColors(
            bg = AdminBg,
            navBg = AdminCard,
            card = AdminCard,
            cardHover = AdminCardHover,
            line = AdminLine,
            text = AdminText,
            dim = AdminDim,
            accent = AdminAccent,
            isAdminMode = true,
            isDark = true
        )
        adminMode && !darkTheme -> NenowaExtraColors(
            bg = AdminLightBg,
            navBg = AdminLightCard,
            card = AdminLightCard,
            cardHover = AdminLightCardHover,
            line = AdminLightLine,
            text = AdminLightText,
            dim = AdminLightDim,
            accent = AdminLightAccent,
            isAdminMode = true,
            isDark = false
        )
        darkTheme -> NenowaExtraColors(
            bg = NenowaBg,
            navBg = NenowaNavBg,
            card = NenowaCard,
            cardHover = NenowaCardHover,
            line = NenowaLine,
            text = NenowaText,
            dim = NenowaDim,
            accent = NenowaAccent,
            isAdminMode = false,
            isDark = true
        )
        else -> NenowaExtraColors(
            bg = NenowaLightBg,
            navBg = NenowaLightCard,
            card = NenowaLightCard,
            cardHover = NenowaLightCardHover,
            line = NenowaLightLine,
            text = NenowaLightText,
            dim = NenowaLightDim,
            accent = NenowaLightAccent,
            isAdminMode = false,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalNenowaColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NenowaTypography,
            shapes = NenowaShapes,
            content = content
        )
    }
}
