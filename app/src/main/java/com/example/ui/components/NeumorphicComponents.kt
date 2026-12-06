package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Shader
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.ThemeColorMode
import com.example.ui.theme.ThemeStyle

/**
 * Generates and caches seamless tileable micro-grain material textures for Light (matte stone),
 * Dark (brushed velvet slate), and Warm (organic parchment fiber) modes.
 */
private object NeuMaterialTexture {
    private const val TILE_SIZE = 96
    private val paintCache = mutableMapOf<Pair<ThemeColorMode, Boolean>, Paint>()

    private fun hashNoise(x: Int, y: Int, seed: Int): Float {
        val wx = (x + TILE_SIZE) % TILE_SIZE
        val wy = (y + TILE_SIZE) % TILE_SIZE
        var n = wx * 374761393 + wy * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return ((n and 0x7FFFFFFF).toFloat() / Int.MAX_VALUE.toFloat()) * 2f - 1f
    }

    private fun smoothedGrain(x: Int, y: Int, isWarm: Boolean): Float {
        val center = hashNoise(x, y, 17) * 0.52f
        val neighbors = (
            hashNoise(x - 1, y, 17) +
                hashNoise(x + 1, y, 17) +
                hashNoise(x, y - 1, 17) +
                hashNoise(x, y + 1, 17)
            ) * 0.12f
        val fiber = if (isWarm) {
            // Subtle horizontal/diagonal paper-fiber weave for Warm parchment mode
            (hashNoise(x / 2, y, 53) * 0.22f) + (hashNoise(x, y / 2, 89) * 0.14f)
        } else {
            hashNoise((x + y) / 2, (x - y) / 2, 41) * 0.16f
        }
        return (center + neighbors + fiber).coerceIn(-1f, 1f)
    }

    @Synchronized
    fun paintFor(mode: ThemeColorMode, isGlass: Boolean): Paint {
        val key = mode to isGlass
        paintCache[key]?.let { return it }

        val pixels = IntArray(TILE_SIZE * TILE_SIZE)
        val isWarm = mode == ThemeColorMode.WARM
        val isDark = mode == ThemeColorMode.DARK

        // Mild, eye-friendly grain intensity (3% to 5.5% max alpha)
        val maxLightAlpha = when {
            isDark && isGlass -> 13
            isDark -> 11
            isWarm -> 15
            else -> 14
        }
        val maxDarkAlpha = when {
            isDark -> 15
            isWarm -> 13
            else -> 11
        }

        val lightRgb = when (mode) {
            ThemeColorMode.LIGHT -> 0xFFFFFF
            ThemeColorMode.DARK -> 0xB8C7DC
            ThemeColorMode.WARM -> 0xFFF9EE
        }
        val darkRgb = when (mode) {
            ThemeColorMode.LIGHT -> 0x4E5B6E
            ThemeColorMode.DARK -> 0x05070A
            ThemeColorMode.WARM -> 0x5E4B38
        }

        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val g = smoothedGrain(x, y, isWarm)
                val argb = if (g >= 0f) {
                    val a = (g * maxLightAlpha).toInt().coerceIn(0, 255)
                    (a shl 24) or lightRgb
                } else {
                    val a = (-g * maxDarkAlpha).toInt().coerceIn(0, 255)
                    (a shl 24) or darkRgb
                }
                pixels[y * TILE_SIZE + x] = argb
            }
        }

        val bitmap = Bitmap.createBitmap(pixels, TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888)
        val shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val paint = Paint().apply {
            asFrameworkPaint().apply {
                isAntiAlias = true
                isFilterBitmap = true
                this.shader = shader
            }
        }
        paintCache[key] = paint
        return paint
    }
}

/**
 * Applies the mild tactile material grain to the root background canvas so cards, wells,
 * and background share one unified material texture.
 */
fun Modifier.neuCanvasTexture(): Modifier = composed {
    val palette = LocalNeuPalette.current
    val isGlass = palette.style == ThemeStyle.GLASSMORPHIC
    this.drawBehind {
        val texturePaint = NeuMaterialTexture.paintFor(palette.colorMode, isGlass)
        drawIntoCanvas { canvas ->
            canvas.drawRect(0f, 0f, size.width, size.height, texturePaint)
        }
    }
}

