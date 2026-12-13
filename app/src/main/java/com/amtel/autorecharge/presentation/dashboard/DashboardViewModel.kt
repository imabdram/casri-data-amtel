package com.amtel.autorecharge.presentation.dashboard

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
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
    private val unknownPaymentRepository: UnknownPaymentRepository,
    private val settings: SettingsDataStore
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state

    init {
        combine(
            settings.masterSwitch,
            settings.latestEvcBalance,
            unknownPaymentRepository.getActiveCount(),
            transactionRepository.getActionNeededCount()
        ) { master, balance, unknownCount, actionNeeded ->
            _state.value = _state.value.copy(
                masterSwitchOn = master,
                evcBalance = balance,
                unknownPaymentsCount = unknownCount,
                actionNeededCount = actionNeeded
            )
        }.launchIn(viewModelScope)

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
        val pendingCount: Int = 0,
        val failedCount: Int = 0,
        val unknownPaymentsCount: Int = 0,
        val actionNeededCount: Int = 0
    )
}
