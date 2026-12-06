package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.anki.AnkiPackageManager
import com.example.data.anki.ImageOcclusionHelper
import com.example.data.local.NeuDeckDatabase
import com.example.data.model.CardState
import com.example.data.model.Flashcard
import com.example.data.model.ReviewRating
import com.example.data.repository.FlashcardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Manages the on/off plugin lifecycle for the Home Screen Revision Widget.
 *
 * When the plugin is turned OFF (`enabled = false`):
 * - All active widget surfaces are put into a zero-polling dormant state.
 * - The Android OS component (`NeuDeckStudyWidgetProvider`) is disabled at the PackageManager level
 *   (`COMPONENT_ENABLED_STATE_DISABLED`), preventing the OS from waking or instantiating the receiver,
 *   saving 100% of widget RAM, CPU, and battery resources.
 */
object NeuDeckWidgetPluginManager {
    private const val PREFS_NAME = "neudeck_widget_plugin_prefs"
    private const val KEY_PLUGIN_ENABLED = "plugin_enabled"
    private const val KEY_TARGET_DECK_ID = "target_deck_id"
    private const val KEY_CURRENT_CARD_ID = "current_card_id"
    private const val KEY_IS_FLIPPED = "is_flipped"
    private const val KEY_SKIP_OFFSET = "skip_offset"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPluginEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PLUGIN_ENABLED, false)

    fun getTargetDeckId(context: Context): String =
        prefs(context).getString(KEY_TARGET_DECK_ID, "") ?: ""

    fun setTargetDeckId(context: Context, deckId: String) {
        prefs(context).edit()
            .putString(KEY_TARGET_DECK_ID, deckId)
            .putString(KEY_CURRENT_CARD_ID, "")
            .putBoolean(KEY_IS_FLIPPED, false)
            .putInt(KEY_SKIP_OFFSET, 0)
            .apply()
        if (isPluginEnabled(context)) {
            NeuDeckStudyWidgetProvider.refreshAllWidgetsAsync(context)
        }
    }

    fun getCurrentCardId(context: Context): String =
        prefs(context).getString(KEY_CURRENT_CARD_ID, "") ?: ""

    fun isFlipped(context: Context): Boolean =
        prefs(context).getBoolean(KEY_IS_FLIPPED, false)

    fun getSkipOffset(context: Context): Int =
        prefs(context).getInt(KEY_SKIP_OFFSET, 0)

    fun updateCardSessionState(
        context: Context,
        cardId: String,
        isFlipped: Boolean,
        skipOffset: Int
    ) {
        prefs(context).edit()
            .putString(KEY_CURRENT_CARD_ID, cardId)
            .putBoolean(KEY_IS_FLIPPED, isFlipped)
            .putInt(KEY_SKIP_OFFSET, skipOffset)
            .apply()
    }

    /**
     * Toggles the widget plugin at the Android OS PackageManager level.
     */
    fun setPluginEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        prefs(appContext).edit()
            .putBoolean(KEY_PLUGIN_ENABLED, enabled)
            .putBoolean(KEY_IS_FLIPPED, false)
            .apply()

        val component = ComponentName(appContext, NeuDeckStudyWidgetProvider::class.java)
        val pm = appContext.packageManager

        if (enabled) {
            pm.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            NeuDeckStudyWidgetProvider.refreshAllWidgetsAsync(appContext)
        } else {
            // Render dormant low-power view on any existing widget instances before unloading receiver
            NeuDeckStudyWidgetProvider.renderDormantPluginState(appContext)
            prefs(appContext).edit()
                .putString(KEY_CURRENT_CARD_ID, "")
                .putBoolean(KEY_IS_FLIPPED, false)
                .putInt(KEY_SKIP_OFFSET, 0)
                .apply()
            pm.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    /**
     * Requests the Android launcher to pin the NeuDeck Study Widget to the Home Screen (API 26+).
     * Automatically enables the widget plugin first if it was turned off.
     */
    fun requestPinWidgetToHomeScreen(context: Context): Boolean {
        val appContext = context.applicationContext
        if (!isPluginEnabled(appContext)) {
            setPluginEnabled(appContext, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = AppWidgetManager.getInstance(appContext)
            val provider = ComponentName(appContext, NeuDeckStudyWidgetProvider::class.java)
            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                return appWidgetManager.requestPinAppWidget(provider, null, null)
            }
        }
        return false
    }
}

class NeuDeckStudyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (!NeuDeckWidgetPluginManager.isPluginEnabled(context)) {
            renderDormantPluginState(context)
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgetsInternal(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action in WIDGET_ACTIONS) {
            if (!NeuDeckWidgetPluginManager.isPluginEnabled(context)) {
                renderDormantPluginState(context)
                return
            }
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    handleWidgetAction(context.applicationContext, action ?: "")
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_FLIP_CARD = "com.example.widget.ACTION_FLIP_CARD"
        const val ACTION_SKIP_CARD = "com.example.widget.ACTION_SKIP_CARD"
        const val ACTION_CYCLE_DECK = "com.example.widget.ACTION_CYCLE_DECK"
        const val ACTION_RATE_AGAIN = "com.example.widget.ACTION_RATE_AGAIN"
        const val ACTION_RATE_HARD = "com.example.widget.ACTION_RATE_HARD"
        const val ACTION_RATE_GOOD = "com.example.widget.ACTION_RATE_GOOD"
        const val ACTION_RATE_EASY = "com.example.widget.ACTION_RATE_EASY"

        private val WIDGET_ACTIONS = setOf(
            ACTION_FLIP_CARD,
            ACTION_SKIP_CARD,
            ACTION_CYCLE_DECK,
            ACTION_RATE_AGAIN,
            ACTION_RATE_HARD,
            ACTION_RATE_GOOD,
            ACTION_RATE_EASY
        )

        fun refreshAllWidgetsAsync(context: Context) {
            val appContext = context.applicationContext
            if (!NeuDeckWidgetPluginManager.isPluginEnabled(appContext)) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                updateWidgetsInternal(appContext)
            }
        }

        fun renderDormantPluginState(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, NeuDeckStudyWidgetProvider::class.java)
            val ids = try {
                manager.getAppWidgetIds(component)
            } catch (_: Exception) {
                IntArray(0)
            }
            if (ids.isEmpty()) return

            val views = RemoteViews(appContext.packageName, R.layout.neudeck_study_widget)
            views.setTextViewText(R.id.widget_deck_pill, "Plugin Off")
            views.setTextViewText(R.id.widget_due_badge, "0 RAM/CPU")
            views.setTextViewText(R.id.widget_side_badge, "DORMANT")
            views.setTextViewText(
                R.id.widget_card_text,
                "Widget Plugin is turned OFF to save RAM, CPU & battery."
            )
            views.setTextViewText(
                R.id.widget_card_subtext,
                "Tap to open NeuDeck Settings and enable the Widget Plugin."
            )
            views.setViewVisibility(R.id.widget_prompt_actions, View.GONE)
            views.setViewVisibility(R.id.widget_answer_actions, View.GONE)

            val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingOpen = PendingIntent.getActivity(
                appContext,
                900,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_card_container, pendingOpen)
            views.setOnClickPendingIntent(R.id.widget_deck_pill, pendingOpen)

