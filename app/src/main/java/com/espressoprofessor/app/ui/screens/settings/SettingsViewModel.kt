package com.espressoprofessor.app.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.espressoprofessor.app.data.backup.BackupManager
import com.espressoprofessor.app.data.local.entity.ThemeMode
import com.espressoprofessor.app.data.preferences.AppSettings
import com.espressoprofessor.app.data.preferences.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val isBackupBusy: Boolean = false,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false
)

class SettingsViewModel(
    private val settingsDataStore: SettingsDataStore,
    private val backupManager: BackupManager
) : ViewModel() {

    private val backupOperationState = MutableStateFlow(BackupOperationState())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsDataStore.settings,
        backupOperationState
    ) { appSettings, opState ->
        SettingsUiState(
            settings = appSettings,
            isBackupBusy = opState.isBusy,
            statusMessage = opState.message,
            statusIsError = opState.isError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            settingsDataStore.setThemeMode(themeMode)
        }
    }

    fun adjustDefaultInnerBurr(delta: Int) {
        val current = uiState.value.settings.defaultInnerBurr
        viewModelScope.launch {
            settingsDataStore.setDefaultInnerBurr(current + delta)
        }
    }

    fun setGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            settingsDataStore.setGeminiApiKey(apiKey)
        }
    }

    fun setGeminiModel(model: String) {
        viewModelScope.launch {
            settingsDataStore.setGeminiModel(model)
        }
    }

    fun exportBackup(destinationUri: Uri) {
        if (backupOperationState.value.isBusy) return
        viewModelScope.launch {
            backupOperationState.value = BackupOperationState(isBusy = true)
            runCatching {
                backupManager.exportBackup(destinationUri)
            }.onSuccess { result ->
                backupOperationState.value = BackupOperationState(
                    isBusy = false,
                    message = "Backup exportiert: ${result.beanCount} Bohnen, ${result.shotCount} Shots, ${result.imageCount} Fotos.",
                    isError = false
                )
            }.onFailure { err ->
                backupOperationState.value = BackupOperationState(
                    isBusy = false,
                    message = "Export fehlgeschlagen: ${err.message ?: "Unbekannter Fehler"}",
                    isError = true
                )
            }
        }
    }

    fun importBackup(sourceUri: Uri) {
        if (backupOperationState.value.isBusy) return
        viewModelScope.launch {
            backupOperationState.value = BackupOperationState(isBusy = true)
            runCatching {
                backupManager.importBackup(sourceUri)
            }.onSuccess { result ->
                backupOperationState.value = BackupOperationState(
                    isBusy = false,
                    message = "Restore erfolgreich: ${result.beanCount} Bohnen, ${result.shotCount} Shots, ${result.imageCount} Fotos wiederhergestellt.",
                    isError = false
                )
            }.onFailure { err ->
                backupOperationState.value = BackupOperationState(
                    isBusy = false,
                    message = "Import fehlgeschlagen: ${err.message ?: "Ungültige Backup-Datei"}",
                    isError = true
                )
            }
        }
    }

    fun clearStatusMessage() {
        backupOperationState.update { it.copy(message = null, isError = false) }
    }

    private data class BackupOperationState(
        val isBusy: Boolean = false,
        val message: String? = null,
        val isError: Boolean = false
    )
}
