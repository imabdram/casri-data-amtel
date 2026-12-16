package com.amtel.autorecharge.presentation.automation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.automation.AutomationReadiness
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.service.AndroidAutomationReadiness
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

@HiltViewModel
class AutomationViewModel @Inject constructor(
    settings: SettingsDataStore,
    private val readinessProvider: AndroidAutomationReadiness,
    transactionRepository: TransactionRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AutomationState())
    val state: StateFlow<AutomationState> = _state

    init {
        combine(
            settings.masterSwitch,
            settings.amtelSubscriptionId,
            settings.amtelSimNotOnDevice,
            settings.overlayEnabled
        ) { master, subscriptionId, notOnDevice, overlayEnabled ->
            ReadinessSnapshot(master, subscriptionId, notOnDevice, overlayEnabled)
        }
            .onEach { snapshot ->
                _state.value = _state.value.copy(
                    masterSwitchOn = snapshot.masterSwitchOn,
                    subscriptionId = snapshot.subscriptionId,
                    amtelSimNotOnDevice = snapshot.amtelSimNotOnDevice,
                    overlayEnabled = snapshot.overlayEnabled,
                    readiness = readinessProvider.evaluate(
                        masterSwitchOn = snapshot.masterSwitchOn,
                        subscriptionId = snapshot.subscriptionId,
                        amtelSimNotOnDevice = snapshot.amtelSimNotOnDevice,
                        overlayEnabled = snapshot.overlayEnabled
                    )
                )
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
        val masterSwitchOn: Boolean = false,
        val subscriptionId: Int = -1,
        val amtelSimNotOnDevice: Boolean = false,
        val overlayEnabled: Boolean = true,
        val readiness: AutomationReadiness = AutomationReadiness.UNCHECKED,
        val ussdStatus: String = "Idle",
        val lastSuccessfulRecharge: com.amtel.autorecharge.domain.repository.TransactionRepository.LastSuccessfulRecharge? = null,
        val queueLength: Int = 0
    )

    private data class ReadinessSnapshot(
        val masterSwitchOn: Boolean,
        val subscriptionId: Int,
        val amtelSimNotOnDevice: Boolean,
        val overlayEnabled: Boolean
    )
}
