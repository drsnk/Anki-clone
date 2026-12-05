package com.example.domain

import com.example.data.model.CardState
import com.example.data.model.Flashcard
import com.example.data.model.ReviewRating
import kotlin.math.max
import kotlin.math.roundToLong

data class ScheduleResult(
    val nextState: CardState,
    val nextEaseFactor: Double,
    val nextIntervalDays: Long,
    val nextRepetitions: Long,
    val nextLapses: Long,
    val nextDueAtMillis: Long,
    val displayInterval: String
)

/**
 * Anki-compatible SM-2 Spaced Repetition Engine.
 * Computes next intervals, ease factors, lapses, and human-friendly interval labels.
 */
object SrsScheduler {

    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 86_400_000L
    private const val MIN_EASE = 1.3
    private const val MAX_EASE = 5.0

    fun previewIntervals(card: Flashcard, nowMillis: Long = System.currentTimeMillis()): Map<ReviewRating, String> =
        ReviewRating.entries.associateWith { rating ->
            schedule(card, rating, nowMillis).displayInterval
        }

    fun schedule(
        card: Flashcard,
        rating: ReviewRating,
        nowMillis: Long = System.currentTimeMillis()
    ): ScheduleResult {
        val currentState = card.cardStateEnum()
        val currentEase = card.easeFactor.coerceIn(MIN_EASE, MAX_EASE)
        val currentIvl = card.intervalDays.coerceAtLeast(0L)
        val currentReps = card.repetitions.coerceAtLeast(0L)
        val currentLapses = card.lapses.coerceAtLeast(0L)

        return when (currentState) {
            CardState.NEW, CardState.LEARNING -> scheduleLearning(
                rating = rating,
                ease = currentEase,
                reps = currentReps,
                lapses = currentLapses,
                nowMillis = nowMillis
            )

            CardState.REVIEW -> scheduleReview(
                rating = rating,
                ease = currentEase,
                intervalDays = max(1L, currentIvl),
                reps = currentReps,
                lapses = currentLapses,
                nowMillis = nowMillis
            )

            CardState.RELEARNING -> scheduleRelearning(
                rating = rating,
                ease = currentEase,
                intervalDays = max(1L, currentIvl),
                reps = currentReps,
                lapses = currentLapses,
                nowMillis = nowMillis
            )
        }
    }

    private fun scheduleLearning(
        rating: ReviewRating,
        ease: Double,
        reps: Long,
        lapses: Long,
        nowMillis: Long
    ): ScheduleResult = when (rating) {
        ReviewRating.AGAIN -> ScheduleResult(
            nextState = CardState.LEARNING,
            nextEaseFactor = ease,
            nextIntervalDays = 0L,
            nextRepetitions = reps + 1L,
            nextLapses = lapses,
            nextDueAtMillis = nowMillis + 1L * MINUTE_MS,
            displayInterval = "1m"
        )

        ReviewRating.HARD -> ScheduleResult(
            nextState = CardState.LEARNING,
            nextEaseFactor = ease,
            nextIntervalDays = 0L,
            nextRepetitions = reps + 1L,
            nextLapses = lapses,
            nextDueAtMillis = nowMillis + 6L * MINUTE_MS,
            displayInterval = "6m"
        )

        ReviewRating.GOOD -> {
            val nextIvl = if (reps == 0L) 1L else 6L
            ScheduleResult(
                nextState = CardState.REVIEW,
                nextEaseFactor = ease,
                nextIntervalDays = nextIvl,
                nextRepetitions = reps + 1L,
                nextLapses = lapses,
                nextDueAtMillis = nowMillis + nextIvl * DAY_MS,
                displayInterval = formatDays(nextIvl)
            )
        }

        ReviewRating.EASY -> ScheduleResult(
            nextState = CardState.REVIEW,
            nextEaseFactor = (ease + 0.15).coerceIn(MIN_EASE, MAX_EASE),
            nextIntervalDays = 4L,
            nextRepetitions = reps + 1L,
            nextLapses = lapses,
            nextDueAtMillis = nowMillis + 4L * DAY_MS,
            displayInterval = "4d"
        )
    }

