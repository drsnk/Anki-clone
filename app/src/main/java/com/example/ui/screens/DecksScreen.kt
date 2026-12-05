package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import java.io.File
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.example.ui.components.neuExtruded
import com.example.ui.components.neuInset
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingEasyColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.RatingHardColor
import kotlin.math.roundToInt

fun parseAccentHex(hex: String, fallback: Color): Color {
    val clean = hex.trim().uppercase()
    return when (clean) {
        "#4A56E2", "#6C5CE7", "#7D8BFF" -> fallback
        "#0284C7", "#2B6CB0", "#356A9E" -> Color(0xFF5694CE)
        "#0D9488", "#287A72", "#2F7870" -> Color(0xFF4CA89E)
        "#D97706", "#B77428", "#A66B28" -> Color(0xFFC88B42)
        "#E05A47", "#C05C4B", "#B0584A" -> Color(0xFFD27263)
        "#16A34A", "#347C52", "#3A7854" -> Color(0xFF54A473)
        "#0891B2", "#2D798C", "#337485" -> Color(0xFF509EB0)
        else -> try {
            Color(android.graphics.Color.parseColor(clean))
        } catch (_: Exception) {
            fallback
        }
    }
}

data class DeckTreeNode(
    val fullPath: String,
    val title: String,
    val depth: Int,
    val directDeck: DeckWithMetrics?,
    val children: List<DeckTreeNode>,
    val allDeckIds: List<String>,
    val accentHex: String,
    val sourceFormat: String,
    val totalCards: Int,
    val newCards: Int,
    val learningCards: Int,
    val reviewDueCards: Int,
    val masteredCards: Int
) {
    val totalDueNow: Int
        get() = newCards + learningCards + reviewDueCards

    val masteryRatio: Float
        get() = if (totalCards == 0) 0f else (masteredCards.toFloat() / totalCards.toFloat()).coerceIn(0f, 1f)

    val subdeckCount: Int
        get() = children.size + children.sumOf { it.subdeckCount }
}

private class MutableDeckNode(
    val fullPath: String,
    val title: String,
    val depth: Int
) {
    var directDeck: DeckWithMetrics? = null
    val children = linkedMapOf<String, MutableDeckNode>()
}

fun buildDeckTree(decks: List<DeckWithMetrics>): List<DeckTreeNode> {
    val roots = linkedMapOf<String, MutableDeckNode>()

    for (metric in decks) {
        val normalized = metric.deck.name
            .replace("\u001F", "::")
            .split("::")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val segments = if (normalized.isEmpty()) listOf(metric.deck.name.trim().ifEmpty { "Deck" }) else normalized

        var currentMap = roots
        var currentPath = ""
        var currentNode: MutableDeckNode? = null

        segments.forEachIndexed { index, segment ->
            currentPath = if (currentPath.isEmpty()) segment else "$currentPath::$segment"
            val key = segment.lowercase()
            val node = currentMap.getOrPut(key) {
                MutableDeckNode(
                    fullPath = currentPath,
                    title = segment,
                    depth = index
                )
            }
            currentNode = node
            currentMap = node.children
        }

        currentNode?.directDeck = metric
    }

    fun freeze(node: MutableDeckNode): DeckTreeNode {
        val frozenChildren = node.children.values.map { freeze(it) }
        val direct = node.directDeck

        val totalCards = (direct?.totalCards ?: 0) + frozenChildren.sumOf { it.totalCards }
        val newCards = (direct?.newCards ?: 0) + frozenChildren.sumOf { it.newCards }
        val learningCards = (direct?.learningCards ?: 0) + frozenChildren.sumOf { it.learningCards }
        val reviewDueCards = (direct?.reviewDueCards ?: 0) + frozenChildren.sumOf { it.reviewDueCards }
        val masteredCards = (direct?.masteredCards ?: 0) + frozenChildren.sumOf { it.masteredCards }

        val allDeckIds = buildList {
            if (direct != null) add(direct.deck.id)
            frozenChildren.forEach { addAll(it.allDeckIds) }
        }.distinct()

        val accentHex = direct?.deck?.accentHex
            ?: frozenChildren.firstOrNull()?.accentHex
            ?: "#0284C7"

        val sourceFormat = direct?.deck?.sourceFormat
            ?: frozenChildren.firstOrNull()?.sourceFormat
            ?: "apkg"

        return DeckTreeNode(
            fullPath = node.fullPath,
            title = node.title,
            depth = node.depth,
            directDeck = direct,
            children = frozenChildren,
            allDeckIds = allDeckIds,
            accentHex = accentHex,
            sourceFormat = sourceFormat,
            totalCards = totalCards,
            newCards = newCards,
            learningCards = learningCards,
            reviewDueCards = reviewDueCards,
            masteredCards = masteredCards
        )
    }

    return roots.values.map { freeze(it) }
}

