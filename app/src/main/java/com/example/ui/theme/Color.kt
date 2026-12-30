package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Clean Facebook-inspired Dark Mode palette (Nenowa identity)
val NenowaBg = Color(0xFF18191A)
val NenowaNavBg = Color(0xFF242526)
val NenowaCard = Color(0xFF242526)
val NenowaCardHover = Color(0xFF3A3B3C)
val NenowaSurfaceElevated = Color(0xFF4E4F50)
val NenowaLine = Color(0xFF3E4042)
val NenowaText = Color(0xFFE4E6EB)
val NenowaDim = Color(0xFFB0B3B8)
val NenowaAccent = Color(0xFF2D88FF)
val NenowaMagenta = Color(0xFF1877F2)
val NenowaViolet = Color(0xFF1877F2)
val NenowaIndigo = Color(0xFF0A66C2)
val NenowaPinkHighlight = Color(0xFF2D88FF)

// Classic social semantic feedback & action colors
val NenowaEmerald = Color(0xFF45BD62)
val NenowaAmber = Color(0xFFF7B928)
val NenowaRose = Color(0xFFF3425F)
val NenowaBadgeRed = Color(0xFFE41E3F)
val NenowaSky = Color(0xFF2D88FF)
val NenowaVerifiedBlue = Color(0xFF1877F2)

// Admin Mode slate-blue palette
val AdminBg = Color(0xFF11161D)
val AdminCard = Color(0xFF1B2330)
val AdminCardHover = Color(0xFF263142)
val AdminLine = Color(0xFF314056)
val AdminText = Color(0xFFEEF3F9)
val AdminDim = Color(0xFF9AA9BF)
val AdminAccent = Color(0xFF2D88FF)
val AdminHot = Color(0xFF1877F2)

// Clean Facebook-inspired Light Mode palette (default)
val NenowaLightBg = Color(0xFFF0F2F5)
val NenowaLightCard = Color(0xFFFFFFFF)
val NenowaLightCardHover = Color(0xFFE4E6EB)
val NenowaLightLine = Color(0xFFCED0D4)
val NenowaLightText = Color(0xFF050505)
val NenowaLightDim = Color(0xFF65676B)
val NenowaLightAccent = Color(0xFF1877F2)

// Light mode Admin palette
val AdminLightBg = Color(0xFFF0F2F5)
val AdminLightCard = Color(0xFFFFFFFF)
val AdminLightCardHover = Color(0xFFE4E6EB)
val AdminLightLine = Color(0xFFCED0D4)
val AdminLightText = Color(0xFF050505)
val AdminLightDim = Color(0xFF65676B)
val AdminLightAccent = Color(0xFF1877F2)

// Solid brand-blue brushes kept under existing token names for clean compatibility
val NenowaHotGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF1877F2), Color(0xFF0A66C2))
)

val NenowaCtaGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF1877F2), Color(0xFF1877F2))
)

val NenowaRingGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF1877F2), Color(0xFF2D88FF))
)

val NenowaHeroScrim = Brush.verticalGradient(
    colors = listOf(
        Color(0x00000000),
        Color(0x40000000),
        Color(0xB8000000)
    )
)

val AdminGradient = Brush.linearGradient(
    colors = listOf(AdminAccent, AdminHot)
)
