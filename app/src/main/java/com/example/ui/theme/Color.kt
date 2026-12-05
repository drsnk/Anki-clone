package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class ThemeStyle(val wireValue: String, val label: String) {
    NEUROMORPHIC("NEUROMORPHIC", "Neuromorphic"),
    GLASSMORPHIC("GLASSMORPHIC", "Glassmorphic");

    companion object {
        fun fromWire(raw: String?): ThemeStyle =
            entries.firstOrNull { it.wireValue == raw } ?: NEUROMORPHIC
    }
}

enum class ThemeColorMode(val wireValue: String, val label: String) {
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark"),
    WARM("WARM", "Warm");

    companion object {
        fun fromWire(raw: String?): ThemeColorMode =
            entries.firstOrNull { it.wireValue == raw } ?: LIGHT
    }
}

/**
 * Eye-friendly, low-glare highlight presets tuned to harmonize with Light, Dark, and Warm canvas inks
 * (No purple, no harsh neon).
 */
enum class HighlightPreset(
    val wireValue: String,
    val label: String,
    val lightColor: Color,
    val darkColor: Color,
    val warmColor: Color,
    val hex: String
) {
    OCEAN_BLUE(
        wireValue = "OCEAN_BLUE",
        label = "Blue",
        lightColor = Color(0xFF356A9E),
        darkColor = Color(0xFF7BB3E0),
        warmColor = Color(0xFF3B688C),
        hex = "#356A9E"
    ),
    EMERALD_TEAL(
        wireValue = "EMERALD_TEAL",
        label = "Teal",
        lightColor = Color(0xFF2F7870),
        darkColor = Color(0xFF6EC4BA),
        warmColor = Color(0xFF367368),
        hex = "#2F7870"
    ),
    AMBER_GOLD(
        wireValue = "AMBER_GOLD",
        label = "Amber",
        lightColor = Color(0xFFA66B28),
        darkColor = Color(0xFFD9A762),
        warmColor = Color(0xFF9E6424),
        hex = "#A66B28"
    ),
    CORAL_TERRACOTTA(
        wireValue = "CORAL_TERRACOTTA",
        label = "Coral",
        lightColor = Color(0xFFB0584A),
        darkColor = Color(0xFFE09385),
        warmColor = Color(0xFFA65243),
        hex = "#B0584A"
    ),
    FOREST_GREEN(
        wireValue = "FOREST_GREEN",
        label = "Sage",
        lightColor = Color(0xFF3A7854),
        darkColor = Color(0xFF79BF93),
        warmColor = Color(0xFF3E734E),
        hex = "#3A7854"
    ),
    CYAN_SLATE(
        wireValue = "CYAN_SLATE",
        label = "Slate",
        lightColor = Color(0xFF337485),
        darkColor = Color(0xFF73B9CA),
        warmColor = Color(0xFF386F7D),
        hex = "#337485"
    );

    fun colorForMode(mode: ThemeColorMode): Color = when (mode) {
        ThemeColorMode.LIGHT -> lightColor
        ThemeColorMode.DARK -> darkColor
        ThemeColorMode.WARM -> warmColor
    }

    companion object {
        fun fromWire(raw: String?): HighlightPreset =
            entries.firstOrNull { it.wireValue == raw } ?: OCEAN_BLUE
    }
}

// Light Mode Palette — Unified Soft Pearl Stone (Surface == Canvas for continuous fluid emergence)
val CanvasLight = Color(0xFFEAECEF)
val SurfaceLight = Color(0xFFEAECEF)
val SurfaceRecessedLight = Color(0xFFE0E4E9)
val HighlightLight = Color(0xFFF6F7F9)
val ShadowLight = Color(0xFFC8CED8)
val PrimaryLight = Color(0xFF356A9E)
val SecondaryLight = Color(0xFF2F7870)
val TertiaryLight = Color(0xFFA66B28)
val TextPrimaryLight = Color(0xFF2B333E)
val TextSecondaryLight = Color(0xFF5A6575)
val OutlineLight = Color(0xFFD2D7E0)

// Dark Mode Palette — Unified Velvet Slate (Surface == Canvas, high-contrast soft alabaster-silver ink)
val CanvasDark = Color(0xFF181C22)
val SurfaceDark = Color(0xFF181C22)
val SurfaceRecessedDark = Color(0xFF13161B)
val HighlightDark = Color(0xFF232932)
val ShadowDark = Color(0xFF0C0E12)
val PrimaryDark = Color(0xFF7BB3E0)
val SecondaryDark = Color(0xFF6EC4BA)
val TertiaryDark = Color(0xFFD9A762)
val TextPrimaryDark = Color(0xFFE2E8F0)
val TextSecondaryDark = Color(0xFFA6B4C6)
val OutlineDark = Color(0xFF2C3440)

// Warm Mode Palette — Unified Oatmeal Parchment (Surface == Canvas, roasted walnut & taupe ink)
val CanvasWarm = Color(0xFFEAE2D5)
val SurfaceWarm = Color(0xFFEAE2D5)
val SurfaceRecessedWarm = Color(0xFFDFD6C7)
val HighlightWarm = Color(0xFFF4EFE6)
val ShadowWarm = Color(0xFFC9BFA9)
val PrimaryWarm = Color(0xFF9C583B)
val SecondaryWarm = Color(0xFF3A7360)
val TertiaryWarm = Color(0xFFA36E2C)
val TextPrimaryWarm = Color(0xFF3B322A)
val TextSecondaryWarm = Color(0xFF6B5E52)
val OutlineWarm = Color(0xFFD4C9B8)

// Balanced SRS Rating Semantic Accents readable across Light, Dark, and Warm modes (No purple)
val RatingAgainColor = Color(0xFFD46A6A)
val RatingHardColor = Color(0xFFD18E47)
val RatingGoodColor = Color(0xFF4CA382)
val RatingEasyColor = Color(0xFF5292CA)
