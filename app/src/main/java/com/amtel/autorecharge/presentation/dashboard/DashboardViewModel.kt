package com.amtel.autorecharge.presentation.dashboard

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.online.ConnectivityMonitor
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.repository.AmtelSalesEventRepository
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.service.AutoRechargeForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val application: Application,
    private val transactionRepository: TransactionRepository,
    private val amtelSalesEventRepository: AmtelSalesEventRepository,
    private val unknownPaymentRepository: UnknownPaymentRepository,
    private val settings: SettingsDataStore,
    connectivityMonitor: ConnectivityMonitor,
    sessionStore: OnlineSessionStore,
    private val customerSyncRepository: CustomerSyncRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state
    val syncState: StateFlow<CustomerSyncUiState> = customerSyncRepository.state

    init {
        combine(
            settings.masterSwitch,
            settings.latestEvcBalance,
            settings.amtelSubscriptionId,
            unknownPaymentRepository.getActiveCount(),
            transactionRepository.getActionNeededCount()
        ) { master, balance, subscriptionId, unknownCount, actionNeeded ->
            _state.value.copy(
                masterSwitchOn = master,
                evcBalance = balance,
                simSelected = subscriptionId >= 0,
                unknownPaymentsCount = unknownCount,
                actionNeededCount = actionNeeded
            )
        }.onEach { _state.value = it }.launchIn(viewModelScope)

        transactionRepository.observeTodayStats(startOfDay())
            .onEach { stats ->
                _state.value = _state.value.copy(
                    todayRecharges = stats.todayRecharges,
                    todayTotal = stats.todayTotal,
                    pendingCount = stats.pendingCount,
                    failedCount = stats.failedCount
                )
            }
            .launchIn(viewModelScope)

        amtelSalesEventRepository.observeTodaySales(startOfDay())
            .onEach { sales ->
                _state.value = _state.value.copy(todaySales = sales)
            }
            .launchIn(viewModelScope)

        transactionRepository.observeLastSuccessfulRecharge()
            .onEach { lastRecharge ->
                _state.value = _state.value.copy(lastSuccessfulRecharge = lastRecharge)
            }
            .launchIn(viewModelScope)

        transactionRepository.observeQueueLength()
            .onEach { queueLength ->
                _state.value = _state.value.copy(queueLength = queueLength)
            }
            .launchIn(viewModelScope)

        refreshReadiness()

        connectivityMonitor.online
            .onEach { online -> _state.value = _state.value.copy(internetAvailable = online) }
            .launchIn(viewModelScope)
        sessionStore.signedIn
            .onEach { signedIn -> _state.value = _state.value.copy(accountSignedIn = signedIn) }
            .launchIn(viewModelScope)
    }

    fun setMasterSwitch(enabled: Boolean) {
        viewModelScope.launch {
            settings.setMasterSwitch(enabled)
            if (enabled) {
                AutoRechargeForegroundService.start(application)
            } else {
                AutoRechargeForegroundService.stop(application)
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch { customerSyncRepository.syncNow() }
    }

    /** Re-reads runtime permission state when the app returns to the foreground. */
    fun refreshReadiness() {
        val smsGranted = ContextCompat.checkSelfPermission(
            application,
            Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
        _state.value = _state.value.copy(smsPermissionGranted = smsGranted)
    }

    private fun startOfDay(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    data class DashboardState(
        val masterSwitchOn: Boolean = false,
        val evcBalance: Double? = null,
        val todayRecharges: Int = 0,
        val todayTotal: Double = 0.0,
        val todaySales: Double = 0.0,
        val pendingCount: Int = 0,
        val failedCount: Int = 0,
        val unknownPaymentsCount: Int = 0,
        val actionNeededCount: Int = 0,
        val smsPermissionGranted: Boolean = true,
        val internetAvailable: Boolean = false,
        val accountSignedIn: Boolean = false,
        val simSelected: Boolean = false,
        val queueLength: Int = 0,
        val lastSuccessfulRecharge: TransactionRepository.LastSuccessfulRecharge? = null
    )
}
