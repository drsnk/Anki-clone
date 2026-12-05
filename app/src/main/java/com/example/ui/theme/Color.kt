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

enum class HighlightPreset(
    val wireValue: String,
    val label: String,
    val lightColor: Color,
    val darkColor: Color,
    val hex: String
) {
    OCEAN_BLUE(
        wireValue = "OCEAN_BLUE",
        label = "Blue",
        lightColor = Color(0xFF0284C7),
        darkColor = Color(0xFF38BDF8),
        hex = "#0284C7"
    ),
    EMERALD_TEAL(
        wireValue = "EMERALD_TEAL",
        label = "Emerald",
        lightColor = Color(0xFF0D9488),
        darkColor = Color(0xFF2DD4BF),
        hex = "#0D9488"
    ),
    AMBER_GOLD(
        wireValue = "AMBER_GOLD",
        label = "Amber",
        lightColor = Color(0xFFD97706),
        darkColor = Color(0xFFF59E0B),
        hex = "#D97706"
    ),
    CORAL_TERRACOTTA(
        wireValue = "CORAL_TERRACOTTA",
        label = "Coral",
        lightColor = Color(0xFFE05A47),
        darkColor = Color(0xFFF87171),
        hex = "#E05A47"
    ),
    FOREST_GREEN(
        wireValue = "FOREST_GREEN",
        label = "Green",
        lightColor = Color(0xFF16A34A),
        darkColor = Color(0xFF4ADE80),
        hex = "#16A34A"
    ),
    CYAN_SLATE(
        wireValue = "CYAN_SLATE",
        label = "Cyan",
        lightColor = Color(0xFF0891B2),
        darkColor = Color(0xFF22D3EE),
        hex = "#0891B2"
    );

    companion object {
        fun fromWire(raw: String?): HighlightPreset =
            entries.firstOrNull { it.wireValue == raw } ?: OCEAN_BLUE
    }
}

// Light Mode Palette
val CanvasLight = Color(0xFFE8EEF5)
val SurfaceLight = Color(0xFFEDF2F8)
val SurfaceRecessedLight = Color(0xFFDCE4F0)
val HighlightLight = Color(0xFFFFFFFF)
val ShadowLight = Color(0xFFBECAD8)
val PrimaryLight = Color(0xFF0284C7)
val SecondaryLight = Color(0xFF0D9488)
val TertiaryLight = Color(0xFFE07A2F)
val TextPrimaryLight = Color(0xFF1A2334)
val TextSecondaryLight = Color(0xFF5A6880)
val OutlineLight = Color(0xFFC5D0DF)

// Dark Mode Palette
val CanvasDark = Color(0xFF181D27)
val SurfaceDark = Color(0xFF202734)
val SurfaceRecessedDark = Color(0xFF141922)
val HighlightDark = Color(0xFF2D3648)
val ShadowDark = Color(0xFF0D1017)
val PrimaryDark = Color(0xFF38BDF8)
val SecondaryDark = Color(0xFF2DD4BF)
val TertiaryDark = Color(0xFFFFA65C)
val TextPrimaryDark = Color(0xFFEDF2FA)
val TextSecondaryDark = Color(0xFF94A3BA)
val OutlineDark = Color(0xFF323E52)

// Warm Mode Palette
val CanvasWarm = Color(0xFFF3ECE1)
val SurfaceWarm = Color(0xFFF8F2E9)
val SurfaceRecessedWarm = Color(0xFFE7DEC9)
val HighlightWarm = Color(0xFFFFFDF9)
val ShadowWarm = Color(0xFFD2C4AE)
val PrimaryWarm = Color(0xFFC85A32)
val SecondaryWarm = Color(0xFF2B8A6E)
val TertiaryWarm = Color(0xFFD48827)
val TextPrimaryWarm = Color(0xFF2E241D)
val TextSecondaryWarm = Color(0xFF756354)
val OutlineWarm = Color(0xFFD8CBB8)

// SRS Rating Semantic Accents (No purple)
val RatingAgainColor = Color(0xFFE04F5F)
val RatingHardColor = Color(0xFFE68A2E)
val RatingGoodColor = Color(0xFF10A37F)
val RatingEasyColor = Color(0xFF0284C7)
