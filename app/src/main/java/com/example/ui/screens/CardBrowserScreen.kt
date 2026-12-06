package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.anki.ImageOcclusionHelper
import com.example.data.anki.ImageOcclusionRect
import com.example.data.model.CardState
import com.example.data.model.DeckWithMetrics
import com.example.data.model.Flashcard
import com.example.ui.components.NeuButton
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuTextField
import com.example.ui.components.neuInset
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingEasyColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.RatingHardColor
import java.io.File
import kotlin.math.roundToInt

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
    onAddCard: (deckId: String, front: String, back: String, noteType: String, tags: String, mediaFiles: List<String>) -> Unit,
    onUpdateCard: (card: Flashcard, front: String, back: String, noteType: String, tags: String, suspended: Boolean, mediaFiles: List<String>) -> Unit,
    onToggleSuspend: (Flashcard) -> Unit,
    onResetProgress: (Flashcard) -> Unit,
    onDeleteCard: (Flashcard) -> Unit,
    resolveMediaFile: (String) -> File? = { null },
    onSavePickedImage: (Uri) -> String? = { null },
    onLoadSampleImage: () -> String? = { null },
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
                            text = "Try clearing your search filters or add a new Basic, Cloze, or Image Occlusion card.",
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
            resolveMediaFile = resolveMediaFile,
            onSavePickedImage = onSavePickedImage,
            onLoadSampleImage = onLoadSampleImage,
            onDismiss = { showAddCardDialog = false },
            onConfirm = { front, back, noteType, tags, _, mediaFiles ->
                onAddCard(activeTargetDeckId, front, back, noteType, tags, mediaFiles)
                showAddCardDialog = false
            }
        )
    }

    editingCard?.let { target ->
        CardEditorDialog(
            deckName = deckMap[target.deckId] ?: "Deck",
            initialCard = target,
            resolveMediaFile = resolveMediaFile,
            onSavePickedImage = onSavePickedImage,
            onLoadSampleImage = onLoadSampleImage,
            onDismiss = { editingCard = null },
            onConfirm = { front, back, noteType, tags, suspended, mediaFiles ->
                onUpdateCard(target, front, back, noteType, tags, suspended, mediaFiles)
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

    val isImageOcclusion = card.noteType == "image_occlusion" || ImageOcclusionHelper.isImageOcclusionSyntax(card.front)
    val displayTitle = remember(card.front, isImageOcclusion) {
        if (isImageOcclusion) {
            ImageOcclusionHelper.parseFrontPayload(card.front).headerPrompt
        } else {
            card.front
        }
    }
    val typeBadgeLabel = if (isImageOcclusion) "IMAGE OCCLUSION" else card.noteType.uppercase()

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
                        text = typeBadgeLabel,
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
                text = displayTitle,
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
    resolveMediaFile: (String) -> File? = { null },
    onSavePickedImage: (Uri) -> String? = { null },
    onLoadSampleImage: () -> String? = { null },
    onDismiss: () -> Unit,
    onConfirm: (front: String, back: String, noteType: String, tags: String, suspended: Boolean, mediaFiles: List<String>) -> Unit
) {
    val initialParsedIo = remember(initialCard) {
        if (initialCard != null && (initialCard.noteType == "image_occlusion" || ImageOcclusionHelper.isImageOcclusionSyntax(initialCard.front))) {
            ImageOcclusionHelper.parseFrontPayload(initialCard.front)
        } else {
            null
        }
    }

    var noteType by rememberSaveable {
        mutableStateOf(
            if (initialParsedIo != null) "image_occlusion" else (initialCard?.noteType ?: "basic")
        )
    }
    var front by rememberSaveable {
        mutableStateOf(
            initialParsedIo?.headerPrompt ?: (initialCard?.front ?: "")
        )
    }
    var back by rememberSaveable { mutableStateOf(initialCard?.back ?: "") }
    var tags by rememberSaveable { mutableStateOf(initialCard?.tags?.joinToString(", ") ?: "") }
    var suspended by rememberSaveable { mutableStateOf(initialCard?.suspended ?: false) }

    var mediaFileName by rememberSaveable {
        mutableStateOf(initialCard?.mediaFiles?.firstOrNull() ?: "")
    }
    var targetMaskOrd by rememberSaveable {
        mutableIntStateOf(initialParsedIo?.targetOrd ?: 1)
    }
    val occlusionRects = remember(initialCard?.id) {
        mutableStateListOf<ImageOcclusionRect>().apply {
            if (initialParsedIo != null && initialParsedIo.rects.isNotEmpty()) {
                addAll(initialParsedIo.rects)
            } else {
                add(
                    ImageOcclusionRect(
                        id = 1,
                        left = 0.28f,
                        top = 0.28f,
                        width = 0.36f,
                        height = 0.24f,
                        isTarget = true
                    )
                )
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedName = onSavePickedImage(uri)
            if (!savedName.isNullOrBlank()) {
                mediaFileName = savedName
            }
        }
    }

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
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Note Type Switcher: Basic, Cloze, Image Occlusion
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeuButton(
                        onClick = { noteType = "basic" },
                        accentColor = if (noteType == "basic") MaterialTheme.colorScheme.primary else null,
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Basic", maxLines = 1)
                    }
                    NeuButton(
                        onClick = { noteType = "cloze" },
                        accentColor = if (noteType == "cloze") MaterialTheme.colorScheme.secondary else null,
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cloze", maxLines = 1)
                    }
                    NeuButton(
                        onClick = {
                            noteType = "image_occlusion"
                            if (mediaFileName.isBlank()) {
                                val sample = onLoadSampleImage()
                                if (!sample.isNullOrBlank()) {
                                    mediaFileName = sample
                                }
                            }
                            if (front.isBlank()) {
                                front = "Identify the occluded region"
                            }
                        },
                        accentColor = if (noteType == "image_occlusion") MaterialTheme.colorScheme.tertiary else null,
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("note_type_image_occlusion_button")
                    ) {
                        Text("Occlusion", maxLines = 1)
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

                if (noteType == "image_occlusion") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeuButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            cornerRadius = 12.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pick Image", style = MaterialTheme.typography.labelSmall)
                        }

                        NeuButton(
                            onClick = {
                                val nextId = (occlusionRects.maxOfOrNull { it.id } ?: 0) + 1
                                val offsetStep = ((nextId - 1) % 4) * 0.08f
                                occlusionRects.add(
                                    ImageOcclusionRect(
                                        id = nextId,
                                        left = (0.18f + offsetStep).coerceAtMost(0.65f),
                                        top = (0.20f + offsetStep).coerceAtMost(0.65f),
                                        width = 0.30f,
                                        height = 0.20f,
                                        isTarget = occlusionRects.isEmpty()
                                    )
                                )
                                if (occlusionRects.size == 1) {
                                    targetMaskOrd = nextId
                                }
                            },
                            accentColor = MaterialTheme.colorScheme.primary,
                            cornerRadius = 12.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_occlusion_mask_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CropFree,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Mask (${occlusionRects.size})", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    val resolvedImageFile = remember(mediaFileName) {
                        if (mediaFileName.isNotBlank()) resolveMediaFile(mediaFileName) else null
                    }

                    if (resolvedImageFile != null && resolvedImageFile.exists()) {
                        val editorAspectRatio = remember(resolvedImageFile.absolutePath) {
                            ImageOcclusionHelper.resolveImageAspectRatio(resolvedImageFile) ?: 1.33f
                        }
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neuInset(cornerRadius = 16.dp, depth = 2.5.dp)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .aspectRatio(editorAspectRatio)
                        ) {
                            val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                            val density = LocalDensity.current

                            AsyncImage(
                                model = resolvedImageFile,
                                contentDescription = "Occlusion Base Image",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )

                            occlusionRects.forEachIndexed { index, rect ->
                                val isTarget = rect.id == targetMaskOrd
                                val leftPx = (rect.left * boxW).roundToInt()
                                val topPx = (rect.top * boxH).roundToInt()
                                val widthDp = with(density) { (rect.width * boxW).coerceAtLeast(24f).toDp() }
                                val heightDp = with(density) { (rect.height * boxH).coerceAtLeast(20f).toDp() }

                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(leftPx, topPx) }
                                        .size(width = widthDp, height = heightDp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isTarget) RatingAgainColor.copy(alpha = 0.85f)
                                            else RatingHardColor.copy(alpha = 0.78f)
                                        )
                                        .border(
                                            width = if (isTarget) 2.dp else 1.dp,
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            targetMaskOrd = rect.id
                                        }
                                        .pointerInput(rect.id) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val currentIdx = occlusionRects.indexOfFirst { it.id == rect.id }
                                                if (currentIdx != -1) {
                                                    val cur = occlusionRects[currentIdx]
                                                    occlusionRects[currentIdx] = cur.copy(
                                                        left = cur.left + (dragAmount.x / boxW),
                                                        top = cur.top + (dragAmount.y / boxH)
                                                    ).clamped()
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isTarget) "Target #${rect.id}" else "#${rect.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.surface
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Drag boxes to position • Tap box to set target",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (occlusionRects.size > 1) {
                                Text(
                                    text = "Remove last",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RatingAgainColor,
                                    modifier = Modifier.clickable {
                                        if (occlusionRects.size > 1) {
                                            occlusionRects.removeAt(occlusionRects.lastIndex)
                                            if (occlusionRects.none { it.id == targetMaskOrd }) {
                                                targetMaskOrd = occlusionRects.first().id
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                NeuTextField(
                    value = front,
                    onValueChange = { front = it },
                    placeholder = when (noteType) {
                        "cloze" -> "Cloze text (e.g. The {{c1::mitochondria}} generates ATP)"
                        "image_occlusion" -> "Header prompt (e.g. Identify the occluded structure)"
                        else -> "Front prompt / question..."
                    },
                    singleLine = noteType == "image_occlusion",
                    minLines = if (noteType == "image_occlusion") 1 else 2,
                    maxLines = if (noteType == "image_occlusion") 2 else 5,
                    modifier = Modifier.testTag("dialog_card_front_input")
                )

                NeuTextField(
                    value = back,
                    onValueChange = { back = it },
                    placeholder = when (noteType) {
                        "cloze" -> "Extra notes shown on back (optional)..."
                        "image_occlusion" -> "Answer label & remarks shown when mask is revealed..."
                        else -> "Back answer / explanation..."
                    },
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
            val isValid = if (noteType == "image_occlusion") {
                mediaFileName.isNotBlank() && occlusionRects.isNotEmpty()
            } else {
                front.isNotBlank()
            }
            NeuButton(
                onClick = {
                    val encodedFront = if (noteType == "image_occlusion") {
                        ImageOcclusionHelper.encodeFrontPayload(
                            headerPrompt = front,
                            targetOrd = targetMaskOrd,
                            rects = occlusionRects.map { it.copy(isTarget = it.id == targetMaskOrd) }
                        )
                    } else {
                        front
                    }
                    val finalMedia = if (noteType == "image_occlusion" && mediaFileName.isNotBlank()) {
                        listOf(mediaFileName)
                    } else {
                        initialCard?.mediaFiles ?: emptyList()
                    }
                    onConfirm(encodedFront, back, noteType, tags, suspended, finalMedia)
                },
                enabled = isValid,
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