/**
 * Fluid emergent surface modifier:
 * - In Neuromorphic mode, uses the exact same base hue as the canvas with zero hard border and wide,
 *   diffused dual-sided shadows plus a mild tactile material grain so cards emerge like a continuous
 *   sculpted surface from the background.
 * - In Glassmorphic mode, blends a soft translucent frosted layer with fine frosted micro-texture.
 */
fun Modifier.neuExtruded(
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 5.dp,
    blurRadius: Dp = 14.dp,
    surfaceColor: Color? = null
): Modifier = composed {
    val palette = LocalNeuPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val fill = surfaceColor ?: palette.surface

    if (palette.style == ThemeStyle.GLASSMORPHIC) {
        val topHighlight = lerp(fill, palette.highlightShadow, if (palette.isDark) 0.25f else 0.42f)
        val bottomShade = lerp(fill, palette.recessed, if (palette.isDark) 0.22f else 0.28f)
        val borderStart = palette.highlightShadow.copy(alpha = if (palette.isDark) 0.14f else 0.36f)
        val borderEnd = palette.darkShadow.copy(alpha = if (palette.isDark) 0.20f else 0.18f)
        val shadowTint = palette.darkShadow.copy(alpha = if (palette.isDark) 0.34f else 0.22f)

        this
            .drawBehind {
                val offsetPx = (elevation * 0.55f).toPx()
                val blurPx = (blurRadius * 1.15f).toPx().coerceAtLeast(1f)
                val radiusPx = cornerRadius.toPx()

                drawIntoCanvas { canvas ->
                    val dropPaint = Paint().apply {
                        asFrameworkPaint().apply {
                            isAntiAlias = true
                            color = shadowTint.toArgb()
                            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                        }
                    }
                    canvas.drawRoundRect(
                        left = offsetPx * 0.25f,
                        top = offsetPx,
                        right = size.width + offsetPx * 0.25f,
                        bottom = size.height + offsetPx,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = dropPaint
                    )
                }
            }
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        topHighlight.copy(alpha = if (palette.isDark) 0.82f else 0.88f),
                        fill.copy(alpha = if (palette.isDark) 0.74f else 0.80f),
                        bottomShade.copy(alpha = if (palette.isDark) 0.68f else 0.74f)
                    ),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape = shape
            )
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                val texturePaint = NeuMaterialTexture.paintFor(palette.colorMode, true)
                drawIntoCanvas { canvas ->
                    canvas.drawRoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = texturePaint
                    )
                }
            }
            .border(
                width = 0.6.dp,
                brush = Brush.linearGradient(
                    colors = listOf(borderStart, Color.Transparent, borderEnd),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape = shape
            )
    } else {
        val lightShadow = palette.highlightShadow
        val darkShadow = palette.darkShadow
        // Soft surface gradient that seamlessly blends the raised top-left crest into the canvas hue
        val topSurfaceBlend = lerp(fill, lightShadow, if (palette.isDark) 0.14f else 0.20f)
        val bottomSurfaceBlend = lerp(fill, darkShadow, if (palette.isDark) 0.08f else 0.06f)

        this
            .drawBehind {
                val offsetPx = (elevation * 0.62f).toPx()
                val blurPx = (blurRadius * 1.25f).toPx().coerceAtLeast(1f)
                val radiusPx = cornerRadius.toPx()

                drawIntoCanvas { canvas ->
                    val lightPaint = Paint().apply {
                        asFrameworkPaint().apply {
                            isAntiAlias = true
                            color = lightShadow.copy(alpha = if (palette.isDark) 0.36f else 0.65f).toArgb()
                            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                        }
                    }
                    val darkPaint = Paint().apply {
                        asFrameworkPaint().apply {
                            isAntiAlias = true
                            color = darkShadow.copy(alpha = if (palette.isDark) 0.54f else 0.46f).toArgb()
                            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                        }
                    }

                    canvas.drawRoundRect(
                        left = offsetPx,
                        top = offsetPx,
                        right = size.width + offsetPx,
                        bottom = size.height + offsetPx,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = darkPaint
                    )
                    canvas.drawRoundRect(
                        left = -offsetPx,
                        top = -offsetPx,
                        right = size.width - offsetPx,
                        bottom = size.height - offsetPx,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = lightPaint
                    )
                }
            }
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(topSurfaceBlend, fill, bottomSurfaceBlend),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape = shape
            )
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                val texturePaint = NeuMaterialTexture.paintFor(palette.colorMode, false)
                drawIntoCanvas { canvas ->
                    canvas.drawRoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = texturePaint
                    )
                }
            }
    }
}