            ids.forEach { id ->
                manager.updateAppWidget(id, views)
            }
        }

        private suspend fun handleWidgetAction(context: Context, action: String) {
            val dao = NeuDeckDatabase.getInstance(context).neuDeckDao()
            val repository = FlashcardRepository(dao, AnkiPackageManager(context))
            val decks = dao.observeAllDecks().first()
            val allCards = dao.observeAllCards().first()

            when (action) {
                ACTION_FLIP_CARD -> {
                    val currentId = NeuDeckWidgetPluginManager.getCurrentCardId(context)
                    val flipped = NeuDeckWidgetPluginManager.isFlipped(context)
                    val offset = NeuDeckWidgetPluginManager.getSkipOffset(context)
                    NeuDeckWidgetPluginManager.updateCardSessionState(
                        context = context,
                        cardId = currentId,
                        isFlipped = !flipped,
                        skipOffset = offset
                    )
                }

                ACTION_SKIP_CARD -> {
                    val offset = NeuDeckWidgetPluginManager.getSkipOffset(context) + 1
                    NeuDeckWidgetPluginManager.updateCardSessionState(
                        context = context,
                        cardId = "",
                        isFlipped = false,
                        skipOffset = offset
                    )
                }

                ACTION_CYCLE_DECK -> {
                    val currentDeckId = NeuDeckWidgetPluginManager.getTargetDeckId(context)
                    val deckIdsRing = listOf("") + decks.map { it.id }
                    val currentIdx = deckIdsRing.indexOf(currentDeckId)
                    val nextDeckId = if (currentIdx == -1 || currentIdx + 1 >= deckIdsRing.size) {
                        ""
                    } else {
                        deckIdsRing[currentIdx + 1]
                    }
                    NeuDeckWidgetPluginManager.setTargetDeckId(context, nextDeckId)
                }

                ACTION_RATE_AGAIN, ACTION_RATE_HARD, ACTION_RATE_GOOD, ACTION_RATE_EASY -> {
                    val rating = when (action) {
                        ACTION_RATE_AGAIN -> ReviewRating.AGAIN
                        ACTION_RATE_HARD -> ReviewRating.HARD
                        ACTION_RATE_GOOD -> ReviewRating.GOOD
                        else -> ReviewRating.EASY
                    }
                    val currentId = NeuDeckWidgetPluginManager.getCurrentCardId(context)
                    val targetCard = allCards.firstOrNull { it.id == currentId }
                    if (targetCard != null) {
                        repository.submitCardReview(targetCard, rating, 3500L)
                    }
                    NeuDeckWidgetPluginManager.updateCardSessionState(
                        context = context,
                        cardId = "",
                        isFlipped = false,
                        skipOffset = NeuDeckWidgetPluginManager.getSkipOffset(context)
                    )
                }
            }

            updateWidgetsInternal(context)
        }

        private suspend fun updateWidgetsInternal(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, NeuDeckStudyWidgetProvider::class.java)
            val widgetIds = try {
                manager.getAppWidgetIds(component)
            } catch (_: Exception) {
                IntArray(0)
            }
            if (widgetIds.isEmpty()) return

            val dao = NeuDeckDatabase.getInstance(context).neuDeckDao()
            val decks = dao.observeAllDecks().first()
            val allCards = dao.observeAllCards().first()
            val now = System.currentTimeMillis()

            val targetDeckId = NeuDeckWidgetPluginManager.getTargetDeckId(context)
            val selectedDeck = decks.firstOrNull { it.id == targetDeckId }
            val deckLabel = selectedDeck?.name?.substringAfterLast("::")?.let { "$it ▾" } ?: "All Decks ▾"

            val activeDeckCards = allCards.filter { card ->
                !card.suspended && (targetDeckId.isBlank() || card.deckId == targetDeckId)
            }
            val dueCards = activeDeckCards
                .filter { it.isDue(now) }
                .sortedWith(
                    compareBy<Flashcard> {
                        when (it.cardStateEnum()) {
                            CardState.LEARNING, CardState.RELEARNING -> 0
                            CardState.REVIEW -> 1
                            CardState.NEW -> 2
                        }
                    }.thenBy { it.dueAtMillis }
                )

            val studyPool = dueCards.ifEmpty { activeDeckCards }
            val savedCardId = NeuDeckWidgetPluginManager.getCurrentCardId(context)
            val skipOffset = NeuDeckWidgetPluginManager.getSkipOffset(context)
            var isFlipped = NeuDeckWidgetPluginManager.isFlipped(context)

            val activeCard: Flashcard? = if (studyPool.isEmpty()) {
                null
            } else {
                studyPool.firstOrNull { it.id == savedCardId }
                    ?: studyPool[skipOffset.mod(studyPool.size)]
            }

            if (activeCard != null && activeCard.id != savedCardId) {
                isFlipped = false
                NeuDeckWidgetPluginManager.updateCardSessionState(
                    context = context,
                    cardId = activeCard.id,
                    isFlipped = false,
                    skipOffset = skipOffset
                )
            }

            val views = buildActiveRemoteViews(
                context = context,
                deckLabel = deckLabel,
                dueCount = dueCards.size,
                totalPoolCount = activeDeckCards.size,
                activeCard = activeCard,
                isFlipped = isFlipped
            )

            widgetIds.forEach { id ->
                manager.updateAppWidget(id, views)
            }
        }

        private fun buildActiveRemoteViews(
            context: Context,
            deckLabel: String,
            dueCount: Int,
            totalPoolCount: Int,
            activeCard: Flashcard?,
            isFlipped: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.neudeck_study_widget)

            views.setTextViewText(R.id.widget_deck_pill, deckLabel)
            views.setTextViewText(
                R.id.widget_due_badge,
                if (dueCount > 0) "$dueCount DUE" else "$totalPoolCount CRAM"
            )

            views.setOnClickPendingIntent(
                R.id.widget_deck_pill,
                broadcastPendingIntent(context, ACTION_CYCLE_DECK, 101)
            )

            if (activeCard == null) {
                views.setTextViewText(R.id.widget_side_badge, "READY")
                views.setTextViewText(R.id.widget_card_text, "No cards in this deck yet.")
                views.setTextViewText(R.id.widget_card_subtext, "Tap deck pill above to switch decks")
                views.setViewVisibility(R.id.widget_prompt_actions, View.GONE)
                views.setViewVisibility(R.id.widget_answer_actions, View.GONE)
            } else {
                val cleanFront = formatCardFrontForWidget(activeCard)
                val cleanBack = formatCardBackForWidget(activeCard)

                if (!isFlipped) {
                    views.setTextViewText(R.id.widget_side_badge, "PROMPT • TAP TO FLIP")
                    views.setTextViewText(R.id.widget_card_text, cleanFront)
                    views.setTextViewText(
                        R.id.widget_card_subtext,
                        "EF ${String.format("%.2f", activeCard.easeFactor)} • Interval ${activeCard.intervalDays}d"
                    )
                    views.setViewVisibility(R.id.widget_prompt_actions, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_answer_actions, View.GONE)
                } else {
                    views.setTextViewText(R.id.widget_side_badge, "ANSWER • RATE BELOW")
                    views.setTextViewText(R.id.widget_card_text, cleanBack)
                    views.setTextViewText(R.id.widget_card_subtext, "Prompt: $cleanFront")
                    views.setViewVisibility(R.id.widget_prompt_actions, View.GONE)
                    views.setViewVisibility(R.id.widget_answer_actions, View.VISIBLE)
                }

                val flipIntent = broadcastPendingIntent(context, ACTION_FLIP_CARD, 102)
                views.setOnClickPendingIntent(R.id.widget_card_container, flipIntent)
                views.setOnClickPendingIntent(R.id.widget_btn_flip, flipIntent)
                views.setOnClickPendingIntent(
                    R.id.widget_btn_skip,
                    broadcastPendingIntent(context, ACTION_SKIP_CARD, 103)
                )

                views.setOnClickPendingIntent(
                    R.id.widget_btn_again,
                    broadcastPendingIntent(context, ACTION_RATE_AGAIN, 104)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_hard,
                    broadcastPendingIntent(context, ACTION_RATE_HARD, 105)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_good,
                    broadcastPendingIntent(context, ACTION_RATE_GOOD, 106)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_easy,
                    broadcastPendingIntent(context, ACTION_RATE_EASY, 107)
                )
            }

            return views
        }

        fun formatCardFrontForWidget(card: Flashcard): String {
            return when {
                card.noteType == "image_occlusion" || ImageOcclusionHelper.isImageOcclusionSyntax(card.front) -> {
                    val parsed = ImageOcclusionHelper.parseFrontPayload(card.front)
                    "[Diagram Occlusion] ${parsed.headerPrompt}"
                }
                card.noteType == "cloze" && card.front.contains("{{c") -> {
                    AnkiPackageManager.formatClozeFront(card.front, 1)
                }
                else -> card.front
            }
        }

        fun formatCardBackForWidget(card: Flashcard): String {
            return when {
                card.noteType == "cloze" && card.front.contains("{{c") -> {
                    val revealed = AnkiPackageManager.formatClozeBack(card.front)
                    if (card.back.isNotBlank()) "$revealed — ${card.back}" else revealed
                }
                else -> card.back.ifBlank { "(Tap rating to schedule)" }
            }
        }

        private fun broadcastPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, NeuDeckStudyWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
