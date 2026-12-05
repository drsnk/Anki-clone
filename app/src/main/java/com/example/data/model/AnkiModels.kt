package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import org.json.JSONArray
import java.util.UUID

enum class CardState(val wireValue: String, val displayLabel: String) {
    NEW("NEW", "New"),
    LEARNING("LEARNING", "Learning"),
    REVIEW("REVIEW", "Review"),
    RELEARNING("RELEARNING", "Relearning");

    companion object {
        fun fromWire(raw: String?): CardState =
            entries.firstOrNull { it.wireValue == raw } ?: NEW
    }
}

enum class ReviewRating(val code: Long, val label: String) {
    AGAIN(1L, "Again"),
    HARD(2L, "Hard"),
    GOOD(3L, "Good"),
    EASY(4L, "Easy");

    companion object {
        fun fromCode(code: Long): ReviewRating =
            entries.firstOrNull { it.code == code } ?: GOOD
    }
}

class RoomListConverters {
    @TypeConverter
    fun fromStringList(list: List<String>?): String {
        val arr = JSONArray()
        list.orEmpty().forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun toStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "")
                    if (value.isNotBlank()) add(value)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Entity(tableName = "decks")
data class FlashcardDeck(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val description: String = "",
    val accentHex: String = "#0284C7",
    val sourceFormat: String = "native",
    val cardCount: Long = 0L,
    val dueCount: Long = 0L,
    val newCount: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cards",
    foreignKeys = [
        ForeignKey(
            entity = FlashcardDeck::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["deckId"]), Index(value = ["dueAtMillis"])]
)
data class Flashcard(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val deckId: String = "",
    val front: String = "",
    val back: String = "",
    val noteType: String = "basic",
    val tags: List<String> = emptyList(),
    val mediaFiles: List<String> = emptyList(),
    val state: String = CardState.NEW.wireValue,
    val easeFactor: Double = 2.5,
    val intervalDays: Long = 0L,
    val repetitions: Long = 0L,
    val lapses: Long = 0L,
    val dueAtMillis: Long = 0L,
    val suspended: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun cardStateEnum(): CardState = CardState.fromWire(state)

    fun isDue(nowMillis: Long): Boolean =
        !suspended && (cardStateEnum() == CardState.NEW || dueAtMillis <= nowMillis)
}

@Entity(
    tableName = "review_logs",
    indices = [Index(value = ["deckId"]), Index(value = ["cardId"]), Index(value = ["reviewedAtMillis"])]
)
data class ReviewLog(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val deckId: String = "",
    val cardId: String = "",
    val rating: Long = 3L,
    val previousInterval: Long = 0L,
    val newInterval: Long = 1L,
    val durationMs: Long = 0L,
    val reviewedAtMillis: Long = System.currentTimeMillis()
)

data class DeckWithMetrics(
    val deck: FlashcardDeck,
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
}

data class PackageImportSummary(
    val format: String,
    val decksImported: Int,
    val cardsImported: Int,
    val mediaFilesExtracted: Int
)

data class ParsedAnkiDeck(
    val sourceDeckId: String,
    val name: String,
    val description: String,
    val cards: List<ParsedAnkiCard>
)

data class ParsedAnkiCard(
    val front: String,
    val back: String,
    val noteType: String,
    val tags: List<String>,
    val mediaFiles: List<String>,
    val state: CardState,
    val easeFactor: Double,
    val intervalDays: Long,
    val repetitions: Long,
    val lapses: Long,
    val dueAtMillis: Long,
    val suspended: Boolean
)
