package com.espressoprofessor.app.ui.screens.vault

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
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class VaultFilter(val labelDe: String) {
    ALL("Alle"),
    ACTIVE_HOPPER("Im Hopper"),
    ARCHIVED("Archiv")
}

data class VaultUiState(
    val beans: List<BeanWithSummary> = emptyList(),
    val filter: VaultFilter = VaultFilter.ALL,
    val searchQuery: String = "",
    val totalCount: Int = 0
)

class VaultViewModel(
    private val repository: EspressoRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(VaultFilter.ALL)
    private val queryFlow = MutableStateFlow("")

    val uiState: StateFlow<VaultUiState> = combine(
        repository.allBeansWithSummary,
        filterFlow,
        queryFlow
    ) { allBeans, filter, query ->
        val trimmedQuery = query.trim()
        val filtered = allBeans
            .filter { summary ->
                when (filter) {
                    VaultFilter.ALL -> true
                    VaultFilter.ACTIVE_HOPPER -> summary.bean.status == BeanStatus.ACTIVE_HOPPER
                    VaultFilter.ARCHIVED -> summary.bean.status == BeanStatus.ARCHIVED
                }
            }
            .filter { summary ->
                if (trimmedQuery.isEmpty()) {
                    true
                } else {
                    summary.bean.roaster.contains(trimmedQuery, ignoreCase = true) ||
                        summary.bean.name.contains(trimmedQuery, ignoreCase = true) ||
                        (summary.bean.tastingNotes?.contains(trimmedQuery, ignoreCase = true) == true)
                }
            }

        VaultUiState(
            beans = filtered,
            filter = filter,
            searchQuery = query,
            totalCount = allBeans.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VaultUiState()
    )

    fun setFilter(filter: VaultFilter) {
        filterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        queryFlow.value = query
    }

    fun reactivateBean(beanId: Long, newRoastDate: LocalDate?) {
        viewModelScope.launch {
            repository.reactivateBean(beanId, newRoastDate)
        }
    }
}
