package com.example.ui.components

import android.graphics.BlurMaskFilter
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.ThemeStyle

/**
 * Adaptive surface modifier supporting both Neuromorphic (extruded dual-sided soft shadows)
 * and Glassmorphic (translucent frosted glass with specular gradient border and ambient glow).
 */
fun Modifier.neuExtruded(
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 7.dp,
    blurRadius: Dp = 14.dp,
    surfaceColor: Color? = null
): Modifier = composed {
    val palette = LocalNeuPalette.current
    val shape = RoundedCornerShape(cornerRadius)

    if (palette.style == ThemeStyle.GLASSMORPHIC) {
        val baseFill = surfaceColor ?: palette.surface
        val isAccentFill = surfaceColor != null && surfaceColor != palette.surface && surfaceColor != palette.recessed
        val topGlassAlpha = when {
            isAccentFill -> 0.88f
            palette.isDark -> 0.62f
            else -> 0.72f
        }
        val bottomGlassAlpha = when {
            isAccentFill -> 0.76f
            palette.isDark -> 0.42f
            else -> 0.52f
        }
        val borderStart = if (palette.isDark) Color.White.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.92f)
        val borderMid = if (palette.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.35f)
        val borderEnd = if (palette.isDark) palette.ambientGlowPrimary else Color.White.copy(alpha = 0.65f)
        val shadowTint = palette.darkShadow.copy(alpha = if (palette.isDark) 0.55f else 0.45f)

        this
            .drawBehind {
                val offsetPx = (elevation * 0.85f).toPx()
                val blurPx = (blurRadius * 1.2f).toPx().coerceAtLeast(1f)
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
                        left = offsetPx * 0.4f,
                        top = offsetPx,
                        right = size.width + offsetPx * 0.4f,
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
                        baseFill.copy(alpha = topGlassAlpha),
                        baseFill.copy(alpha = bottomGlassAlpha)
                    ),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape = shape
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(borderStart, borderMid, borderEnd),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape = shape
            )
    } else {
        val fill = surfaceColor ?: palette.surface
        val lightShadow = palette.highlightShadow
        val darkShadow = palette.darkShadow
        val rimTopColor = if (palette.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f)
        val rimBottomColor = if (palette.isDark) Color.Black.copy(alpha = 0.30f) else darkShadow.copy(alpha = 0.35f)

        this
            .drawBehind {
                val offsetPx = elevation.toPx()
                val blurPx = blurRadius.toPx().coerceAtLeast(1f)
                val radiusPx = cornerRadius.toPx()

                drawIntoCanvas { canvas ->
                    val lightPaint = Paint().apply {
                        asFrameworkPaint().apply {
                            isAntiAlias = true
                            color = lightShadow.copy(alpha = if (palette.isDark) 0.55f else 0.92f).toArgb()
                            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                        }
                    }
                    val darkPaint = Paint().apply {
                        asFrameworkPaint().apply {
                            isAntiAlias = true
                            color = darkShadow.copy(alpha = if (palette.isDark) 0.78f else 0.88f).toArgb()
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
            .background(fill, shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(rimTopColor, Color.Transparent, rimBottomColor),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape = shape
            )
    }
}

/**
 * Adaptive recessed well modifier supporting both Neuromorphic inner bevels
 * and Glassmorphic translucent smoked wells.
 */
fun Modifier.neuInset(
    cornerRadius: Dp = 18.dp,
    depth: Dp = 4.dp,
    surfaceColor: Color? = null
): Modifier = composed {
    val palette = LocalNeuPalette.current
    val fill = surfaceColor ?: palette.recessed
    val shape = RoundedCornerShape(cornerRadius)

    if (palette.style == ThemeStyle.GLASSMORPHIC) {
        val wellAlpha = if (palette.isDark) 0.45f else 0.52f
        val rimStart = if (palette.isDark) Color.Black.copy(alpha = 0.45f) else palette.darkShadow.copy(alpha = 0.55f)
        val rimEnd = if (palette.isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.85f)

        this
            .clip(shape)
            .background(fill.copy(alpha = wellAlpha), shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(rimStart, rimEnd),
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
            .drawWithContent {
                drawContent()
                val depthPx = depth.toPx()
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
                            strokeWidth = depthPx * 2.1f
                            color = darkShadow.copy(alpha = if (palette.isDark) 0.85f else 0.78f).toArgb()
                            maskFilter = BlurMaskFilter(depthPx * 1.8f, BlurMaskFilter.Blur.NORMAL)
                        }
                    }
                    canvas.drawRoundRect(
                        left = -depthPx,
                        top = -depthPx,
                        right = size.width + depthPx * 1.4f,
                        bottom = size.height + depthPx * 1.4f,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                        paint = darkInnerPaint
                    )

                    val lightInnerPaint = Paint().apply {
                        asFrameworkPaint().apply {
                            isAntiAlias = true
                            style = android.graphics.Paint.Style.STROKE
                            strokeWidth = depthPx * 1.8f
                            color = lightShadow.copy(alpha = if (palette.isDark) 0.55f else 0.90f).toArgb()
                            maskFilter = BlurMaskFilter(depthPx * 1.6f, BlurMaskFilter.Blur.NORMAL)
                        }
                    }
                    canvas.drawRoundRect(
                        left = -depthPx * 1.4f,
                        top = -depthPx * 1.4f,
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
    elevation: Dp = 6.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "neuCardScale"
    )
    val effectiveElevation = if (onClick != null && isPressed) (elevation * 0.45f) else elevation

    val baseModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .neuExtruded(
            cornerRadius = cornerRadius,
            elevation = effectiveElevation,
            blurRadius = effectiveElevation * 2f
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

    Box(
        modifier = finalModifier.padding(contentPadding),
        content = content
    )
}

@Composable
fun NeuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color? = null,
    contentColor: Color? = null,
    cornerRadius: Dp = 18.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "neuButtonScale"
    )
    val palette = LocalNeuPalette.current
    val bgColor = when {
        !enabled -> palette.recessed
        accentColor != null -> accentColor
        else -> palette.surface
    }
    val fgColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        contentColor != null -> contentColor
        accentColor != null -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }

    val shapeModifier = if (isPressed && enabled) {
        Modifier.neuInset(cornerRadius = cornerRadius, depth = 3.dp, surfaceColor = bgColor)
    } else {
        Modifier.neuExtruded(cornerRadius = cornerRadius, elevation = 5.dp, blurRadius = 11.dp, surfaceColor = bgColor)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(shapeModifier)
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

@Composable
fun NeuIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    pressed: Boolean = false,
    accentColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val activePressed = pressed || isPressed
    val palette = LocalNeuPalette.current
    val fill = accentColor ?: palette.surface

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (activePressed) {
                    Modifier.neuInset(cornerRadius = size / 2, depth = 3.dp, surfaceColor = fill)
                } else {
                    Modifier.neuExtruded(cornerRadius = size / 2, elevation = 4.dp, blurRadius = 9.dp, surfaceColor = fill)
                }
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
        CompositionLocalProvider(LocalContentColor provides contentColor) {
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
    Box(
        modifier = modifier
            .neuInset(cornerRadius = 12.dp, depth = 2.dp, surfaceColor = palette.recessed)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor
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
                            colors = listOf(accentColor, accentColor.copy(alpha = 0.78f))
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
    val textColor = MaterialTheme.colorScheme.onSurface
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .neuInset(cornerRadius = 16.dp, depth = 3.dp)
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
