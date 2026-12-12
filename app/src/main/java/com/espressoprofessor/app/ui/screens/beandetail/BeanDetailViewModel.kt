package com.espressoprofessor.app.ui.screens.beandetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.espressoprofessor.app.data.local.entity.Bean
import com.espressoprofessor.app.data.local.entity.Shot
import com.espressoprofessor.app.data.repository.EspressoRepository
import com.espressoprofessor.app.domain.engine.FreshnessStatus
import com.espressoprofessor.app.domain.model.BeanWithSummary
import com.espressoprofessor.app.domain.model.calculateDaysOffRoast
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BeanDetailUiState(
    val bean: Bean? = null,
    val shots: List<Shot> = emptyList(),
    val godShot: Shot? = null,
    val daysOffRoast: Int? = null,
    val freshnessStatus: FreshnessStatus = FreshnessStatus.UNKNOWN,
    val freshnessHint: String? = null,
    val isLoaded: Boolean = false
) {
    fun toSummary(): BeanWithSummary? {
        val currentBean = bean ?: return null
        return BeanWithSummary(
            bean = currentBean,
            latestShot = shots.firstOrNull(),
            godShot = godShot,
            shotCount = shots.size,
            isReactivatedPendingShot = false,
            daysOffRoast = daysOffRoast,
            freshnessStatus = freshnessStatus,
            freshnessHint = freshnessHint
        )
    }
}

class BeanDetailViewModel(
    private val beanId: Long,
    private val repository: EspressoRepository
) : ViewModel() {

    val uiState: StateFlow<BeanDetailUiState> = combine(
        repository.observeBean(beanId),
        repository.observeShotsForBean(beanId)
    ) { bean, shots ->
        val godShot = bean?.godShotId?.let { gid -> shots.firstOrNull { it.id == gid } }
            ?: shots.firstOrNull { it.isGodShot }
        val daysOffRoast = calculateDaysOffRoast(bean?.roastDate, LocalDate.now())
        val (freshStatus, freshHint) = when {
            daysOffRoast == null -> FreshnessStatus.UNKNOWN to null
            daysOffRoast < 7 -> FreshnessStatus.TOO_FRESH to
                "Sehr frisch (< 7 Tage) – viel CO₂, Bezug kann unruhig laufen."
            daysOffRoast > 90 -> FreshnessStatus.OLD to
                "Ältere Röstung – ggf. etwas feiner mahlen oder Dosis leicht erhöhen."
            else -> FreshnessStatus.OPTIMAL to null
        }
        BeanDetailUiState(
            bean = bean,
            shots = shots,
            godShot = godShot,
            daysOffRoast = daysOffRoast,
            freshnessStatus = freshStatus,
            freshnessHint = freshHint,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BeanDetailUiState()
    )

    fun setGodShot(shotId: Long) {
        viewModelScope.launch {
            repository.setGodShot(beanId = beanId, shotId = shotId)
        }
    }

    fun deleteShot(shot: Shot) {
        viewModelScope.launch {
            repository.deleteShot(shot)
        }
    }

    fun archiveBean() {
        viewModelScope.launch {
            repository.archiveBean(beanId)
        }
    }

    fun reactivateBean(newRoastDate: LocalDate?) {
        viewModelScope.launch {
            repository.reactivateBean(beanId, newRoastDate)
        }
    }

    fun deleteBean(onDeleted: () -> Unit) {
        val bean = uiState.value.bean ?: return
        viewModelScope.launch {
            repository.deleteBean(bean)
            onDeleted()
        }
    }
}
