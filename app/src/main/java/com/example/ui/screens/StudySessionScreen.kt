package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.anki.AnkiPackageManager
import com.example.data.local.MenuBarSide
import com.example.data.model.Flashcard
import com.example.data.model.ReviewRating
import com.example.domain.SrsScheduler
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudySessionScreen(
    session: StudySessionUiState,
    flipAnimationMs: Int = 380,
    showCardMetadata: Boolean = true,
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
    val intervalPreviews = remember(currentCard?.id, currentCard?.state, currentCard?.intervalDays, currentCard?.easeFactor) {
        if (currentCard != null) SrsScheduler.previewIntervals(currentCard) else emptyMap()
    }

    val primaryAccent = MaterialTheme.colorScheme.primary
    val studyButtonsById = remember(session.isFlipped, currentCard, intervalPreviews, primaryAccent) {
        mapOf(
            "back" to RailButtonSpec(
                id = "back",
                label = "Back",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                selected = false,
                testTag = "close_study_button",
                onClick = onCloseSession
            ),
            "flip" to RailButtonSpec(
                id = "flip",
                label = if (session.isFlipped) "Prompt" else "Answer",
                icon = Icons.Default.Flip,
                selected = session.isFlipped,
                accentColor = primaryAccent,
                testTag = "reveal_answer_button",
                onClick = onFlipCard
            ),
            "again" to RailButtonSpec(
                id = "again",
                label = "Again",
                icon = Icons.Default.Replay,
                accentColor = RatingAgainColor,
                badgeText = intervalPreviews[ReviewRating.AGAIN] ?: "1m",
                testTag = "rate_again_button",
                onClick = { onRateCard(ReviewRating.AGAIN) }
            ),
            "hard" to RailButtonSpec(
                id = "hard",
                label = "Hard",
                icon = Icons.Default.History,
                accentColor = RatingHardColor,
                badgeText = intervalPreviews[ReviewRating.HARD] ?: "6m",
                testTag = "rate_hard_button",
                onClick = { onRateCard(ReviewRating.HARD) }
            ),
            "good" to RailButtonSpec(
                id = "good",
                label = "Good",
                icon = Icons.Default.Check,
                accentColor = RatingGoodColor,
                badgeText = intervalPreviews[ReviewRating.GOOD] ?: "1d",
                testTag = "rate_good_button",
                onClick = { onRateCard(ReviewRating.GOOD) }
            ),
            "easy" to RailButtonSpec(
                id = "easy",
                label = "Easy",
                icon = Icons.Default.Bolt,
                accentColor = RatingEasyColor,
                badgeText = intervalPreviews[ReviewRating.EASY] ?: "4d",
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
                    start = if (menuBarSide == MenuBarSide.LEFT) 8.dp else 16.dp,
                    end = if (menuBarSide == MenuBarSide.RIGHT) 8.dp else 16.dp,
                    top = 14.dp,
                    bottom = 14.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Clean Study Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = session.deckName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(10.dp))

                NeuPillBadge(
                    text = if (session.isFinished || session.queue.isEmpty()) "DONE"
                    else "${session.currentIndex + 1} / ${session.queue.size}",
                    accentColor = MaterialTheme.colorScheme.primary
                )
            }

            NeuProgressBar(
                progress = if (session.isFinished) 1f else session.progressFraction,
                height = 8.dp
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
                        .fillMaxWidth()
                ) {
                    Neu3DFlipFlashcard(
                        card = currentCard,
                        isFlipped = session.isFlipped,
                        flipAnimationMs = flipAnimationMs,
                        showCardMetadata = showCardMetadata,
                        resolveMediaFile = resolveMediaFile,
                        onFlip = onFlipCard,
                        modifier = Modifier.fillMaxSize()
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

    NeuCard(
        cornerRadius = 30.dp,
        elevation = 8.dp,
        contentPadding = PaddingValues(22.dp),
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeuPillBadge(
                        text = if (showingBack) "ANSWER" else "PROMPT",
                        accentColor = if (showingBack) RatingGoodColor else MaterialTheme.colorScheme.primary
                    )
                    NeuPillBadge(
                        text = card.noteType.uppercase(),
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
                    .padding(vertical = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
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
                            .padding(14.dp)
                    ) {
                        Text(
                            text = displayFront,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = displayBack,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (card.mediaFiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    card.mediaFiles.forEach { mediaName ->
                        val file = resolveMediaFile(mediaName)
                        if (file != null) {
                            AsyncImage(
                                model = file,
                                contentDescription = mediaName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (card.tags.isNotEmpty()) {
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
