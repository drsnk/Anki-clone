package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.local.MenuBarSide
import com.example.ui.theme.LocalNeuPalette
import kotlin.math.roundToInt

data class RailButtonSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean = false,
    val accentColor: Color? = null,
    val badgeText: String? = null,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun RepositionableRailBar(
    items: List<RailButtonSpec>,
    side: MenuBarSide,
    verticalBias: Float,
    onSwitchSide: (MenuBarSide) -> Unit,
    onUpdateVerticalBias: (Float) -> Unit,
    onReorderItems: (List<String>) -> Unit,
    railTestTag: String = "vertical_menu_bar",
    modifier: Modifier = Modifier
) {
    val currentItems by rememberUpdatedState(items)
    val currentSide by rememberUpdatedState(side)
    val currentBias by rememberUpdatedState(verticalBias)
    val currentOnReorder by rememberUpdatedState(onReorderItems)
    val currentOnSwitchSide by rememberUpdatedState(onSwitchSide)
    val currentOnUpdateBias by rememberUpdatedState(onUpdateVerticalBias)

    var draggedItemId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var pillHeightPx by remember { mutableIntStateOf(0) }

    val density = LocalDensity.current
    val itemSlotHeightPx = with(density) { 66.dp.toPx() }
    val horizontalSwitchThresholdPx = with(density) { 42.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .width(80.dp)
            .fillMaxHeight()
            .padding(
                start = if (side == MenuBarSide.LEFT) 10.dp else 4.dp,
                end = if (side == MenuBarSide.RIGHT) 10.dp else 4.dp,
                top = 12.dp,
                bottom = 12.dp
            )
            .testTag(railTestTag)
    ) {
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val maxScrollRangePx = (containerHeightPx - pillHeightPx).coerceAtLeast(0f)
        val topOffsetPx = (maxScrollRangePx * verticalBias.coerceIn(0f, 1f)).roundToInt()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, topOffsetPx) }
                .onSizeChanged { pillHeightPx = it.height }
                .neuExtruded(cornerRadius = 26.dp, elevation = 6.dp, blurRadius = 14.dp)
                .padding(vertical = 10.dp, horizontal = 8.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Subtle Pill Drag Handle: drag vertically to reposition bar, drag horizontally or tap to switch Left/Right side
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true),
                        onClick = {
                            val nextSide = if (currentSide == MenuBarSide.LEFT) MenuBarSide.RIGHT else MenuBarSide.LEFT
                            currentOnSwitchSide(nextSide)
                        }
                    )
                    .pointerInput(Unit) {
                        var totalDx = 0f
                        var startBias = currentBias
                        var accumDy = 0f
                        detectDragGestures(
                            onDragStart = {
                                totalDx = 0f
                                accumDy = 0f
                                startBias = currentBias
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                totalDx += dragAmount.x
                                accumDy += dragAmount.y
                                val range = (containerHeightPx - pillHeightPx).coerceAtLeast(120f)
                                val updatedBias = (startBias + (accumDy / range)).coerceIn(0f, 1f)
                                currentOnUpdateBias(updatedBias)

                                if (currentSide == MenuBarSide.LEFT && totalDx > horizontalSwitchThresholdPx) {
                                    currentOnSwitchSide(MenuBarSide.RIGHT)
                                    totalDx = 0f
                                } else if (currentSide == MenuBarSide.RIGHT && totalDx < -horizontalSwitchThresholdPx) {
                                    currentOnSwitchSide(MenuBarSide.LEFT)
                                    totalDx = 0f
                                }
                            }
                        )
                    }
                    .testTag("rail_drag_handle"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                )
            }

            items.forEach { item ->
                val isDraggingThis = draggedItemId == item.id
                RailButtonTile(
                    item = item,
                    isBeingDragged = isDraggingThis,
                    dragTranslationY = if (isDraggingThis) dragOffsetY else 0f,
                    onStartDrag = {
                        draggedItemId = item.id
                        dragOffsetY = 0f
                        dragOffsetX = 0f
                    },
                    onDragDelta = { dx, dy ->
                        if (draggedItemId != item.id) return@RailButtonTile
                        dragOffsetY += dy
                        dragOffsetX += dx

                        // Check if user dragged horizontally across screen to switch bar side
                        if (currentSide == MenuBarSide.LEFT && dragOffsetX > horizontalSwitchThresholdPx * 1.3f) {
                            currentOnSwitchSide(MenuBarSide.RIGHT)
                            dragOffsetX = 0f
                        } else if (currentSide == MenuBarSide.RIGHT && dragOffsetX < -horizontalSwitchThresholdPx * 1.3f) {
                            currentOnSwitchSide(MenuBarSide.LEFT)
                            dragOffsetX = 0f
                        }

                        // Check if dragged vertically enough to swap with neighbor button
                        val list = currentItems.map { it.id }.toMutableList()
                        val currentIndex = list.indexOf(item.id)
                        if (currentIndex != -1) {
                            val slotShift = (dragOffsetY / itemSlotHeightPx).toInt()
                            if (slotShift != 0) {
                                val targetIndex = (currentIndex + slotShift).coerceIn(0, list.lastIndex)
                                if (targetIndex != currentIndex) {
                                    val moved = list.removeAt(currentIndex)
                                    list.add(targetIndex, moved)
                                    currentOnReorder(list)
                                    dragOffsetY -= (targetIndex - currentIndex) * itemSlotHeightPx
                                }
                            }
                        }
                    },
                    onEndDrag = {
                        draggedItemId = null
                        dragOffsetY = 0f
                        dragOffsetX = 0f
                    }
                )
            }
        }
    }
}

@Composable
private fun RailButtonTile(
    item: RailButtonSpec,
    isBeingDragged: Boolean,
    dragTranslationY: Float,
    onStartDrag: () -> Unit,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onEndDrag: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val activeAccent = item.accentColor ?: MaterialTheme.colorScheme.primary
    val contentColor = when {
        item.selected -> activeAccent
        item.accentColor != null -> item.accentColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val dragScale by animateFloatAsState(
        targetValue = if (isBeingDragged) 1.08f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "railItemDragScale"
    )

    val shapeModifier = if (item.selected || isBeingDragged) {
        Modifier.neuInset(cornerRadius = 18.dp, depth = 3.dp, surfaceColor = palette.recessed)
    } else {
        Modifier.neuExtruded(cornerRadius = 18.dp, elevation = 3.dp, blurRadius = 7.dp, surfaceColor = palette.surface)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minWidth = 52.dp, minHeight = 56.dp)
            .zIndex(if (isBeingDragged) 10f else 0f)
            .graphicsLayer {
                translationY = dragTranslationY
                scaleX = dragScale
                scaleY = dragScale
            }
            .then(shapeModifier)
            .then(
                if (isBeingDragged) {
                    Modifier.border(1.5.dp, activeAccent, RoundedCornerShape(18.dp))
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = item.onClick
            )
            .pointerInput(item.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onStartDrag() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    },
                    onDragEnd = { onEndDrag() },
                    onDragCancel = { onEndDrag() }
                )
            }
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(item.testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )

                if (!item.badgeText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(activeAccent.copy(alpha = 0.18f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = activeAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (item.selected) MaterialTheme.colorScheme.onSurface else contentColor,
                fontWeight = if (item.selected || item.accentColor != null) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
