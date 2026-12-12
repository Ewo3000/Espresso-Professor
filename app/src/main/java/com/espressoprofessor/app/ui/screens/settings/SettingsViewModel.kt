package com.espressoprofessor.app.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.espressoprofessor.app.data.backup.BackupManager
import com.espressoprofessor.app.data.local.entity.ThemeMode
import com.espressoprofessor.app.data.preferences.AppSettings
import com.espressoprofessor.app.data.preferences.SettingsDataStore
import com.espressoprofessor.app.network.AppReleaseInfo
import com.espressoprofessor.app.network.AppUpdateManager
import com.espressoprofessor.app.network.UpdateCheckResult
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
    val statusIsError: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateMessage: String? = null,
    val updateMessageIsError: Boolean = false,
    val availableUpdate: AppReleaseInfo? = null
)

class SettingsViewModel(
    private val settingsDataStore: SettingsDataStore,
    private val backupManager: BackupManager,
    private val appUpdateManager: AppUpdateManager
) : ViewModel() {

    private val backupOperationState = MutableStateFlow(BackupOperationState())
    private val updateCheckState = MutableStateFlow(UpdateUiState())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsDataStore.settings,
        backupOperationState,
        updateCheckState
    ) { appSettings, opState, updState ->
        SettingsUiState(
            settings = appSettings,
            isBackupBusy = opState.isBusy,
            statusMessage = opState.message,
            statusIsError = opState.isError,
            isCheckingUpdate = updState.isChecking,
            updateMessage = updState.message,
            updateMessageIsError = updState.isError,
            availableUpdate = updState.availableUpdate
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

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setAutoUpdateCheckEnabled(enabled)
        }
    }

    fun checkForUpdatesManually() {
        if (updateCheckState.value.isChecking) return
        viewModelScope.launch {
            updateCheckState.value = UpdateUiState(isChecking = true)
            when (val result = appUpdateManager.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    updateCheckState.value = UpdateUiState(
                        isChecking = false,
                        availableUpdate = result.release
                    )
                }

                UpdateCheckResult.UpToDate -> {
                    updateCheckState.value = UpdateUiState(
                        isChecking = false,
                        message = "Du nutzt bereits die aktuellste Version.",
                        isError = false
                    )
                }

                is UpdateCheckResult.Error -> {
                    updateCheckState.value = UpdateUiState(
                        isChecking = false,
                        message = "Update-Prüfung fehlgeschlagen: ${result.message}",
                        isError = true
                    )
                }
            }
        }
    }

    fun clearAvailableUpdate() {
        updateCheckState.update { it.copy(availableUpdate = null) }
    }

    fun dismissUpdateTag(tagName: String) {
        viewModelScope.launch {
            settingsDataStore.setDismissedUpdateTag(tagName)
        }
        clearAvailableUpdate()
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

    private data class UpdateUiState(
        val isChecking: Boolean = false,
        val message: String? = null,
        val isError: Boolean = false,
        val availableUpdate: AppReleaseInfo? = null
    )
}
