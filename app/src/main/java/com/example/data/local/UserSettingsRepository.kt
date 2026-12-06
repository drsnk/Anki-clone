package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.HighlightPreset
import com.example.ui.theme.ThemeColorMode
import com.example.ui.theme.ThemeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.neuDeckDataStore by preferencesDataStore(name = "neudeck_settings")

enum class MenuBarSide(val wireValue: String, val label: String) {
    LEFT("LEFT", "Left"),
    RIGHT("RIGHT", "Right");

    companion object {
        fun fromWire(raw: String?): MenuBarSide =
            entries.firstOrNull { it.wireValue == raw } ?: LEFT
    }
}

val DEFAULT_MENU_BUTTON_ORDER = listOf("decks", "browser", "stats", "settings")
val DEFAULT_STUDY_BUTTON_ORDER = listOf("back", "flip", "again", "hard", "good", "easy")

data class AppSettings(
    val themeStyle: ThemeStyle = ThemeStyle.NEUROMORPHIC,
    val colorMode: ThemeColorMode = ThemeColorMode.LIGHT,
    val highlightPreset: HighlightPreset = HighlightPreset.OCEAN_BLUE,
    val menuBarSide: MenuBarSide = MenuBarSide.LEFT,
    val menuBarVerticalBias: Float = 0.35f,
    val menuButtonOrder: List<String> = DEFAULT_MENU_BUTTON_ORDER,
    val studyButtonOrder: List<String> = DEFAULT_STUDY_BUTTON_ORDER,
    val newCardsPerDayLimit: Int = 20,
    val maxReviewsPerDayLimit: Int = 200,
    val startingEaseFactor: Double = 2.50,
    val requeueLapsedCardsInSession: Boolean = true,
    val flipAnimationMs: Int = 380,
    val showCardMetadataOnStudy: Boolean = true,
    val cardWidthFraction: Float = 0.94f,
    val cardHeightFraction: Float = 0.62f,
    val widgetPluginEnabled: Boolean = false,
    val widgetTargetDeckId: String = ""
)

class UserSettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val COLOR_MODE = stringPreferencesKey("color_mode")
        val HIGHLIGHT_PRESET = stringPreferencesKey("highlight_preset")
        val MENU_BAR_SIDE = stringPreferencesKey("menu_bar_side")
        val MENU_BAR_VERTICAL_BIAS = floatPreferencesKey("menu_bar_vertical_bias")
        val MENU_BUTTON_ORDER = stringPreferencesKey("menu_button_order")
        val STUDY_BUTTON_ORDER = stringPreferencesKey("study_button_order")
        val NEW_CARDS_PER_DAY = intPreferencesKey("new_cards_per_day")
        val MAX_REVIEWS_PER_DAY = intPreferencesKey("max_reviews_per_day")
        val STARTING_EASE = doublePreferencesKey("starting_ease")
        val REQUEUE_LAPSED = booleanPreferencesKey("requeue_lapsed")
        val FLIP_ANIMATION_MS = intPreferencesKey("flip_animation_ms")
        val SHOW_CARD_META = booleanPreferencesKey("show_card_meta")
        val CARD_WIDTH_FRACTION = floatPreferencesKey("card_width_fraction")
        val CARD_HEIGHT_FRACTION = floatPreferencesKey("card_height_fraction")
        val WIDGET_PLUGIN_ENABLED = booleanPreferencesKey("widget_plugin_enabled")
        val WIDGET_TARGET_DECK_ID = stringPreferencesKey("widget_target_deck_id")
    }

    val settingsFlow: Flow<AppSettings> = context.neuDeckDataStore.data.map { prefs ->
        val rawMenuOrder = prefs[Keys.MENU_BUTTON_ORDER]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it in DEFAULT_MENU_BUTTON_ORDER }
            .orEmpty()
        val normalizedMenuOrder = (rawMenuOrder + DEFAULT_MENU_BUTTON_ORDER).distinct()

        val rawStudyOrder = prefs[Keys.STUDY_BUTTON_ORDER]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it in DEFAULT_STUDY_BUTTON_ORDER }
            .orEmpty()
        val normalizedStudyOrder = (rawStudyOrder + DEFAULT_STUDY_BUTTON_ORDER).distinct()

        AppSettings(
            themeStyle = ThemeStyle.fromWire(prefs[Keys.THEME_STYLE]),
            colorMode = ThemeColorMode.fromWire(prefs[Keys.COLOR_MODE]),
            highlightPreset = HighlightPreset.fromWire(prefs[Keys.HIGHLIGHT_PRESET]),
            menuBarSide = MenuBarSide.fromWire(prefs[Keys.MENU_BAR_SIDE]),
            menuBarVerticalBias = (prefs[Keys.MENU_BAR_VERTICAL_BIAS] ?: 0.35f).coerceIn(0f, 1f),
            menuButtonOrder = normalizedMenuOrder,
            studyButtonOrder = normalizedStudyOrder,
            newCardsPerDayLimit = prefs[Keys.NEW_CARDS_PER_DAY] ?: 20,
            maxReviewsPerDayLimit = prefs[Keys.MAX_REVIEWS_PER_DAY] ?: 200,
            startingEaseFactor = prefs[Keys.STARTING_EASE] ?: 2.50,
            requeueLapsedCardsInSession = prefs[Keys.REQUEUE_LAPSED] ?: true,
            flipAnimationMs = prefs[Keys.FLIP_ANIMATION_MS] ?: 380,
            showCardMetadataOnStudy = prefs[Keys.SHOW_CARD_META] ?: true,
            cardWidthFraction = (prefs[Keys.CARD_WIDTH_FRACTION] ?: 0.94f).coerceIn(0.55f, 1.0f),
            cardHeightFraction = (prefs[Keys.CARD_HEIGHT_FRACTION] ?: 0.62f).coerceIn(0.35f, 1.0f),
            widgetPluginEnabled = prefs[Keys.WIDGET_PLUGIN_ENABLED] ?: false,
            widgetTargetDeckId = prefs[Keys.WIDGET_TARGET_DECK_ID] ?: ""
        )
    }

    suspend fun setThemeStyle(style: ThemeStyle) {
        context.neuDeckDataStore.edit { it[Keys.THEME_STYLE] = style.wireValue }
    }

    suspend fun setColorMode(mode: ThemeColorMode) {
        context.neuDeckDataStore.edit { it[Keys.COLOR_MODE] = mode.wireValue }
    }

    suspend fun setHighlightPreset(preset: HighlightPreset) {
        context.neuDeckDataStore.edit { it[Keys.HIGHLIGHT_PRESET] = preset.wireValue }
    }

    suspend fun setMenuBarSide(side: MenuBarSide) {
        context.neuDeckDataStore.edit { it[Keys.MENU_BAR_SIDE] = side.wireValue }
    }

    suspend fun setMenuBarVerticalBias(bias: Float) {
        context.neuDeckDataStore.edit { it[Keys.MENU_BAR_VERTICAL_BIAS] = bias.coerceIn(0f, 1f) }
    }

    suspend fun setMenuButtonOrder(order: List<String>) {
        val valid = (order.filter { it in DEFAULT_MENU_BUTTON_ORDER } + DEFAULT_MENU_BUTTON_ORDER).distinct()
        context.neuDeckDataStore.edit { it[Keys.MENU_BUTTON_ORDER] = valid.joinToString(",") }
    }

    suspend fun setStudyButtonOrder(order: List<String>) {
        val valid = (order.filter { it in DEFAULT_STUDY_BUTTON_ORDER } + DEFAULT_STUDY_BUTTON_ORDER).distinct()
        context.neuDeckDataStore.edit { it[Keys.STUDY_BUTTON_ORDER] = valid.joinToString(",") }
    }

    suspend fun resetButtonPositions() {
        context.neuDeckDataStore.edit {
            it[Keys.MENU_BAR_VERTICAL_BIAS] = 0.35f
            it[Keys.MENU_BUTTON_ORDER] = DEFAULT_MENU_BUTTON_ORDER.joinToString(",")
            it[Keys.STUDY_BUTTON_ORDER] = DEFAULT_STUDY_BUTTON_ORDER.joinToString(",")
        }
    }

    suspend fun setNewCardsPerDayLimit(limit: Int) {
        context.neuDeckDataStore.edit { it[Keys.NEW_CARDS_PER_DAY] = limit }
    }

    suspend fun setMaxReviewsPerDayLimit(limit: Int) {
        context.neuDeckDataStore.edit { it[Keys.MAX_REVIEWS_PER_DAY] = limit }
    }

    suspend fun setStartingEaseFactor(ease: Double) {
        context.neuDeckDataStore.edit { it[Keys.STARTING_EASE] = ease.coerceIn(1.30, 5.00) }
    }

    suspend fun setRequeueLapsedCards(enabled: Boolean) {
        context.neuDeckDataStore.edit { it[Keys.REQUEUE_LAPSED] = enabled }
    }

    suspend fun setFlipAnimationMs(durationMs: Int) {
        context.neuDeckDataStore.edit { it[Keys.FLIP_ANIMATION_MS] = durationMs.coerceIn(180, 700) }
    }

    suspend fun setShowCardMetadataOnStudy(enabled: Boolean) {
        context.neuDeckDataStore.edit { it[Keys.SHOW_CARD_META] = enabled }
    }

    suspend fun setCardWidthFraction(fraction: Float) {
        context.neuDeckDataStore.edit { it[Keys.CARD_WIDTH_FRACTION] = fraction.coerceIn(0.55f, 1.0f) }
    }

    suspend fun setCardHeightFraction(fraction: Float) {
        context.neuDeckDataStore.edit { it[Keys.CARD_HEIGHT_FRACTION] = fraction.coerceIn(0.35f, 1.0f) }
    }

    suspend fun setCardDimensions(widthFraction: Float, heightFraction: Float) {
        context.neuDeckDataStore.edit {
            it[Keys.CARD_WIDTH_FRACTION] = widthFraction.coerceIn(0.55f, 1.0f)
            it[Keys.CARD_HEIGHT_FRACTION] = heightFraction.coerceIn(0.35f, 1.0f)
        }
    }

    suspend fun setWidgetPluginEnabled(enabled: Boolean) {
        context.neuDeckDataStore.edit { it[Keys.WIDGET_PLUGIN_ENABLED] = enabled }
    }

    suspend fun setWidgetTargetDeckId(deckId: String) {
        context.neuDeckDataStore.edit { it[Keys.WIDGET_TARGET_DECK_ID] = deckId }
    }
}
