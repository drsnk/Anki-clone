package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.MenuBarSide
import com.example.ui.NeuDeckViewModel
import com.example.ui.components.RailButtonSpec
import com.example.ui.components.RepositionableRailBar
import com.example.ui.components.neuCanvasTexture
import com.example.ui.screens.CardBrowserScreen
import com.example.ui.screens.CustomStudyDialog
import com.example.ui.screens.DecksScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.StudySessionScreen
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuDeckTheme
import com.example.ui.theme.ThemeStyle

enum class NeuDeckTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DECKS("decks", "Decks", Icons.Filled.Layers, Icons.Outlined.Layers),
    BROWSER("browser", "Cards", Icons.Filled.Style, Icons.Outlined.Style),
    STATS("stats", "Stats", Icons.Filled.Analytics, Icons.Outlined.Analytics),
    SETTINGS("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val viewModel: NeuDeckViewModel = viewModel(
                factory = NeuDeckViewModel.provideFactory(context)
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            NeuDeckTheme(
                themeStyle = settings.themeStyle,
                colorMode = settings.colorMode,
                highlightPreset = settings.highlightPreset
            ) {
                NeuDeckApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun NeuDeckApp(viewModel: NeuDeckViewModel) {
    val decks by viewModel.filteredDecks.collectAsStateWithLifecycle()
    val allDecks by viewModel.decksWithMetrics.collectAsStateWithLifecycle()
    val allCards by viewModel.allCards.collectAsStateWithLifecycle()
    val browserCards by viewModel.filteredBrowserCards.collectAsStateWithLifecycle()
    val reviewLogs by viewModel.reviewLogs.collectAsStateWithLifecycle()
    val deckSearchQuery by viewModel.deckSearchQuery.collectAsStateWithLifecycle()
    val browserDeckFilterId by viewModel.browserDeckFilterId.collectAsStateWithLifecycle()
    val browserStateFilter by viewModel.browserStateFilter.collectAsStateWithLifecycle()
    val browserSearchQuery by viewModel.browserSearchQuery.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val studySession by viewModel.studySession.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(NeuDeckTab.DECKS) }
    var showCreateDeckDialog by rememberSaveable { mutableStateOf(false) }
    var showCustomStudyDialog by rememberSaveable { mutableStateOf(false) }
    var isDeckSearchVisible by rememberSaveable { mutableStateOf(false) }

    val totalDueCount = remember(allDecks) { allDecks.sumOf { it.totalDueNow } }

    val importPackageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAnkiPackageFromUri(uri)
        }
    }

    val exportApkgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            viewModel.exportAnkiPackageToUri(
                uri = uri,
                deckIds = emptyList(),
                isCollectionPackage = false
            )
        }
    }

    val exportColpkgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            viewModel.exportAnkiPackageToUri(
                uri = uri,
                deckIds = emptyList(),
                isCollectionPackage = true
            )
        }
    }

    if (currentTab != NeuDeckTab.DECKS && studySession == null) {
        BackHandler {
            currentTab = NeuDeckTab.DECKS
        }
    }

    val palette = LocalNeuPalette.current

    val navSpecsById = remember(currentTab) {
        NeuDeckTab.entries.associate { tab ->
            val isSelected = currentTab == tab
            tab.route to RailButtonSpec(
                id = tab.route,
                label = tab.label,
                icon = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                selected = isSelected,
                showLabel = false,
                testTag = "nav_tab_${tab.route}",
                onClick = { currentTab = tab }
            )
        }
    }

    val secondaryActionItems = remember(
        currentTab,
        showCreateDeckDialog,
        showCustomStudyDialog,
        isDeckSearchVisible,
        deckSearchQuery
    ) {
        val searchActive = isDeckSearchVisible || deckSearchQuery.isNotBlank()
        listOf(
            RailButtonSpec(
                id = "custom_study",
                label = "Study",
                icon = Icons.Filled.PlayArrow,
                selected = showCustomStudyDialog,
                showLabel = false,
                testTag = "custom_study_button",
                onClick = {
                    showCustomStudyDialog = true
                }
            ),
            RailButtonSpec(
                id = "search",
                label = "Search",
                icon = if (searchActive) Icons.Filled.Search else Icons.Outlined.Search,
                selected = searchActive,
                showLabel = false,
                testTag = "nav_tab_search",
                onClick = {
                    if (currentTab != NeuDeckTab.DECKS) {
                        currentTab = NeuDeckTab.DECKS
                        isDeckSearchVisible = true
                    } else {
                        val nextState = !searchActive
                        isDeckSearchVisible = nextState
                        if (!nextState) {
                            viewModel.updateDeckSearchQuery("")
                        }
                    }
                }
            ),
            RailButtonSpec(
                id = "add_deck",
                label = "Add",
                icon = Icons.Filled.Add,
                selected = showCreateDeckDialog,
                showLabel = false,
                testTag = "create_deck_button",
                onClick = {
                    currentTab = NeuDeckTab.DECKS
                    showCreateDeckDialog = true
                }
            )
        )
    }

    val orderedNavItems = remember(settings.menuButtonOrder, navSpecsById) {
        val orderedRoutes = (settings.menuButtonOrder + navSpecsById.keys).distinct()
        orderedRoutes.mapNotNull { navSpecsById[it] }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .neuCanvasTexture()
            .drawBehind {
                if (palette.style == ThemeStyle.GLASSMORPHIC) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.ambientGlowPrimary, Color.Transparent),
                            center = Offset(size.width * 0.2f, size.height * 0.15f),
                            radius = size.minDimension * 0.85f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.ambientGlowSecondary, Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.8f),
                            radius = size.minDimension * 0.9f
                        )
                    )
                }
            },
        containerColor = Color.Transparent,
        contentColor = palette.textPrimary,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        val activeSession = studySession
        if (activeSession != null) {
            StudySessionScreen(
                session = activeSession,
                flipAnimationMs = settings.flipAnimationMs,
                showCardMetadata = settings.showCardMetadataOnStudy,
                cardWidthFraction = settings.cardWidthFraction,
                cardHeightFraction = settings.cardHeightFraction,
                menuBarSide = settings.menuBarSide,
                menuBarVerticalBias = settings.menuBarVerticalBias,
                studyButtonOrder = settings.studyButtonOrder,
                onSwitchMenuBarSide = viewModel::setMenuBarSide,
                onUpdateMenuBarVerticalBias = viewModel::setMenuBarVerticalBias,
                onReorderStudyButtons = viewModel::setStudyButtonOrder,
                resolveMediaFile = viewModel::resolveMediaFile,
                onFlipCard = viewModel::flipStudyCard,
                onRateCard = viewModel::rateCurrentCard,
                onRestartCramSession = {
                    val targetIds = activeSession.deckIds.ifEmpty { listOf(activeSession.deckId) }
                    viewModel.startStudySessionForDecks(
                        deckIds = targetIds,
                        deckTitle = activeSession.deckName,
                        cramAllCards = true
                    )
                },
                onCloseSession = viewModel::closeStudySession,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (settings.menuBarSide == MenuBarSide.LEFT) {
                    RepositionableRailBar(
                        items = orderedNavItems,
                        secondaryItems = secondaryActionItems,
                        side = settings.menuBarSide,
                        verticalBias = settings.menuBarVerticalBias,
                        onSwitchSide = viewModel::setMenuBarSide,
                        onUpdateVerticalBias = viewModel::setMenuBarVerticalBias,
                        onReorderItems = viewModel::setMenuButtonOrder,
                        railTestTag = "vertical_menu_bar"
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when (currentTab) {
                        NeuDeckTab.DECKS -> DecksScreen(
                            decks = decks,
                            searchQuery = deckSearchQuery,
                            isSearchVisible = isDeckSearchVisible,
                            onSearchQueryChange = viewModel::updateDeckSearchQuery,
                            onCloseSearch = {
                                isDeckSearchVisible = false
                                viewModel.updateDeckSearchQuery("")
                            },
                            showCreateDeckDialog = showCreateDeckDialog,
                            onOpenCreateDeckDialog = { showCreateDeckDialog = true },
                            onDismissCreateDeckDialog = { showCreateDeckDialog = false },
                            isBusy = isBusy,
                            bannerMessage = bannerMessage,
                            onDismissBanner = viewModel::dismissBanner,
                            onStartStudy = { deckId, cram ->
                                viewModel.startStudySession(deckId, cram)
                            },
                            onStartStudyGroup = { deckIds, title, cram ->
                                viewModel.startStudySessionForDecks(deckIds, title, cram)
                            },
                            onOpenDeckInBrowser = { deckId ->
                                viewModel.setBrowserDeckFilter(deckId)
                                currentTab = NeuDeckTab.BROWSER
                            },
                            onCreateDeck = viewModel::createDeck,
                            onUpdateDeck = viewModel::updateDeck,
                            onDeleteDeck = viewModel::deleteDeck,
                            onDeleteDeckGroup = viewModel::deleteDeckGroup,
                            onAddCardToDeck = viewModel::addCard,
                            resolveMediaFile = viewModel::resolveMediaFile,
                            onSavePickedImage = viewModel::savePickedImageToMedia,
                            onLoadSampleImage = viewModel::ensureBundledDiagramFile
                        )

                        NeuDeckTab.BROWSER -> CardBrowserScreen(
                            decks = allDecks,
                            cards = browserCards,
                            selectedDeckId = browserDeckFilterId,
                            onSelectDeckId = viewModel::setBrowserDeckFilter,
                            selectedStateFilter = browserStateFilter,
                            onSelectStateFilter = viewModel::setBrowserStateFilter,
                            searchQuery = browserSearchQuery,
                            onSearchQueryChange = viewModel::updateBrowserSearchQuery,
                            onAddCard = viewModel::addCard,
                            onUpdateCard = viewModel::updateCard,
                            onToggleSuspend = viewModel::toggleCardSuspended,
                            onResetProgress = viewModel::resetCardProgress,
                            onDeleteCard = viewModel::deleteCard,
                            resolveMediaFile = viewModel::resolveMediaFile,
                            onSavePickedImage = viewModel::savePickedImageToMedia,
                            onLoadSampleImage = viewModel::ensureBundledDiagramFile
                        )

                        NeuDeckTab.STATS -> StatsScreen(
                            allCards = allCards,
                            reviewLogs = reviewLogs
                        )

                        NeuDeckTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            decks = allDecks,
                            allCards = allCards,
                            onSetThemeStyle = viewModel::setThemeStyle,
                            onSetColorMode = viewModel::setColorMode,
                            onSetHighlightPreset = viewModel::setHighlightPreset,
                            onSetMenuBarSide = viewModel::setMenuBarSide,
                            onResetButtonPositions = viewModel::resetButtonPositions,
                            onSetCardDimensions = viewModel::setCardDimensions,
                            onSetWidgetPluginEnabled = viewModel::setWidgetPluginEnabled,
                            onSetWidgetTargetDeckId = viewModel::setWidgetTargetDeckId,
                            onPinWidgetToHomeScreen = viewModel::requestPinHomeWidget,
                            onRateCardFromWidgetPreview = viewModel::rateCardFromWidgetPreview,
                            onSetNewCardsPerDay = viewModel::setNewCardsPerDayLimit,
                            onSetMaxReviewsPerDay = viewModel::setMaxReviewsPerDayLimit,
                            onSetStartingEaseFactor = viewModel::setStartingEaseFactor,
                            onSetRequeueLapsedCards = viewModel::setRequeueLapsedCards,
                            onSetFlipAnimationMs = viewModel::setFlipAnimationMs,
                            onSetShowCardMetadata = viewModel::setShowCardMetadataOnStudy,
                            onTriggerImportPackage = {
                                importPackageLauncher.launch(arrayOf("*/*"))
                            },
                            onTriggerExportApkg = {
                                exportApkgLauncher.launch("neudeck_decks.apkg")
                            },
                            onTriggerExportColpkg = {
                                exportColpkgLauncher.launch("neudeck_collection.colpkg")
                            },
                            onRunDemoApkgImport = viewModel::runRoundTripDemoApkgImport,
                            onRestoreStarterDecks = viewModel::restoreStarterDecks,
                            onResetAllStudyProgress = viewModel::resetAllStudyProgress
                        )
                    }
                }

                if (settings.menuBarSide == MenuBarSide.RIGHT) {
                    RepositionableRailBar(
                        items = orderedNavItems,
                        secondaryItems = secondaryActionItems,
                        side = settings.menuBarSide,
                        verticalBias = settings.menuBarVerticalBias,
                        onSwitchSide = viewModel::setMenuBarSide,
                        onUpdateVerticalBias = viewModel::setMenuBarVerticalBias,
                        onReorderItems = viewModel::setMenuButtonOrder,
                        railTestTag = "vertical_menu_bar"
                    )
                }
            }
        }

        if (showCustomStudyDialog) {
            CustomStudyDialog(
                decks = allDecks,
                allCards = allCards,
                onDismiss = { showCustomStudyDialog = false },
                onStartCustomStudy = { config ->
                    showCustomStudyDialog = false
                    viewModel.startCustomStudySession(config)
                }
            )
        }
    }
}
