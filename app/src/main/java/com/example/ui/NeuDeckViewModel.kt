package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.anki.AnkiPackageManager
import com.example.data.local.AppSettings
import com.example.data.local.MenuBarSide
import com.example.data.local.NeuDeckDatabase
import com.example.data.local.UserSettingsRepository
import com.example.data.model.CardState
import com.example.data.model.DeckWithMetrics
import com.example.data.model.Flashcard
import com.example.data.model.FlashcardDeck
import com.example.data.model.ReviewLog
import com.example.data.model.ReviewRating
import com.example.data.repository.FlashcardRepository
import com.example.ui.screens.CustomStudyConfig
import com.example.ui.screens.filterCardsForCustomStudy
import com.example.ui.theme.HighlightPreset
import com.example.ui.theme.ThemeColorMode
import com.example.ui.theme.ThemeStyle
import com.example.widget.NeuDeckStudyWidgetProvider
import com.example.widget.NeuDeckWidgetPluginManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class StudySessionUiState(
    val deckId: String = "",
    val deckIds: List<String> = emptyList(),
    val deckName: String = "",
    val queue: List<Flashcard> = emptyList(),
    val currentIndex: Int = 0,
    val isFlipped: Boolean = false,
    val isCramMode: Boolean = false,
    val completedCount: Int = 0,
    val correctCount: Int = 0,
    val cardShownAtMillis: Long = System.currentTimeMillis()
) {
    val currentCard: Flashcard?
        get() = queue.getOrNull(currentIndex)

    val isFinished: Boolean
        get() = queue.isNotEmpty() && currentIndex >= queue.size

    val progressFraction: Float
        get() = if (queue.isEmpty()) 0f else (currentIndex.toFloat() / queue.size.toFloat()).coerceIn(0f, 1f)
}

data class BannerMessage(
    val title: String,
    val detail: String,
    val isError: Boolean = false
)

