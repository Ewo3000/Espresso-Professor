package com.espressoprofessor.app.ui.screens.hopper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.espressoprofessor.app.data.local.entity.BeanStatus
import com.espressoprofessor.app.data.repository.EspressoRepository
import com.espressoprofessor.app.domain.model.BeanWithSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HopperUiState(
    val activeBeans: List<BeanWithSummary> = emptyList(),
    val selectedBeanId: Long? = null,
    val totalBeanCount: Int = 0,
    val isLoaded: Boolean = false
) {
    val selectedBean: BeanWithSummary?
        get() = activeBeans.firstOrNull { it.bean.id == selectedBeanId } ?: activeBeans.firstOrNull()
}

class HopperViewModel(
    private val repository: EspressoRepository
) : ViewModel() {

    private val selectedBeanIdFlow = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<HopperUiState> = combine(
        repository.allBeansWithSummary,
        selectedBeanIdFlow
    ) { allBeans, chosenId ->
        val active = allBeans.filter { it.bean.status == BeanStatus.ACTIVE_HOPPER }
        val resolvedId = chosenId?.takeIf { id -> active.any { it.bean.id == id } }
            ?: active.firstOrNull()?.bean?.id

        HopperUiState(
            activeBeans = active,
            selectedBeanId = resolvedId,
            totalBeanCount = allBeans.size,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HopperUiState()
    )

    fun selectBean(beanId: Long) {
        selectedBeanIdFlow.value = beanId
    }
}
