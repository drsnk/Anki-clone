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
import androidx.compose.ui.unit.sp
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
    val showLabel: Boolean = false,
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
    secondaryItems: List<RailButtonSpec> = emptyList(),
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
    val itemSlotHeightPx = with(density) { 52.dp.toPx() }
    val horizontalSwitchThresholdPx = with(density) { 38.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .width(60.dp)
            .fillMaxHeight()
            .padding(
                start = if (side == MenuBarSide.LEFT) 6.dp else 2.dp,
                end = if (side == MenuBarSide.RIGHT) 6.dp else 2.dp,
                top = 10.dp,
                bottom = 10.dp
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
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Primary Menubar Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuExtruded(cornerRadius = 20.dp, elevation = 5.dp, blurRadius = 11.dp)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Compact Pill Drag Handle: drag vertically to reposition bar, drag horizontally or tap to switch Left/Right side
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(9.dp))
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
                            .width(22.dp)
                            .height(3.5.dp)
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

                            if (currentSide == MenuBarSide.LEFT && dragOffsetX > horizontalSwitchThresholdPx * 1.3f) {
                                currentOnSwitchSide(MenuBarSide.RIGHT)
                                dragOffsetX = 0f
                            } else if (currentSide == MenuBarSide.RIGHT && dragOffsetX < -horizontalSwitchThresholdPx * 1.3f) {
                                currentOnSwitchSide(MenuBarSide.LEFT)
                                dragOffsetX = 0f
                            }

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

            // Dedicated Search & Add Section aligned with the menubar alignment and size
            if (secondaryItems.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuExtruded(cornerRadius = 20.dp, elevation = 5.dp, blurRadius = 11.dp)
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("rail_secondary_section"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    secondaryItems.forEach { item ->
                        RailButtonTile(
                            item = item,
                            isBeingDragged = false,
                            dragTranslationY = 0f,
                            onStartDrag = {},
                            onDragDelta = { dx, _ ->
                                dragOffsetX += dx
                                if (currentSide == MenuBarSide.LEFT && dragOffsetX > horizontalSwitchThresholdPx * 1.3f) {
                                    currentOnSwitchSide(MenuBarSide.RIGHT)
                                    dragOffsetX = 0f
                                } else if (currentSide == MenuBarSide.RIGHT && dragOffsetX < -horizontalSwitchThresholdPx * 1.3f) {
                                    currentOnSwitchSide(MenuBarSide.LEFT)
                                    dragOffsetX = 0f
                                }
                            },
                            onEndDrag = {
                                dragOffsetX = 0f
                            }
                        )
                    }
                }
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
        else -> palette.textSecondary
    }

    val dragScale by animateFloatAsState(
        targetValue = if (isBeingDragged) 1.06f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "railItemDragScale"
    )

    val wellFill = when {
        item.selected || isBeingDragged -> androidx.compose.ui.graphics.lerp(
            palette.recessed,
            activeAccent,
            0.18f
        )
        item.accentColor != null -> androidx.compose.ui.graphics.lerp(
            palette.recessed,
            item.accentColor,
            0.09f
        )
        else -> palette.recessed
    }

    val wellDepth = if (item.selected || isBeingDragged) 3.4.dp else 2.4.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minWidth = 44.dp, minHeight = 46.dp)
            .zIndex(if (isBeingDragged) 10f else 0f)
            .graphicsLayer {
                translationY = dragTranslationY
                scaleX = dragScale
                scaleY = dragScale
            }
            .neuInset(
                cornerRadius = 14.dp,
                depth = wellDepth,
                surfaceColor = wellFill
            )
            .clip(RoundedCornerShape(14.dp))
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
            .padding(horizontal = 2.dp, vertical = 6.dp)
            .testTag(item.testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label.ifBlank { item.id },
                    tint = contentColor,
                    modifier = Modifier.size(if (item.showLabel && item.label.isNotBlank()) 18.dp else 22.dp)
                )

                if (!item.badgeText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(activeAccent.copy(alpha = 0.20f))
                            .padding(horizontal = 3.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = item.badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 9.sp),
                            color = activeAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (item.showLabel && item.label.isNotBlank()) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 11.sp),
                    color = if (item.selected) MaterialTheme.colorScheme.onSurface else contentColor,
                    fontWeight = if (item.selected || item.accentColor != null) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
