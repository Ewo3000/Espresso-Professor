package com.espressoprofessor.app.ui.screens.shotlog

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.espressoprofessor.app.data.local.entity.BasketType
import com.espressoprofessor.app.domain.engine.DialInRuleEngine
import com.espressoprofessor.app.domain.engine.FreshnessStatus
import com.espressoprofessor.app.domain.engine.RecommendationCategory
import com.espressoprofessor.app.domain.model.SavedShotFeedback
import com.espressoprofessor.app.domain.model.formatBrewRatioGerman
import com.espressoprofessor.app.domain.model.formatGramsGerman
import com.espressoprofessor.app.domain.model.formatTemperature
import com.espressoprofessor.app.domain.model.tasteScoreLabel
import com.espressoprofessor.app.ui.components.CompactStepperRow
import com.espressoprofessor.app.ui.components.ExpressiveStepperCard
import com.espressoprofessor.app.ui.components.SegmentedPillRow
import com.espressoprofessor.app.ui.components.TasteSliderCard
import com.espressoprofessor.app.ui.theme.BalancedSage
import com.espressoprofessor.app.ui.theme.BitterTerracotta
import com.espressoprofessor.app.ui.theme.KpiHeroNumberStyle
import com.espressoprofessor.app.ui.theme.KpiRatioStyle
import com.espressoprofessor.app.ui.theme.SourAmber
import com.espressoprofessor.app.ui.theme.WarningAmber
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShotLogScreen(
    viewModel: ShotLogViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val view = LocalView.current

    var showInnerBurrDialog by remember { mutableStateOf(false) }
    var showNotesDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Zurück"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.bean?.name ?: "Shot erfassen",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        uiState.baseline?.let { base ->
                            Text(
                                text = "Basis: ${base.source.labelDe}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Protected Inner Burr Pill (discreet top button to avoid accidental edits)
                FilledTonalButton(
                    onClick = { showInnerBurrDialog = true },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "IB ${uiState.innerBurr}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { showNotesDialog = true },
                        shape = CircleShape,
                        modifier = Modifier.height(60.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "Notiz"
                        )
                    }

                    Button(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            viewModel.saveShot()
                        },
                        enabled = uiState.isLoaded && !uiState.isSaving,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                    ) {
                        Text(
                            text = if (uiState.isSaving) "Speichert..." else "Shot speichern",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (!uiState.isLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        val baseline = uiState.baseline

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Hero KPI + Ratio Summary Strip
            LiveRecipeSummaryCard(
                grindSize = uiState.grindSize,
                doseGrams = uiState.doseGrams,
                yieldGrams = uiState.yieldGrams,
                brewTimeSeconds = uiState.brewTimeSeconds,
                brewRatio = uiState.brewRatio
            )

            // Basket & Temperature Segmented Pills
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SIEB & TEMPERATUR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
                SegmentedPillRow(
                    options = BasketType.entries.toList(),
                    selectedOption = uiState.basketType,
                    labelProvider = { it.labelDe },
                    onSelect = viewModel::setBasketType
                )
                SegmentedPillRow(
                    options = listOf(-2, -1, 0, 1, 2),
                    selectedOption = uiState.temperature,
                    labelProvider = { formatTemperature(it) },
                    onSelect = viewModel::setTemperature
                )
            }

            // 4 Large Ergonomic Haptic Steppers (Zero-Keyboard)
            ExpressiveStepperCard(
                label = "Mahlgrad (Äußeres Mahlwerk)",
                valueText = "${uiState.grindSize}",
                canDecrement = uiState.grindSize > DialInRuleEngine.MIN_GRIND_SIZE,
                canIncrement = uiState.grindSize < DialInRuleEngine.MAX_GRIND_SIZE,
                deltaText = baseline?.let { formatIntDelta(uiState.grindSize - it.grindSize) },
                subHint = "1–30",
                onDecrement = { viewModel.adjustGrindSize(-1) },
                onIncrement = { viewModel.adjustGrindSize(1) }
            )

            ExpressiveStepperCard(
                label = "Dosis",
                valueText = formatGramsGerman(uiState.doseGrams),
                canDecrement = uiState.doseGrams > 7.0,
                canIncrement = uiState.doseGrams < 28.0,
                deltaText = baseline?.let { formatDoubleDelta(uiState.doseGrams - it.doseGrams) },
                subHint = "0,1 g Schritte",
                onDecrement = { viewModel.adjustDose(-0.1) },
                onIncrement = { viewModel.adjustDose(0.1) },
                onLongDecrement = { viewModel.adjustDose(-0.5) },
                onLongIncrement = { viewModel.adjustDose(0.5) }
            )

            ExpressiveStepperCard(
                label = "Yield · Ratio ${formatBrewRatioGerman(uiState.brewRatio)}",
                valueText = formatGramsGerman(uiState.yieldGrams),
                canDecrement = uiState.yieldGrams > 10.0,
                canIncrement = uiState.yieldGrams < 90.0,
                deltaText = baseline?.let { formatDoubleDelta(uiState.yieldGrams - it.yieldGrams) },
                subHint = "Tap 0,5 g · Halten 1,0 g",
                onDecrement = { viewModel.adjustYield(-0.5) },
                onIncrement = { viewModel.adjustYield(0.5) },
                onLongDecrement = { viewModel.adjustYield(-1.0) },
                onLongIncrement = { viewModel.adjustYield(1.0) }
            )

            ExpressiveStepperCard(
                label = "Bezugszeit (Barista Pro Timer)",
                valueText = "${uiState.brewTimeSeconds} s",
                canDecrement = uiState.brewTimeSeconds > 5,
                canIncrement = uiState.brewTimeSeconds < 90,
                deltaText = baseline?.let { formatIntDelta(uiState.brewTimeSeconds - it.brewTimeSeconds, " s") },
                subHint = "1 s · Halten 5 s",
                onDecrement = { viewModel.adjustBrewTime(-1) },
                onIncrement = { viewModel.adjustBrewTime(1) },
                onLongDecrement = { viewModel.adjustBrewTime(-5) },
                onLongIncrement = { viewModel.adjustBrewTime(5) }
            )

            // Wide Expressive Taste Slider (-5 Sauer .. 0 Ausgewogen .. +5 Bitter)
            TasteSliderCard(
                value = uiState.tasteScore,
                onValueChange = viewModel::setTasteScore
            )

            if (uiState.notes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "Notiz: ${uiState.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showInnerBurrDialog) {
        AlertDialog(
            onDismissRequest = { showInnerBurrDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Internes Mahlwerk (Inner Burr)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Die Verstellung erfolgt direkt am oberen Mahlkegel der Sage Barista Pro. Nur anpassen, wenn du ihn mechanisch verstellt hast.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CompactStepperRow(
                        label = "Stufe (1–10)",
                        valueText = "${uiState.innerBurr}",
                        onDecrement = { viewModel.adjustInnerBurr(-1) },
                        onIncrement = { viewModel.adjustInnerBurr(1) },
                        canDecrement = uiState.innerBurr > DialInRuleEngine.MIN_INNER_BURR,
                        canIncrement = uiState.innerBurr < DialInRuleEngine.MAX_INNER_BURR
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showInnerBurrDialog = false },
                    shape = CircleShape
                ) {
                    Text("Fertig")
                }
            }
        )
    }

    if (showNotesDialog) {
        var draftNotes by remember(uiState.notes) { mutableStateOf(uiState.notes) }
        AlertDialog(
            onDismissRequest = { showNotesDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Optionale Shot-Notiz") },
            text = {
                OutlinedTextField(
                    value = draftNotes,
                    onValueChange = { draftNotes = it },
                    label = { Text("z. B. WDT genutzt, Bodenloser Siebträger") },
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setNotes(draftNotes)
                        showNotesDialog = false
                    },
                    shape = CircleShape
                ) {
                    Text("Übernehmen")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotesDialog = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    val savedFeedback = uiState.savedFeedback
    if (savedFeedback != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onBack,
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            SavedShotResultSheetContent(
                feedback = savedFeedback,
                isSavedAsGodShot = uiState.isSavedAsGodShot,
                onSaveAsGodShot = viewModel::markSavedShotAsGodShot,
                onNextShot = viewModel::prepareNextShotAfterSave,
                onDone = onBack
            )
        }
    }
}

@Composable
private fun LiveRecipeSummaryCard(
    grindSize: Int,
    doseGrams: Double,
    yieldGrams: Double,
    brewTimeSeconds: Int,
    brewRatio: Double
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE-REZEPT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Ratio ${formatBrewRatioGerman(brewRatio)}",
                        style = KpiRatioStyle,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryKpiItem("Mahlgrad", "$grindSize", Modifier.weight(1f))
                SummaryKpiItem("Dosis", formatGramsGerman(doseGrams), Modifier.weight(1f))
                SummaryKpiItem("Yield", formatGramsGerman(yieldGrams), Modifier.weight(1f))
                SummaryKpiItem("Zeit", "${brewTimeSeconds} s", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryKpiItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = KpiHeroNumberStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun SavedShotResultSheetContent(
    feedback: SavedShotFeedback,
    isSavedAsGodShot: Boolean,
    onSaveAsGodShot: () -> Unit,
    onNextShot: () -> Unit,
    onDone: () -> Unit
) {
    val shot = feedback.shot
    val result = feedback.dialInResult
    val accent = when (result.category) {
        RecommendationCategory.GOD_SHOT_CANDIDATE -> BalancedSage
        RecommendationCategory.CHANNELING_SUSPECTED -> BitterTerracotta
        RecommendationCategory.GRIND_FINER,
        RecommendationCategory.ADJUST_YIELD,
        RecommendationCategory.ADJUST_TEMPERATURE -> MaterialTheme.colorScheme.primary
        RecommendationCategory.GRIND_COARSER -> SourAmber
        RecommendationCategory.CHECK_PUCK_PREP -> WarningAmber
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Bezug gespeichert",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Text(
                text = "MG ${shot.grindSize} (IB ${shot.innerBurr}) · ${shot.basketType.labelDe} · ${formatTemperature(shot.temperature)} · ${formatGramsGerman(shot.doseGrams)} → ${formatGramsGerman(shot.yieldGrams)} (${formatBrewRatioGerman(result.brewRatio)}) · ${shot.brewTimeSeconds} s · ${tasteScoreLabel(shot.tasteScore)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            )
        }

        // Rule Engine Recommendation Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (result.suggestGodShot) {
                            Icons.Rounded.AutoAwesome
                        } else {
                            Icons.Rounded.TipsAndUpdates
                        },
                        contentDescription = null,
                        tint = accent
                    )
                    Text(
                        text = "Empfehlung für den nächsten Bezug",
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = result.recommendation,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (result.suggestGodShot) {
                    Button(
                        onClick = onSaveAsGodShot,
                        enabled = !isSavedAsGodShot,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = if (isSavedAsGodShot) Icons.Rounded.Check else Icons.Rounded.AutoAwesome,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSavedAsGodShot) {
                                "Als God Shot gespeichert"
                            } else {
                                "Als God Shot speichern"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Freshness Badge if applicable
        if (result.freshnessHint != null &&
            (result.freshnessStatus == FreshnessStatus.TOO_FRESH ||
                result.freshnessStatus == FreshnessStatus.OLD)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WarningAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = WarningAmber
                    )
                    Text(
                        text = result.freshnessHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onNextShot,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text("Weiterer Shot")
            }
            Button(
                onClick = onDone,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text("Fertig")
            }
        }
    }
}

private fun formatIntDelta(delta: Int, suffix: String = ""): String? {
    if (delta == 0) return null
    val sign = if (delta > 0) "+" else ""
    return "$sign$delta$suffix"
}

private fun formatDoubleDelta(delta: Double): String? {
    if (abs(delta) < 0.05) return null
    val sign = if (delta > 0) "+" else "-"
    return "$sign${String.format(Locale.GERMANY, "%.1f", abs(delta))} g"
}
