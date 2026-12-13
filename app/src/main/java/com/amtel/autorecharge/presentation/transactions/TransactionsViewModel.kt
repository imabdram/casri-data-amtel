package com.amtel.autorecharge.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionHistoryFilter
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.BundleRepository
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import com.amtel.autorecharge.service.UssdQueueManager
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import javax.inject.Inject

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val customerRepository: CustomerRepository,
    private val bundleRepository: BundleRepository,
    private val executeRecharge: ExecuteRechargeUseCase,
    private val ussdQueueManager: UssdQueueManager
) : ViewModel() {

    private val _state = MutableStateFlow(TransactionsState())
    val state: StateFlow<TransactionsState> = _state
    private val historyFilter = MutableStateFlow(TransactionHistoryFilter.ALL)
    val history: Flow<PagingData<TransactionListItem>> = historyFilter
        .flatMapLatest { filter ->
            Pager(PagingConfig(pageSize = 30, prefetchDistance = 10, enablePlaceholders = false)) {
                transactionRepository.getHistory(filter)
            }.flow
        }
        .cachedIn(viewModelScope)

    init {
        bundleRepository.getAll()
            .onEach { bundles ->
                _state.value = _state.value.copy(bundles = bundles.filter { it.isEnabled })
            }
            .launchIn(viewModelScope)
    }

    fun setFilter(filter: TransactionFilter) {
        _state.value = _state.value.copy(filter = filter)
        historyFilter.value = filter.toDomain()
    }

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
            executeRecharge(customer.copy(plan = plan), amount)
        }
    }

    data class TransactionsState(
        val bundles: List<BundleEntity> = emptyList(),
        val filter: TransactionFilter = TransactionFilter.ALL
    )

    enum class TransactionFilter { ALL, CONFIRMED, PENDING, FAILED }

    private fun TransactionFilter.toDomain(): TransactionHistoryFilter = when (this) {
        TransactionFilter.ALL -> TransactionHistoryFilter.ALL
        TransactionFilter.CONFIRMED -> TransactionHistoryFilter.CONFIRMED
        TransactionFilter.PENDING -> TransactionHistoryFilter.PENDING
        TransactionFilter.FAILED -> TransactionHistoryFilter.FAILED
    }
}