    private fun scheduleReview(
        rating: ReviewRating,
        ease: Double,
        intervalDays: Long,
        reps: Long,
        lapses: Long,
        nowMillis: Long
    ): ScheduleResult = when (rating) {
        ReviewRating.AGAIN -> ScheduleResult(
            nextState = CardState.RELEARNING,
            nextEaseFactor = (ease - 0.20).coerceIn(MIN_EASE, MAX_EASE),
            nextIntervalDays = max(1L, (intervalDays * 0.5).roundToLong()),
            nextRepetitions = reps + 1L,
            nextLapses = lapses + 1L,
            nextDueAtMillis = nowMillis + 10L * MINUTE_MS,
            displayInterval = "10m"
        )

        ReviewRating.HARD -> {
            val nextIvl = max(intervalDays + 1L, (intervalDays * 1.2).roundToLong())
            ScheduleResult(
                nextState = CardState.REVIEW,
                nextEaseFactor = (ease - 0.15).coerceIn(MIN_EASE, MAX_EASE),
                nextIntervalDays = nextIvl,
                nextRepetitions = reps + 1L,
                nextLapses = lapses,
                nextDueAtMillis = nowMillis + nextIvl * DAY_MS,
                displayInterval = formatDays(nextIvl)
            )
        }

        ReviewRating.GOOD -> {
            val nextIvl = max(intervalDays + 1L, (intervalDays * ease).roundToLong())
            ScheduleResult(
                nextState = CardState.REVIEW,
                nextEaseFactor = ease,
                nextIntervalDays = nextIvl,
                nextRepetitions = reps + 1L,
                nextLapses = lapses,
                nextDueAtMillis = nowMillis + nextIvl * DAY_MS,
                displayInterval = formatDays(nextIvl)
            )
        }

        ReviewRating.EASY -> {
            val nextEase = (ease + 0.15).coerceIn(MIN_EASE, MAX_EASE)
            val nextIvl = max(intervalDays + 2L, (intervalDays * nextEase * 1.3).roundToLong())
            ScheduleResult(
                nextState = CardState.REVIEW,
                nextEaseFactor = nextEase,
                nextIntervalDays = nextIvl,
                nextRepetitions = reps + 1L,
                nextLapses = lapses,
                nextDueAtMillis = nowMillis + nextIvl * DAY_MS,
                displayInterval = formatDays(nextIvl)
            )
        }
    }

    private fun scheduleRelearning(
        rating: ReviewRating,
        ease: Double,
        intervalDays: Long,
        reps: Long,
        lapses: Long,
        nowMillis: Long
    ): ScheduleResult = when (rating) {
        ReviewRating.AGAIN -> ScheduleResult(
            nextState = CardState.RELEARNING,
            nextEaseFactor = ease,
            nextIntervalDays = 1L,
            nextRepetitions = reps + 1L,
            nextLapses = lapses,
            nextDueAtMillis = nowMillis + 5L * MINUTE_MS,
            displayInterval = "5m"
        )

        ReviewRating.HARD -> ScheduleResult(
            nextState = CardState.RELEARNING,
            nextEaseFactor = ease,
            nextIntervalDays = 1L,
            nextRepetitions = reps + 1L,
            nextLapses = lapses,
            nextDueAtMillis = nowMillis + 15L * MINUTE_MS,
            displayInterval = "15m"
        )

        ReviewRating.GOOD -> {
            val graduated = max(1L, intervalDays)
            ScheduleResult(
                nextState = CardState.REVIEW,
                nextEaseFactor = ease,
                nextIntervalDays = graduated,
                nextRepetitions = reps + 1L,
                nextLapses = lapses,
                nextDueAtMillis = nowMillis + graduated * DAY_MS,
                displayInterval = formatDays(graduated)
            )
        }

        ReviewRating.EASY -> {
            val nextIvl = max(4L, intervalDays + 2L)
            ScheduleResult(
                nextState = CardState.REVIEW,
                nextEaseFactor = (ease + 0.10).coerceIn(MIN_EASE, MAX_EASE),
                nextIntervalDays = nextIvl,
                nextRepetitions = reps + 1L,
                nextLapses = lapses,
                nextDueAtMillis = nowMillis + nextIvl * DAY_MS,
                displayInterval = formatDays(nextIvl)
            )
        }
    }

    fun formatDays(days: Long): String = when {
        days <= 0L -> "<1d"
        days < 30L -> "${days}d"
        days < 365L -> {
            val months = days / 30.0
            if (months >= 10.0) "${months.roundToLong()}mo" else String.format("%.1fmo", months)
        }
        else -> {
            val years = days / 365.0
            String.format("%.1fy", years)
        }
    }
}
