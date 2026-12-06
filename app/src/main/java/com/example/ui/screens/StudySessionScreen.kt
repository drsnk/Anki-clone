package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import android.graphics.BitmapFactory
import com.example.data.anki.AnkiPackageManager
import com.example.data.anki.ImageOcclusionHelper
import com.example.data.anki.ImageOcclusionRect
import com.example.data.local.MenuBarSide
import com.example.data.model.Flashcard
import com.example.data.model.ReviewRating
import com.example.ui.StudySessionUiState
import com.example.ui.components.NeuButton
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuProgressBar
import com.example.ui.components.RailButtonSpec
import com.example.ui.components.RepositionableRailBar
import com.example.ui.components.neuInset
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingEasyColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.RatingHardColor
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudySessionScreen(
    session: StudySessionUiState,
    flipAnimationMs: Int = 380,
    showCardMetadata: Boolean = true,
    cardWidthFraction: Float = 0.94f,
    cardHeightFraction: Float = 0.62f,
    menuBarSide: MenuBarSide = MenuBarSide.LEFT,
    menuBarVerticalBias: Float = 0.35f,
    studyButtonOrder: List<String> = listOf("back", "flip", "again", "hard", "good", "easy"),
    onSwitchMenuBarSide: (MenuBarSide) -> Unit = {},
    onUpdateMenuBarVerticalBias: (Float) -> Unit = {},
    onReorderStudyButtons: (List<String>) -> Unit = {},
    resolveMediaFile: (String) -> File?,
    onFlipCard: () -> Unit,
    onRateCard: (ReviewRating) -> Unit,
    onRestartCramSession: () -> Unit,
    onCloseSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCloseSession)

    val currentCard = session.currentCard
    val primaryAccent = MaterialTheme.colorScheme.primary
    val studyButtonsById = remember(session.isFlipped, primaryAccent) {
        mapOf(
            "back" to RailButtonSpec(
                id = "back",
                label = "Back",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                selected = false,
                showLabel = false,
                testTag = "close_study_button",
                onClick = onCloseSession
            ),
            "flip" to RailButtonSpec(
                id = "flip",
                label = if (session.isFlipped) "Prompt" else "Answer",
                icon = Icons.Default.Flip,
                selected = session.isFlipped,
                accentColor = primaryAccent,
                showLabel = false,
                testTag = "reveal_answer_button",
                onClick = onFlipCard
            ),
            "again" to RailButtonSpec(
                id = "again",
                label = "Again",
                icon = Icons.Default.Replay,
                accentColor = RatingAgainColor,
                showLabel = false,
                testTag = "rate_again_button",
                onClick = { onRateCard(ReviewRating.AGAIN) }
            ),
            "hard" to RailButtonSpec(
                id = "hard",
                label = "Hard",
                icon = Icons.Default.History,
                accentColor = RatingHardColor,
                showLabel = false,
                testTag = "rate_hard_button",
                onClick = { onRateCard(ReviewRating.HARD) }
            ),
            "good" to RailButtonSpec(
                id = "good",
                label = "Good",
                icon = Icons.Default.Check,
                accentColor = RatingGoodColor,
                showLabel = false,
                testTag = "rate_good_button",
                onClick = { onRateCard(ReviewRating.GOOD) }
            ),
            "easy" to RailButtonSpec(
                id = "easy",
                label = "Easy",
                icon = Icons.Default.Bolt,
                accentColor = RatingEasyColor,
                showLabel = false,
                testTag = "rate_easy_button",
                onClick = { onRateCard(ReviewRating.EASY) }
            )
        )
    }

    val orderedStudyButtons = remember(studyButtonOrder, studyButtonsById) {
        val orderedIds = (studyButtonOrder + studyButtonsById.keys).distinct()
        orderedIds.mapNotNull { studyButtonsById[it] }
    }

    Row(
        modifier = modifier.fillMaxSize()
    ) {
        if (menuBarSide == MenuBarSide.LEFT) {
            RepositionableRailBar(
                items = orderedStudyButtons,
                side = menuBarSide,
                verticalBias = menuBarVerticalBias,
                onSwitchSide = onSwitchMenuBarSide,
                onUpdateVerticalBias = onUpdateMenuBarVerticalBias,
                onReorderItems = onReorderStudyButtons,
                railTestTag = "study_action_bar"
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(
                    start = if (menuBarSide == MenuBarSide.LEFT) 4.dp else 12.dp,
                    end = if (menuBarSide == MenuBarSide.RIGHT) 4.dp else 12.dp,
                    top = 12.dp,
                    bottom = 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Clean Study Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = session.deckName.substringAfterLast("::"),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                NeuPillBadge(
                    text = if (session.isFinished || session.queue.isEmpty()) "DONE"
                    else "${session.currentIndex + 1} / ${session.queue.size}",
                    accentColor = MaterialTheme.colorScheme.primary
                )
            }

            NeuProgressBar(
                progress = if (session.isFinished) 1f else session.progressFraction,
                height = 7.dp
            )

            if (session.queue.isEmpty() || session.isFinished || currentCard == null) {
                StudyCompletionCard(
                    session = session,
                    onRestartCramSession = onRestartCramSession,
                    onCloseSession = onCloseSession,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Neu3DFlipFlashcard(
                        card = currentCard,
                        isFlipped = session.isFlipped,
                        flipAnimationMs = flipAnimationMs,
                        showCardMetadata = showCardMetadata,
                        resolveMediaFile = resolveMediaFile,
                        onFlip = onFlipCard,
                        modifier = Modifier
                            .fillMaxWidth(cardWidthFraction.coerceIn(0.55f, 1.0f))
                            .fillMaxHeight(cardHeightFraction.coerceIn(0.35f, 1.0f))
                    )
                }
            }
        }

        if (menuBarSide == MenuBarSide.RIGHT) {
            RepositionableRailBar(
                items = orderedStudyButtons,
                side = menuBarSide,
                verticalBias = menuBarVerticalBias,
                onSwitchSide = onSwitchMenuBarSide,
                onUpdateVerticalBias = onUpdateMenuBarVerticalBias,
                onReorderItems = onReorderStudyButtons,
                railTestTag = "study_action_bar"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Neu3DFlipFlashcard(
    card: Flashcard,
    isFlipped: Boolean,
    flipAnimationMs: Int,
    showCardMetadata: Boolean,
    resolveMediaFile: (String) -> File?,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = flipAnimationMs, easing = FastOutSlowInEasing),
        label = "card3DRotation"
    )
    val density = LocalDensity.current.density
    val showingBack = rotation > 90f

    // Hashtags are collapsed by default for each card during study
    var isTagsExpanded by rememberSaveable(card.id) { mutableStateOf(false) }

    val isImageOcclusion = remember(card.noteType, card.front) {
        card.noteType == "image_occlusion" || ImageOcclusionHelper.isImageOcclusionSyntax(card.front)
    }

    val displayFront = remember(card.front, card.noteType) {
        if (card.noteType == "cloze" && card.front.contains("{{c")) {
            AnkiPackageManager.formatClozeFront(card.front, 1)
        } else {
            card.front
        }
    }
    val displayBack = remember(card.front, card.back, card.noteType) {
        if (card.noteType == "cloze" && card.front.contains("{{c")) {
            val revealed = AnkiPackageManager.formatClozeBack(card.front)
            if (card.back.isNotBlank()) "$revealed\n\n${card.back}" else revealed
        } else {
            card.back.ifBlank { "(No back text)" }
        }
    }

    val noteTypeBadgeText = when {
        isImageOcclusion -> "IMAGE OCCLUSION"
        else -> card.noteType.uppercase()
    }

    NeuCard(
        cornerRadius = 28.dp,
        elevation = 7.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onFlip,
        modifier = modifier
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .testTag("study_flip_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (showingBack) {
                        rotationY = 180f
                    }
                },
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NeuPillBadge(
                        text = if (showingBack) "ANSWER" else "PROMPT",
                        accentColor = if (showingBack) RatingGoodColor else MaterialTheme.colorScheme.primary
                    )
                    NeuPillBadge(
                        text = noteTypeBadgeText,
                        accentColor = MaterialTheme.colorScheme.secondary
                    )
                }

                if (showCardMetadata) {
                    Text(
                        text = "EF ${String.format("%.2f", card.easeFactor)} • ${card.intervalDays}d",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isImageOcclusion) {
                    ImageOcclusionStudyContent(
                        card = card,
                        showingBack = showingBack,
                        resolveMediaFile = resolveMediaFile
                    )
                } else {
                    if (!showingBack) {
                        Text(
                            text = displayFront,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neuInset(cornerRadius = 16.dp, depth = 2.5.dp)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = displayFront,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = displayBack,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (card.mediaFiles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        card.mediaFiles.forEach { mediaName ->
                            val file = resolveMediaFile(mediaName)
                            if (file != null && file.exists()) {
                                val aspectRatio = remember(file.absolutePath) {
                                    ImageOcclusionHelper.resolveImageAspectRatio(file)
                                }
                                AsyncImage(
                                    model = file,
                                    contentDescription = mediaName,
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .let { baseMod ->
                                            if (aspectRatio != null && aspectRatio > 0f) {
                                                baseMod.aspectRatio(aspectRatio)
                                            } else {
                                                baseMod
                                            }
                                        }
                                        .clip(RoundedCornerShape(16.dp))
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Hashtags Section (collapsed by default to keep study card clean)
            if (card.tags.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .neuInset(cornerRadius = 10.dp, depth = 1.5.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { isTagsExpanded = !isTagsExpanded }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("toggle_card_tags_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isTagsExpanded) "Hide tags" else "${card.tags.size} tag${if (card.tags.size > 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (isTagsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isTagsExpanded) "Collapse tags" else "Expand tags",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = isTagsExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            card.tags.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .neuInset(cornerRadius = 10.dp, depth = 1.5.dp)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun ImageOcclusionStudyContent(
    card: Flashcard,
    showingBack: Boolean,
    resolveMediaFile: (String) -> File?
) {
    val parsedIo = remember(card.front) {
        ImageOcclusionHelper.parseFrontPayload(card.front)
    }

    val baseImageFile = remember(card.mediaFiles) {
        card.mediaFiles.firstOrNull { !it.endsWith(".svg", ignoreCase = true) }?.let(resolveMediaFile)
            ?: card.mediaFiles.firstOrNull()?.let(resolveMediaFile)
    }

    val effectiveRects: List<ImageOcclusionRect> = remember(card.id, parsedIo.rects, card.mediaFiles) {
        if (parsedIo.rects.isNotEmpty()) {
            parsedIo.rects
        } else {
            val qSvg = card.mediaFiles.firstOrNull {
                it.endsWith("-Q.svg", ignoreCase = true) || it.endsWith(".svg", ignoreCase = true)
            }?.let(resolveMediaFile)
            val aSvg = card.mediaFiles.firstOrNull {
                it.endsWith("-A.svg", ignoreCase = true)
            }?.let(resolveMediaFile)
            if (qSvg != null) {
                ImageOcclusionHelper.parseSvgMaskFile(qSvg, aSvg)
            } else {
                emptyList()
            }
        }
    }

    val rasterQuestionMaskFile = remember(card.mediaFiles) {
        card.mediaFiles.drop(1).firstOrNull {
            !it.endsWith(".svg", ignoreCase = true) &&
                (it.contains("-Q.", ignoreCase = true) || card.mediaFiles.size >= 2)
        }?.let(resolveMediaFile)
    }

    val rasterAnswerMaskFile = remember(card.mediaFiles) {
        card.mediaFiles.drop(1).firstOrNull {
            !it.endsWith(".svg", ignoreCase = true) && it.contains("-A.", ignoreCase = true)
        }?.let(resolveMediaFile)
    }

    val imageAspectRatio = remember(baseImageFile?.absolutePath) {
        ImageOcclusionHelper.resolveImageAspectRatio(baseImageFile) ?: 1.33f
    }

    // Track per-mask manual peek state so user can tap individual masks to peek/hide
    val manuallyRevealedMasks = remember(card.id, showingBack) {
        mutableStateMapOf<Int, Boolean>()
    }
    var revealAllMasks by remember(card.id, showingBack) {
        mutableStateOf(false)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = parsedIo.headerPrompt,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (baseImageFile != null && baseImageFile.exists()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuInset(cornerRadius = 18.dp, depth = 3.dp)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .aspectRatio(imageAspectRatio)
                    .testTag("image_occlusion_canvas")
            ) {
                val boxWidthPx = constraints.maxWidth.toFloat()
                val boxHeightPx = constraints.maxHeight.toFloat()
                val density = LocalDensity.current

                AsyncImage(
                    model = baseImageFile,
                    contentDescription = parsedIo.headerPrompt,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                if (effectiveRects.isNotEmpty()) {
                    effectiveRects.forEachIndexed { idx, rect ->
                        val isTarget = rect.isTarget
                        val defaultRevealed = showingBack && isTarget
                        val isRevealed = revealAllMasks || (manuallyRevealedMasks[idx] ?: defaultRevealed)

                        val leftPx = (rect.left * boxWidthPx).roundToInt()
                        val topPx = (rect.top * boxHeightPx).roundToInt()
                        val widthDp = with(density) { (rect.width * boxWidthPx).coerceAtLeast(24f).toDp() }
                        val heightDp = with(density) { (rect.height * boxHeightPx).coerceAtLeast(20f).toDp() }

                        val maskFillColor = when {
                            isRevealed -> Color.Transparent
                            isTarget -> RatingAgainColor.copy(alpha = 0.94f)
                            else -> RatingHardColor.copy(alpha = 0.88f)
                        }
                        val maskBorderColor = when {
                            isRevealed && isTarget -> RatingGoodColor
                            isRevealed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                            isTarget -> Color.White.copy(alpha = 0.9f)
                            else -> Color.White.copy(alpha = 0.55f)
                        }

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(width = widthDp, height = heightDp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(maskFillColor)
                                .border(
                                    width = if (isTarget) 2.5.dp else 1.5.dp,
                                    color = maskBorderColor,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    manuallyRevealedMasks[idx] = !isRevealed
                                }
                                .testTag("occlusion_mask_${idx + 1}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!isRevealed) {
                                Text(
                                    text = if (isTarget) "?" else "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    val activeRasterMask = if (showingBack) {
                        rasterAnswerMaskFile
                    } else {
                        rasterQuestionMaskFile
                    }
                    if (activeRasterMask != null && activeRasterMask.exists() && !revealAllMasks) {
                        AsyncImage(
                            model = activeRasterMask,
                            contentDescription = "Occlusion Mask",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            if (effectiveRects.size > 1 || rasterQuestionMaskFile != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showingBack) "Target mask revealed • Tap any box to peek"
                        else "Tap card to flip or tap a box to peek",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .neuInset(cornerRadius = 10.dp, depth = 1.8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { revealAllMasks = !revealAllMasks }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("toggle_all_occlusion_masks_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (revealAllMasks) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (revealAllMasks) "Restore Masks" else "Toggle Masks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuInset(cornerRadius = 16.dp, depth = 2.5.dp)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Image asset not found (${card.mediaFiles.firstOrNull() ?: "none"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (showingBack && card.back.isNotBlank()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuInset(cornerRadius = 16.dp, depth = 2.5.dp)
                    .padding(12.dp)
            ) {
                Text(
                    text = card.back,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StudyCompletionCard(
    session: StudySessionUiState,
    onRestartCramSession: () -> Unit,
    onCloseSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accuracy = if (session.completedCount == 0) 100
    else ((session.correctCount.toFloat() / session.completedCount.toFloat()) * 100).toInt()

    NeuCard(
        cornerRadius = 28.dp,
        elevation = 7.dp,
        contentPadding = PaddingValues(24.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = RatingGoodColor,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Session Complete",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuInset(cornerRadius = 18.dp, depth = 3.dp)
                    .padding(vertical = 16.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = session.completedCount.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "REVIEWS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$accuracy%",
                        style = MaterialTheme.typography.headlineMedium,
                        color = RatingGoodColor
                    )
                    Text(
                        text = "RETENTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NeuButton(
                    onClick = onRestartCramSession,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Practice")
                }

                NeuButton(
                    onClick = onCloseSession,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("finish_session_button")
                ) {
                    Text("Done")
                }
            }
        }
    }
}
