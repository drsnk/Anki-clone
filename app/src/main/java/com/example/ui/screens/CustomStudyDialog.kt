package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.anki.ImageOcclusionHelper
import com.example.data.model.CardState
import com.example.data.model.DeckWithMetrics
import com.example.data.model.Flashcard
import com.example.ui.components.NeuButton
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuTextField
import com.example.ui.components.neuInset
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingEasyColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.RatingHardColor

enum class StudyOrderStrategy(val label: String) {
    DUE_FIRST("Due First"),
    SHUFFLED("Random"),
    HARDEST_FIRST("Hardest"),
    NEWEST_FIRST("Newest")
}

data class CustomStudyConfig(
    val selectedDeckIds: List<String>,
    val sessionTitle: String,
    val cardLimit: Int,
    val onlyDueNow: Boolean,
    val includeNew: Boolean,
    val includeLearning: Boolean,
    val includeReview: Boolean,
    val onlyStruggling: Boolean,
    val includeBasic: Boolean,
    val includeCloze: Boolean,
    val includeImageOcclusion: Boolean,
    val selectedTags: Set<String>,
    val orderStrategy: StudyOrderStrategy
)

/**
 * Evaluates and orders flashcards matching [config] so both the live preview counter
 * in [CustomStudyDialog] and the session launcher in [com.example.ui.NeuDeckViewModel]
 * use identical filter logic.
 */
