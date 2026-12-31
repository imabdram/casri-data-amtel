package com.amtel.autorecharge.presentation.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.repository.BundleRepository
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.domain.repository.DebtRepository
import com.amtel.autorecharge.domain.sync.CustomerSyncRefreshPolicy
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import com.amtel.autorecharge.domain.ussd.CustomerNumberRules
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CustomersViewModel @Inject constructor(
    private val customerRepository: CustomerRepository,
    private val ignoredNumberRepository: IgnoredNumberRepository,
    private val bundleRepository: BundleRepository,
    private val executeRecharge: ExecuteRechargeUseCase,
    private val transactionRepository: TransactionRepository,
    private val customerSyncRepository: CustomerSyncRepository,
    private val debtRepository: DebtRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CustomersState())
    val state: StateFlow<CustomersState> = _state
    val syncState: StateFlow<CustomerSyncUiState> = customerSyncRepository.state
    private val _saveError = MutableStateFlow<String?>(null)
    val saveError: StateFlow<String?> = _saveError
    private val _pendingRecharge = MutableStateFlow<PendingManualRecharge?>(null)
    /** A recharge the user selected but has not confirmed yet. Never queued until confirmed. */
    val pendingRecharge: StateFlow<PendingManualRecharge?> = _pendingRecharge
    private val _customerHistory = MutableStateFlow<List<TransactionEntity>>(emptyList())
    /** Recent transactions for the customer whose details are open. */
    val customerHistory: StateFlow<List<TransactionEntity>> = _customerHistory
    private val debtCustomerId = MutableStateFlow<Long?>(null)
    private val _debtEvents = MutableStateFlow<List<DebtEventEntity>>(emptyList())
    /** Debt audit trail for the customer whose debt sheet is open. */
    val debtEvents: StateFlow<List<DebtEventEntity>> = _debtEvents
    private val searchQuery = MutableStateFlow("")
    private val planFilter = MutableStateFlow<PlanType?>(null)
    private val statusFilter = MutableStateFlow<CustomerStatusFilter?>(null)
    private val sortOrder = MutableStateFlow(CustomerSort.NAME)
    /** Serializes deletes and undos so an immediate Undo cannot race a pending bulk delete. */
    private val deleteMutex = Mutex()

    init {
        val searchedCustomers = combine(
            searchQuery.debounce(250).distinctUntilChanged(),
            planFilter,
            statusFilter
        ) { query, plan, status -> Triple(query, plan, status) }
            .flatMapLatest { (query, plan, status) ->
                customerRepository.search(effectiveSearchQuery(query)).map { customers ->
                    filterCustomers(customers, plan, status)
                }
            }

        combine(
            searchedCustomers,
            ignoredNumberRepository.getAll(),
            bundleRepository.getAll(),
            customerRepository.observeRechargeSummaries(),
            sortOrder
        ) { customers, ignored, bundles, summaries, sort ->
            val summaryByCustomer = summaries.associateBy { it.customerId }
            _state.value = _state.value.copy(
                customers = sortCustomers(customers, summaryByCustomer, sort),
                ignoredNumbers = ignored,
                bundles = bundles.filter { it.isEnabled },
                summaries = summaryByCustomer,
                searchQuery = searchQuery.value,
                sort = sort,
                isLoading = false
            )
        }.launchIn(viewModelScope)

        customerRepository.observeCount()
            .onEach { count -> _state.value = _state.value.copy(customerCount = count) }
            .launchIn(viewModelScope)

        debtCustomerId
            .flatMapLatest { id ->
                if (id == null) kotlinx.coroutines.flow.flowOf(emptyList())
                else debtRepository.observeEvents(id)
            }
            .onEach { events -> _debtEvents.value = events }
            .launchIn(viewModelScope)
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
        _state.value = _state.value.copy(searchQuery = query)
    }

    fun clearSearch() {
        setSearchQuery("")
    }

    fun setPlanFilter(plan: PlanType?) {
        planFilter.value = plan
        _state.value = _state.value.copy(planFilter = plan)
    }

    fun setStatusFilter(status: CustomerStatusFilter?) {
        statusFilter.value = status
        _state.value = _state.value.copy(statusFilter = status)
    }

    fun setSort(sort: CustomerSort) {
        sortOrder.value = sort
        _state.value = _state.value.copy(sort = sort)
    }

    fun setTab(index: Int) {
        _state.value = _state.value.copy(selectedTab = index)
    }

    fun syncNow() {
        viewModelScope.launch { customerSyncRepository.syncNow() }
    }

    /** Refreshes only when the last successful sync is stale; safe to call on open and on a timer. */
    fun refreshIfStale() {
        if (!CustomerSyncRefreshPolicy.shouldRefresh(syncState.value, System.currentTimeMillis())) return
        syncNow()
    }

    fun saveCustomer(customer: CustomerEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val formatError = customerNumberError(customer)
            if (formatError != null) {
                _saveError.value = formatError
                return@launch
            }
            val normalized = normalizeCustomerNumbers(customer)
            val error = duplicatePaymentError(normalized)
            if (error != null) {
                _saveError.value = error
                return@launch
            }
            _saveError.value = null
            persistWithDebt(normalized, customer.debtAmount)
            onSaved()
        }
    }

    fun saveCustomerAndSend(
        customer: CustomerEntity,
        amount: Double,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val formatError = customerNumberError(customer)
            if (formatError != null) {
                _saveError.value = formatError
                return@launch
            }
            val normalized = normalizeCustomerNumbers(customer)
            val error = duplicatePaymentError(normalized)
            if (error != null) {
                _saveError.value = error
                return@launch
            }
            _saveError.value = null
            val id = persistWithDebt(normalized, customer.debtAmount)
            executeRecharge(normalized.copy(id = id, debtAmount = customer.debtAmount), amount)
            onSaved()
        }
    }

    /**
     * Saves the customer without changing debt first, then writes a debt change through the
     * debt repository so the form edit gets an audit event and queues the sync update.
     */
    private suspend fun persistWithDebt(customer: CustomerEntity, targetDebt: Double): Long {
        val existing = customer.id.takeIf { it != 0L }?.let { customerRepository.getById(it) }
        val baseDebt = existing?.debtAmount ?: 0.0
        val id = customerRepository.save(customer.copy(debtAmount = baseDebt))
        val safeTarget = if (targetDebt.isFinite() && targetDebt >= 0.0) targetDebt else baseDebt
        if (kotlin.math.abs(safeTarget - baseDebt) > 0.0001) {
            debtRepository.setDebt(
                customerId = id,
                newDebtAmount = safeTarget,
                note = if (existing == null) "Opening balance" else "Updated in customer form"
            )
        }
        return id
    }

    fun clearSaveError() {
        _saveError.value = null
    }

    suspend fun isPaymentNumberDuplicate(number: String, customerId: Long): Boolean {
        if (CustomerNumberRules.paymentNumberError(number) != null) return false
        return customerRepository.findByAnyNumberExcept(number, customerId) != null
    }

    suspend fun isAmtelNumberDuplicate(number: String, customerId: Long): Boolean {
        if (CustomerNumberRules.rechargeNumberError(number) != null) return false
        return customerRepository.findByAnyNumberExcept(number, customerId) != null
    }

    private fun customerNumberError(customer: CustomerEntity): String? =
        CustomerNumberRules.paymentNumberError(customer.payingNumber)
            ?: customer.payingNumber2
                ?.takeIf { it.isNotBlank() }
                ?.let(CustomerNumberRules::paymentNumberError)
            ?: CustomerNumberRules.rechargeNumberError(customer.rechargeNumber)

    private suspend fun duplicatePaymentError(customer: CustomerEntity): String? {
        val numbers = listOfNotNull(
            "Payment number" to customer.payingNumber,
            customer.payingNumber2?.let { "Additional payment number" to it },
            "Amtel recharge number" to customer.rechargeNumber
        )
        val duplicates = numbers.groupBy { it.second }.filterValues { it.size > 1 }.values.firstOrNull()
        if (duplicates != null) {
            val samePrimaryPaymentAndAmtel = customer.payingNumber == customer.rechargeNumber &&
                customer.payingNumber.startsWith("71")
            val onlyAllowedPair = samePrimaryPaymentAndAmtel &&
                duplicates.size == 2 &&
                duplicates.any { it.first == "Payment number" } &&
                duplicates.any { it.first == "Amtel recharge number" }
            if (!onlyAllowedPair) {
                return "${duplicates.joinToString(" and ") { it.first }} must be different."
            }
        }
        for ((label, number) in numbers) {
            if (customerRepository.findByAnyNumberExcept(number, customer.id) != null) {
                return "$label overlaps another customer's payment or Amtel number."
            }
        }
        return null
    }

    private fun normalizeCustomerNumbers(customer: CustomerEntity): CustomerEntity = customer.copy(
        payingNumber = PhoneNormalizer.normalize(customer.payingNumber),
        payingNumber2 = customer.payingNumber2
            ?.takeIf { it.isNotBlank() }
            ?.let(PhoneNormalizer::normalize)
            ?.takeIf { it.isNotBlank() },
        rechargeNumber = PhoneNormalizer.normalize(customer.rechargeNumber)
    )

    fun toggleEnabled(customer: CustomerEntity) {
        viewModelScope.launch {
            customerRepository.update(customer.copy(isEnabled = !customer.isEnabled))
        }
    }

    fun setEnabled(customers: List<CustomerEntity>, enabled: Boolean) {
        if (customers.isEmpty()) return
        viewModelScope.launch {
            customers
                .filter { it.isEnabled != enabled }
                .forEach { customerRepository.update(it.copy(isEnabled = enabled)) }
        }
    }

    /** Undo for bulk pause/activate: restores each customer's previous enabled flag on the current row. */
    fun restoreEnabled(previous: List<Pair<Long, Boolean>>) {
        if (previous.isEmpty()) return
        viewModelScope.launch {
            previous.forEach { (id, wasEnabled) ->
                customerRepository.getById(id)?.let { current ->
                    if (current.isEnabled != wasEnabled) {
                        customerRepository.update(current.copy(isEnabled = wasEnabled))
                    }
                }
            }
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        deleteCustomers(listOf(customer))
    }

    fun deleteCustomers(customers: List<CustomerEntity>) {
        if (customers.isEmpty()) return
        viewModelScope.launch {
            deleteMutex.withLock {
                customers.forEach { customerRepository.delete(it) }
            }
        }
    }

    /** Undo for delete: re-saves the customers, which clears the tombstones with newer versions. */
    fun restoreCustomer(customer: CustomerEntity) {
        restoreCustomers(listOf(customer))
    }

    fun restoreCustomers(customers: List<CustomerEntity>) {
        if (customers.isEmpty()) return
        viewModelScope.launch {
            deleteMutex.withLock {
                customers.forEach { customerRepository.save(it.copy(deletedAt = null)) }
            }
        }
    }

    fun loadCustomerHistory(customerId: Long) {
        viewModelScope.launch {
            _customerHistory.value = transactionRepository.getRecentByCustomer(customerId, HISTORY_LIMIT)
        }
    }

    fun clearCustomerHistory() {
        _customerHistory.value = emptyList()
    }

    fun openDebt(customerId: Long) {
        debtCustomerId.value = customerId
    }

    fun closeDebt() {
        debtCustomerId.value = null
        _debtEvents.value = emptyList()
    }

    fun setDebt(customerId: Long, newDebtAmount: Double, note: String?) {
        if (!newDebtAmount.isFinite() || newDebtAmount < 0.0) return
        viewModelScope.launch {
            debtRepository.setDebt(customerId, newDebtAmount, note?.trim()?.takeIf { it.isNotEmpty() })
        }
    }

    fun addDebt(customerId: Long, amount: Double, note: String?) {
        if (!amount.isFinite() || amount <= 0.0) return
        viewModelScope.launch {
            debtRepository.addDebt(customerId, amount, note?.trim()?.takeIf { it.isNotEmpty() })
        }
    }

    fun recordDebtPayment(customerId: Long, amount: Double, note: String?) {
        if (!amount.isFinite() || amount <= 0.0) return
        viewModelScope.launch {
            debtRepository.recordPayment(customerId, amount, note?.trim()?.takeIf { it.isNotEmpty() })
        }
    }

    fun reverseDebtEvent(eventId: Long) {
        viewModelScope.launch {
            debtRepository.reverseEvent(eventId)
        }
    }

    fun manualRecharge(customer: CustomerEntity, amount: Double) {
        viewModelScope.launch {
            executeRecharge(customer, amount)
        }
    }

    /** Stages a manual recharge for final confirmation; does not queue anything yet. */
    fun requestManualRecharge(customer: CustomerEntity, amount: Double) {
        _pendingRecharge.value = PendingManualRecharge(
            customer = customer,
            plan = customer.plan,
            amount = amount
        )
    }

    /** Queues the staged recharge exactly once, then clears it. */
    fun confirmManualRecharge() {
        val pending = _pendingRecharge.value ?: return
        _pendingRecharge.value = null
        manualRecharge(pending.customer, pending.amount)
    }

    /** Dismisses the staged recharge without queueing anything. */
    fun cancelManualRecharge() {
        _pendingRecharge.value = null
    }

    fun unignore(entity: IgnoredNumberEntity) {
        viewModelScope.launch {
            ignoredNumberRepository.delete(entity)
        }
    }

    data class PendingManualRecharge(
        val customer: CustomerEntity,
        val plan: PlanType,
        val amount: Double
    )

    data class CustomersState(
        val customers: List<CustomerEntity> = emptyList(),
        val summaries: Map<Long, CustomerRechargeSummary> = emptyMap(),
        val ignoredNumbers: List<IgnoredNumberEntity> = emptyList(),
        val bundles: List<BundleEntity> = emptyList(),
        val searchQuery: String = "",
        val planFilter: PlanType? = null,
        val statusFilter: CustomerStatusFilter? = null,
        val sort: CustomerSort = CustomerSort.NAME,
        val selectedTab: Int = 0,
        val customerCount: Int = 0,
        val isLoading: Boolean = true
    )

    private companion object {
        const val HISTORY_LIMIT = 10
    }
}

