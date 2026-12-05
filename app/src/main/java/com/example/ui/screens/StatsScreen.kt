package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CardState
import com.example.data.model.Flashcard
import com.example.data.model.ReviewLog
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuProgressBar
import com.example.ui.components.neuInset
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingEasyColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.RatingHardColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    allCards: List<Flashcard>,
    reviewLogs: List<ReviewLog>,
    modifier: Modifier = Modifier
) {
    val newCount = remember(allCards) { allCards.count { !it.suspended && it.cardStateEnum() == CardState.NEW } }
    val learningCount = remember(allCards) {
        allCards.count {
            val st = it.cardStateEnum()
            !it.suspended && (st == CardState.LEARNING || st == CardState.RELEARNING)
        }
    }
    val youngReviewCount = remember(allCards) {
        allCards.count { !it.suspended && it.cardStateEnum() == CardState.REVIEW && it.intervalDays < 14L }
    }
    val matureReviewCount = remember(allCards) {
        allCards.count { !it.suspended && it.cardStateEnum() == CardState.REVIEW && it.intervalDays >= 14L }
    }
    val averageEase = remember(allCards) {
        if (allCards.isEmpty()) 2.50 else allCards.map { it.easeFactor }.average()
    }

    val againReviews = remember(reviewLogs) { reviewLogs.count { it.rating == 1L } }
    val hardReviews = remember(reviewLogs) { reviewLogs.count { it.rating == 2L } }
    val goodReviews = remember(reviewLogs) { reviewLogs.count { it.rating == 3L } }
    val easyReviews = remember(reviewLogs) { reviewLogs.count { it.rating == 4L } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("stats_screen_list"),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Statistics",
                style = MaterialTheme.typography.headlineLarge
            )
        }

        // 1. Key Overview Metrics
        item {
            NeuCard(
                cornerRadius = 26.dp,
                elevation = 6.dp,
                contentPadding = PaddingValues(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuInset(cornerRadius = 18.dp, depth = 3.dp)
                        .padding(vertical = 16.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatHeroCell(
                        label = "TOTAL REVIEWS",
                        value = reviewLogs.size.toString(),
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatHeroCell(
                        label = "AVG EASE",
                        value = "${String.format("%.2f", averageEase)}x",
                        color = MaterialTheme.colorScheme.secondary
                    )
                    StatHeroCell(
                        label = "MATURE (≥14D)",
                        value = matureReviewCount.toString(),
                        color = RatingGoodColor
                    )
                }
            }
        }

        // 2. 7-Day Review Activity Bar Chart (Custom Canvas)
        item {
            NeuCard(
                cornerRadius = 26.dp,
                elevation = 6.dp,
                contentPadding = PaddingValues(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "7-Day Review Activity",
                            style = MaterialTheme.typography.titleLarge
                        )
                        NeuPillBadge(
                            text = "${reviewLogs.size} LOGGED",
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }

                    SevenDayReviewBarChart(
                        reviewLogs = reviewLogs,
                        barColor = MaterialTheme.colorScheme.primary,
                        emptyBarColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
                }
            }
        }

        // 3. Card Maturity Breakdown
        item {
            NeuCard(
                cornerRadius = 26.dp,
                elevation = 6.dp,
                contentPadding = PaddingValues(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val total = allCards.size.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Card Maturity Distribution",
                        style = MaterialTheme.typography.titleLarge
                    )

                    MaturityRow(
                        label = "New (Unseen)",
                        count = newCount,
                        fraction = newCount.toFloat() / total,
                        color = RatingEasyColor
                    )
                    MaturityRow(
                        label = "Learning / Relearning",
                        count = learningCount,
                        fraction = learningCount.toFloat() / total,
                        color = RatingHardColor
                    )
                    MaturityRow(
                        label = "Young Review (<14 days)",
                        count = youngReviewCount,
                        fraction = youngReviewCount.toFloat() / total,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    MaturityRow(
                        label = "Mature Review (≥14 days)",
                        count = matureReviewCount,
                        fraction = matureReviewCount.toFloat() / total,
                        color = RatingGoodColor
                    )
                }
            }
        }

        // 4. Answer Rating Breakdown
        item {
            NeuCard(
                cornerRadius = 26.dp,
                elevation = 6.dp,
                contentPadding = PaddingValues(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val totalRev = reviewLogs.size.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "SM-2 Button Accuracy Breakdown",
                        style = MaterialTheme.typography.titleLarge
                    )

                    MaturityRow(
                        label = "Again (Lapse / Repeat)",
                        count = againReviews,
                        fraction = againReviews.toFloat() / totalRev,
                        color = RatingAgainColor
                    )
                    MaturityRow(
                        label = "Hard (1.2x Interval)",
                        count = hardReviews,
                        fraction = hardReviews.toFloat() / totalRev,
                        color = RatingHardColor
                    )
                    MaturityRow(
                        label = "Good (Standard EF Interval)",
                        count = goodReviews,
                        fraction = goodReviews.toFloat() / totalRev,
                        color = RatingGoodColor
                    )
                    MaturityRow(
                        label = "Easy (Bonus EF Boost)",
                        count = easyReviews,
                        fraction = easyReviews.toFloat() / totalRev,
                        color = RatingEasyColor
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatHeroCell(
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
private fun MaturityRow(
    label: String,
    count: Int,
    fraction: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(
                text = "$count (${(fraction * 100).toInt()}%)",
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
        }
        NeuProgressBar(
            progress = fraction,
            accentColor = color,
            height = 8.dp
        )
    }
}

@Composable
private fun SevenDayReviewBarChart(
    reviewLogs: List<ReviewLog>,
    barColor: Color,
    emptyBarColor: Color
) {
    val dayBuckets = remember(reviewLogs) {
        val fmt = SimpleDateFormat("EEE", Locale.US)
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis
        val dayMs = 86_400_000L

        (6 downTo 0).map { daysAgo ->
            val start = todayStart - daysAgo * dayMs
            val end = start + dayMs
            val count = reviewLogs.count { it.reviewedAtMillis in start until end }
            val label = fmt.format(Date(start))
            label to count
        }
    }

    val maxCount = remember(dayBuckets) { dayBuckets.maxOfOrNull { it.second }?.coerceAtLeast(5) ?: 5 }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .neuInset(cornerRadius = 18.dp, depth = 3.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val barCount = dayBuckets.size
            val slotWidth = size.width / barCount
            val barWidth = (slotWidth * 0.46f).coerceAtMost(32.dp.toPx())

            dayBuckets.forEachIndexed { index, (_, count) ->
                val centerX = slotWidth * index + slotWidth / 2f
                val ratio = (count.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f)
                val barHeight = size.height * ratio
                val topY = size.height - barHeight

                drawRoundRect(
                    color = if (count > 0) barColor else emptyBarColor,
                    topLeft = Offset(centerX - barWidth / 2f, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            dayBuckets.forEach { (dayLabel, count) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (count > 0) barColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