fun filterCardsForCustomStudy(
    allCards: List<Flashcard>,
    config: CustomStudyConfig,
    nowMillis: Long = System.currentTimeMillis()
): List<Flashcard> {
    if (config.selectedDeckIds.isEmpty()) return emptyList()
    val deckSet = config.selectedDeckIds.toSet()

    val filtered = allCards.filter { card ->
        if (card.suspended || card.deckId !in deckSet) return@filter false

        // 1. Due filter
        if (config.onlyDueNow && !card.isDue(nowMillis)) return@filter false

        // 2. State filter
        val st = card.cardStateEnum()
        val stateMatch = when (st) {
            CardState.NEW -> config.includeNew
            CardState.LEARNING, CardState.RELEARNING -> config.includeLearning
            CardState.REVIEW -> config.includeReview
        }
        if (!stateMatch) return@filter false

        // 3. Struggling / Lapsed filter
        if (config.onlyStruggling && card.lapses == 0L && card.easeFactor >= 2.25) {
            return@filter false
        }

        // 4. Note type filter
        val isIo = card.noteType == "image_occlusion" || ImageOcclusionHelper.isImageOcclusionSyntax(card.front)
        val isCloze = !isIo && card.noteType == "cloze"
        val isBasic = !isIo && !isCloze
        val typeMatch = (isBasic && config.includeBasic) ||
            (isCloze && config.includeCloze) ||
            (isIo && config.includeImageOcclusion)
        if (!typeMatch) return@filter false

        // 5. Optional tag filter
        if (config.selectedTags.isNotEmpty()) {
            val cardTagsLower = card.tags.map { it.lowercase() }.toSet()
            if (config.selectedTags.none { it.lowercase() in cardTagsLower }) {
                return@filter false
            }
        }

        true
    }

    val ordered = when (config.orderStrategy) {
        StudyOrderStrategy.DUE_FIRST -> filtered.sortedWith(
            compareBy<Flashcard> {
                when (it.cardStateEnum()) {
                    CardState.LEARNING, CardState.RELEARNING -> 0
                    CardState.REVIEW -> 1
                    CardState.NEW -> 2
                }
            }.thenBy { it.dueAtMillis }
        )
        StudyOrderStrategy.SHUFFLED -> filtered.shuffled()
        StudyOrderStrategy.HARDEST_FIRST -> filtered.sortedWith(
            compareByDescending<Flashcard> { it.lapses }
                .thenBy { it.easeFactor }
                .thenBy { it.intervalDays }
        )
        StudyOrderStrategy.NEWEST_FIRST -> filtered.sortedByDescending { it.createdAtMillis }
    }

    return if (config.cardLimit <= 0 || config.cardLimit >= 9999) {
        ordered
    } else {
        ordered.take(config.cardLimit)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomStudyDialog(
    decks: List<DeckWithMetrics>,
    allCards: List<Flashcard>,
    onDismiss: () -> Unit,
    onStartCustomStudy: (CustomStudyConfig) -> Unit
) {
    val palette = LocalNeuPalette.current
    val deckTreeRoots = remember(decks) { buildDeckTree(decks) }
    val allAvailableDeckIds = remember(decks) { decks.map { it.deck.id } }

    // By default, select all decks so the user can immediately study or narrow down specific decks/subdecks
    var selectedDeckIds by remember(allAvailableDeckIds) {
        mutableStateOf(allAvailableDeckIds.toSet())
    }
    var deckFilterQuery by rememberSaveable { mutableStateOf("") }
    val expandedNodes = remember { mutableStateMapOf<String, Boolean>() }

    // Card count limit (presets: 10, 20, 30, 50, 100, All = 9999)
    var cardLimit by rememberSaveable { mutableIntStateOf(20) }

    // Filter toggles
    var onlyDueNow by rememberSaveable { mutableStateOf(false) }
    var includeNew by rememberSaveable { mutableStateOf(true) }
    var includeLearning by rememberSaveable { mutableStateOf(true) }
    var includeReview by rememberSaveable { mutableStateOf(true) }
    var onlyStruggling by rememberSaveable { mutableStateOf(false) }

    var includeBasic by rememberSaveable { mutableStateOf(true) }
    var includeCloze by rememberSaveable { mutableStateOf(true) }
    var includeImageOcclusion by rememberSaveable { mutableStateOf(true) }

    var selectedTags by remember { mutableStateOf(emptySet<String>()) }
    var orderStrategy by rememberSaveable { mutableStateOf(StudyOrderStrategy.DUE_FIRST) }

    // Available tags across currently selected decks
    val availableTags by remember(allCards, selectedDeckIds) {
        derivedStateOf {
            allCards
                .asSequence()
                .filter { !it.suspended && it.deckId in selectedDeckIds }
                .flatMap { it.tags.asSequence() }
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .groupingBy { it.lowercase() }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(12)
                .map { it.key }
        }
    }

    val sessionTitle by remember(decks, selectedDeckIds) {
        derivedStateOf {
            when {
                selectedDeckIds.isEmpty() -> "Custom Study"
                selectedDeckIds.size == allAvailableDeckIds.size && allAvailableDeckIds.size > 1 -> "All Decks"
                selectedDeckIds.size == 1 -> {
                    val singleId = selectedDeckIds.first()
                    decks.firstOrNull { it.deck.id == singleId }?.deck?.name?.substringAfterLast("::") ?: "Custom Study"
                }
                else -> "${selectedDeckIds.size} Subdecks"
            }
        }
    }

    val currentConfig = remember(
        selectedDeckIds,
        sessionTitle,
        cardLimit,
        onlyDueNow,
        includeNew,
        includeLearning,
        includeReview,
        onlyStruggling,
        includeBasic,
        includeCloze,
        includeImageOcclusion,
        selectedTags,
        orderStrategy
    ) {
        CustomStudyConfig(
            selectedDeckIds = selectedDeckIds.toList(),
            sessionTitle = sessionTitle,
            cardLimit = cardLimit,
            onlyDueNow = onlyDueNow,
            includeNew = includeNew,
            includeLearning = includeLearning,
            includeReview = includeReview,
            onlyStruggling = onlyStruggling,
            includeBasic = includeBasic,
            includeCloze = includeCloze,
            includeImageOcclusion = includeImageOcclusion,
            selectedTags = selectedTags,
            orderStrategy = orderStrategy
        )
    }

    // Total matching pool before applying cardLimit, plus final queue size after limit
    val totalMatchingPoolCount by remember(allCards, currentConfig) {
        derivedStateOf {
            filterCardsForCustomStudy(
                allCards = allCards,
                config = currentConfig.copy(cardLimit = 9999)
            ).size
        }
    }
    val effectiveStudyCount = remember(totalMatchingPoolCount, cardLimit) {
        if (cardLimit >= 9999) totalMatchingPoolCount else minOf(totalMatchingPoolCount, cardLimit)
    }

    val visibleTreeNodes = remember(deckTreeRoots, expandedNodes.toMap(), deckFilterQuery) {
        val result = mutableListOf<DeckTreeNode>()
        val query = deckFilterQuery.trim().lowercase()
        fun matchesOrDescendantMatches(node: DeckTreeNode): Boolean {
            if (query.isBlank()) return true
            if (node.title.lowercase().contains(query) || node.fullPath.lowercase().contains(query)) return true
            return node.children.any { matchesOrDescendantMatches(it) }
        }
        fun visit(node: DeckTreeNode) {
            if (!matchesOrDescendantMatches(node)) return
            result.add(node)
            val expanded = query.isNotBlank() || (expandedNodes[node.fullPath] ?: true)
            if (node.children.isNotEmpty() && expanded) {
                node.children.forEach { visit(it) }
            }
        }
        deckTreeRoots.forEach { visit(it) }
        result
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        NeuCard(
            cornerRadius = 28.dp,
            elevation = 8.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("custom_study_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                                .size(36.dp)
                                .neuInset(cornerRadius = 18.dp, depth = 2.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Custom Study",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "$effectiveStudyCount of $totalMatchingPoolCount matching cards",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    NeuIconButton(
                        onClick = onDismiss,
                        size = 38.dp,
                        modifier = Modifier.testTag("close_custom_study_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Scrollable Filter Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Number of Cards Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Number of Cards",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NeuIconButton(
                                    onClick = {
                                        val base = if (cardLimit >= 9999) totalMatchingPoolCount.coerceAtLeast(10) else cardLimit
                                        cardLimit = (base - 5).coerceAtLeast(5)
                                    },
                                    size = 30.dp,
                                    modifier = Modifier.testTag("decrease_card_limit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = "Decrease cards",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                NeuPillBadge(
                                    text = if (cardLimit >= 9999) "ALL ($totalMatchingPoolCount)" else "$cardLimit CARDS",
                                    accentColor = MaterialTheme.colorScheme.primary
                                )
                                NeuIconButton(
                                    onClick = {
                                        val base = if (cardLimit >= 9999) 50 else cardLimit
                                        cardLimit = (base + 5).coerceAtMost(500)
                                    },
                                    size = 30.dp,
                                    modifier = Modifier.testTag("increase_card_limit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Increase cards",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(10, 20, 30, 50, 100, 9999).forEach { preset ->
                                val isSelected = cardLimit == preset
                                val label = if (preset >= 9999) "All" else "$preset"
                                NeuButton(
                                    onClick = { cardLimit = preset },
                                    accentColor = if (isSelected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("study_limit_chip_$label")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // 2. Deck & Subdeck Hierarchy Multi-Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Decks & Subdecks (${selectedDeckIds.size}/${allAvailableDeckIds.size})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterMiniPill(
                                    label = "All",
                                    selected = selectedDeckIds.size == allAvailableDeckIds.size,
                                    onClick = { selectedDeckIds = allAvailableDeckIds.toSet() }
                                )
                                FilterMiniPill(
                                    label = "Due Only",
                                    selected = false,
                                    onClick = {
                                        val dueIds = decks.filter { it.totalDueNow > 0 }.map { it.deck.id }.toSet()
                                        if (dueIds.isNotEmpty()) {
                                            selectedDeckIds = dueIds
                                        }
                                    }
                                )
                                FilterMiniPill(
                                    label = "None",
                                    selected = selectedDeckIds.isEmpty(),
                                    onClick = { selectedDeckIds = emptySet() }
                                )
                            }
                        }

                        NeuTextField(
                            value = deckFilterQuery,
                            onValueChange = { deckFilterQuery = it },
                            placeholder = "Filter decks or subdecks...",
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("custom_study_deck_search")
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neuInset(cornerRadius = 16.dp, depth = 2.8.dp)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (visibleTreeNodes.isEmpty()) {
                                Text(
                                    text = "No matching decks or subdecks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp)
                                )
                            } else {
                                visibleTreeNodes.forEach { node ->
                                    val nodeIds = node.allDeckIds
                                    val allSelected = nodeIds.isNotEmpty() && nodeIds.all { it in selectedDeckIds }
                                    val partiallySelected = !allSelected && nodeIds.any { it in selectedDeckIds }
                                    val hasChildren = node.children.isNotEmpty()
                                    val isExpanded = deckFilterQuery.isNotBlank() || (expandedNodes[node.fullPath] ?: true)
                                    val accentColor = parseAccentHex(node.accentHex, MaterialTheme.colorScheme.primary)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = (node.depth.coerceAtMost(4) * 14).dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (allSelected) accentColor.copy(alpha = 0.14f)
                                                else if (partiallySelected) accentColor.copy(alpha = 0.07f)
                                                else androidx.compose.ui.graphics.Color.Transparent
                                            )
                                            .clickable {
                                                selectedDeckIds = if (allSelected) {
                                                    selectedDeckIds - nodeIds.toSet()
                                                } else {
                                                    selectedDeckIds + nodeIds.toSet()
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("custom_study_node_${node.fullPath.replace("::", "_")}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            // Indented checkbox well
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .neuInset(
                                                        cornerRadius = 7.dp,
                                                        depth = 2.dp,
                                                        surfaceColor = if (allSelected) accentColor.copy(alpha = 0.25f) else palette.recessed
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (allSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Selected",
                                                        tint = accentColor,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                } else if (partiallySelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(accentColor)
                                                    )
                                                }
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = node.title,
                                                    style = if (node.depth == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (allSelected || node.depth == 0) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${node.totalDueNow} due • ${node.totalCards} cards",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (hasChildren) {
                                            Row(
                                                modifier = Modifier
                                                    .neuInset(cornerRadius = 10.dp, depth = 1.8.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        expandedNodes[node.fullPath] = !isExpanded
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AccountTree,
                                                    contentDescription = null,
                                                    tint = accentColor,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "${node.subdeckCount}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accentColor
                                                )
                                                Icon(
                                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                                    tint = accentColor,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // 3. Card State & Schedule Filters
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Card Status & Queue Filter",
                            style = MaterialTheme.typography.titleSmall
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NeuButton(
                                onClick = { onlyDueNow = false },
                                accentColor = if (!onlyDueNow) MaterialTheme.colorScheme.primary else null,
                                cornerRadius = 12.dp,
                                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("All Matching (Cram)", style = MaterialTheme.typography.labelMedium)
                            }
                            NeuButton(
                                onClick = { onlyDueNow = true },
                                accentColor = if (onlyDueNow) MaterialTheme.colorScheme.primary else null,
                                cornerRadius = 12.dp,
                                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Due Now Only", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterMiniPill(
                                label = "New",
                                selected = includeNew,
                                accentColor = RatingEasyColor,
                                onClick = { includeNew = !includeNew }
                            )
                            FilterMiniPill(
                                label = "Learning",
                                selected = includeLearning,
                                accentColor = RatingHardColor,
                                onClick = { includeLearning = !includeLearning }
                            )
                            FilterMiniPill(
                                label = "Review",
                                selected = includeReview,
                                accentColor = RatingGoodColor,
                                onClick = { includeReview = !includeReview }
                            )
                            FilterMiniPill(
                                label = "Struggling / Lapsed Only",
                                selected = onlyStruggling,
                                accentColor = RatingAgainColor,
                                onClick = { onlyStruggling = !onlyStruggling }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // 4. Note Types & Ordering Strategy
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Card Types",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterMiniPill(
                                label = "Basic",
                                selected = includeBasic,
                                onClick = { includeBasic = !includeBasic },
                                modifier = Modifier.weight(1f)
                            )
                            FilterMiniPill(
                                label = "Cloze",
                                selected = includeCloze,
                                onClick = { includeCloze = !includeCloze },
                                modifier = Modifier.weight(1f)
                            )
                            FilterMiniPill(
                                label = "Occlusion",
                                selected = includeImageOcclusion,
                                onClick = { includeImageOcclusion = !includeImageOcclusion },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "Card Order",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudyOrderStrategy.entries.forEach { strategy ->
                                val selected = orderStrategy == strategy
                                FilterMiniPill(
                                    label = strategy.label,
                                    selected = selected,
                                    onClick = { orderStrategy = strategy },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 5. Optional Tag Filter (shown when selected decks have tags)
                    AnimatedVisibility(
                        visible = availableTags.isNotEmpty(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Filter by Tags (Optional)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (selectedTags.isNotEmpty()) {
                                    Text(
                                        text = "Clear tags",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { selectedTags = emptySet() }
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableTags.forEach { tag ->
                                    val isTagSelected = tag in selectedTags
                                    FilterMiniPill(
                                        label = "#$tag",
                                        selected = isTagSelected,
                                        onClick = {
                                            selectedTags = if (isTagSelected) {
                                                selectedTags - tag
                                            } else {
                                                selectedTags + tag
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeuButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.38f)
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }

                    NeuButton(
                        onClick = { onStartCustomStudy(currentConfig) },
                        enabled = effectiveStudyCount > 0,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(0.62f)
                            .testTag("launch_custom_study_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (effectiveStudyCount > 0) "Study $effectiveStudyCount Card${if (effectiveStudyCount == 1) "" else "s"}"
                            else "No Matching Cards",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterMiniPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    val palette = LocalNeuPalette.current
    val fill = if (selected) {
        androidx.compose.ui.graphics.lerp(palette.recessed, accentColor, 0.20f)
    } else {
        palette.recessed
    }
    val textColor = when {
        selected && palette.isDark -> androidx.compose.ui.graphics.lerp(accentColor, palette.textPrimary, 0.22f)
        selected -> accentColor
        else -> palette.textSecondary
    }

    Box(
        modifier = modifier
            .neuInset(
                cornerRadius = 12.dp,
                depth = if (selected) 3.dp else 2.dp,
                surfaceColor = fill
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
