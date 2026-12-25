package com.espressoprofessor.app.ui.screens.shotlog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.espressoprofessor.app.data.local.entity.BasketType
import com.espressoprofessor.app.data.local.entity.Bean
import com.espressoprofessor.app.data.local.entity.Shot
import com.espressoprofessor.app.data.repository.EspressoRepository
import com.espressoprofessor.app.domain.engine.DialInRuleEngine
import com.espressoprofessor.app.domain.model.SavedShotFeedback
import com.espressoprofessor.app.domain.model.ShotBaseline
import com.espressoprofessor.app.domain.model.calculateBrewRatio
import com.espressoprofessor.app.domain.model.calculateDaysOffRoast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ShotLogUiState(
    val bean: Bean? = null,
    val baseline: ShotBaseline? = null,
    val basketType: BasketType = BasketType.DOUBLE,
    val innerBurr: Int = 6,
    val grindSize: Int = 14,
    val temperature: Int = 0,
    val doseGrams: Double = 18.0,
    val grindTimeSeconds: Double? = null,
    val yieldGrams: Double = 36.0,
    val brewTimeSeconds: Int = 28,
    val tasteScore: Int = 0,
    val notes: String = "",
    val isLoaded: Boolean = false,
    val isSaving: Boolean = false,
    val savedFeedback: SavedShotFeedback? = null,
    val isSavedAsGodShot: Boolean = false
) {
    val brewRatio: Double
        get() = calculateBrewRatio(doseGrams, yieldGrams)

    val daysOffRoast: Int?
        get() = calculateDaysOffRoast(bean?.roastDate)
}

class ShotLogViewModel(
    private val beanId: Long,
    private val repository: EspressoRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShotLogUiState())
    val uiState: StateFlow<ShotLogUiState> = _uiState.asStateFlow()

    init {
        loadBaseline()
    }

    private fun loadBaseline() {
        viewModelScope.launch {
            val bean = repository.getBean(beanId)
            val baseline = repository.getShotBaseline(beanId)
            _uiState.value = ShotLogUiState(
                bean = bean,
                baseline = baseline,
                basketType = baseline.basketType,
                innerBurr = baseline.innerBurr,
                grindSize = baseline.grindSize,
                temperature = baseline.temperature,
                doseGrams = roundOneDecimal(baseline.doseGrams),
                grindTimeSeconds = baseline.grindTimeSeconds?.let(::roundOneDecimal),
                yieldGrams = roundOneDecimal(baseline.yieldGrams),
                brewTimeSeconds = baseline.brewTimeSeconds,
                tasteScore = 0,
                notes = "",
                isLoaded = true
            )
        }
    }

    fun setBasketType(basketType: BasketType) {
        _uiState.update { it.copy(basketType = basketType) }
    }

    fun adjustInnerBurr(delta: Int) {
        _uiState.update { state ->
            state.copy(
                innerBurr = (state.innerBurr + delta).coerceIn(
                    DialInRuleEngine.MIN_INNER_BURR,
                    DialInRuleEngine.MAX_INNER_BURR
                )
            )
        }
    }

    fun adjustGrindSize(delta: Int) {
        _uiState.update { state ->
            state.copy(
                grindSize = (state.grindSize + delta).coerceIn(
                    DialInRuleEngine.MIN_GRIND_SIZE,
                    DialInRuleEngine.MAX_GRIND_SIZE
                )
            )
        }
    }

    fun setTemperature(temp: Int) {
        _uiState.update { state ->
            state.copy(
                temperature = temp.coerceIn(
                    DialInRuleEngine.MIN_TEMPERATURE,
                    DialInRuleEngine.MAX_TEMPERATURE
                )
            )
        }
    }

    fun adjustDose(deltaGrams: Double) {
        _uiState.update { state ->
            val next = roundOneDecimal((state.doseGrams + deltaGrams).coerceIn(7.0, 28.0))
            state.copy(doseGrams = next)
        }
    }

    fun setGrindTimeEnabled(enabled: Boolean) {
        _uiState.update { state ->
            if (enabled) {
                state.copy(
                    grindTimeSeconds = state.grindTimeSeconds ?: defaultGrindTimeFor(state.basketType)
                )
            } else {
                state.copy(grindTimeSeconds = null)
            }
        }
    }

    fun setGrindTimeSeconds(seconds: Double) {
        _uiState.update { state ->
            val next = roundOneDecimal(
                seconds.coerceIn(Shot.MIN_GRIND_TIME_SECONDS, Shot.MAX_GRIND_TIME_SECONDS)
            )
            state.copy(grindTimeSeconds = next)
        }
    }

    fun adjustGrindTime(deltaSeconds: Double) {
        _uiState.update { state ->
            val base = state.grindTimeSeconds ?: defaultGrindTimeFor(state.basketType)
            val next = roundOneDecimal(
                (base + deltaSeconds).coerceIn(
                    Shot.MIN_GRIND_TIME_SECONDS,
                    Shot.MAX_GRIND_TIME_SECONDS
                )
            )
            state.copy(grindTimeSeconds = next)
        }
    }

    fun adjustYield(deltaGrams: Double) {
        _uiState.update { state ->
            val next = roundOneDecimal((state.yieldGrams + deltaGrams).coerceIn(10.0, 90.0))
            state.copy(yieldGrams = next)
        }
    }

    fun adjustBrewTime(deltaSeconds: Int) {
        _uiState.update { state ->
            state.copy(brewTimeSeconds = (state.brewTimeSeconds + deltaSeconds).coerceIn(5, 90))
        }
    }

    fun setTasteScore(score: Int) {
        _uiState.update { it.copy(tasteScore = score.coerceIn(-5, 5)) }
    }

    fun setNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun saveShot() {
        val current = _uiState.value
        if (current.isSaving || !current.isLoaded) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val feedback = repository.logShot(
                beanId = beanId,
                basketType = current.basketType,
                innerBurr = current.innerBurr,
                grindSize = current.grindSize,
                temperature = current.temperature,
                doseGrams = current.doseGrams,
                grindTimeSeconds = current.grindTimeSeconds,
                yieldGrams = current.yieldGrams,
                brewTimeSeconds = current.brewTimeSeconds,
                tasteScore = current.tasteScore,
                notes = current.notes
            )
            _uiState.update {
                it.copy(
                    isSaving = false,
                    savedFeedback = feedback,
                    isSavedAsGodShot = false
                )
            }
        }
    }

    fun markSavedShotAsGodShot() {
        val shot = _uiState.value.savedFeedback?.shot ?: return
        viewModelScope.launch {
            repository.setGodShot(beanId = beanId, shotId = shot.id)
            _uiState.update { it.copy(isSavedAsGodShot = true) }
        }
    }

    fun prepareNextShotAfterSave() {
        _uiState.update { it.copy(savedFeedback = null, isSavedAsGodShot = false) }
        loadBaseline()
    }

    private fun defaultGrindTimeFor(basketType: BasketType): Double = when (basketType) {
        BasketType.SINGLE -> Shot.DEFAULT_SINGLE_GRIND_TIME_SECONDS
        BasketType.DOUBLE -> Shot.DEFAULT_DOUBLE_GRIND_TIME_SECONDS
    }

    private fun roundOneDecimal(value: Double): Double =
        (value * 10.0).roundToInt() / 10.0
}
