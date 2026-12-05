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
data class NeuPalette(
    val style: ThemeStyle,
    val colorMode: ThemeColorMode,
    val highlightPreset: HighlightPreset,
    val highlightColor: Color,
    val canvas: Color,
    val surface: Color,
    val recessed: Color,
    val highlightShadow: Color,
    val darkShadow: Color,
    val ambientGlowPrimary: Color,
    val ambientGlowSecondary: Color,
    val isDark: Boolean
)

fun buildNeuPalette(
    style: ThemeStyle,
    colorMode: ThemeColorMode,
    highlightPreset: HighlightPreset
): NeuPalette {
    val activeHighlight = if (colorMode == ThemeColorMode.DARK) {
        highlightPreset.darkColor
    } else {
        highlightPreset.lightColor
    }

    return when (colorMode) {
        ThemeColorMode.LIGHT -> NeuPalette(
            style = style,
            colorMode = colorMode,
            highlightPreset = highlightPreset,
            highlightColor = activeHighlight,
            canvas = CanvasLight,
            surface = SurfaceLight,
            recessed = SurfaceRecessedLight,
            highlightShadow = HighlightLight,
            darkShadow = ShadowLight,
            ambientGlowPrimary = activeHighlight.copy(alpha = 0.16f),
            ambientGlowSecondary = SecondaryLight.copy(alpha = 0.14f),
            isDark = false
        )

        ThemeColorMode.DARK -> NeuPalette(
            style = style,
            colorMode = colorMode,
            highlightPreset = highlightPreset,
            highlightColor = activeHighlight,
            canvas = CanvasDark,
            surface = SurfaceDark,
            recessed = SurfaceRecessedDark,
            highlightShadow = HighlightDark,
            darkShadow = ShadowDark,
            ambientGlowPrimary = activeHighlight.copy(alpha = 0.22f),
            ambientGlowSecondary = SecondaryDark.copy(alpha = 0.18f),
            isDark = true
        )

        ThemeColorMode.WARM -> NeuPalette(
            style = style,
            colorMode = colorMode,
            highlightPreset = highlightPreset,
            highlightColor = activeHighlight,
            canvas = CanvasWarm,
            surface = SurfaceWarm,
            recessed = SurfaceRecessedWarm,
            highlightShadow = HighlightWarm,
            darkShadow = ShadowWarm,
            ambientGlowPrimary = activeHighlight.copy(alpha = 0.16f),
            ambientGlowSecondary = TertiaryWarm.copy(alpha = 0.16f),
            isDark = false
        )
    }
}

val LocalNeuPalette = staticCompositionLocalOf {
    buildNeuPalette(ThemeStyle.NEUROMORPHIC, ThemeColorMode.LIGHT, HighlightPreset.OCEAN_BLUE)
}

val NeuShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun NeuDeckTheme(
    themeStyle: ThemeStyle = ThemeStyle.NEUROMORPHIC,
    colorMode: ThemeColorMode = ThemeColorMode.LIGHT,
    highlightPreset: HighlightPreset = HighlightPreset.OCEAN_BLUE,
    content: @Composable () -> Unit
) {
    val activeHighlight = if (colorMode == ThemeColorMode.DARK) {
        highlightPreset.darkColor
    } else {
        highlightPreset.lightColor
    }

    val colorScheme = when (colorMode) {
        ThemeColorMode.LIGHT -> lightColorScheme(
            primary = activeHighlight,
            onPrimary = Color.White,
            secondary = SecondaryLight,
            onSecondary = Color.White,
            tertiary = TertiaryLight,
            onTertiary = Color.White,
            error = RatingAgainColor,
            onError = Color.White,
            background = CanvasLight,
            onBackground = TextPrimaryLight,
            surface = SurfaceLight,
            onSurface = TextPrimaryLight,
            surfaceVariant = SurfaceRecessedLight,
            onSurfaceVariant = TextSecondaryLight,
            outline = OutlineLight
        )

        ThemeColorMode.DARK -> darkColorScheme(
            primary = activeHighlight,
            onPrimary = Color(0xFF081C24),
            secondary = SecondaryDark,
            onSecondary = Color(0xFF00382B),
            tertiary = TertiaryDark,
            onTertiary = Color(0xFF4A2200),
            error = Color(0xFFFF7B85),
            onError = Color(0xFF5A0913),
            background = CanvasDark,
            onBackground = TextPrimaryDark,
            surface = SurfaceDark,
            onSurface = TextPrimaryDark,
            surfaceVariant = SurfaceRecessedDark,
            onSurfaceVariant = TextSecondaryDark,
            outline = OutlineDark
        )

        ThemeColorMode.WARM -> lightColorScheme(
            primary = activeHighlight,
            onPrimary = Color.White,
            secondary = SecondaryWarm,
            onSecondary = Color.White,
            tertiary = TertiaryWarm,
            onTertiary = Color.White,
            error = RatingAgainColor,
            onError = Color.White,
            background = CanvasWarm,
            onBackground = TextPrimaryWarm,
            surface = SurfaceWarm,
            onSurface = TextPrimaryWarm,
            surfaceVariant = SurfaceRecessedWarm,
            onSurfaceVariant = TextSecondaryWarm,
            outline = OutlineWarm
        )
    }

    val neuPalette = buildNeuPalette(themeStyle, colorMode, highlightPreset)

    CompositionLocalProvider(LocalNeuPalette provides neuPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = NeuShapes,
            content = content
        )
    }
}