private fun flattenVisibleTree(
    nodes: List<DeckTreeNode>,
    expandedPaths: Map<String, Boolean>,
    forceExpandAll: Boolean
): List<DeckTreeNode> {
    val result = mutableListOf<DeckTreeNode>()
    fun visit(node: DeckTreeNode) {
        result.add(node)
        val isExpanded = forceExpandAll || (expandedPaths[node.fullPath] ?: false)
        if (node.children.isNotEmpty() && isExpanded) {
            node.children.forEach { visit(it) }
        }
    }
    nodes.forEach { visit(it) }
    return result
}

private fun flattenAllDescendants(node: DeckTreeNode): List<DeckTreeNode> {
    val result = mutableListOf<DeckTreeNode>()
    fun visit(current: DeckTreeNode) {
        current.children.forEach { child ->
            result.add(child)
            visit(child)
        }
    }
    visit(node)
    return result
}

@Composable
fun DecksScreen(
    decks: List<DeckWithMetrics>,
    searchQuery: String,
    isSearchVisible: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    showCreateDeckDialog: Boolean,
    onOpenCreateDeckDialog: () -> Unit,
    onDismissCreateDeckDialog: () -> Unit,
    isBusy: Boolean,
    bannerMessage: BannerMessage?,
    onDismissBanner: () -> Unit,
    onStartStudy: (deckId: String, cramMode: Boolean) -> Unit,
    onStartStudyGroup: (deckIds: List<String>, deckTitle: String, cramMode: Boolean) -> Unit,
    onOpenDeckInBrowser: (deckId: String) -> Unit,
    onCreateDeck: (name: String, description: String, accentHex: String) -> Unit,
    onUpdateDeck: (deckId: String, name: String, description: String, accentHex: String) -> Unit,
    onDeleteDeck: (FlashcardDeck) -> Unit,
    onDeleteDeckGroup: (deckIds: List<String>, displayName: String) -> Unit,
    onAddCardToDeck: (deckId: String, front: String, back: String, noteType: String, tags: String, mediaFiles: List<String>) -> Unit,
    resolveMediaFile: (String) -> File? = { null },
    onSavePickedImage: (Uri) -> String? = { null },
    onLoadSampleImage: () -> String? = { null },
    modifier: Modifier = Modifier
) {
    var prefilledParentPrefix by rememberSaveable { mutableStateOf<String?>(null) }
    var editingDeck by remember { mutableStateOf<FlashcardDeck?>(null) }
    var quickAddCardDeck by remember { mutableStateOf<FlashcardDeck?>(null) }
    var exploringRootPath by rememberSaveable { mutableStateOf<String?>(null) }

    val expandedPaths = remember { mutableStateMapOf<String, Boolean>() }

    val totalDueToday = remember(decks) { decks.sumOf { it.totalDueNow } }
    val totalCardsCount = remember(decks) { decks.sumOf { it.totalCards } }
    val totalMasteredCount = remember(decks) { decks.sumOf { it.masteredCards } }

    val deckTreeRoots = remember(decks) { buildDeckTree(decks) }
    val visibleNodes = remember(deckTreeRoots, expandedPaths.toMap(), searchQuery) {
        flattenVisibleTree(
            nodes = deckTreeRoots,
            expandedPaths = expandedPaths,
            forceExpandAll = searchQuery.isNotBlank()
        )
    }

    val exploringNode = remember(deckTreeRoots, exploringRootPath) {
        val targetPath = exploringRootPath ?: return@remember null
        fun findNode(list: List<DeckTreeNode>): DeckTreeNode? {
            for (n in list) {
                if (n.fullPath == targetPath) return n
                val found = findNode(n.children)
                if (found != null) return found
            }
            return null
        }
        findNode(deckTreeRoots)
    }

    val startStudyForNode: (DeckTreeNode) -> Unit = { targetNode ->
        val cram = targetNode.totalDueNow == 0
        if (targetNode.allDeckIds.size == 1) {
            onStartStudy(targetNode.allDeckIds.first(), cram)
        } else if (targetNode.allDeckIds.isNotEmpty()) {
            onStartStudyGroup(targetNode.allDeckIds, targetNode.title, cram)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("decks_list"),
        contentPadding = PaddingValues(start = 10.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Clean Top Header Bar (Add Deck and Search buttons moved to vertical menu bar)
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
            }
        }

        // 2. Collapsible Search Input (toggled via Search button in menu bar)
        if (isSearchVisible || searchQuery.isNotBlank()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeuTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = "Search decks & subdecks...",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("deck_search_input")
                    )

                    NeuIconButton(
                        onClick = onCloseSearch,
                        size = 42.dp,
                        modifier = Modifier.testTag("close_deck_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 3. Notification / Package Status Banner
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

        // 4. Summary Metrics Card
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

        // 5. Hierarchical Deck & Subdeck Tree List
        if (visibleNodes.isEmpty()) {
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
            items(items = visibleNodes, key = { it.fullPath }) { node ->
                val isExpanded = searchQuery.isNotBlank() || (expandedPaths[node.fullPath] ?: false)
                val primaryTargetDeck = node.directDeck?.deck ?: remember(node.fullPath, node.allDeckIds) {
                    decks.firstOrNull { it.deck.id in node.allDeckIds }?.deck
                }

                NeuDeckTreeNodeCard(
                    node = node,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedPaths[node.fullPath] = !(expandedPaths[node.fullPath] ?: false)
                    },
                    onOpenSubdeckExplorer = {
                        exploringRootPath = node.fullPath
                    },
                    onStudyClick = {
                        startStudyForNode(node)
                    },
                    onAddSubdeckClick = {
                        prefilledParentPrefix = node.fullPath
                        onOpenCreateDeckDialog()
                    },
                    onBrowseCardsClick = {
                        val targetId = node.directDeck?.deck?.id ?: node.allDeckIds.firstOrNull()
                        if (targetId != null) {
                            onOpenDeckInBrowser(targetId)
                        }
                    },
                    onQuickAddCardClick = {
                        if (primaryTargetDeck != null) {
                            quickAddCardDeck = primaryTargetDeck
                        }
                    },
                    onEditDeckClick = {
                        if (node.directDeck != null) {
                            editingDeck = node.directDeck.deck
                        }
                    },
                    onDeleteDeckClick = {
                        if (node.allDeckIds.size == 1 && node.directDeck != null) {
                            onDeleteDeck(node.directDeck.deck)
                        } else if (node.allDeckIds.isNotEmpty()) {
                            onDeleteDeckGroup(node.allDeckIds, node.fullPath)
                        }
                    }
                )
            }
        }
    }

    exploringNode?.let { rootNode ->
        SubdeckExplorerDialog(
            rootNode = rootNode,
            onDismiss = { exploringRootPath = null },
            onSelectNodeToStudy = { chosenNode ->
                exploringRootPath = null
                startStudyForNode(chosenNode)
            },
            onAddSubdeckUnder = { parentPath ->
                exploringRootPath = null
                prefilledParentPrefix = parentPath
                onOpenCreateDeckDialog()
            }
        )
    }

    if (showCreateDeckDialog) {
        DeckEditorDialog(
            initialDeck = null,
            parentPrefix = prefilledParentPrefix,
            onDismiss = {
                onDismissCreateDeckDialog()
                prefilledParentPrefix = null
            },
            onConfirm = { name, desc, accent ->
                onCreateDeck(name, desc, accent)
                prefilledParentPrefix = null
                onDismissCreateDeckDialog()
            }
        )
    }

    editingDeck?.let { target ->
        DeckEditorDialog(
            initialDeck = target,
            parentPrefix = null,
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
            resolveMediaFile = resolveMediaFile,
            onSavePickedImage = onSavePickedImage,
            onLoadSampleImage = onLoadSampleImage,
            onDismiss = { quickAddCardDeck = null },
            onConfirm = { front, back, noteType, tags, _, mediaFiles ->
                onAddCardToDeck(targetDeck.id, front, back, noteType, tags, mediaFiles)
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
private fun NeuDeckTreeNodeCard(
    node: DeckTreeNode,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenSubdeckExplorer: () -> Unit,
    onStudyClick: () -> Unit,
    onAddSubdeckClick: () -> Unit,
    onBrowseCardsClick: () -> Unit,
    onQuickAddCardClick: () -> Unit,
    onEditDeckClick: () -> Unit,
    onDeleteDeckClick: () -> Unit
) {
    val accentColor = parseAccentHex(node.accentHex, MaterialTheme.colorScheme.primary)
    val hasSubdecks = node.children.isNotEmpty()
    val indentDp = (node.depth.coerceAtMost(4) * 16).dp
    val testId = node.directDeck?.deck?.id ?: node.fullPath.replace("::", "_")

    var isActionsRevealed by rememberSaveable(node.fullPath) { mutableStateOf(false) }
    var horizontalDragOffset by remember { mutableFloatStateOf(0f) }

    val animatedSwipeOffset by animateFloatAsState(
        targetValue = horizontalDragOffset,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "deckSwipeOffset"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (node.depth > 0) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .width(3.dp)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.45f))
            )
        }

        NeuCard(
            cornerRadius = if (node.depth == 0) 22.dp else 18.dp,
            elevation = if (node.depth == 0) 6.dp else 4.dp,
            contentPadding = PaddingValues(if (node.depth == 0) 16.dp else 14.dp),
            onClick = {
                when {
                    isActionsRevealed -> isActionsRevealed = false
                    node.totalCards > 0 -> onStudyClick()
                    hasSubdecks -> onToggleExpand()
                    else -> isActionsRevealed = !isActionsRevealed
                }
            },
            modifier = Modifier
                .weight(1f)
                .pointerInput(node.fullPath) {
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
                .testTag("deck_card_$testId")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )

                        Text(
                            text = node.title,
                            style = if (node.depth == 0) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    if (hasSubdecks) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Dedicated inline expand/collapse subdecks indented pill
                            Row(
                                modifier = Modifier
                                    .neuInset(cornerRadius = 12.dp, depth = 2.4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleExpand() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("toggle_subdecks_$testId"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountTree,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${node.subdeckCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = if (isExpanded) {
                                        Icons.Default.KeyboardArrowDown
                                    } else {
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight
                                    },
                                    contentDescription = if (isExpanded) "Collapse subdecks" else "Expand subdecks",
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            // Dedicated Subdeck Explorer Modal button
                            NeuIconButton(
                                onClick = onOpenSubdeckExplorer,
                                size = 32.dp,
                                contentColor = accentColor,
                                modifier = Modifier.testTag("explore_subdecks_button_$testId")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = "Explore Subdecks",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        NeuPillBadge(
                            text = ".${node.sourceFormat.uppercase()}",
                            accentColor = accentColor
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuInset(cornerRadius = 14.dp, depth = 2.5.dp)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QueueBadgeItem(label = "NEW", count = node.newCards, color = RatingEasyColor)
                    QueueBadgeItem(label = "LEARN", count = node.learningCards, color = RatingHardColor)
                    QueueBadgeItem(label = "REVIEW", count = node.reviewDueCards, color = RatingGoodColor)
                    QueueBadgeItem(
                        label = "TOTAL",
                        count = node.totalCards,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                NeuProgressBar(
                    progress = node.masteryRatio,
                    accentColor = accentColor,
                    height = 7.dp
                )

                // Action buttons revealed ONLY when user swipes right-to-left on the deck or subdeck (no Study button)
                AnimatedVisibility(
                    visible = isActionsRevealed,
                    enter = expandVertically() + slideInHorizontally(initialOffsetX = { it / 3 }) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasSubdecks) {
                            NeuButton(
                                onClick = onOpenSubdeckExplorer,
                                accentColor = accentColor,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("swipe_explore_subdecks_button_$testId")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Subdecks (${node.subdeckCount})",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }

                        NeuIconButton(
                            onClick = onAddSubdeckClick,
                            size = 42.dp,
                            modifier = Modifier.testTag("add_subdeck_button_$testId")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = "Add Subdeck",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (node.allDeckIds.isNotEmpty()) {
                            NeuIconButton(
                                onClick = onQuickAddCardClick,
                                size = 42.dp,
                                modifier = Modifier.testTag("add_card_button_$testId")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add Card",
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            NeuIconButton(
                                onClick = onBrowseCardsClick,
                                size = 42.dp,
                                modifier = Modifier.testTag("browse_deck_button_$testId")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Style,
                                    contentDescription = "Browse Cards",
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        if (node.directDeck != null) {
                            NeuIconButton(
                                onClick = onEditDeckClick,
                                size = 42.dp
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Deck",
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        NeuIconButton(
                            onClick = onDeleteDeckClick,
                            size = 42.dp,
                            contentColor = RatingAgainColor
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete Deck",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubdeckExplorerDialog(
    rootNode: DeckTreeNode,
    onDismiss: () -> Unit,
    onSelectNodeToStudy: (DeckTreeNode) -> Unit,
    onAddSubdeckUnder: (String) -> Unit
) {
    var filterQuery by rememberSaveable(rootNode.fullPath) { mutableStateOf("") }
    var activeFocusPath by rememberSaveable(rootNode.fullPath) { mutableStateOf(rootNode.fullPath) }

    val focusNode = remember(rootNode, activeFocusPath) {
        if (activeFocusPath == rootNode.fullPath) return@remember rootNode
        fun find(current: DeckTreeNode): DeckTreeNode? {
            if (current.fullPath == activeFocusPath) return current
            for (c in current.children) {
                val found = find(c)
                if (found != null) return found
            }
            return null
        }
        find(rootNode) ?: rootNode
    }

    val subdecksToDisplay = remember(focusNode, filterQuery) {
        if (filterQuery.isBlank()) {
            flattenAllDescendants(focusNode)
        } else {
            val q = filterQuery.trim().lowercase()
            flattenAllDescendants(focusNode).filter {
                it.title.lowercase().contains(q) || it.fullPath.lowercase().contains(q)
            }
        }
    }

    val accentColor = parseAccentHex(focusNode.accentHex, MaterialTheme.colorScheme.primary)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        NeuCard(
            cornerRadius = 26.dp,
            elevation = 8.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp)
                .testTag("subdeck_explorer_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = focusNode.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${subdecksToDisplay.size} subdeck${if (subdecksToDisplay.size == 1) "" else "s"} • Tap any subdeck to study",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeuIconButton(
                            onClick = { onAddSubdeckUnder(focusNode.fullPath) },
                            size = 36.dp,
                            contentColor = accentColor
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = "New Subdeck",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        NeuIconButton(
                            onClick = onDismiss,
                            size = 36.dp
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Search subdecks
                NeuTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = "Filter subdecks...",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier.testTag("subdeck_explorer_search")
                )

                // Study all cards in parent deck option
                NeuCard(
                    cornerRadius = 16.dp,
                    elevation = 3.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = {
                        if (focusNode.totalCards > 0) {
                            onSelectNodeToStudy(focusNode)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_all_subdecks_item")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All in ${focusNode.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${focusNode.totalDueNow} due • ${focusNode.totalCards} total cards",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        NeuPillBadge(
                            text = "ALL",
                            accentColor = accentColor
                        )
                    }
                }

                // Individual subdecks list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = subdecksToDisplay, key = { it.fullPath }) { subNode ->
                        val relativeLevel = (subNode.depth - focusNode.depth - 1).coerceAtLeast(0)
                        val relativePathLabel = subNode.fullPath
                            .removePrefix("${focusNode.fullPath}::")
                            .replace("::", " ▸ ")
                        val subAccent = parseAccentHex(subNode.accentHex, accentColor)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (relativeLevel.coerceAtMost(3) * 12).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (relativeLevel > 0) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .width(2.5.dp)
                                        .height(36.dp)
                                        .clip(CircleShape)
                                        .background(subAccent.copy(alpha = 0.45f))
                                )
                            }

                            NeuCard(
                                cornerRadius = 16.dp,
                                elevation = 3.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                                onClick = {
                                    if (subNode.totalCards > 0) {
                                        onSelectNodeToStudy(subNode)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("explorer_subdeck_${subNode.fullPath.replace("::", "_")}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = subNode.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (relativePathLabel != subNode.title) {
                                                Text(
                                                    text = relativePathLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${subNode.newCards}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = RatingEasyColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${subNode.learningCards}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = RatingHardColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${subNode.reviewDueCards}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = RatingGoodColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            NeuPillBadge(
                                                text = "${subNode.totalCards}",
                                                accentColor = subAccent
                                            )
                                        }
                                    }

                                    NeuProgressBar(
                                        progress = subNode.masteryRatio,
                                        accentColor = subAccent,
                                        height = 5.dp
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
    parentPrefix: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, accentHex: String) -> Unit
) {
    val defaultName = remember(initialDeck, parentPrefix) {
        when {
            initialDeck != null -> initialDeck.name
            !parentPrefix.isNullOrBlank() -> "${parentPrefix}::"
            else -> ""
        }
    }
    var name by rememberSaveable(defaultName) { mutableStateOf(defaultName) }
    var description by rememberSaveable(initialDeck?.id) { mutableStateOf(initialDeck?.description ?: "") }
    val paletteHexes = listOf("#2B6CB0", "#287A72", "#B77428", "#C05C4B", "#347C52", "#2D798C")
    val defaultInitialHex = initialDeck?.accentHex?.takeIf {
        val u = it.uppercase()
        u != "#4A56E2" && u != "#6C5CE7"
    } ?: paletteHexes.first()
    var selectedHex by rememberSaveable(defaultInitialHex) { mutableStateOf(defaultInitialHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = when {
                    initialDeck != null -> "Edit Deck"
                    !parentPrefix.isNullOrBlank() -> "New Subdeck"
                    else -> "New Deck"
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NeuTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "Deck Name (use :: for subdecks)",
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
                                        .background(MaterialTheme.colorScheme.surface)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val cleanedName = name.trim().trimEnd(':')
            NeuButton(
                onClick = { onConfirm(cleanedName, description, selectedHex) },
                enabled = cleanedName.isNotBlank(),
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
