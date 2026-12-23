package com.amtel.autorecharge.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.data.local.model.TransactionStatusCounts
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionHistoryFilter
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.BundleRepository
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.sync.CustomerSyncRefreshPolicy
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import com.amtel.autorecharge.service.UssdQueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val customerRepository: CustomerRepository,
    private val bundleRepository: BundleRepository,
    private val executeRecharge: ExecuteRechargeUseCase,
    private val ussdQueueManager: UssdQueueManager,
    private val customerSyncRepository: CustomerSyncRepository
) : ViewModel() {

    private val _state = MutableStateFlow(TransactionsState())
    val state: StateFlow<TransactionsState> = _state
    val syncState: StateFlow<CustomerSyncUiState> = customerSyncRepository.state

    private val filter = MutableStateFlow(TransactionHistoryFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val dateRange = MutableStateFlow(TransactionDateRange.ALL)
    private val selectedTransactionId = MutableStateFlow<Long?>(null)

    val history: Flow<PagingData<TransactionListItem>> = combine(
        filter,
        searchQuery.debounce(250).distinctUntilChanged(),
        dateRange
    ) { statusFilter, query, range ->
        HistoryQuery(statusFilter, query.trim(), range)
    }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            Pager(
                PagingConfig(pageSize = 30, prefetchDistance = 10, enablePlaceholders = false)
            ) {
                transactionRepository.searchHistory(
                    search = query.search,
                    filter = query.filter,
                    fromTimestamp = query.range.fromTimestamp(),
                    toTimestamp = Long.MAX_VALUE
                )
            }.flow
        }
        .cachedIn(viewModelScope)

    init {
        bundleRepository.getAll()
            .onEach { bundles ->
                _state.value = _state.value.copy(bundles = bundles.filter { it.isEnabled })
            }
            .launchIn(viewModelScope)

        transactionRepository.observeStatusCounts()
            .onEach { counts -> _state.value = _state.value.copy(counts = counts) }
            .launchIn(viewModelScope)

        transactionRepository.observeTodayStats(startOfDay())
            .onEach { stats ->
                _state.value = _state.value.copy(
                    todayCount = stats.todayRecharges,
                    todayTotal = stats.todayTotal
                )
            }
            .launchIn(viewModelScope)

        selectedTransactionId
            .flatMapLatest { id ->
                if (id == null) flowOf(null) else transactionRepository.observeById(id)
            }
            .onEach { entity -> _state.value = _state.value.copy(selectedTransaction = entity) }
            .launchIn(viewModelScope)
    }

    fun setFilter(next: TransactionFilter) {
        _state.value = _state.value.copy(filter = next)
        filter.value = next.toDomain()
    }

    fun setSearchQuery(query: String) {
        _state.value = _state.value.copy(searchQuery = query)
        searchQuery.value = query
    }

    fun setDateRange(range: TransactionDateRange) {
        _state.value = _state.value.copy(dateRange = range)
        dateRange.value = range
    }

    fun clearFilters() {
        searchQuery.value = ""
        filter.value = TransactionHistoryFilter.ALL
        dateRange.value = TransactionDateRange.ALL
        _state.value = _state.value.copy(
            searchQuery = "",
            filter = TransactionFilter.ALL,
            dateRange = TransactionDateRange.ALL
        )
    }

    fun selectTransaction(id: Long) {
        selectedTransactionId.value = id
    }

    fun clearSelection() {
        selectedTransactionId.value = null
        _state.value = _state.value.copy(selectedTransaction = null)
    }

    fun syncNow() {
        viewModelScope.launch { customerSyncRepository.syncNow() }
    }

    /** Refreshes only when the last successful sync is stale; safe to call on open and on a timer. */
    fun refreshIfStale() {
        if (!CustomerSyncRefreshPolicy.shouldRefresh(syncState.value, System.currentTimeMillis())) return
        syncNow()
    }

    /** Retry and "Approve & Send" both re-queue the same stored transaction. */
    fun retry(transactionId: Long) {
        viewModelScope.launch {
            if (!transactionRepository.claimForRetry(transactionId)) return@launch
            val transaction = transactionRepository.getById(transactionId) ?: return@launch
            ussdQueueManager.enqueue(
                RechargeRequest(
                    transactionId = transactionId,
                    customerName = transaction.customerName,
                    payingNumber = transaction.payingNumber,
                    rechargeNumber = transaction.rechargeNumber,
                    amount = transaction.amount,
                    plan = transaction.plan,
                    ussdCode = transaction.ussdCode
                )
            )
        }
    }

    fun dismiss(transactionId: Long) {
        viewModelScope.launch {
            transactionRepository.updateStatus(transactionId, TransactionStatus.DISMISSED)
            clearSelection()
        }
    }

    fun sendManualBundle(tx: TransactionListItem, plan: PlanType, amount: Double) {
        viewModelScope.launch {
            val customer = tx.customerId?.let { customerRepository.getById(it) }
                ?: CustomerEntity(
                    name = tx.customerName,
                    payingNumber = tx.payingNumber,
                    rechargeNumber = tx.rechargeNumber,
                    plan = plan
                )
            executeRecharge(customer.copy(plan = plan), amount, customerId = tx.customerId)
        }
    }

    private fun startOfDay(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private data class HistoryQuery(
        val filter: TransactionHistoryFilter,
        val search: String,
        val range: TransactionDateRange
    )

    data class TransactionsState(
        val bundles: List<BundleEntity> = emptyList(),
        val filter: TransactionFilter = TransactionFilter.ALL,
        val searchQuery: String = "",
        val dateRange: TransactionDateRange = TransactionDateRange.ALL,
        val counts: TransactionStatusCounts = TransactionStatusCounts(),
        val todayCount: Int = 0,
        val todayTotal: Double = 0.0,
        val selectedTransaction: TransactionEntity? = null
    )

    enum class TransactionFilter(val label: String) {
        ALL("All"),
        CONFIRMED("Confirmed"),
        PENDING("Pending"),
        FAILED("Failed");

        fun toDomain(): TransactionHistoryFilter = when (this) {
            ALL -> TransactionHistoryFilter.ALL
            CONFIRMED -> TransactionHistoryFilter.CONFIRMED
            PENDING -> TransactionHistoryFilter.PENDING
            FAILED -> TransactionHistoryFilter.FAILED
        }
    }

    enum class TransactionDateRange(val label: String, val days: Int?) {
        ALL("All time", null),
        TODAY("Today", 0),
        WEEK("7 days", 7),
        MONTH("30 days", 30);

        fun fromTimestamp(): Long = when (this) {
            ALL -> 0L
            TODAY -> Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            WEEK, MONTH -> System.currentTimeMillis() -
                (days ?: 0) * 24L * 60L * 60L * 1000L
        }
    }
}