class NeuDeckViewModel(
    private val repository: FlashcardRepository,
    private val settingsRepository: UserSettingsRepository,
    private val appContext: Context
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    val decksWithMetrics: StateFlow<List<DeckWithMetrics>> = repository.decksWithMetricsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allCards: StateFlow<List<Flashcard>> = repository.allCardsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val reviewLogs: StateFlow<List<ReviewLog>> = repository.reviewLogsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _deckSearchQuery = MutableStateFlow("")
    val deckSearchQuery: StateFlow<String> = _deckSearchQuery.asStateFlow()

    private val _browserDeckFilterId = MutableStateFlow<String?>(null)
    val browserDeckFilterId: StateFlow<String?> = _browserDeckFilterId.asStateFlow()

    private val _browserStateFilter = MutableStateFlow<String?>(null)
    val browserStateFilter: StateFlow<String?> = _browserStateFilter.asStateFlow()

    private val _browserSearchQuery = MutableStateFlow("")
    val browserSearchQuery: StateFlow<String> = _browserSearchQuery.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _bannerMessage = MutableStateFlow<BannerMessage?>(null)
    val bannerMessage: StateFlow<BannerMessage?> = _bannerMessage.asStateFlow()

    private val _studySession = MutableStateFlow<StudySessionUiState?>(null)
    val studySession: StateFlow<StudySessionUiState?> = _studySession.asStateFlow()

    val filteredDecks: StateFlow<List<DeckWithMetrics>> = combine(
        decksWithMetrics,
        _deckSearchQuery
    ) { decks, query ->
        if (query.isBlank()) {
            decks
        } else {
            val q = query.trim().lowercase()
            decks.filter {
                it.deck.name.lowercase().contains(q) ||
                    it.deck.description.lowercase().contains(q) ||
                    it.deck.sourceFormat.lowercase().contains(q)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val filteredBrowserCards: StateFlow<List<Flashcard>> = combine(
        allCards,
        _browserDeckFilterId,
        _browserStateFilter,
        _browserSearchQuery
    ) { cards, deckId, stateFilter, query ->
        cards.filter { card ->
            val matchesDeck = deckId == null || card.deckId == deckId
            val matchesState = when (stateFilter) {
                null -> true
                "SUSPENDED" -> card.suspended
                else -> !card.suspended && card.state == stateFilter
            }
            val matchesQuery = if (query.isBlank()) {
                true
            } else {
                val q = query.trim().lowercase()
                card.front.lowercase().contains(q) ||
                    card.back.lowercase().contains(q) ||
                    card.tags.any { it.lowercase().contains(q) }
            }
            matchesDeck && matchesState && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            repository.seedStarterDecksIfEmpty()
        }
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { current ->
                if (NeuDeckWidgetPluginManager.isPluginEnabled(appContext) != current.widgetPluginEnabled) {
                    NeuDeckWidgetPluginManager.setPluginEnabled(appContext, current.widgetPluginEnabled)
                }
                if (NeuDeckWidgetPluginManager.getTargetDeckId(appContext) != current.widgetTargetDeckId) {
                    NeuDeckWidgetPluginManager.setTargetDeckId(appContext, current.widgetTargetDeckId)
                }
            }
        }
    }

    fun setThemeStyle(style: ThemeStyle) {
        viewModelScope.launch {
            settingsRepository.setThemeStyle(style)
        }
    }

    fun setColorMode(mode: ThemeColorMode) {
        viewModelScope.launch {
            settingsRepository.setColorMode(mode)
        }
    }

    fun setHighlightPreset(preset: HighlightPreset) {
        viewModelScope.launch {
            settingsRepository.setHighlightPreset(preset)
        }
    }

    fun setMenuBarSide(side: MenuBarSide) {
        viewModelScope.launch {
            settingsRepository.setMenuBarSide(side)
        }
    }

    fun setMenuBarVerticalBias(bias: Float) {
        viewModelScope.launch {
            settingsRepository.setMenuBarVerticalBias(bias)
        }
    }

    fun setMenuButtonOrder(order: List<String>) {
        viewModelScope.launch {
            settingsRepository.setMenuButtonOrder(order)
        }
    }

    fun setStudyButtonOrder(order: List<String>) {
        viewModelScope.launch {
            settingsRepository.setStudyButtonOrder(order)
        }
    }

    fun resetButtonPositions() {
        viewModelScope.launch {
            settingsRepository.resetButtonPositions()
        }
    }

    fun setNewCardsPerDayLimit(limit: Int) {
        viewModelScope.launch {
            settingsRepository.setNewCardsPerDayLimit(limit)
        }
    }

    fun setMaxReviewsPerDayLimit(limit: Int) {
        viewModelScope.launch {
            settingsRepository.setMaxReviewsPerDayLimit(limit)
        }
    }

    fun setStartingEaseFactor(ease: Double) {
        viewModelScope.launch {
            settingsRepository.setStartingEaseFactor(ease)
        }
    }

    fun setRequeueLapsedCards(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setRequeueLapsedCards(enabled)
        }
    }

    fun setFlipAnimationMs(durationMs: Int) {
        viewModelScope.launch {
            settingsRepository.setFlipAnimationMs(durationMs)
        }
    }

    fun setShowCardMetadataOnStudy(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setShowCardMetadataOnStudy(enabled)
        }
    }

    fun setCardDimensions(widthFraction: Float, heightFraction: Float) {
        viewModelScope.launch {
            settingsRepository.setCardDimensions(widthFraction, heightFraction)
        }
    }

    fun setWidgetPluginEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWidgetPluginEnabled(enabled)
            NeuDeckWidgetPluginManager.setPluginEnabled(appContext, enabled)
            _bannerMessage.value = if (enabled) {
                BannerMessage(
                    title = "Widget Plugin Active",
                    detail = "Home Screen revision widget enabled (event-driven, zero polling)."
                )
            } else {
                BannerMessage(
                    title = "Widget Plugin Unloaded",
                    detail = "Receiver disabled at OS level to save RAM, CPU & battery."
                )
            }
        }
    }

    fun setWidgetTargetDeckId(deckId: String) {
        viewModelScope.launch {
            settingsRepository.setWidgetTargetDeckId(deckId)
            NeuDeckWidgetPluginManager.setTargetDeckId(appContext, deckId)
        }
    }

    fun requestPinHomeWidget() {
        viewModelScope.launch {
            if (!settings.value.widgetPluginEnabled) {
                settingsRepository.setWidgetPluginEnabled(true)
                NeuDeckWidgetPluginManager.setPluginEnabled(appContext, true)
            }
            val pinned = NeuDeckWidgetPluginManager.requestPinWidgetToHomeScreen(appContext)
            _bannerMessage.value = if (pinned) {
                BannerMessage(
                    title = "Add to Home Screen",
                    detail = "Confirm the launcher prompt to place the NeuDeck Study Widget."
                )
            } else {
                BannerMessage(
                    title = "Widget Ready",
                    detail = "Long-press your Home Screen -> Widgets -> NeuDeck Study Widget."
                )
            }
        }
    }

    fun rateCardFromWidgetPreview(card: Flashcard, rating: ReviewRating) {
        viewModelScope.launch {
            repository.submitCardReview(card, rating, 3000L)
            if (settings.value.widgetPluginEnabled) {
                NeuDeckStudyWidgetProvider.refreshAllWidgetsAsync(appContext)
            }
        }
    }

    fun restoreStarterDecks() {
        viewModelScope.launch {
            repository.seedStarterDecks()
            _bannerMessage.value = BannerMessage(
                title = "Starter Decks Added",
                detail = "Added sample decks."
            )
        }
    }

    fun resetAllStudyProgress() {
        viewModelScope.launch {
            val ease = settings.value.startingEaseFactor
            repository.resetAllStudyProgress(ease)
            _bannerMessage.value = BannerMessage(
                title = "Progress Reset",
                detail = "All cards returned to New."
            )
        }
    }

    fun updateDeckSearchQuery(query: String) {
        _deckSearchQuery.value = query
    }

    fun setBrowserDeckFilter(deckId: String?) {
        _browserDeckFilterId.value = deckId
    }

    fun setBrowserStateFilter(state: String?) {
        _browserStateFilter.value = state
    }

    fun updateBrowserSearchQuery(query: String) {
        _browserSearchQuery.value = query
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun resolveMediaFile(fileName: String): File? =
        repository.resolveMediaFile(fileName)

    fun savePickedImageToMedia(uri: Uri): String? =
        repository.savePickedImageToMedia(uri)

    fun ensureBundledDiagramFile(): String? =
        repository.ensureBundledDiagramFile()

    fun startStudySession(deckId: String, cramAllCards: Boolean = false) {
        val deckMetrics = decksWithMetrics.value.firstOrNull { it.deck.id == deckId }
        val deckName = deckMetrics?.deck?.name ?: "Study"
        startStudySessionForDecks(
            deckIds = listOf(deckId),
            deckTitle = deckName,
            cramAllCards = cramAllCards
        )
    }

    fun startStudySessionForDecks(
        deckIds: List<String>,
        deckTitle: String,
        cramAllCards: Boolean = false
    ) {
        val targetIds = deckIds.distinct()
        if (targetIds.isEmpty()) return
        val currentSettings = settings.value
        val targetIdSet = targetIds.toSet()
        val deckCards = allCards.value.filter { it.deckId in targetIdSet && !it.suspended }
        val now = System.currentTimeMillis()

        val dueQueue = if (cramAllCards) {
            deckCards
        } else {
            val dueCards = deckCards.filter { it.isDue(now) }
            val learningAndReview = dueCards
                .filter { it.cardStateEnum() != CardState.NEW }
                .sortedWith(
                    compareBy<Flashcard> {
                        if (it.cardStateEnum() == CardState.LEARNING || it.cardStateEnum() == CardState.RELEARNING) 0 else 1
                    }.thenBy { it.dueAtMillis }
                )
                .take(currentSettings.maxReviewsPerDayLimit)

            val newCards = dueCards
                .filter { it.cardStateEnum() == CardState.NEW }
                .take(currentSettings.newCardsPerDayLimit)

            learningAndReview + newCards
        }

        _studySession.value = StudySessionUiState(
            deckId = targetIds.first(),
            deckIds = targetIds,
            deckName = deckTitle,
            queue = dueQueue,
            currentIndex = 0,
            isFlipped = false,
            isCramMode = cramAllCards,
            completedCount = 0,
            correctCount = 0,
            cardShownAtMillis = System.currentTimeMillis()
        )
    }

    fun startCustomStudySession(config: CustomStudyConfig) {
        val targetIds = config.selectedDeckIds.distinct()
        if (targetIds.isEmpty()) return
        val filteredQueue = filterCardsForCustomStudy(
            allCards = allCards.value,
            config = config,
            nowMillis = System.currentTimeMillis()
        )
        if (filteredQueue.isEmpty()) {
            _bannerMessage.value = BannerMessage(
                title = "No Matching Cards",
                detail = "Adjust your custom study filters or deck selection.",
                isError = true
            )
            return
        }

        _studySession.value = StudySessionUiState(
            deckId = targetIds.first(),
            deckIds = targetIds,
            deckName = config.sessionTitle,
            queue = filteredQueue,
            currentIndex = 0,
            isFlipped = false,
            isCramMode = !config.onlyDueNow,
            completedCount = 0,
            correctCount = 0,
            cardShownAtMillis = System.currentTimeMillis()
        )
    }

    fun flipStudyCard() {
        _studySession.update { session ->
            session?.copy(isFlipped = !session.isFlipped)
        }
    }

    fun rateCurrentCard(rating: ReviewRating) {
        val session = _studySession.value ?: return
        val card = session.currentCard ?: return
        val elapsed = (System.currentTimeMillis() - session.cardShownAtMillis).coerceAtLeast(250L)
        val shouldRequeueAgain = settings.value.requeueLapsedCardsInSession

        viewModelScope.launch {
            val updatedCard = repository.submitCardReview(card, rating, elapsed)
            if (settings.value.widgetPluginEnabled) {
                NeuDeckStudyWidgetProvider.refreshAllWidgetsAsync(appContext)
            }
            _studySession.update { current ->
                if (current == null) return@update null
                val requeue = shouldRequeueAgain && rating == ReviewRating.AGAIN
                val updatedQueue = if (requeue) {
                    current.queue + updatedCard
                } else {
                    current.queue
                }
                val isCorrect = rating == ReviewRating.GOOD || rating == ReviewRating.EASY
                current.copy(
                    queue = updatedQueue,
                    currentIndex = current.currentIndex + 1,
                    isFlipped = false,
                    completedCount = current.completedCount + 1,
                    correctCount = current.correctCount + (if (isCorrect) 1 else 0),
                    cardShownAtMillis = System.currentTimeMillis()
                )
            }
        }
    }

    fun closeStudySession() {
        _studySession.value = null
    }

    fun createDeck(name: String, description: String, accentHex: String) {
        viewModelScope.launch {
            val created = repository.createDeck(name, description, accentHex)
            _bannerMessage.value = BannerMessage(
                title = "Deck Created",
                detail = created.name
            )
        }
    }

    fun updateDeck(deckId: String, name: String, description: String, accentHex: String) {
        viewModelScope.launch {
            repository.updateDeck(deckId, name, description, accentHex)
            _bannerMessage.value = BannerMessage(
                title = "Deck Updated",
                detail = name
            )
        }
    }

    fun deleteDeck(deck: FlashcardDeck) {
        deleteDeckGroup(listOf(deck.id), deck.name)
    }

    fun deleteDeckGroup(deckIds: List<String>, displayName: String) {
        viewModelScope.launch {
            repository.deleteDecks(deckIds)
            if (_browserDeckFilterId.value in deckIds) {
                _browserDeckFilterId.value = null
            }
            _bannerMessage.value = BannerMessage(
                title = "Deck Deleted",
                detail = displayName
            )
        }
    }

    fun addCard(
        deckId: String,
        front: String,
        back: String,
        noteType: String,
        tagsInput: String,
        mediaFiles: List<String> = emptyList()
    ) {
        val tags = tagsInput.split(",", " ").map { it.trim() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            repository.addCard(
                deckId = deckId,
                front = front,
                back = back,
                noteType = noteType,
                tags = tags,
                mediaFiles = mediaFiles
            )
            val typeLabel = when (noteType) {
                "cloze" -> "Cloze"
                "image_occlusion" -> "Image Occlusion"
                else -> "Basic"
            }
            _bannerMessage.value = BannerMessage(
                title = "Card Added",
                detail = typeLabel
            )
        }
    }

    fun updateCard(
        card: Flashcard,
        front: String,
        back: String,
        noteType: String,
        tagsInput: String,
        suspended: Boolean,
        mediaFiles: List<String> = card.mediaFiles
    ) {
        val tags = tagsInput.split(",", " ").map { it.trim() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            repository.updateCardContent(
                card = card,
                front = front,
                back = back,
                noteType = noteType,
                tags = tags,
                suspended = suspended,
                mediaFiles = mediaFiles
            )
            _bannerMessage.value = BannerMessage(
                title = "Card Updated",
                detail = "Changes saved"
            )
        }
    }

    fun toggleCardSuspended(card: Flashcard) {
        viewModelScope.launch {
            repository.toggleCardSuspended(card)
        }
    }

    fun resetCardProgress(card: Flashcard) {
        viewModelScope.launch {
            repository.resetCardProgress(card)
            _bannerMessage.value = BannerMessage(
                title = "Card Reset",
                detail = "Returned to New"
            )
        }
    }

    fun deleteCard(card: Flashcard) {
        viewModelScope.launch {
            repository.deleteCard(card)
        }
    }

    fun importAnkiPackageFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.importAnkiPackage(uri)
            _isBusy.value = false
            result.fold(
                onSuccess = { summary ->
                    _bannerMessage.value = BannerMessage(
                        title = "Imported .${summary.format.uppercase()}",
                        detail = "${summary.decksImported} deck(s), ${summary.cardsImported} cards"
                    )
                },
                onFailure = { error ->
                    _bannerMessage.value = BannerMessage(
                        title = "Import Failed",
                        detail = error.localizedMessage ?: "Invalid package file.",
                        isError = true
                    )
                }
            )
        }
    }

    fun exportAnkiPackageToUri(
        uri: Uri,
        deckIds: List<String>,
        isCollectionPackage: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val decks = decksWithMetrics.value.map { it.deck }
            val result = repository.exportAnkiPackage(
                uri = uri,
                deckIds = deckIds,
                allDecks = decks,
                isCollectionPackage = isCollectionPackage
            )
            _isBusy.value = false
            val ext = if (isCollectionPackage) "colpkg" else "apkg"
            result.fold(
                onSuccess = { totalCards ->
                    _bannerMessage.value = BannerMessage(
                        title = "Exported .$ext",
                        detail = "$totalCards card(s)"
                    )
                },
                onFailure = { error ->
                    _bannerMessage.value = BannerMessage(
                        title = "Export Failed",
                        detail = error.localizedMessage ?: "Write error.",
                        isError = true
                    )
                }
            )
        }
    }

    fun runRoundTripDemoApkgImport() {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val sampleFile = File(appContext.cacheDir, "sample_biochemistry_deck.apkg")
                val krebsDeckId = "demo_biochem_krebs"
                val glycolysisDeckId = "demo_biochem_glycolysis"
                val diagramMediaName = repository.ensureBundledDiagramFile()
                val krebsDeck = FlashcardDeck(
                    id = krebsDeckId,
                    name = "Biochemistry::Citric Acid Cycle",
                    description = "Krebs cycle & mitochondrial matrix energetics.",
                    accentHex = "#0284C7",
                    sourceFormat = "apkg"
                )
                val glycolysisDeck = FlashcardDeck(
                    id = glycolysisDeckId,
                    name = "Biochemistry::Glycolysis & ATP",
                    description = "Glycolytic pathway enzymes & oxidative phosphorylation.",
                    accentHex = "#0284C7",
                    sourceFormat = "apkg"
                )
                val krebsCards = buildList {
                    add(
                        Flashcard(
                            deckId = krebsDeckId,
                            front = "Where in the eukaryotic cell does the Citric Acid Cycle (Krebs Cycle) take place?",
                            back = "The Mitochondrial Matrix.",
                            noteType = "basic",
                            tags = listOf("biochem", "metabolism"),
                            state = CardState.NEW.wireValue,
                            easeFactor = 2.5,
                            intervalDays = 0L
                        )
                    )
                    if (diagramMediaName != null) {
                        add(
                            Flashcard(
                                deckId = krebsDeckId,
                                front = "Identify the occluded synaptic hub region in the neural network diagram\n{{c1::image-occlusion:rect:left=0.3200:top=0.2600:width=0.3600:height=0.2800}}\n{{c2::image-occlusion:rect:left=0.1400:top=0.6200:width=0.2800:height=0.2200}}",
                                back = "Presynaptic Bouton & Active Zone — voltage-gated Ca2+ channels trigger vesicle fusion here.",
                                noteType = "image_occlusion",
                                tags = listOf("biochem", "image-occlusion", "diagram"),
                                mediaFiles = listOf(diagramMediaName),
                                state = CardState.NEW.wireValue,
                                easeFactor = 2.5,
                                intervalDays = 0L
                            )
                        )
                    }
                }
                val glycolysisCards = listOf(
                    Flashcard(
                        deckId = glycolysisDeckId,
                        front = "ATP Synthase is powered by a {{c1::proton-motive force (H+ gradient)::gradient type}} across the inner mitochondrial membrane.",
                        back = "Chemiosmotic coupling drives rotary catalysis in the F1Fo-ATPase complex.",
                        noteType = "cloze",
                        tags = listOf("biochem", "atp", "cloze"),
                        state = CardState.NEW.wireValue,
                        easeFactor = 2.5,
                        intervalDays = 0L
                    ),
                    Flashcard(
                        deckId = glycolysisDeckId,
                        front = "What enzyme catalyzes the committed rate-limiting step of glycolysis?",
                        back = "Phosphofructokinase-1 (PFK-1), converting Fructose-6-phosphate to Fructose-1,6-bisphosphate.",
                        noteType = "basic",
                        tags = listOf("biochem", "glycolysis"),
                        state = CardState.REVIEW.wireValue,
                        easeFactor = 2.55,
                        intervalDays = 5L,
                        repetitions = 2L,
                        dueAtMillis = System.currentTimeMillis() - 10_000L
                    )
                )

                val packageManager = AnkiPackageManager(appContext)
                val exportRes = packageManager.exportPackage(
                    uri = sampleFile.toUri(),
                    decks = listOf(krebsDeck, glycolysisDeck),
                    cardsByDeckId = mapOf(
                        krebsDeckId to krebsCards,
                        glycolysisDeckId to glycolysisCards
                    ),
                    isCollectionPackage = false
                )
                exportRes.getOrThrow()

                val importRes = repository.importAnkiPackage(sampleFile.toUri())
                sampleFile.delete()
                val summary = importRes.getOrThrow()
                _bannerMessage.value = BannerMessage(
                    title = "Imported .APKG",
                    detail = "${summary.decksImported} subdecks, ${summary.cardsImported} cards loaded"
                )
            } catch (e: Exception) {
                _bannerMessage.value = BannerMessage(
                    title = "Import Error",
                    detail = e.localizedMessage ?: "Failed.",
                    isError = true
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val db = NeuDeckDatabase.getInstance(appContext)
                val pkgManager = AnkiPackageManager(appContext)
                val repo = FlashcardRepository(db.neuDeckDao(), pkgManager)
                val settingsRepo = UserSettingsRepository(appContext)
                NeuDeckViewModel(repo, settingsRepo, appContext)
            }
        }
    }
}
