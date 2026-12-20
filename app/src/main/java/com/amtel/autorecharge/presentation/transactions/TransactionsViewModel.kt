package com.amtel.autorecharge.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.amtel.autorecharge.data.local.AmtelSimReadiness
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.data.local.model.TransactionStatusCounts
import com.amtel.autorecharge.data.online.OnlineAuthRepository
import com.amtel.autorecharge.data.online.OnlineDevice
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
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
    private val customerSyncRepository: CustomerSyncRepository,
    private val onlineAuthRepository: OnlineAuthRepository,
    private val settings: SettingsDataStore
) : ViewModel() {

    private val _state = MutableStateFlow(TransactionsState())
    val state: StateFlow<TransactionsState> = _state
    val syncState: StateFlow<CustomerSyncUiState> = customerSyncRepository.state
    private var statusPollJob: Job? = null

    private val filter = MutableStateFlow(TransactionHistoryFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val dateRange = MutableStateFlow(TransactionDateRange.ALL)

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
        combine(settings.amtelSubscriptionId, settings.amtelSimNotOnDevice) { id, notOnDevice ->
            AmtelSimReadiness.isReady(id, notOnDevice)
        }
            .onEach { ready ->
                _state.value = _state.value.copy(amtelSimReady = ready)
            }
            .launchIn(viewModelScope)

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
        viewModelScope.launch {
            val entity = transactionRepository.getById(id) ?: return@launch
            _state.value = _state.value.copy(selectedTransaction = entity)
        }
    }

    fun clearSelection() {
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
            val transaction = transactionRepository.getById(transactionId) ?: return@launch
            transactionRepository.updateStatus(transactionId, TransactionStatus.QUEUED)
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

    /** Opens the phone picker so another registered phone can retry this transaction. */
    fun startRemoteRecharge(transaction: TransactionEntity) {
        _state.value = _state.value.copy(
            remoteRechargeFor = transaction,
            remoteRechargeDevices = emptyList(),
            remoteRechargeLoading = true,
            remoteRechargeMessage = null
        )
        viewModelScope.launch {
            val currentDeviceId = onlineAuthRepository.currentDeviceId
            onlineAuthRepository.listDevices()
                .onSuccess { list ->
                    val devices = list.devices
                        .filter { it.id != currentDeviceId }
                        .sortedWith(
                            compareByDescending<OnlineDevice> { it.amtelSendReady }
                                .thenBy { it.displayName.lowercase() }
                        )
                    _state.value = _state.value.copy(
                        remoteRechargeDevices = devices,
                        remoteRechargeLoading = false,
                        remoteRechargeMessage = if (devices.isEmpty()) {
                            "No other phone is registered to this account."
                        } else {
                            null
                        }
                    )
                }
                .onFailure { failure ->
                    _state.value = _state.value.copy(
                        remoteRechargeLoading = false,
                        remoteRechargeMessage = failure.message ?: "Could not load the other phones."
                    )
                }
        }
    }

    fun sendRemoteRecharge(targetDeviceId: String) {
        val transaction = _state.value.remoteRechargeFor ?: return
        if (_state.value.remoteRechargeLoading) return
        _state.value = _state.value.copy(remoteRechargeLoading = true, remoteRechargeMessage = null)
        viewModelScope.launch {
            onlineAuthRepository.requestRemoteRecharge(
                targetDeviceId = targetDeviceId,
                transactionSyncId = transaction.syncId,
                expectedUpdatedAt = transaction.updatedAt,
                idempotencyKey = java.util.UUID.randomUUID().toString()
            ).onSuccess { requestId ->
                _state.value = _state.value.copy(
                    remoteRechargeLoading = false,
                    remoteRechargeDevices = emptyList(),
                    remoteRechargeRequestId = requestId,
                    remoteRechargeStatus = "PENDING",
                    remoteRechargeMessage = "Request sent. Waiting for the other phone."
                )
                watchRemoteRecharge(requestId)
            }.onFailure { failure ->
                _state.value = _state.value.copy(
                    remoteRechargeLoading = false,
                    remoteRechargeMessage = failure.message ?: "Could not send the request."
                )
            }
        }
    }

    /** Polls the request while its dialog is open so pending/claimed/accepted is visible. */
    private fun watchRemoteRecharge(requestId: String) {
        statusPollJob?.cancel()
        statusPollJob = viewModelScope.launch {
            while (true) {
                delay(5_000)
                val status = onlineAuthRepository.remoteRechargeStatus(requestId)
                    .getOrNull()?.status ?: continue
                _state.value = _state.value.copy(
                    remoteRechargeStatus = status,
                    remoteRechargeMessage = when (status) {
                        "PENDING" -> "Waiting for the other phone."
                        "CLAIMED" -> "The other phone is preparing the recharge."
                        "ACCEPTED" -> "The other phone queued the recharge."
                        "REJECTED" -> "The other phone could not queue it. Check the transaction."
                        "EXPIRED" -> "The request expired. Send it again."
                        "CANCELLED" -> "Request cancelled."
                        else -> "Request status: $status"
                    }
                )
                if (status in TERMINAL_REQUEST_STATUSES) return@launch
            }
        }
    }

    fun cancelRemoteRecharge() {
        val requestId = _state.value.remoteRechargeRequestId ?: return
        viewModelScope.launch {
            onlineAuthRepository.cancelRemoteRecharge(requestId).onSuccess {
                statusPollJob?.cancel()
                _state.value = _state.value.copy(
                    remoteRechargeStatus = "CANCELLED",
                    remoteRechargeMessage = "Request cancelled."
                )
            }.onFailure { failure ->
                _state.value = _state.value.copy(
                    remoteRechargeMessage = failure.message ?: "Could not cancel the request."
                )
            }
        }
    }

    fun closeRemoteRecharge() {
        statusPollJob?.cancel()
        statusPollJob = null
        _state.value = _state.value.copy(
            remoteRechargeFor = null,
            remoteRechargeDevices = emptyList(),
            remoteRechargeLoading = false,
            remoteRechargeRequestId = null,
            remoteRechargeStatus = null,
            remoteRechargeMessage = null
        )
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

    private companion object {
        val TERMINAL_REQUEST_STATUSES = setOf("ACCEPTED", "REJECTED", "EXPIRED", "CANCELLED")
    }

    data class TransactionsState(
        val bundles: List<BundleEntity> = emptyList(),
        val filter: TransactionFilter = TransactionFilter.ALL,
        val searchQuery: String = "",
        val dateRange: TransactionDateRange = TransactionDateRange.ALL,
        val counts: TransactionStatusCounts = TransactionStatusCounts(),
        val todayCount: Int = 0,
        val todayTotal: Double = 0.0,
        val selectedTransaction: TransactionEntity? = null,
        val remoteRechargeFor: TransactionEntity? = null,
        val remoteRechargeDevices: List<OnlineDevice> = emptyList(),
        val remoteRechargeLoading: Boolean = false,
        val remoteRechargeRequestId: String? = null,
        val remoteRechargeStatus: String? = null,
        val remoteRechargeMessage: String? = null,
        val amtelSimReady: Boolean = true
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
