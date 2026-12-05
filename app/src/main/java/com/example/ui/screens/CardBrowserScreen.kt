package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CardState
import com.example.data.model.DeckWithMetrics
import com.example.data.model.Flashcard
import com.example.ui.components.NeuButton
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuTextField
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingEasyColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.RatingHardColor

@Composable
fun CardBrowserScreen(
    decks: List<DeckWithMetrics>,
    cards: List<Flashcard>,
    selectedDeckId: String?,
    onSelectDeckId: (String?) -> Unit,
    selectedStateFilter: String?,
    onSelectStateFilter: (String?) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAddCard: (deckId: String, front: String, back: String, noteType: String, tags: String) -> Unit,
    onUpdateCard: (card: Flashcard, front: String, back: String, noteType: String, tags: String, suspended: Boolean) -> Unit,
    onToggleSuspend: (Flashcard) -> Unit,
    onResetProgress: (Flashcard) -> Unit,
    onDeleteCard: (Flashcard) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddCardDialog by rememberSaveable { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<Flashcard?>(null) }

    val deckMap = remember(decks) { decks.associate { it.deck.id to it.deck.name } }
    val activeTargetDeckId = selectedDeckId ?: decks.firstOrNull()?.deck?.id

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("card_browser_list"),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + New Card Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cards (${cards.size})",
                    style = MaterialTheme.typography.headlineLarge
                )

                if (activeTargetDeckId != null) {
                    NeuButton(
                        onClick = { showAddCardDialog = true },
                        accentColor = MaterialTheme.colorScheme.primary,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier.testTag("browser_add_card_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Card")
                    }
                }
            }
        }

        // Search input well
        item {
            NeuTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Search front, back, or #tags...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = Modifier.testTag("browser_search_input")
            )
        }

        // Deck Filter Pills
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChipButton(
                        label = "All Decks",
                        selected = selectedDeckId == null,
                        onClick = { onSelectDeckId(null) }
                    )
                    decks.forEach { d ->
                        FilterChipButton(
                            label = d.deck.name,
                            selected = selectedDeckId == d.deck.id,
                            onClick = { onSelectDeckId(d.deck.id) }
                        )
                    }
                }

                // Queue State Filter Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChipButton(
                        label = "All States",
                        selected = selectedStateFilter == null,
                        onClick = { onSelectStateFilter(null) }
                    )
                    CardState.entries.forEach { st ->
                        FilterChipButton(
                            label = st.displayLabel,
                            selected = selectedStateFilter == st.wireValue,
                            onClick = { onSelectStateFilter(st.wireValue) }
                        )
                    }
                    FilterChipButton(
                        label = "Suspended",
                        selected = selectedStateFilter == "SUSPENDED",
                        onClick = { onSelectStateFilter("SUSPENDED") }
                    )
                }
            }
        }

        if (cards.isEmpty()) {
            item {
                NeuCard(
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "No matching cards",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Try clearing your search filters or add a new Basic or Cloze card.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(items = cards, key = { it.id }) { card ->
                BrowserCardRow(
                    card = card,
                    deckName = deckMap[card.deckId] ?: "Deck",
                    onEdit = { editingCard = card },
                    onToggleSuspend = { onToggleSuspend(card) },
                    onResetProgress = { onResetProgress(card) },
                    onDelete = { onDeleteCard(card) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showAddCardDialog && activeTargetDeckId != null) {
        CardEditorDialog(
            deckName = deckMap[activeTargetDeckId] ?: "Selected Deck",
            initialCard = null,
            onDismiss = { showAddCardDialog = false },
            onConfirm = { front, back, noteType, tags, _ ->
                onAddCard(activeTargetDeckId, front, back, noteType, tags)
                showAddCardDialog = false
            }
        )
    }

    editingCard?.let { target ->
        CardEditorDialog(
            deckName = deckMap[target.deckId] ?: "Deck",
            initialCard = target,
            onDismiss = { editingCard = null },
            onConfirm = { front, back, noteType, tags, suspended ->
                onUpdateCard(target, front, back, noteType, tags, suspended)
                editingCard = null
            }
        )
    }
}

@Composable
private fun FilterChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    NeuButton(
        onClick = onClick,
        accentColor = if (selected) MaterialTheme.colorScheme.primary else null,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
private fun BrowserCardRow(
    card: Flashcard,
    deckName: String,
    onEdit: () -> Unit,
    onToggleSuspend: () -> Unit,
    onResetProgress: () -> Unit,
    onDelete: () -> Unit
) {
    val stateColor = when {
        card.suspended -> RatingAgainColor
        card.cardStateEnum() == CardState.NEW -> RatingEasyColor
        card.cardStateEnum() == CardState.REVIEW -> RatingGoodColor
        else -> RatingHardColor
    }

    NeuCard(
        cornerRadius = 22.dp,
        elevation = 5.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("browser_card_${card.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuPillBadge(
                        text = if (card.suspended) "SUSPENDED" else card.state,
                        accentColor = stateColor
                    )
                    NeuPillBadge(
                        text = card.noteType.uppercase(),
                        accentColor = MaterialTheme.colorScheme.secondary
                    )
                }

                Text(
                    text = "IVL ${card.intervalDays}d • EF ${String.format("%.2f", card.easeFactor)} • Reps ${card.repetitions}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = card.front,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (card.back.isNotBlank()) {
                Text(
                    text = card.back,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = deckName + if (card.tags.isNotEmpty()) " • #${card.tags.joinToString(" #")}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuIconButton(onClick = onEdit, size = 40.dp) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Card",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    NeuIconButton(onClick = onToggleSuspend, size = 40.dp) {
                        Icon(
                            imageVector = if (card.suspended) Icons.Default.PlayCircleOutline else Icons.Default.PauseCircleOutline,
                            contentDescription = if (card.suspended) "Unsuspend Card" else "Suspend Card",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    NeuIconButton(onClick = onResetProgress, size = 40.dp) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset SM-2 Schedule",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    NeuIconButton(
                        onClick = onDelete,
                        size = 40.dp,
                        contentColor = RatingAgainColor
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Card",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CardEditorDialog(
    deckName: String,
    initialCard: Flashcard?,
    onDismiss: () -> Unit,
    onConfirm: (front: String, back: String, noteType: String, tags: String, suspended: Boolean) -> Unit
) {
    var noteType by rememberSaveable { mutableStateOf(initialCard?.noteType ?: "basic") }
    var front by rememberSaveable { mutableStateOf(initialCard?.front ?: "") }
    var back by rememberSaveable { mutableStateOf(initialCard?.back ?: "") }
    var tags by rememberSaveable { mutableStateOf(initialCard?.tags?.joinToString(", ") ?: "") }
    var suspended by rememberSaveable { mutableStateOf(initialCard?.suspended ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text(
                    text = if (initialCard == null) "New Flashcard" else "Edit Flashcard",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Deck: $deckName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Note Type Switcher: Basic vs Cloze
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeuButton(
                        onClick = { noteType = "basic" },
                        accentColor = if (noteType == "basic") MaterialTheme.colorScheme.primary else null,
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Basic (Front/Back)")
                    }
                    NeuButton(
                        onClick = { noteType = "cloze" },
                        accentColor = if (noteType == "cloze") MaterialTheme.colorScheme.secondary else null,
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cloze Deletion")
                    }
                }

                if (noteType == "cloze") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Use {{c1::answer::hint}} syntax",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        NeuButton(
                            onClick = { front = "$front {{c1::target}}" },
                            cornerRadius = 10.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Insert {{c1::...}}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                NeuTextField(
                    value = front,
                    onValueChange = { front = it },
                    placeholder = if (noteType == "cloze") "Cloze text (e.g. The {{c1::mitochondria}} generates ATP)"
                    else "Front prompt / question...",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.testTag("dialog_card_front_input")
                )

                NeuTextField(
                    value = back,
                    onValueChange = { back = it },
                    placeholder = if (noteType == "cloze") "Extra notes shown on back (optional)..."
                    else "Back answer / explanation...",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.testTag("dialog_card_back_input")
                )

                NeuTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    placeholder = "Tags separated by commas (e.g. neuro, exam1)",
                    modifier = Modifier.testTag("dialog_card_tags_input")
                )

                if (initialCard != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Suspend from study queue",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = suspended,
                            onCheckedChange = { suspended = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            NeuButton(
                onClick = { onConfirm(front, back, noteType, tags, suspended) },
                enabled = front.isNotBlank(),
                accentColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier.testTag("dialog_card_save_button")
            ) {
                Text("Save Card")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
