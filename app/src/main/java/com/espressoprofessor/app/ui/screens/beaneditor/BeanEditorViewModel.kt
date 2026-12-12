package com.espressoprofessor.app.ui.screens.beaneditor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.espressoprofessor.app.data.local.entity.BeanStatus
import com.espressoprofessor.app.data.local.entity.RoastLevel
import com.espressoprofessor.app.data.preferences.SettingsDataStore
import com.espressoprofessor.app.data.repository.EspressoRepository
import com.espressoprofessor.app.data.storage.ImageStorageManager
import com.espressoprofessor.app.network.GeminiLabelScanner
import com.espressoprofessor.app.network.ScanOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BeanEditorUiState(
    val beanId: Long? = null,
    val roaster: String = "",
    val name: String = "",
    val roastLevel: RoastLevel = RoastLevel.MEDIUM,
    val roastDate: LocalDate? = null,
    val tastingNotes: String = "",
    val status: BeanStatus = BeanStatus.ACTIVE_HOPPER,
    val existingImagePath: String? = null,
    val pendingImageUri: Uri? = null,
    val removeImage: Boolean = false,
    val isScanning: Boolean = false,
    val scanMessage: String? = null,
    val scanIsError: Boolean = false,
    val validationError: String? = null,
    val isSaving: Boolean = false,
    val isLoaded: Boolean = false
) {
    val hasAnyImage: Boolean
        get() = !removeImage && (pendingImageUri != null || !existingImagePath.isNullOrBlank())
}

class BeanEditorViewModel(
    private val beanId: Long?,
    private val repository: EspressoRepository,
    private val imageStorageManager: ImageStorageManager,
    private val settingsDataStore: SettingsDataStore,
    private val geminiLabelScanner: GeminiLabelScanner
) : ViewModel() {

    private val _uiState = MutableStateFlow(BeanEditorUiState(beanId = beanId))
    val uiState: StateFlow<BeanEditorUiState> = _uiState.asStateFlow()

    init {
        if (beanId != null && beanId > 0L) {
            viewModelScope.launch {
                val bean = repository.getBean(beanId)
                if (bean != null) {
                    _uiState.update {
                        it.copy(
                            beanId = bean.id,
                            roaster = bean.roaster,
                            name = bean.name,
                            roastLevel = bean.roastLevel,
                            roastDate = bean.roastDate,
                            tastingNotes = bean.tastingNotes.orEmpty(),
                            status = bean.status,
                            existingImagePath = bean.imagePath,
                            isLoaded = true
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoaded = true) }
                }
            }
        } else {
            _uiState.update { it.copy(isLoaded = true) }
        }
    }

    fun setRoaster(value: String) {
        _uiState.update { it.copy(roaster = value, validationError = null) }
    }

    fun setName(value: String) {
        _uiState.update { it.copy(name = value, validationError = null) }
    }

    fun setRoastLevel(level: RoastLevel) {
        _uiState.update { it.copy(roastLevel = level) }
    }

    fun setRoastDate(date: LocalDate?) {
        _uiState.update { it.copy(roastDate = date) }
    }

    fun setTastingNotes(notes: String) {
        _uiState.update { it.copy(tastingNotes = notes) }
    }

    fun setStatus(status: BeanStatus) {
        _uiState.update { it.copy(status = status) }
    }

    fun setSelectedImageUri(uri: Uri) {
        _uiState.update {
            it.copy(
                pendingImageUri = uri,
                removeImage = false,
                scanMessage = null,
                scanIsError = false
            )
        }
    }

    fun clearImage() {
        _uiState.update {
            it.copy(
                pendingImageUri = null,
                removeImage = true,
                scanMessage = null,
                scanIsError = false
            )
        }
    }

    fun createCameraUri(): Uri = imageStorageManager.createTempCameraUri()

    fun scanLabel() {
        val state = _uiState.value
        if (state.isScanning || !state.hasAnyImage) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(isScanning = true, scanMessage = null, scanIsError = false)
            }

            val settings = settingsDataStore.settings.first()
            if (settings.geminiApiKey.isBlank()) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanMessage = "Kein Gemini API-Key hinterlegt. Du kannst alle Felder einfach manuell ausfüllen oder einen Key in den Einstellungen ergänzen.",
                        scanIsError = false
                    )
                }
                return@launch
            }

            val imageResult = imageStorageManager.readImageBytesForScan(
                sourceUri = if (state.removeImage) null else state.pendingImageUri,
                existingRelativePath = if (state.removeImage) null else state.existingImagePath
            )

            val (bytes, mimeType) = imageResult.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanMessage = "Foto konnte für den Scan nicht geladen werden (${err.message ?: err::class.simpleName}).",
                        scanIsError = true
                    )
                }
                return@launch
            }
            when (val outcome = geminiLabelScanner.scanLabel(
                imageBytes = bytes,
                mimeType = mimeType,
                apiKey = settings.geminiApiKey,
                model = settings.geminiModel
            )) {
                is ScanOutcome.Success -> {
                    val scanned = outcome.label
                    _uiState.update { current ->
                        current.copy(
                            roaster = scanned.roaster ?: current.roaster,
                            name = scanned.name ?: current.name,
                            roastLevel = scanned.roastLevel ?: current.roastLevel,
                            roastDate = scanned.roastDate ?: current.roastDate,
                            tastingNotes = scanned.tastingNotes ?: current.tastingNotes,
                            isScanning = false,
                            scanMessage = "Etikett analysiert! Bitte Angaben prüfen und bei Bedarf anpassen.",
                            scanIsError = false,
                            validationError = null
                        )
                    }
                }

                ScanOutcome.MissingApiKey -> {
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            scanMessage = "Kein API-Key hinterlegt – manuelles Speichern funktioniert weiterhin.",
                            scanIsError = false
                        )
                    }
                }

                is ScanOutcome.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            scanMessage = "Keine Verbindung zur Gemini API (${outcome.message}). Felder einfach manuell ausfüllen.",
                            scanIsError = false
                        )
                    }
                }

                is ScanOutcome.ApiError -> {
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            scanMessage = "Gemini API-Fehler (${outcome.statusCode}): ${outcome.message}",
                            scanIsError = true
                        )
                    }
                }

                is ScanOutcome.ParseError -> {
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            scanMessage = "Etikett war schwer lesbar (${outcome.message}). Bitte Felder manuell ergänzen.",
                            scanIsError = true
                        )
                    }
                }
            }
        }
    }

    fun saveBean(onSaved: (Long) -> Unit) {
        val current = _uiState.value
        if (current.isSaving) return

        val roaster = current.roaster.trim()
        val name = current.name.trim()
        if (roaster.isEmpty() || name.isEmpty()) {
            _uiState.update {
                it.copy(validationError = "Bitte Rösterei und Sortenname angeben.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, validationError = null) }
            try {
                val finalImagePath = when {
                    current.removeImage -> null
                    current.pendingImageUri != null ->
                        imageStorageManager.saveCompressedImage(current.pendingImageUri)
                    else -> current.existingImagePath
                }

                val savedId = repository.saveBean(
                    id = current.beanId,
                    roaster = roaster,
                    name = name,
                    imagePath = finalImagePath,
                    roastLevel = current.roastLevel,
                    roastDate = current.roastDate,
                    tastingNotes = current.tastingNotes,
                    status = current.status
                )
                imageStorageManager.clearCameraTempFiles()
                onSaved(savedId)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        validationError = "Fehler beim Speichern: ${t.message ?: "Unbekannt"}"
                    )
                }
            }
        }
    }
}
