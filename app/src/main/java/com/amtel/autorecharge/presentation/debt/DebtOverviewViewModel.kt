package com.amtel.autorecharge.presentation.debt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

@HiltViewModel
class DebtOverviewViewModel @Inject constructor(
    customerRepository: CustomerRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DebtOverviewState())
    val state: StateFlow<DebtOverviewState> = _state
    private val query = MutableStateFlow("")

    init {
        combine(customerRepository.getAll(), query) { customers, search ->
            val allDebtors = customers
                .filter { it.debtAmount > 0.0 }
                .sortedByDescending { it.debtAmount }
            val trimmed = search.trim()
            val visible = if (trimmed.isEmpty()) {
                allDebtors
            } else {
                allDebtors.filter { customer ->
                    customer.name.contains(trimmed, ignoreCase = true) ||
                        customer.payingNumber.contains(trimmed) ||
                        customer.rechargeNumber.contains(trimmed)
                }
            }
            val total = allDebtors.sumOf { it.debtAmount }
            val count = allDebtors.size
            DebtOverviewState(
                debtors = visible,
                totalDebt = total,
                debtorCount = count,
                averageDebt = if (count > 0) total / count else 0.0,
                topDebtor = allDebtors.firstOrNull(),
                query = search,
                isLoading = false
            )
        }
            .onEach { _state.value = it }
            .launchIn(viewModelScope)
    }

    fun setQuery(value: String) {
        query.value = value
    }

    data class DebtOverviewState(
        val debtors: List<CustomerEntity> = emptyList(),
        val totalDebt: Double = 0.0,
        val debtorCount: Int = 0,
        val averageDebt: Double = 0.0,
        val topDebtor: CustomerEntity? = null,
        val query: String = "",
        val isLoading: Boolean = true
    )
}
