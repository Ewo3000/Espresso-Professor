package com.espressoprofessor.app.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.espressoprofessor.app.BuildConfig
import com.espressoprofessor.app.data.local.entity.ThemeMode
import com.espressoprofessor.app.data.preferences.AppSettings
import com.espressoprofessor.app.domain.engine.DialInRuleEngine
import com.espressoprofessor.app.network.AppUpdateManager
import com.espressoprofessor.app.ui.components.CompactStepperRow
import com.espressoprofessor.app.ui.components.SegmentedPillRow
import com.espressoprofessor.app.ui.components.UpdateAvailableDialog
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    appUpdateManager: AppUpdateManager,
    contentPadding: PaddingValues
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings

    var apiKeyInput by remember { mutableStateOf(settings.geminiApiKey) }
    var modelInput by remember { mutableStateOf(settings.geminiModel) }
    var showApiKey by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(settings.geminiApiKey) {
        if (apiKeyInput != settings.geminiApiKey) {
            apiKeyInput = settings.geminiApiKey
        }
    }
    LaunchedEffect(settings.geminiModel) {
        if (modelInput != settings.geminiModel) {
            modelInput = settings.geminiModel
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Einstellungen",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 12.dp)
        )

        // Theme Selection
        SettingsSectionCard(title = "Darstellung") {
            SegmentedPillRow(
                options = ThemeMode.entries.toList(),
                selectedOption = settings.themeMode,
                labelProvider = { it.labelDe },
                onSelect = viewModel::setThemeMode
            )
            Text(
                text = "Standard: Tiefer Espresso-OLED-Darkmode (#0B0908) für maximalen Kontrast am Morgen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Barista Pro Defaults
        SettingsSectionCard(title = "Sage Barista Pro Standard") {
            CompactStepperRow(
                label = "Standard Inner Burr",
                valueText = "${settings.defaultInnerBurr}",
                onDecrement = { viewModel.adjustDefaultInnerBurr(-1) },
                onIncrement = { viewModel.adjustDefaultInnerBurr(1) },
                canDecrement = settings.defaultInnerBurr > DialInRuleEngine.MIN_INNER_BURR,
                canIncrement = settings.defaultInnerBurr < DialInRuleEngine.MAX_INNER_BURR
            )
            Text(
                text = "Wird als Startwert für neue Bohnen genutzt (Werkseinstellung: 6).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Gemini Vision Scanner Config
        SettingsSectionCard(
            title = "KI-Etiketten-Scan (Gemini Vision)"
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Optional: Nur erforderlich, wenn du Packungsetiketten automatisch auslesen möchtest.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = {
                    apiKeyInput = it
                    viewModel.setGeminiApiKey(it)
                },
                label = { Text("Gemini API-Key") },
                placeholder = { Text("AIza...") },
                singleLine = true,
                visualTransformation = if (showApiKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { showApiKey = !showApiKey }) {
                        Icon(
                            imageVector = if (showApiKey) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = "API-Key anzeigen"
                        )
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = modelInput,
                onValueChange = {
                    modelInput = it
                    viewModel.setGeminiModel(it)
                },
                label = { Text("Gemini Modell") },
                placeholder = { Text(AppSettings.DEFAULT_GEMINI_MODEL) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val modelPresets = listOf("gemini-4-hydrogen", "gemini-4-neon", "gemini-4-carbon")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modelPresets.forEach { preset ->
                    FilterChip(
                        selected = settings.geminiModel == preset,
                        onClick = {
                            modelInput = preset
                            viewModel.setGeminiModel(preset)
                        },
                        label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                        shape = CircleShape
                    )
                }
            }
            Text(
                text = "Empfohlen: gemini-4-hydrogen (schnell & effizient) oder gemini-4-neon (höchste Präzision).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1-Click Backup & Restore
        SettingsSectionCard(title = "1-Klick-Backup & Restore (.zip)") {
            Text(
                text = "Sichert deine komplette lokale Datenbank (backup.json) inklusive aller WebP-Bohnen-Fotos (images/) offline als ZIP-Archiv.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        viewModel.clearStatusMessage()
                        val fileName = "espresso-professor-backup-${LocalDate.now()}.zip"
                        createBackupLauncher.launch(fileName)
                    },
                    enabled = !uiState.isBackupBusy,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    if (uiState.isBackupBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(imageVector = Icons.Rounded.Backup, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Backup", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        viewModel.clearStatusMessage()
                        openBackupLauncher.launch(
                            arrayOf("application/zip", "application/x-zip-compressed", "*/*")
                        )
                    },
                    enabled = !uiState.isBackupBusy,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Restore, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore", fontWeight = FontWeight.Bold)
                }
            }

            uiState.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (uiState.statusIsError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.statusIsError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }
        }

        // App-Updates (GitHub Releases)
        SettingsSectionCard(title = "App-Updates (GitHub Releases)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Installierte Version",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Beim Start automatisch prüfen",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Prüft still im Hintergrund auf neue GitHub-Releases.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.autoUpdateCheckEnabled,
                    onCheckedChange = viewModel::setAutoUpdateCheckEnabled
                )
            }

            OutlinedButton(
                onClick = viewModel::checkForUpdatesManually,
                enabled = !uiState.isCheckingUpdate,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (uiState.isCheckingUpdate) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Suche nach Updates…")
                } else {
                    Icon(imageVector = Icons.Rounded.SystemUpdate, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Nach Updates suchen", fontWeight = FontWeight.Bold)
                }
            }

            uiState.updateMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (uiState.updateMessageIsError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.updateMessageIsError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Backup wiederherstellen?") },
            text = {
                Text(
                    "Alle aktuell gespeicherten Bohnen, Bezüge und Bohnen-Fotos werden durch die Daten aus dem ausgewählten Backup ersetzt. Dein Gemini API-Key bleibt erhalten."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreUri = null
                        viewModel.importBackup(uri)
                    },
                    shape = CircleShape
                ) {
                    Text("Wiederherstellen")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    uiState.availableUpdate?.let { release ->
        UpdateAvailableDialog(
            release = release,
            appUpdateManager = appUpdateManager,
            showSkipButton = false,
            onDismiss = viewModel::clearAvailableUpdate,
            onSkipVersion = viewModel::dismissUpdateTag
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}