/**
 * Carved indented well modifier used for all buttons, rail tiles, pills, text fields, and recessed wells
 * so interactive elements sit pressed into the continuous textured fluid surface.
 */
fun Modifier.neuInset(
    cornerRadius: Dp = 18.dp,
    depth: Dp = 3.dp,
    surfaceColor: Color? = null
): Modifier = composed {
    val palette = LocalNeuPalette.current
    val fill = surfaceColor ?: palette.recessed
    val shape = RoundedCornerShape(cornerRadius)

    if (palette.style == ThemeStyle.GLASSMORPHIC) {
        val wellAlpha = if (palette.isDark) 0.68f else 0.76f
        val rimStart = palette.darkShadow.copy(alpha = if (palette.isDark) 0.42f else 0.34f)
        val rimEnd = palette.highlightShadow.copy(alpha = if (palette.isDark) 0.14f else 0.46f)

        this
            .clip(shape)
            .background(fill.copy(alpha = wellAlpha), shape)
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                val texturePaint = NeuMaterialTexture.paintFor(palette.colorMode, true)
                drawIntoCanvas { canvas ->
                    canvas.drawRoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = texturePaint
                    )
                }
            }
            .border(
                width = 0.7.dp,
                brush = Brush.linearGradient(
                    colors = listOf(rimStart, Color.Transparent, rimEnd),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape = shape
            )
    } else {
        val lightShadow = palette.highlightShadow
        val darkShadow = palette.darkShadow

        this
            .clip(shape)
            .background(fill, shape)
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                val texturePaint = NeuMaterialTexture.paintFor(palette.colorMode, false)
                drawIntoCanvas { canvas ->
                    canvas.drawRoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = texturePaint
                    )
                }
            }
            .drawWithContent {
                drawContent()
                val depthPx = (depth * 0.78f).toPx()
                val radiusPx = cornerRadius.toPx()

                drawIntoCanvas { canvas ->
                    val clipPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(0f, 0f, size.width, size.height),
                                cornerRadius = CornerRadius(radiusPx, radiusPx)
                            )
                        )
                    }
                    canvas.save()
                    canvas.clipPath(clipPath)

                    val darkInnerPaint = Paint().apply {
                        asFrameworkPaint().apply {
                            isAntiAlias = true
                            style = android.graphics.Paint.Style.STROKE
                            strokeWidth = depthPx * 1.55f
                            color = darkShadow.copy(alpha = if (palette.isDark) 0.56f else 0.46f).toArgb()
                            maskFilter = BlurMaskFilter(depthPx * 1.5f, BlurMaskFilter.Blur.NORMAL)
                        }
                    }
                    canvas.drawRoundRect(
                        left = -depthPx,
                        top = -depthPx,
                        right = size.width + depthPx * 1.25f,
                        bottom = size.height + depthPx * 1.25f,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = darkInnerPaint
                    )

                    val lightInnerPaint = Paint().apply {
                        asFrameworkPaint().apply {
                            isAntiAlias = true
                            style = android.graphics.Paint.Style.STROKE
                            strokeWidth = depthPx * 1.35f
                            color = lightShadow.copy(alpha = if (palette.isDark) 0.28f else 0.56f).toArgb()
                            maskFilter = BlurMaskFilter(depthPx * 1.4f, BlurMaskFilter.Blur.NORMAL)
                        }
                    }
                    canvas.drawRoundRect(
                        left = -depthPx * 1.25f,
                        top = -depthPx * 1.25f,
                        right = size.width + depthPx,
                        bottom = size.height + depthPx,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = lightInnerPaint
                    )

                    canvas.restore()
                }
            }
    }
}