/** Customers list ordering. */
enum class CustomerSort(val label: String) {
    NAME("Name A–Z"),
    RECENTLY_ADDED("Recently added"),
    MOST_RECHARGED("Most recharged"),
    LEAST_RECHARGED("Least recharged")
}

/** Receiving-payments switch state used to filter the list. */
enum class CustomerStatusFilter { ACTIVE, PAUSED }

internal fun filterCustomers(
    customers: List<CustomerEntity>,
    plan: PlanType?,
    status: CustomerStatusFilter?
): List<CustomerEntity> = customers.filter { customer ->
    (plan == null || customer.plan == plan) &&
        (status == null || customer.isEnabled == (status == CustomerStatusFilter.ACTIVE))
}

/** Saved numbers drop the leading 0 and country code, so a typed number is matched the same way. */
internal fun effectiveSearchQuery(query: String): String {
    val trimmed = query.trim()
    if (trimmed.any { it.isLetter() }) return trimmed
    return PhoneNormalizer.normalize(trimmed).ifEmpty { trimmed }
}

internal fun sortCustomers(
    customers: List<CustomerEntity>,
    summaries: Map<Long, CustomerRechargeSummary>,
    sort: CustomerSort
): List<CustomerEntity> = when (sort) {
    CustomerSort.NAME -> customers.sortedBy { it.name.lowercase() }
    CustomerSort.RECENTLY_ADDED -> customers.sortedByDescending { it.createdAt }
    CustomerSort.MOST_RECHARGED -> customers.sortedByDescending { summaries[it.id]?.confirmedTotal ?: 0.0 }
    CustomerSort.LEAST_RECHARGED -> customers.sortedBy { summaries[it.id]?.confirmedTotal ?: 0.0 }
}
