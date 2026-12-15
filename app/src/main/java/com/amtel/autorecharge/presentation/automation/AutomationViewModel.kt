package com.amtel.autorecharge.presentation.automation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

@HiltViewModel
class AutomationViewModel @Inject constructor(
    private val settings: SettingsDataStore,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AutomationState())
    val state: StateFlow<AutomationState> = _state

    init {
        combine(settings.amtelSubscriptionId, settings.amtelSimNotOnDevice) { subscriptionId, notOnDevice ->
            subscriptionId to notOnDevice
        }
            .onEach { (subscriptionId, notOnDevice) ->
                _state.value = _state.value.copy(subscriptionId = subscriptionId, amtelSimNotOnDevice = notOnDevice)
            }
            .launchIn(viewModelScope)

        transactionRepository.observeLastSuccessfulRecharge()
            .onEach { lastSuccess ->
                _state.value = _state.value.copy(lastSuccessfulRecharge = lastSuccess)
            }
            .launchIn(viewModelScope)

        transactionRepository.observeQueueLength()
            .onEach { queueLength -> _state.value = _state.value.copy(queueLength = queueLength) }
            .launchIn(viewModelScope)
    }

    data class AutomationState(
        val subscriptionId: Int = -1,
        val amtelSimNotOnDevice: Boolean = false,
        val smsListenerActive: Boolean = true,
        val ussdStatus: String = "Idle",
        val lastSuccessfulRecharge: com.amtel.autorecharge.domain.repository.TransactionRepository.LastSuccessfulRecharge? = null,
        val queueLength: Int = 0
    )
}
