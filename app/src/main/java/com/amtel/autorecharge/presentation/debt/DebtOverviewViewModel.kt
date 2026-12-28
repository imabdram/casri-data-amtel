package com.amtel.autorecharge.presentation.debt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

@HiltViewModel
class DebtOverviewViewModel @Inject constructor(
    customerRepository: CustomerRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DebtOverviewState())
    val state: StateFlow<DebtOverviewState> = _state

    init {
        customerRepository.getAll()
            .onEach { customers ->
                val debtors = customers
                    .filter { it.debtAmount > 0.0 }
                    .sortedByDescending { it.debtAmount }
                val total = debtors.sumOf { it.debtAmount }
                val count = debtors.size
                _state.value = DebtOverviewState(
                    debtors = debtors,
                    totalDebt = total,
                    debtorCount = count,
                    averageDebt = if (count > 0) total / count else 0.0,
                    topDebtor = debtors.firstOrNull(),
                    isLoading = false
                )
            }
            .launchIn(viewModelScope)
    }

    data class DebtOverviewState(
        val debtors: List<CustomerEntity> = emptyList(),
        val totalDebt: Double = 0.0,
        val debtorCount: Int = 0,
        val averageDebt: Double = 0.0,
        val topDebtor: CustomerEntity? = null,
        val isLoading: Boolean = true
    )
}
