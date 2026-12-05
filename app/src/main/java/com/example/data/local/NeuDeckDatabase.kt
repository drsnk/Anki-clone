package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverters
import androidx.room.Update
import com.example.data.model.Flashcard
import com.example.data.model.FlashcardDeck
import com.example.data.model.ReviewLog
import com.example.data.model.RoomListConverters
import kotlinx.coroutines.flow.Flow

@Dao
interface NeuDeckDao {

    @Query("SELECT * FROM decks ORDER BY updatedAtMillis DESC")
    fun observeAllDecks(): Flow<List<FlashcardDeck>>

    @Query("SELECT * FROM decks WHERE id = :deckId LIMIT 1")
    suspend fun getDeckById(deckId: String): FlashcardDeck?

    @Query("SELECT COUNT(*) FROM decks")
    suspend fun getDeckCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: FlashcardDeck)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDecks(decks: List<FlashcardDeck>)

    @Update
    suspend fun updateDeck(deck: FlashcardDeck)

    @Query("DELETE FROM decks WHERE id = :deckId")
    suspend fun deleteDeckById(deckId: String)

    @Query("SELECT * FROM cards ORDER BY createdAtMillis ASC")
    fun observeAllCards(): Flow<List<Flashcard>>

    @Query("SELECT * FROM cards WHERE deckId = :deckId ORDER BY createdAtMillis ASC")
    fun observeCardsByDeck(deckId: String): Flow<List<Flashcard>>

    @Query("SELECT * FROM cards WHERE deckId = :deckId ORDER BY createdAtMillis ASC")
    suspend fun getCardsByDeckOnce(deckId: String): List<Flashcard>

    @Query("SELECT * FROM cards WHERE id = :cardId LIMIT 1")
    suspend fun getCardById(cardId: String): Flashcard?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: Flashcard)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<Flashcard>)

    @Update
    suspend fun updateCard(card: Flashcard)

    @Query("DELETE FROM cards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: String)

    @Query("SELECT * FROM review_logs ORDER BY reviewedAtMillis DESC LIMIT 500")
    fun observeReviewLogs(): Flow<List<ReviewLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReviewLog(log: ReviewLog)

    @Query("UPDATE cards SET state = 'NEW', easeFactor = :startingEase, intervalDays = 0, repetitions = 0, lapses = 0, dueAtMillis = 0, suspended = 0")
    suspend fun resetAllCardsToNew(startingEase: Double = 2.5)

    @Query("DELETE FROM review_logs")
    suspend fun clearAllReviewLogs()

    @Transaction
    suspend fun insertDecksWithCards(
        decks: List<FlashcardDeck>,
        cards: List<Flashcard>
    ) {
        insertDecks(decks)
        insertCards(cards)
    }
}

@Database(
    entities = [FlashcardDeck::class, Flashcard::class, ReviewLog::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(RoomListConverters::class)
abstract class NeuDeckDatabase : RoomDatabase() {
    abstract fun neuDeckDao(): NeuDeckDao

    companion object {
        @Volatile
        private var INSTANCE: NeuDeckDatabase? = null

        fun getInstance(context: Context): NeuDeckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NeuDeckDatabase::class.java,
                    "neudeck_anki.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
