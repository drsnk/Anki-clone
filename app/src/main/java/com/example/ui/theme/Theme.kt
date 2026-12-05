package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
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
    val textPrimary: Color,
    val textSecondary: Color,
    val ambientGlowPrimary: Color,
    val ambientGlowSecondary: Color,
    val isDark: Boolean
)

fun buildNeuPalette(
    style: ThemeStyle,
    colorMode: ThemeColorMode,
    highlightPreset: HighlightPreset
): NeuPalette {
    val activeHighlight = highlightPreset.colorForMode(colorMode)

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
            textPrimary = TextPrimaryLight,
            textSecondary = TextSecondaryLight,
            ambientGlowPrimary = activeHighlight.copy(alpha = 0.07f),
            ambientGlowSecondary = SecondaryLight.copy(alpha = 0.05f),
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
            textPrimary = TextPrimaryDark,
            textSecondary = TextSecondaryDark,
            ambientGlowPrimary = activeHighlight.copy(alpha = 0.09f),
            ambientGlowSecondary = SecondaryDark.copy(alpha = 0.07f),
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
            textPrimary = TextPrimaryWarm,
            textSecondary = TextSecondaryWarm,
            ambientGlowPrimary = activeHighlight.copy(alpha = 0.07f),
            ambientGlowSecondary = TertiaryWarm.copy(alpha = 0.06f),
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
    val activeHighlight = highlightPreset.colorForMode(colorMode)

    val colorScheme = when (colorMode) {
        ThemeColorMode.LIGHT -> lightColorScheme(
            primary = activeHighlight,
            onPrimary = TextPrimaryLight,
            secondary = SecondaryLight,
            onSecondary = TextPrimaryLight,
            tertiary = TertiaryLight,
            onTertiary = TextPrimaryLight,
            error = RatingAgainColor,
            onError = TextPrimaryLight,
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
            onPrimary = TextPrimaryDark,
            secondary = SecondaryDark,
            onSecondary = TextPrimaryDark,
            tertiary = TertiaryDark,
            onTertiary = TextPrimaryDark,
            error = Color(0xFFCF7A7A),
            onError = TextPrimaryDark,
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
            onPrimary = TextPrimaryWarm,
            secondary = SecondaryWarm,
            onSecondary = TextPrimaryWarm,
            tertiary = TertiaryWarm,
            onTertiary = TextPrimaryWarm,
            error = RatingAgainColor,
            onError = TextPrimaryWarm,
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

    CompositionLocalProvider(
        LocalNeuPalette provides neuPalette,
        LocalContentColor provides neuPalette.textPrimary
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = NeuShapes,
            content = content
        )
    }
}
