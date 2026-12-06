package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CardState
import com.example.data.model.DeckWithMetrics
import com.example.data.model.Flashcard
import com.example.data.model.ReviewRating
import com.example.ui.components.NeuButton
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.neuExtruded
import com.example.ui.components.neuInset
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingEasyColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.RatingHardColor
import com.example.widget.NeuDeckStudyWidgetProvider
import kotlin.math.abs
import kotlin.math.roundToInt

private data class CardSizePresetSpec(
    val label: String,
    val widthFraction: Float,
    val heightFraction: Float
)

private val CARD_SIZE_PRESETS = listOf(
    CardSizePresetSpec("Compact", 0.88f, 0.48f),
    CardSizePresetSpec("Balanced", 0.94f, 0.62f),
    CardSizePresetSpec("4:3 Card", 0.92f, 0.54f),
    CardSizePresetSpec("Full", 1.00f, 1.00f)
)

@Composable
fun FreeformCardSizeConfigurator(
    widthFraction: Float,
    heightFraction: Float,
    onUpdateDimensions: (width: Float, height: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentWidth by rememberUpdatedState(widthFraction.coerceIn(0.55f, 1.0f))
    val currentHeight by rememberUpdatedState(heightFraction.coerceIn(0.35f, 1.0f))
    val currentOnUpdate by rememberUpdatedState(onUpdateDimensions)

    val widthPercent = (currentWidth * 100).roundToInt()
    val heightPercent = (currentHeight * 100).roundToInt()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AspectRatio,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Freeform Study Card Size",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            NeuPillBadge(
                text = "${widthPercent}% W × ${heightPercent}% H",
                accentColor = MaterialTheme.colorScheme.primary
            )
        }

        // Quick Preset Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CARD_SIZE_PRESETS.forEach { preset ->
                val isSelected = abs(currentWidth - preset.widthFraction) < 0.025f &&
                    abs(currentHeight - preset.heightFraction) < 0.025f
                NeuButton(
                    onClick = { onUpdateDimensions(preset.widthFraction, preset.heightFraction) },
                    accentColor = if (isSelected) MaterialTheme.colorScheme.primary else null,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("card_size_preset_${preset.label.lowercase().replace(" ", "_")}")
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }

        // Interactive 2D Freeform Drag Canvas Preview
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
                .neuInset(cornerRadius = 18.dp, depth = 3.dp)
                .padding(12.dp)
                .testTag("freeform_card_size_stage"),
            contentAlignment = Alignment.Center
        ) {
            val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val density = LocalDensity.current
            val cardW = with(density) { (stageW * currentWidth).toDp() }
            val cardH = with(density) { (stageH * currentHeight).toDp() }

            Box(
                modifier = Modifier
                    .size(width = cardW, height = cardH)
                    .neuExtruded(cornerRadius = 16.dp, elevation = 4.dp, blurRadius = 9.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val nextW = (currentWidth + (dragAmount.x * 1.4f / stageW)).coerceIn(0.55f, 1.0f)
                            val nextH = (currentHeight + (dragAmount.y * 1.4f / stageH)).coerceIn(0.35f, 1.0f)
                            currentOnUpdate(nextW, nextH)
                        }
                    }
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${widthPercent}% × ${heightPercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Drag card or sliders to resize freeform",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // Bottom-right corner resize grip indicator
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .neuInset(cornerRadius = 7.dp, depth = 1.8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenWith,
                        contentDescription = "Freeform Resize Handle",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        // Precision Freeform Width & Height Sliders
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Card Width",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$widthPercent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Slider(
                value = currentWidth,
                onValueChange = { onUpdateDimensions(it.coerceIn(0.55f, 1.0f), currentHeight) },
                valueRange = 0.55f..1.0f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("freeform_card_width_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Card Height",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$heightPercent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Slider(
                value = currentHeight,
                onValueChange = { onUpdateDimensions(currentWidth, it.coerceIn(0.35f, 1.0f)) },
                valueRange = 0.35f..1.0f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("freeform_card_height_slider")
            )
        }
    }
}

@Composable
fun HomeScreenWidgetPluginSectionCard(
    pluginEnabled: Boolean,
    targetDeckId: String,
    decks: List<DeckWithMetrics>,
    allCards: List<Flashcard>,
    onTogglePlugin: (Boolean) -> Unit,
    onSelectTargetDeckId: (String) -> Unit,
    onPinWidgetToHomeScreen: () -> Unit,
    onRateCardFromPreview: (Flashcard, ReviewRating) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNeuPalette.current
    var previewSkipIndex by rememberSaveable { mutableIntStateOf(0) }
    var previewFlipped by rememberSaveable { mutableStateOf(false) }

    val matchingCards = remember(allCards, targetDeckId) {
        val now = System.currentTimeMillis()
        val pool = allCards.filter { card ->
            !card.suspended && (targetDeckId.isBlank() || card.deckId == targetDeckId)
        }
        val due = pool.filter { it.isDue(now) }.sortedWith(
            compareBy<Flashcard> {
                when (it.cardStateEnum()) {
                    CardState.LEARNING, CardState.RELEARNING -> 0
                    CardState.REVIEW -> 1
                    CardState.NEW -> 2
                }
            }.thenBy { it.dueAtMillis }
        )
        due.ifEmpty { pool }
    }

    val dueCount = remember(allCards, targetDeckId) {
        val now = System.currentTimeMillis()
        allCards.count { card ->
            !card.suspended && (targetDeckId.isBlank() || card.deckId == targetDeckId) && card.isDue(now)
        }
    }

    val activePreviewCard = remember(matchingCards, previewSkipIndex) {
        if (matchingCards.isEmpty()) null else matchingCards[previewSkipIndex.mod(matchingCards.size)]
    }

    NeuCard(
        cornerRadius = 24.dp,
        elevation = 6.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("widget_plugin_section_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Section Title + Resource Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Home Screen Widget Plugin",
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                NeuPillBadge(
                    text = if (pluginEnabled) "PLUGIN ON" else "0 RAM/CPU",
                    accentColor = if (pluginEnabled) RatingGoodColor else MaterialTheme.colorScheme.secondary
                )
            }

            // Plugin Master Power Toggle Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuInset(cornerRadius = 16.dp, depth = 2.6.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (pluginEnabled) Icons.Default.Memory else Icons.Default.BatterySaver,
                            contentDescription = null,
                            tint = if (pluginEnabled) RatingGoodColor else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (pluginEnabled) "Widget Process Enabled" else "Widget Process Unloaded",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(
                        text = if (pluginEnabled) {
                            "Event-driven OS receiver active (0 background polling). Turn off anytime to unload."
                        } else {
                            "Receiver disabled in Android PackageManager — uses 0 RAM, 0 CPU, and 0 battery."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = pluginEnabled,
                    onCheckedChange = onTogglePlugin,
                    modifier = Modifier.testTag("widget_plugin_master_switch")
                )
            }

            // Expanded Widget Controls & Interactive Home Screen Widget Simulator when Plugin is ON
            AnimatedVisibility(
                visible = pluginEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // Deck / Subdeck Target Filter for Home Screen Widget
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Widget Deck Filter",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val allSelected = targetDeckId.isBlank()
                            NeuButton(
                                onClick = {
                                    onSelectTargetDeckId("")
                                    previewFlipped = false
                                    previewSkipIndex = 0
                                },
                                accentColor = if (allSelected) MaterialTheme.colorScheme.primary else null,
                                cornerRadius = 12.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text("All Decks", style = MaterialTheme.typography.labelSmall)
                            }

                            decks.forEach { metric ->
                                val isDeckSelected = targetDeckId == metric.deck.id
                                val shortName = metric.deck.name.replace("::", " ▸ ")
                                NeuButton(
                                    onClick = {
                                        onSelectTargetDeckId(metric.deck.id)
                                        previewFlipped = false
                                        previewSkipIndex = 0
                                    },
                                    accentColor = if (isDeckSelected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "$shortName (${metric.totalDueNow})",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Pin to Home Screen Button
                    NeuButton(
                        onClick = onPinWidgetToHomeScreen,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_widget_to_homescreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Widgets,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Add Widget to Home Screen",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    // Interactive Live Widget Revision Preview (mirrors the exact Home Screen Widget behavior)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuInset(cornerRadius = 20.dp, depth = 3.2.dp)
                            .padding(14.dp)
                            .testTag("interactive_widget_preview"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val currentDeckTitle = decks
                            .firstOrNull { it.deck.id == targetDeckId }
                            ?.deck?.name?.substringAfterLast("::")
                            ?: "All Decks"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NeuPillBadge(
                                text = "WIDGET LIVE PREVIEW • $currentDeckTitle",
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                            NeuPillBadge(
                                text = if (dueCount > 0) "$dueCount DUE" else "${matchingCards.size} CRAM",
                                accentColor = RatingGoodColor
                            )
                        }

                        if (activePreviewCard == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No cards available in selected deck.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val promptText = remember(activePreviewCard) {
                                NeuDeckStudyWidgetProvider.formatCardFrontForWidget(activePreviewCard)
                            }
                            val answerText = remember(activePreviewCard) {
                                NeuDeckStudyWidgetProvider.formatCardBackForWidget(activePreviewCard)
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surface.copy(alpha = 0.65f))
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { previewFlipped = !previewFlipped }
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (previewFlipped) "ANSWER • RATE BELOW" else "PROMPT • TAP TO FLIP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (previewFlipped) RatingGoodColor else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (previewFlipped) answerText else promptText,
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (previewFlipped) "Prompt: $promptText"
                                    else "EF ${String.format("%.2f", activePreviewCard.easeFactor)} • Interval ${activePreviewCard.intervalDays}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!previewFlipped) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NeuButton(
                                        onClick = { previewFlipped = true },
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        cornerRadius = 12.dp,
                                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("widget_preview_flip_button")
                                    ) {
                                        Text("Flip Answer", style = MaterialTheme.typography.labelMedium)
                                    }
                                    NeuButton(
                                        onClick = {
                                            previewFlipped = false
                                            previewSkipIndex += 1
                                        },
                                        cornerRadius = 12.dp,
                                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 12.dp),
                                        modifier = Modifier.testTag("widget_preview_next_button")
                                    ) {
                                        Text("Next ▸", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        Triple("Again", ReviewRating.AGAIN, RatingAgainColor),
                                        Triple("Hard", ReviewRating.HARD, RatingHardColor),
                                        Triple("Good", ReviewRating.GOOD, RatingGoodColor),
                                        Triple("Easy", ReviewRating.EASY, RatingEasyColor)
                                    ).forEach { (label, rating, color) ->
                                        NeuButton(
                                            onClick = {
                                                onRateCardFromPreview(activePreviewCard, rating)
                                                previewFlipped = false
                                            },
                                            accentColor = color,
                                            cornerRadius = 12.dp,
                                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("widget_preview_rate_${label.lowercase()}")
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
