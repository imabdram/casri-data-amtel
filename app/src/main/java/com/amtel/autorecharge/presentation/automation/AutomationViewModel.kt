package com.amtel.autorecharge.presentation.automation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

@HiltViewModel
class AutomationViewModel @Inject constructor(
    private val settings: SettingsDataStore,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AutomationState())
    val state: StateFlow<AutomationState> = _state

    init {
        settings.amtelSubscriptionId
            .onEach { _state.value = _state.value.copy(subscriptionId = it) }
            .launchIn(viewModelScope)

        transactionRepository.getAll()
            .onEach { transactions ->
                val lastSuccess = transactions
                    .filter { it.status == TransactionStatus.CONFIRMED }
                    .maxByOrNull { it.timestamp }
                _state.value = _state.value.copy(
                    lastSuccessfulRecharge = lastSuccess,
                    queueLength = transactions.count { it.status == TransactionStatus.QUEUED || it.status == TransactionStatus.SENDING }
                )
            }
            .launchIn(viewModelScope)
    }

    data class AutomationState(
        val subscriptionId: Int = -1,
        val smsListenerActive: Boolean = true,
        val ussdStatus: String = "Idle",
        val lastSuccessfulRecharge: com.amtel.autorecharge.data.local.entity.TransactionEntity? = null,
        val queueLength: Int = 0
    )
}
