package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.MenuBarSide
import com.example.data.model.DeckWithMetrics
import com.example.data.model.Flashcard
import com.example.data.model.ReviewRating
import com.example.ui.components.NeuButton
import com.example.ui.components.NeuCard
import com.example.ui.components.neuExtruded
import com.example.ui.components.neuInset
import com.example.ui.theme.HighlightPreset
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.RatingAgainColor
import com.example.ui.theme.RatingGoodColor
import com.example.ui.theme.ThemeColorMode
import com.example.ui.theme.ThemeStyle

@Composable
fun SettingsScreen(
    settings: AppSettings,
    decks: List<DeckWithMetrics> = emptyList(),
    allCards: List<Flashcard> = emptyList(),
    onSetThemeStyle: (ThemeStyle) -> Unit,
    onSetColorMode: (ThemeColorMode) -> Unit,
    onSetHighlightPreset: (HighlightPreset) -> Unit,
    onSetMenuBarSide: (MenuBarSide) -> Unit,
    onResetButtonPositions: () -> Unit,
    onSetCardDimensions: (Float, Float) -> Unit = { _, _ -> },
    onSetWidgetPluginEnabled: (Boolean) -> Unit = {},
    onSetWidgetTargetDeckId: (String) -> Unit = {},
    onPinWidgetToHomeScreen: () -> Unit = {},
    onRateCardFromWidgetPreview: (Flashcard, ReviewRating) -> Unit = { _, _ -> },
    onSetNewCardsPerDay: (Int) -> Unit,
    onSetMaxReviewsPerDay: (Int) -> Unit,
    onSetStartingEaseFactor: (Double) -> Unit,
    onSetRequeueLapsedCards: (Boolean) -> Unit,
    onSetFlipAnimationMs: (Int) -> Unit,
    onSetShowCardMetadata: (Boolean) -> Unit,
    onTriggerImportPackage: () -> Unit,
    onTriggerExportApkg: () -> Unit,
    onTriggerExportColpkg: () -> Unit,
    onRunDemoApkgImport: () -> Unit,
    onRestoreStarterDecks: () -> Unit,
    onResetAllStudyProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirmResetDialog by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge
            )
        }

        // 1. Theme Section
        item {
            NeuCard(
                cornerRadius = 24.dp,
                elevation = 6.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SettingsSectionTitle(
                        icon = Icons.Default.Palette,
                        title = "Theme"
                    )

                    // Style: Neuromorphic vs Glassmorphic
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Design Style",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThemeStyle.entries.forEach { style ->
                                val selected = settings.themeStyle == style
                                NeuButton(
                                    onClick = { onSetThemeStyle(style) },
                                    accentColor = if (selected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_style_${style.wireValue.lowercase()}")
                                ) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // Color Mode: Light, Dark, Warm
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Color Mode",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThemeColorMode.entries.forEach { mode ->
                                val selected = settings.colorMode == mode
                                NeuButton(
                                    onClick = { onSetColorMode(mode) },
                                    accentColor = if (selected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("color_mode_${mode.wireValue.lowercase()}")
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // Highlight Color Selector
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Highlight Color",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val palette = LocalNeuPalette.current
                            HighlightPreset.entries.forEach { preset ->
                                val isSelected = settings.highlightPreset == preset
                                val swatchColor = preset.colorForMode(palette.colorMode)
                                val wellFill = if (isSelected) {
                                    androidx.compose.ui.graphics.lerp(palette.recessed, swatchColor, 0.18f)
                                } else {
                                    palette.recessed
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .neuInset(
                                            cornerRadius = 14.dp,
                                            depth = if (isSelected) 3.4.dp else 2.2.dp,
                                            surfaceColor = wellFill
                                        )
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSetHighlightPreset(preset) }
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                        .testTag("highlight_color_${preset.wireValue.lowercase()}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = preset.label,
                                                tint = palette.surface,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) swatchColor else palette.textSecondary,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // Menu Bar Side (Left vs Right) + Reset Button Positions
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Menu Bar Side",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MenuBarSide.entries.forEach { side ->
                                val selected = settings.menuBarSide == side
                                NeuButton(
                                    onClick = { onSetMenuBarSide(side) },
                                    accentColor = if (selected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("menu_side_${side.wireValue.lowercase()}")
                                ) {
                                    Text(
                                        text = side.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            NeuButton(
                                onClick = onResetButtonPositions,
                                cornerRadius = 14.dp,
                                contentPadding = PaddingValues(vertical = 10.dp, horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reset_button_order_button")
                            ) {
                                Text(
                                    text = "Reset Order",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // Card Flip Speed
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Flip Speed",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(240 to "Fast", 380 to "Standard", 520 to "Smooth").forEach { (ms, label) ->
                                val selected = settings.flipAnimationMs == ms
                                NeuButton(
                                    onClick = { onSetFlipAnimationMs(ms) },
                                    accentColor = if (selected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    CleanSwitchRow(
                        title = "Card Interval Badges",
                        checked = settings.showCardMetadataOnStudy,
                        onCheckedChange = onSetShowCardMetadata,
                        testTag = "settings_show_meta_switch"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    FreeformCardSizeConfigurator(
                        widthFraction = settings.cardWidthFraction,
                        heightFraction = settings.cardHeightFraction,
                        onUpdateDimensions = onSetCardDimensions
                    )
                }
            }
        }

        // 1B. Home Screen Revision Widget Plugin Section
        item {
            HomeScreenWidgetPluginSectionCard(
                pluginEnabled = settings.widgetPluginEnabled,
                targetDeckId = settings.widgetTargetDeckId,
                decks = decks,
                allCards = allCards,
                onTogglePlugin = onSetWidgetPluginEnabled,
                onSelectTargetDeckId = onSetWidgetTargetDeckId,
                onPinWidgetToHomeScreen = onPinWidgetToHomeScreen,
                onRateCardFromPreview = onRateCardFromWidgetPreview
            )
        }

        // 2. Study Scheduler Section
        item {
            NeuCard(
                cornerRadius = 24.dp,
                elevation = 6.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SettingsSectionTitle(
                        icon = Icons.Default.Tune,
                        title = "Scheduler"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "New Cards / Session",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(10, 20, 50, 999).forEach { limit ->
                                val selected = settings.newCardsPerDayLimit == limit
                                NeuButton(
                                    onClick = { onSetNewCardsPerDay(limit) },
                                    accentColor = if (selected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (limit >= 999) "All" else "$limit",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Max Reviews / Session",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(50, 100, 200, 999).forEach { limit ->
                                val selected = settings.maxReviewsPerDayLimit == limit
                                NeuButton(
                                    onClick = { onSetMaxReviewsPerDay(limit) },
                                    accentColor = if (selected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (limit >= 999) "All" else "$limit",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Starting Ease",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(2.30, 2.50, 2.70).forEach { ease ->
                                val selected = kotlin.math.abs(settings.startingEaseFactor - ease) < 0.05
                                NeuButton(
                                    onClick = { onSetStartingEaseFactor(ease) },
                                    accentColor = if (selected) MaterialTheme.colorScheme.primary else null,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "${String.format("%.1f", ease)}x",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    CleanSwitchRow(
                        title = "Repeat 'Again' Cards",
                        checked = settings.requeueLapsedCardsInSession,
                        onCheckedChange = onSetRequeueLapsedCards,
                        testTag = "settings_requeue_again_switch"
                    )
                }
            }
        }

        // 3. Packages & Data Section (All Import & Export buttons live exclusively here)
        item {
            NeuCard(
                cornerRadius = 24.dp,
                elevation = 6.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSectionTitle(
                        icon = Icons.Default.FolderZip,
                        title = "Packages & Data"
                    )

                    NeuButton(
                        onClick = onTriggerImportPackage,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_import_package_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import .apkg / .colpkg", style = MaterialTheme.typography.labelLarge)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeuButton(
                            onClick = onTriggerExportApkg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_export_apkg_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .apkg", style = MaterialTheme.typography.labelLarge)
                        }

                        NeuButton(
                            onClick = onTriggerExportColpkg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_export_colpkg_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .colpkg", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeuButton(
                            onClick = onRunDemoApkgImport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_demo_apkg_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = RatingGoodColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sample .apkg", style = MaterialTheme.typography.labelLarge)
                        }

                        NeuButton(
                            onClick = onRestoreStarterDecks,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_restore_starter_decks_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LibraryAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Starter Decks", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    NeuButton(
                        onClick = { showConfirmResetDialog = true },
                        contentColor = RatingAgainColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_reset_all_progress_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            tint = RatingAgainColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reset Study Progress", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showConfirmResetDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmResetDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Reset Study Progress?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "All cards will return to New and review history will be cleared.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                NeuButton(
                    onClick = {
                        onResetAllStudyProgress()
                        showConfirmResetDialog = false
                    },
                    accentColor = RatingAgainColor,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionTitle(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge
        )
    }
}

@Composable
private fun CleanSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
