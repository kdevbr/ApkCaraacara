package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Warm Tabletop Party Palette — Coral Vermilion, Deep Teal & Golden Amber
val CoralPrimary = Color(0xFFE84A27)
val OnCoralPrimary = Color(0xFFFFFFFF)
val CoralContainer = Color(0xFFFFDAD1)
val OnCoralContainer = Color(0xFF410D03)

val TealSecondary = Color(0xFF0D7377)
val OnTealSecondary = Color(0xFFFFFFFF)
val TealContainer = Color(0xFFC2F0F2)
val OnTealContainer = Color(0xFF002021)

val AmberTertiary = Color(0xFFB56E00)
val OnAmberTertiary = Color(0xFFFFFFFF)
val AmberContainer = Color(0xFFFFE0B2)
val OnAmberContainer = Color(0xFF331D00)

val IvoryBackground = Color(0xFFFFFBF5)
val InkOnBackground = Color(0xFF1F1A17)
val WarmSurface = Color(0xFFFFFBF5)
val WarmSurfaceVariant = Color(0xFFF3E9DE)
val OnWarmSurfaceVariant = Color(0xFF53473F)
val WarmSurfaceContainer = Color(0xFFF9F2E9)
val WarmSurfaceContainerHigh = Color(0xFFF2E7DA)
val WarmOutline = Color(0xFF86776C)
val WarmOutlineVariant = Color(0xFFD8C9BC)

// Dark Tabletop Palette
val CoralPrimaryDark = Color(0xFFFF8A6D)
val OnCoralPrimaryDark = Color(0xFF5F1505)
val CoralContainerDark = Color(0xFF8B230C)
val OnCoralContainerDark = Color(0xFFFFDAD1)

val TealSecondaryDark = Color(0xFF6AD9DE)
val OnTealSecondaryDark = Color(0xFF003739)
val TealContainerDark = Color(0xFF004F52)
val OnTealContainerDark = Color(0xFFC2F0F2)

val AmberTertiaryDark = Color(0xFFFFC25C)
val OnAmberTertiaryDark = Color(0xFF4B2B00)
val AmberContainerDark = Color(0xFF6C4000)
val OnAmberContainerDark = Color(0xFFFFE0B2)

val MidnightBackground = Color(0xFF161318)
val MidnightOnBackground = Color(0xFFF2EAE3)
val MidnightSurface = Color(0xFF161318)
val MidnightSurfaceVariant = Color(0xFF2B2429)
val MidnightOnSurfaceVariant = Color(0xFFD5C4B9)
val MidnightSurfaceContainer = Color(0xFF211C23)
val MidnightSurfaceContainerHigh = Color(0xFF2C252F)
val MidnightOutline = Color(0xFF9D8E84)
val MidnightOutlineVariant = Color(0xFF4D433D)

// Vibrant distinct accents for player badges & mystery cards
val PlayerAccentColors = listOf(
    Color(0xFFE84A27), // Vermilion Coral
    Color(0xFF0D7377), // Deep Teal
    Color(0xFFD98200), // Marigold Amber
    Color(0xFF6D4AFF), // Electric Indigo
    Color(0xFFD6336C), // Berry Rose
    Color(0xFF2B8A3E), // Forest Emerald
    Color(0xFF1971C2), // Cobalt Blue
    Color(0xFFAE3EC9), // Vivid Plum
)

fun playerAccentColor(colorIndex: Int): Color {
    val safeIndex = ((colorIndex % PlayerAccentColors.size) + PlayerAccentColors.size) % PlayerAccentColors.size
    return PlayerAccentColors[safeIndex]
}
