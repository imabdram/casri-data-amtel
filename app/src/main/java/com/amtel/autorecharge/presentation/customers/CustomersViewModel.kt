package com.amtel.autorecharge.presentation.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CustomersViewModel @Inject constructor(
    private val customerRepository: CustomerRepository,
    private val ignoredNumberRepository: IgnoredNumberRepository,
    private val bundleRepository: com.amtel.autorecharge.domain.repository.BundleRepository,
    private val executeRecharge: ExecuteRechargeUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(CustomersState())
    val state: StateFlow<CustomersState> = _state

    init {
        combine(
            customerRepository.getAll(),
            ignoredNumberRepository.getAll(),
            bundleRepository.getAll(),
            _state
        ) { customers, ignored, bundles, state ->
            val filtered = if (state.searchQuery.isBlank()) {
                customers
            } else {
                customers.filter {
                    it.name.contains(state.searchQuery, ignoreCase = true)
                            || it.payingNumber.contains(state.searchQuery)
                            || it.payingNumber2?.contains(state.searchQuery) == true
                            || it.rechargeNumber.contains(state.searchQuery)
                }
            }
            _state.value = state.copy(
                customers = filtered,
                ignoredNumbers = ignored,
                bundles = bundles.filter { it.isEnabled }
            )
        }.launchIn(viewModelScope)
    }

    fun setSearchQuery(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
    }

    fun setTab(index: Int) {
        _state.value = _state.value.copy(selectedTab = index)
    }

    fun saveCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            customerRepository.save(customer)
        }
    }

    fun toggleEnabled(customer: CustomerEntity) {
        viewModelScope.launch {
            customerRepository.update(customer.copy(isEnabled = !customer.isEnabled))
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            customerRepository.delete(customer)
        }
    }

    fun manualRecharge(customer: CustomerEntity, amount: Double) {
        viewModelScope.launch {
            executeRecharge(customer, amount)
        }
    }

    fun unignore(entity: IgnoredNumberEntity) {
        viewModelScope.launch {
            ignoredNumberRepository.delete(entity)
        }
    }

    data class CustomersState(
        val customers: List<CustomerEntity> = emptyList(),
        val ignoredNumbers: List<IgnoredNumberEntity> = emptyList(),
        val bundles: List<com.amtel.autorecharge.data.local.entity.BundleEntity> = emptyList(),
        val searchQuery: String = "",
        val selectedTab: Int = 0
    )
}
