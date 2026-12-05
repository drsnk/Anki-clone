package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeckWithMetrics
import com.example.data.model.FlashcardDeck
import com.example.ui.BannerMessage
import com.example.ui.components.NeuButton
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuProgressBar
import com.example.ui.components.NeuTextField
import com.example.ui.components.neuInset
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingEasyColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.RatingHardColor
import kotlin.math.roundToInt

fun parseAccentHex(hex: String, fallback: Color): Color {
    val clean = hex.trim().uppercase()
    if (clean == "#4A56E2" || clean == "#6C5CE7" || clean == "#7D8BFF") {
        return fallback
    }
    return try {
        Color(android.graphics.Color.parseColor(clean))
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun DecksScreen(
    decks: List<DeckWithMetrics>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isBusy: Boolean,
    bannerMessage: BannerMessage?,
    onDismissBanner: () -> Unit,
    onStartStudy: (deckId: String, cramMode: Boolean) -> Unit,
    onOpenDeckInBrowser: (deckId: String) -> Unit,
    onCreateDeck: (name: String, description: String, accentHex: String) -> Unit,
    onUpdateDeck: (deckId: String, name: String, description: String, accentHex: String) -> Unit,
    onDeleteDeck: (FlashcardDeck) -> Unit,
    onAddCardToDeck: (deckId: String, front: String, back: String, noteType: String, tags: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDeckDialog by rememberSaveable { mutableStateOf(false) }
    var editingDeck by remember { mutableStateOf<FlashcardDeck?>(null) }
    var quickAddCardDeck by remember { mutableStateOf<FlashcardDeck?>(null) }

    val totalDueToday = remember(decks) { decks.sumOf { it.totalDueNow } }
    val totalCardsCount = remember(decks) { decks.sumOf { it.totalCards } }
    val totalMasteredCount = remember(decks) { decks.sumOf { it.masteredCards } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("decks_list"),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Clean Top Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Decks",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                NeuButton(
                    onClick = { showCreateDeckDialog = true },
                    accentColor = MaterialTheme.colorScheme.primary,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("create_deck_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "New Deck",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // 2. Notification / Package Status Banner
        if (bannerMessage != null || isBusy) {
            item {
                NeuCard(
                    cornerRadius = 20.dp,
                    elevation = 4.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Processing package...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else if (bannerMessage != null) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (bannerMessage.isError) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.secondary
                                    )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bannerMessage.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (bannerMessage.isError) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = bannerMessage.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            NeuIconButton(
                                onClick = onDismissBanner,
                                size = 34.dp
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Summary Metrics Card (No import/export buttons here)
        item {
            NeuCard(
                cornerRadius = 24.dp,
                elevation = 6.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuInset(cornerRadius = 16.dp, depth = 3.dp)
                        .padding(vertical = 12.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MetricStatColumn(
                        label = "DUE",
                        value = totalDueToday.toString(),
                        color = MaterialTheme.colorScheme.primary
                    )
                    MetricStatColumn(
                        label = "CARDS",
                        value = totalCardsCount.toString(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    MetricStatColumn(
                        label = "MATURE",
                        value = totalMasteredCount.toString(),
                        color = RatingGoodColor
                    )
                }
            }
        }

        // 4. Search Input
        item {
            NeuTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Search decks...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = Modifier.testTag("deck_search_input")
            )
        }

        // 5. Deck List
        if (decks.isEmpty()) {
            item {
                NeuCard(
                    cornerRadius = 24.dp,
                    elevation = 6.dp,
                    contentPadding = PaddingValues(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_deck_1796409608467),
                            contentDescription = "Empty deck",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Text(
                            text = "No Decks",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
            }
        } else {
            items(items = decks, key = { it.deck.id }) { item ->
                NeuDeckItemCard(
                    metrics = item,
                    onStudyClick = { cram -> onStartStudy(item.deck.id, cram) },
                    onBrowseCardsClick = { onOpenDeckInBrowser(item.deck.id) },
                    onQuickAddCardClick = { quickAddCardDeck = item.deck },
                    onEditDeckClick = { editingDeck = item.deck },
                    onDeleteDeckClick = { onDeleteDeck(item.deck) }
                )
            }
        }
    }

    if (showCreateDeckDialog) {
        DeckEditorDialog(
            initialDeck = null,
            onDismiss = { showCreateDeckDialog = false },
            onConfirm = { name, desc, accent ->
                onCreateDeck(name, desc, accent)
                showCreateDeckDialog = false
            }
        )
    }

    editingDeck?.let { target ->
        DeckEditorDialog(
            initialDeck = target,
            onDismiss = { editingDeck = null },
            onConfirm = { name, desc, accent ->
                onUpdateDeck(target.id, name, desc, accent)
                editingDeck = null
            }
        )
    }

    quickAddCardDeck?.let { targetDeck ->
        CardEditorDialog(
            deckName = targetDeck.name,
            initialCard = null,
            onDismiss = { quickAddCardDeck = null },
            onConfirm = { front, back, noteType, tags, _ ->
                onAddCardToDeck(targetDeck.id, front, back, noteType, tags)
                quickAddCardDeck = null
            }
        )
    }
}

@Composable
private fun MetricStatColumn(
    label: String,
    value: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = color,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NeuDeckItemCard(
    metrics: DeckWithMetrics,
    onStudyClick: (cramMode: Boolean) -> Unit,
    onBrowseCardsClick: () -> Unit,
    onQuickAddCardClick: () -> Unit,
    onEditDeckClick: () -> Unit,
    onDeleteDeckClick: () -> Unit
) {
    val deck = metrics.deck
    val accentColor = parseAccentHex(deck.accentHex, MaterialTheme.colorScheme.primary)
    val hasDue = metrics.totalDueNow > 0

    var isActionsRevealed by rememberSaveable(deck.id) { mutableStateOf(false) }
    var horizontalDragOffset by remember { mutableFloatStateOf(0f) }

    val animatedSwipeOffset by animateFloatAsState(
        targetValue = horizontalDragOffset,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "deckSwipeOffset"
    )

    NeuCard(
        cornerRadius = 24.dp,
        elevation = 6.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = {
            if (!isActionsRevealed && metrics.totalCards > 0) {
                onStudyClick(!hasDue)
            } else {
                isActionsRevealed = !isActionsRevealed
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(deck.id) {
                var cumulativeDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        cumulativeDrag = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        cumulativeDrag += dragAmount
                        horizontalDragOffset = (cumulativeDrag * 0.35f).coerceIn(-48f, 16f)
                        if (cumulativeDrag < -28f && !isActionsRevealed) {
                            isActionsRevealed = true
                        } else if (cumulativeDrag > 28f && isActionsRevealed) {
                            isActionsRevealed = false
                        }
                    },
                    onDragEnd = {
                        horizontalDragOffset = 0f
                    },
                    onDragCancel = {
                        horizontalDragOffset = 0f
                    }
                )
            }
            .testTag("deck_card_${deck.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(animatedSwipeOffset.roundToInt(), 0) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = deck.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
                NeuPillBadge(
                    text = ".${deck.sourceFormat.uppercase()}",
                    accentColor = accentColor
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuInset(cornerRadius = 14.dp, depth = 2.5.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QueueBadgeItem(label = "NEW", count = metrics.newCards, color = RatingEasyColor)
                QueueBadgeItem(label = "LEARN", count = metrics.learningCards, color = RatingHardColor)
                QueueBadgeItem(label = "REVIEW", count = metrics.reviewDueCards, color = RatingGoodColor)
                QueueBadgeItem(
                    label = "TOTAL",
                    count = metrics.totalCards,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            NeuProgressBar(
                progress = metrics.masteryRatio,
                accentColor = accentColor,
                height = 8.dp
            )

            // Action buttons revealed ONLY when user swipes right-to-left on the deck
            AnimatedVisibility(
                visible = isActionsRevealed,
                enter = expandVertically() + slideInHorizontally(initialOffsetX = { it / 3 }) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeuButton(
                        onClick = { onStudyClick(!hasDue) },
                        enabled = metrics.totalCards > 0,
                        accentColor = if (hasDue) accentColor else null,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("study_deck_button_${deck.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                metrics.totalCards == 0 -> "Empty"
                                hasDue -> "Study (${metrics.totalDueNow})"
                                else -> "Practice (${metrics.totalCards})"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    NeuIconButton(
                        onClick = onQuickAddCardClick,
                        size = 44.dp,
                        modifier = Modifier.testTag("add_card_button_${deck.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Card",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    NeuIconButton(
                        onClick = onBrowseCardsClick,
                        size = 44.dp,
                        modifier = Modifier.testTag("browse_deck_button_${deck.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Style,
                            contentDescription = "Browse Cards",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    NeuIconButton(
                        onClick = onEditDeckClick,
                        size = 44.dp
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Deck",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    NeuIconButton(
                        onClick = onDeleteDeckClick,
                        size = 44.dp,
                        contentColor = RatingAgainColor
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Deck",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueBadgeItem(
    label: String,
    count: Int,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DeckEditorDialog(
    initialDeck: FlashcardDeck?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, accentHex: String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialDeck?.name ?: "") }
    var description by rememberSaveable { mutableStateOf(initialDeck?.description ?: "") }
    val paletteHexes = listOf("#0284C7", "#0D9488", "#D97706", "#E05A47", "#16A34A", "#0891B2")
    val defaultInitialHex = initialDeck?.accentHex?.takeIf {
        val u = it.uppercase()
        u != "#4A56E2" && u != "#6C5CE7"
    } ?: paletteHexes.first()
    var selectedHex by rememberSaveable { mutableStateOf(defaultInitialHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialDeck == null) "New Deck" else "Edit Deck",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NeuTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "Deck Name",
                    modifier = Modifier.testTag("dialog_deck_name_input")
                )
                NeuTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = "Notes (optional)",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.testTag("dialog_deck_desc_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    paletteHexes.forEach { hex ->
                        val c = parseAccentHex(hex, MaterialTheme.colorScheme.primary)
                        val isSelected = selectedHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 36.dp else 30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .clickable { selectedHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NeuButton(
                onClick = { onConfirm(name, description, selectedHex) },
                enabled = name.isNotBlank(),
                accentColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier.testTag("dialog_deck_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
