package com.example.data.repository

import android.net.Uri
import com.example.data.anki.AnkiPackageManager
import com.example.data.local.NeuDeckDao
import com.example.data.model.CardState
import com.example.data.model.DeckWithMetrics
import com.example.data.model.Flashcard
import com.example.data.model.FlashcardDeck
import com.example.data.model.PackageImportSummary
import com.example.data.model.ReviewLog
import com.example.data.model.ReviewRating
import com.example.domain.SrsScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.io.File
import java.util.UUID

class FlashcardRepository(
    private val dao: NeuDeckDao,
    private val packageManager: AnkiPackageManager
) {
    val allDecksFlow: Flow<List<FlashcardDeck>> = dao.observeAllDecks()
    val allCardsFlow: Flow<List<Flashcard>> = dao.observeAllCards()
    val reviewLogsFlow: Flow<List<ReviewLog>> = dao.observeReviewLogs()

    val decksWithMetricsFlow: Flow<List<DeckWithMetrics>> = combine(
        dao.observeAllDecks(),
        dao.observeAllCards()
    ) { decks, allCards ->
        val now = System.currentTimeMillis()
        val cardsByDeck = allCards.groupBy { it.deckId }
        decks.map { deck ->
            val cards = cardsByDeck[deck.id].orEmpty()
            val activeCards = cards.filter { !it.suspended }
            val newCards = activeCards.count { it.cardStateEnum() == CardState.NEW }
            val learningCards = activeCards.count {
                val st = it.cardStateEnum()
                (st == CardState.LEARNING || st == CardState.RELEARNING) && it.dueAtMillis <= now
            }
            val reviewDueCards = activeCards.count {
                it.cardStateEnum() == CardState.REVIEW && it.dueAtMillis <= now
            }
            val masteredCards = cards.count {
                it.cardStateEnum() == CardState.REVIEW && it.intervalDays >= 14L
            }
            DeckWithMetrics(
                deck = deck,
                totalCards = cards.size,
                newCards = newCards,
                learningCards = learningCards,
                reviewDueCards = reviewDueCards,
                masteredCards = masteredCards
            )
        }
    }

    fun observeCardsForDeck(deckId: String): Flow<List<Flashcard>> =
        dao.observeCardsByDeck(deckId)

    fun resolveMediaFile(fileName: String): File? =
        packageManager.resolveMediaFile(fileName)

    fun savePickedImageToMedia(uri: Uri): String? =
        packageManager.savePickedImageToMedia(uri)

    fun ensureBundledDiagramFile(): String? =
        packageManager.ensureBundledDiagramFile(
            drawableResId = com.example.R.drawable.img_empty_deck_1796409608467,
            targetFileName = "neuro_synapse_diagram.png"
        )

    private fun normalizeDeckPath(rawName: String): String {
        return rawName
            .replace("\u001F", "::")
            .split("::")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString("::")
            .ifBlank { "Untitled Deck" }
            .take(300)
    }

    suspend fun createDeck(
        name: String,
        description: String,
        accentHex: String
    ): FlashcardDeck {
        val now = System.currentTimeMillis()
        val deck = FlashcardDeck(
            id = UUID.randomUUID().toString(),
            name = normalizeDeckPath(name),
            description = description.trim().take(500),
            accentHex = accentHex,
            sourceFormat = "native",
            cardCount = 0L,
            dueCount = 0L,
            newCount = 0L,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.insertDeck(deck)
        return deck
    }

    suspend fun updateDeck(
        deckId: String,
        name: String,
        description: String,
        accentHex: String
    ) {
        val existing = dao.getDeckById(deckId) ?: return
        dao.updateDeck(
            existing.copy(
                name = normalizeDeckPath(name.ifBlank { existing.name }),
                description = description.trim().take(500),
                accentHex = accentHex,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteDeck(deckId: String) {
        dao.deleteDeckById(deckId)
    }

    suspend fun deleteDecks(deckIds: List<String>) {
        deckIds.forEach { id ->
            dao.deleteDeckById(id)
        }
    }

    private fun normalizeNoteType(noteType: String): String {
        return when (noteType.trim().lowercase()) {
            "cloze" -> "cloze"
            "image_occlusion" -> "image_occlusion"
            else -> "basic"
        }
    }

    suspend fun addCard(
        deckId: String,
        front: String,
        back: String,
        noteType: String,
        tags: List<String>,
        mediaFiles: List<String> = emptyList()
    ): Flashcard {
        val now = System.currentTimeMillis()
        val normalizedType = normalizeNoteType(noteType)
        val cleanFront = front.trim().take(4000)
        val cleanBack = back.trim().take(4000)

        val card = Flashcard(
            id = UUID.randomUUID().toString(),
            deckId = deckId,
            front = cleanFront,
            back = cleanBack,
            noteType = normalizedType,
            tags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15),
            mediaFiles = mediaFiles.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            state = CardState.NEW.wireValue,
            easeFactor = 2.5,
            intervalDays = 0L,
            repetitions = 0L,
            lapses = 0L,
            dueAtMillis = 0L,
            suspended = false,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.insertCard(card)
        refreshDeckCounters(deckId)
        return card
    }

    suspend fun updateCardContent(
        card: Flashcard,
        front: String,
        back: String,
        noteType: String,
        tags: List<String>,
        suspended: Boolean,
        mediaFiles: List<String> = card.mediaFiles
    ) {
        val normalizedType = normalizeNoteType(noteType)
        val updated = card.copy(
            front = front.trim().ifBlank { card.front }.take(4000),
            back = back.trim().take(4000),
            noteType = normalizedType,
            tags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15),
            mediaFiles = mediaFiles.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            suspended = suspended,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.updateCard(updated)
        refreshDeckCounters(card.deckId)
    }

    suspend fun toggleCardSuspended(card: Flashcard) {
        dao.updateCard(
            card.copy(
                suspended = !card.suspended,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        refreshDeckCounters(card.deckId)
    }

    suspend fun resetCardProgress(card: Flashcard) {
        dao.updateCard(
            card.copy(
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                repetitions = 0L,
                lapses = 0L,
                dueAtMillis = 0L,
                suspended = false,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        refreshDeckCounters(card.deckId)
    }

    suspend fun deleteCard(card: Flashcard) {
        dao.deleteCardById(card.id)
        refreshDeckCounters(card.deckId)
    }

    suspend fun submitCardReview(
        card: Flashcard,
        rating: ReviewRating,
        durationMs: Long
    ): Flashcard {
        val now = System.currentTimeMillis()
        val result = SrsScheduler.schedule(card, rating, now)
        val updatedCard = card.copy(
            state = result.nextState.wireValue,
            easeFactor = result.nextEaseFactor,
            intervalDays = result.nextIntervalDays,
            repetitions = result.nextRepetitions,
            lapses = result.nextLapses,
            dueAtMillis = result.nextDueAtMillis,
            updatedAtMillis = now
        )
        dao.updateCard(updatedCard)

        val log = ReviewLog(
            id = UUID.randomUUID().toString(),
            deckId = card.deckId,
            cardId = card.id,
            rating = rating.code,
            previousInterval = card.intervalDays,
            newInterval = result.nextIntervalDays,
            durationMs = durationMs.coerceIn(100L, 600_000L),
            reviewedAtMillis = now
        )
        dao.insertReviewLog(log)
        refreshDeckCounters(card.deckId)
        return updatedCard
    }

    suspend fun importAnkiPackage(uri: Uri): Result<PackageImportSummary> {
        val parsedResult = packageManager.importPackage(uri)
        return parsedResult.map { archive ->
            val now = System.currentTimeMillis()
            val accentPalette = listOf("#2B6CB0", "#287A72", "#B77428", "#C05C4B", "#347C52", "#2D798C")
            val rootAccentMap = mutableMapOf<String, String>()
            val newDecks = mutableListOf<FlashcardDeck>()
            val newCards = mutableListOf<Flashcard>()

            archive.decks.forEach { parsedDeck ->
                val deckId = UUID.randomUUID().toString()
                val normalizedName = normalizeDeckPath(parsedDeck.name)
                val rootName = normalizedName.substringBefore("::").lowercase()
                val accent = rootAccentMap.getOrPut(rootName) {
                    accentPalette[rootAccentMap.size % accentPalette.size]
                }
                val deckCards = parsedDeck.cards.mapIndexed { cIdx, parsedCard ->
                    Flashcard(
                        id = UUID.randomUUID().toString(),
                        deckId = deckId,
                        front = parsedCard.front,
                        back = parsedCard.back,
                        noteType = parsedCard.noteType,
                        tags = parsedCard.tags,
                        mediaFiles = parsedCard.mediaFiles,
                        state = parsedCard.state.wireValue,
                        easeFactor = parsedCard.easeFactor,
                        intervalDays = parsedCard.intervalDays,
                        repetitions = parsedCard.repetitions,
                        lapses = parsedCard.lapses,
                        dueAtMillis = parsedCard.dueAtMillis,
                        suspended = parsedCard.suspended,
                        createdAtMillis = now + cIdx,
                        updatedAtMillis = now + cIdx
                    )
                }
                val newCount = deckCards.count { !it.suspended && it.cardStateEnum() == CardState.NEW }.toLong()
                val dueCount = deckCards.count { it.isDue(now) }.toLong()

                newDecks.add(
                    FlashcardDeck(
                        id = deckId,
                        name = normalizedName,
                        description = parsedDeck.description.ifBlank {
                            "Imported from Anki .${archive.format} package (${deckCards.size} cards)"
                        },
                        accentHex = accent,
                        sourceFormat = archive.format,
                        cardCount = deckCards.size.toLong(),
                        dueCount = dueCount,
                        newCount = newCount,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
                newCards.addAll(deckCards)
            }

            dao.insertDecksWithCards(newDecks, newCards)

            PackageImportSummary(
                format = archive.format,
                decksImported = newDecks.size,
                cardsImported = newCards.size,
                mediaFilesExtracted = archive.extractedMediaCount
            )
        }
    }

    suspend fun exportAnkiPackage(
        uri: Uri,
        deckIds: List<String>,
        allDecks: List<FlashcardDeck>,
        isCollectionPackage: Boolean
    ): Result<Int> {
        val targetDecks = if (isCollectionPackage || deckIds.isEmpty()) {
            allDecks
        } else {
            allDecks.filter { it.id in deckIds }
        }
        val cardsByDeck = mutableMapOf<String, List<Flashcard>>()
        targetDecks.forEach { deck ->
            cardsByDeck[deck.id] = dao.getCardsByDeckOnce(deck.id)
        }
        return packageManager.exportPackage(
            uri = uri,
            decks = targetDecks,
            cardsByDeckId = cardsByDeck,
            isCollectionPackage = isCollectionPackage
        )
    }

    private suspend fun refreshDeckCounters(deckId: String) {
        val deck = dao.getDeckById(deckId) ?: return
        val cards = dao.getCardsByDeckOnce(deckId)
        val now = System.currentTimeMillis()
        val newCount = cards.count { !it.suspended && it.cardStateEnum() == CardState.NEW }.toLong()
        val dueCount = cards.count { it.isDue(now) }.toLong()
        dao.updateDeck(
            deck.copy(
                cardCount = cards.size.toLong(),
                dueCount = dueCount,
                newCount = newCount,
                updatedAtMillis = now
            )
        )
    }

    suspend fun resetAllStudyProgress(startingEase: Double = 2.5) {
        dao.resetAllCardsToNew(startingEase)
        dao.clearAllReviewLogs()
    }

    suspend fun seedStarterDecksIfEmpty() {
        if (dao.getDeckCount() > 0) return
        seedStarterDecks()
    }

    suspend fun seedStarterDecks() {
        val now = System.currentTimeMillis()
        val diagramMediaName = ensureBundledDiagramFile()
        val deck1aId = UUID.randomUUID().toString()
        val deck1bId = UUID.randomUUID().toString()
        val deck2aId = UUID.randomUUID().toString()
        val deck2bId = UUID.randomUUID().toString()
        val deck3Id = UUID.randomUUID().toString()

        val deck1a = FlashcardDeck(
            id = deck1aId,
            name = "Cognitive Neuroscience::Synaptic Plasticity",
            description = "Long-term potentiation, NMDA receptors, and hippocampal consolidation.",
            accentHex = "#0284C7",
            sourceFormat = "apkg",
            cardCount = 3L,
            dueCount = 3L,
            newCount = 2L,
            createdAtMillis = now - 300_000L,
            updatedAtMillis = now
        )

        val deck1b = FlashcardDeck(
            id = deck1bId,
            name = "Cognitive Neuroscience::Memory & SM-2",
            description = "Ebbinghaus forgetting curve, spacing effect, and SM-2 ease factors.",
            accentHex = "#0284C7",
            sourceFormat = "apkg",
            cardCount = 3L,
            dueCount = 3L,
            newCount = 2L,
            createdAtMillis = now - 280_000L,
            updatedAtMillis = now
        )

        val deck2a = FlashcardDeck(
            id = deck2aId,
            name = "Japanese JLPT N4::Core Vocabulary",
            description = "Essential kanji compounds and reading pitch.",
            accentHex = "#0D9488",
            sourceFormat = "apkg",
            cardCount = 3L,
            dueCount = 3L,
            newCount = 2L,
            createdAtMillis = now - 200_000L,
            updatedAtMillis = now
        )

        val deck2b = FlashcardDeck(
            id = deck2bId,
            name = "Japanese JLPT N4::Grammar & Cloze",
            description = "Context sentence cloze deletions.",
            accentHex = "#0D9488",
            sourceFormat = "apkg",
            cardCount = 1L,
            dueCount = 1L,
            newCount = 0L,
            createdAtMillis = now - 180_000L,
            updatedAtMillis = now
        )

        val deck3 = FlashcardDeck(
            id = deck3Id,
            name = "Distributed Systems & SQLite Internals",
            description = "B-Trees, WAL journaling, Anki .apkg/.colpkg schema, and SM-2 parameters.",
            accentHex = "#E07A2F",
            sourceFormat = "colpkg",
            cardCount = 4L,
            dueCount = 4L,
            newCount = 2L,
            createdAtMillis = now - 100_000L,
            updatedAtMillis = now
        )

        val cards = listOf(
            // Deck 1a (Synaptic Plasticity)
            Flashcard(
                deckId = deck1aId,
                front = "Identify the occluded cortical neural hub region in the diagram\n{{c1::image-occlusion:rect:left=0.3100:top=0.2500:width=0.3800:height=0.3000}}\n{{c2::image-occlusion:rect:left=0.6200:top=0.5800:width=0.2600:height=0.2200}}",
                back = "CA1 Pyramidal Synapse — primary site of NMDA-dependent Long-Term Potentiation (LTP).",
                noteType = "image_occlusion",
                tags = listOf("neuroscience", "image-occlusion", "ltp"),
                mediaFiles = listOfNotNull(diagramMediaName),
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                dueAtMillis = 0L
            ),
            Flashcard(
                deckId = deck1aId,
                front = "What cellular mechanism underlies long-term synaptic strengthening in the hippocampus?",
                back = "Long-Term Potentiation (LTP), primarily mediated by NMDA receptor calcium influx and AMPA receptor upregulation.",
                noteType = "basic",
                tags = listOf("neuroscience", "ltp", "synapse"),
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                dueAtMillis = 0L
            ),
            Flashcard(
                deckId = deck1aId,
                front = "Which brain structure acts as a fast temporary index for episodic memories before gradual neocortical consolidation during slow-wave sleep?",
                back = "The Hippocampus (specifically the CA3–CA1 trisynaptic circuit).",
                noteType = "basic",
                tags = listOf("neuroscience", "sleep"),
                state = CardState.REVIEW.wireValue,
                easeFactor = 2.6,
                intervalDays = 4L,
                repetitions = 2L,
                dueAtMillis = now - 120_000L
            ),
            // Deck 1b (Memory & SM-2)
            Flashcard(
                deckId = deck1bId,
                front = "In [ ... ], the spacing effect demonstrates that distributed practice yields exponentially stronger recall than massed cramming.",
                back = "【Hermann Ebbinghaus's Forgetting Curve (1885)】\n\nEach well-timed active recall flattens the decay slope and multiplies the optimal inter-study interval.",
                noteType = "cloze",
                tags = listOf("memory", "cloze", "srs"),
                state = CardState.LEARNING.wireValue,
                easeFactor = 2.5,
                intervalDays = 1L,
                repetitions = 1L,
                dueAtMillis = now - 60_000L
            ),
            Flashcard(
                deckId = deck1bId,
                front = "What does the Ease Factor (EF) represent in the SM-2 Spaced Repetition algorithm?",
                back = "The growth multiplier (default 2.50, floor 1.30) applied to a card's current interval whenever it is rated Good or Easy.",
                noteType = "basic",
                tags = listOf("sm2", "algorithm"),
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                dueAtMillis = 0L
            ),
            Flashcard(
                deckId = deck1bId,
                front = "Why does active retrieval practice outperform passive re-reading (the Testing Effect)?",
                back = "Effortful retrieval reconsolidates neural traces and strengthens cue-target pathways, whereas passive familiarity creates an illusion of competence.",
                noteType = "basic",
                tags = listOf("cognition", "recall"),
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                dueAtMillis = 0L
            ),

            // Deck 2a (Core Vocabulary)
            Flashcard(
                deckId = deck2aId,
                front = "準備 (じゅんび)",
                back = "Preparation / Arrangement\n\nExample: 旅行の準備をする (To make preparations for a trip).",
                noteType = "basic",
                tags = listOf("jlpt-n4", "noun", "suru-verb"),
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                dueAtMillis = 0L
            ),
            Flashcard(
                deckId = deck2aId,
                front = "経験 (けいけん)",
                back = "Experience\n\nExample: 貴重な経験になりました (It became a valuable experience).",
                noteType = "basic",
                tags = listOf("jlpt-n4", "kanji"),
                state = CardState.REVIEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 3L,
                repetitions = 2L,
                dueAtMillis = now - 30_000L
            ),
            Flashcard(
                deckId = deck2aId,
                front = "習慣 (しゅうかん)",
                back = "Habit / Custom\n\nExample: 毎日カードを復習する習慣 (The habit of reviewing flashcards every day).",
                noteType = "basic",
                tags = listOf("jlpt-n4", "vocabulary"),
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                dueAtMillis = 0L
            ),
            // Deck 2b (Grammar & Cloze)
            Flashcard(
                deckId = deck2bId,
                front = "約束を [ verb: keep ] ことが大切です。",
                back = "【守る (まもる)】\n\n約束を守ることが大切です (It is important to keep a promise).",
                noteType = "cloze",
                tags = listOf("jlpt-n4", "cloze", "grammar"),
                state = CardState.LEARNING.wireValue,
                easeFactor = 2.45,
                intervalDays = 1L,
                repetitions = 1L,
                dueAtMillis = now - 10_000L
            ),

            // Deck 3
            Flashcard(
                deckId = deck3Id,
                front = "What is the internal structure of an Anki .apkg or .colpkg file?",
                back = "A standard ZIP archive containing an SQLite database (collection.anki2 or collection.anki21), a JSON 'media' manifest mapping numeric keys to filenames, and numbered media assets.",
                noteType = "basic",
                tags = listOf("anki", "apkg", "colpkg"),
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                dueAtMillis = 0L
            ),
            Flashcard(
                deckId = deck3Id,
                front = "In Anki's SQLite `notes` table, what character separates multiple note fields inside the `flds` column?",
                back = "ASCII Unit Separator 0x1F (\\u001F).",
                noteType = "basic",
                tags = listOf("anki", "sqlite", "schema"),
                state = CardState.REVIEW.wireValue,
                easeFactor = 2.65,
                intervalDays = 7L,
                repetitions = 3L,
                dueAtMillis = now - 45_000L
            ),
            Flashcard(
                deckId = deck3Id,
                front = "How does a `.colpkg` archive differ in purpose from a `.apkg` archive?",
                back = "A `.apkg` exports one or more selected decks (optionally with scheduling), while a `.colpkg` exports an entire Anki collection backup including all decks, models, and scheduling state.",
                noteType = "basic",
                tags = listOf("anki", "colpkg"),
                state = CardState.LEARNING.wireValue,
                easeFactor = 2.5,
                intervalDays = 1L,
                repetitions = 1L,
                dueAtMillis = now - 25_000L
            ),
            Flashcard(
                deckId = deck3Id,
                front = "In SQLite [ mode ], readers do not block writers and writers do not block readers because changes are appended to a separate write-ahead log file.",
                back = "【WAL (Write-Ahead Logging)】",
                noteType = "cloze",
                tags = listOf("sqlite", "wal", "cloze"),
                state = CardState.NEW.wireValue,
                easeFactor = 2.5,
                intervalDays = 0L,
                dueAtMillis = 0L
            )
        )

        dao.insertDecksWithCards(listOf(deck1a, deck1b, deck2a, deck2b, deck3), cards)
    }
}