@Composable
fun NeuCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevation: Dp = 5.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.988f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "neuCardScale"
    )
    val effectiveElevation = if (onClick != null && isPressed) (elevation * 0.5f) else elevation

    val baseModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .neuExtruded(
            cornerRadius = cornerRadius,
            elevation = effectiveElevation,
            blurRadius = effectiveElevation * 2.5f
        )

    val finalModifier = if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true),
            role = Role.Button,
            onClick = onClick
        )
    } else {
        baseModifier
    }

    val palette = LocalNeuPalette.current
    Box(
        modifier = finalModifier.padding(contentPadding)
    ) {
        CompositionLocalProvider(LocalContentColor provides palette.textPrimary) {
            content()
        }
    }
}

/**
 * All interactive buttons are rendered as carved indented wells (`neuInset`) to differentiate them
 * from the fluid emergent cards. Accented buttons gently tint the indented well and use harmonized
 * theme-matched ink instead of harsh solid fills or stark white text.
 */
@Composable
fun NeuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color? = null,
    contentColor: Color? = null,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "neuButtonScale"
    )
    val palette = LocalNeuPalette.current
    val wellFill = when {
        !enabled -> palette.recessed.copy(alpha = 0.65f)
        accentColor != null -> lerp(
            palette.recessed,
            accentColor,
            if (isPressed) 0.24f else 0.16f
        )
        isPressed -> lerp(palette.recessed, palette.darkShadow, 0.15f)
        else -> palette.recessed
    }
    val fgColor = when {
        !enabled -> palette.textSecondary.copy(alpha = 0.45f)
        contentColor != null -> if (palette.isDark) lerp(contentColor, palette.textPrimary, 0.18f) else contentColor
        accentColor != null -> if (palette.isDark) lerp(accentColor, palette.textPrimary, 0.22f) else accentColor
        else -> palette.textPrimary
    }

    val wellDepth = if (isPressed && enabled) 4.dp else 2.8.dp

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .neuInset(
                cornerRadius = cornerRadius,
                depth = wellDepth,
                surfaceColor = wellFill
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides fgColor) {
            content()
        }
    }
}

/**
 * Icon buttons are carved indented circular wells (`neuInset`) that deepen when pressed.
 */
@Composable
fun NeuIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    pressed: Boolean = false,
    accentColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val activePressed = pressed || isPressed
    val palette = LocalNeuPalette.current
    val wellFill = when {
        accentColor != null -> lerp(
            palette.recessed,
            accentColor,
            if (activePressed) 0.24f else 0.15f
        )
        activePressed -> lerp(palette.recessed, palette.darkShadow, 0.15f)
        else -> palette.recessed
    }
    val resolvedContentColor = accentColor ?: contentColor

    Box(
        modifier = modifier
            .size(size)
            .neuInset(
                cornerRadius = size / 2,
                depth = if (activePressed) 3.8.dp else 2.5.dp,
                surfaceColor = wellFill
            )
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
            content()
        }
    }
}

@Composable
fun NeuPillBadge(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalNeuPalette.current
    val tintedWell = lerp(palette.recessed, accentColor, 0.12f)
    val labelColor = if (palette.isDark) lerp(accentColor, palette.textPrimary, 0.22f) else accentColor
    Box(
        modifier = modifier
            .neuInset(cornerRadius = 12.dp, depth = 2.dp, surfaceColor = tintedWell)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor
        )
    }
}

@Composable
fun NeuProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .neuInset(cornerRadius = height / 2, depth = 2.dp)
            .padding(2.dp)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height - 4.dp)
                    .clip(RoundedCornerShape((height - 4.dp) / 2))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.85f), accentColor.copy(alpha = 0.65f))
                        )
                    )
            )
        }
    }
}

@Composable
fun NeuTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val palette = LocalNeuPalette.current
    val textColor = palette.textPrimary
    val hintColor = palette.textSecondary.copy(alpha = 0.68f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .neuInset(cornerRadius = 16.dp, depth = 2.8.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = hintColor
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                keyboardOptions = keyboardOptions,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                textStyle = TextStyle(
                    fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                    fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                    lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                    color = textColor
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
