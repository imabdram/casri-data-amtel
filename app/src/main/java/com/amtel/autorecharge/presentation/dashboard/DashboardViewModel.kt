package com.amtel.autorecharge.presentation.dashboard

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.online.ConnectivityMonitor
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.domain.automation.AutomationReadiness
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.repository.AmtelSalesEventRepository
import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import com.amtel.autorecharge.domain.repository.WalletBalanceRepository
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import com.amtel.autorecharge.service.AndroidAutomationReadiness
import com.amtel.autorecharge.service.AutoRechargeForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/** USSD menu for Amtel top-up, shared by the Dashboard action and its label. */
const val AMTEL_TOP_UP_USSD = "*930#"

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val application: Application,
    private val transactionRepository: TransactionRepository,
    private val amtelSalesEventRepository: AmtelSalesEventRepository,
    private val settings: SettingsDataStore,
    private val readinessProvider: AndroidAutomationReadiness,
    connectivityMonitor: ConnectivityMonitor,
    sessionStore: OnlineSessionStore,
    private val customerSyncRepository: CustomerSyncRepository,
    private val walletBalanceRepository: WalletBalanceRepository,
    private val unknownPaymentRepository: UnknownPaymentRepository,
    private val ussdDispatcher: UssdDispatcher
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state
    val syncState: StateFlow<CustomerSyncUiState> = customerSyncRepository.state

    /** Start of the current day; re-emitted at midnight so today's counters roll over. */
    private val dayStart = MutableStateFlow(startOfDay())

    init {
        combine(
            settings.latestEvcBalance,
            transactionRepository.getActionNeededCount()
        ) { balance, actionNeeded ->
            _state.value.copy(
                evcBalance = balance,
                actionNeededCount = actionNeeded
            )
        }.onEach { _state.value = it }.launchIn(viewModelScope)

        walletBalanceRepository.observeAll()
            .onEach { balances ->
                _state.value = _state.value.copy(
                    walletBalances = balances,
                    walletBalancesLoaded = true,
                    walletBalancesError = null
                )
            }
            .catch {
                _state.value = _state.value.copy(
                    walletBalancesLoaded = true,
                    walletBalancesError = "Wallet balances could not be loaded."
                )
            }
            .launchIn(viewModelScope)

        combine(
            settings.masterSwitch,
            settings.amtelSubscriptionId,
            settings.amtelSimNotOnDevice,
            settings.overlayEnabled
        ) { master, subscriptionId, notOnDevice, overlayEnabled ->
            ReadinessSettings(master, subscriptionId, notOnDevice, overlayEnabled)
        }.onEach { snapshot ->
            _state.value = _state.value.copy(
                masterSwitchOn = snapshot.masterSwitchOn,
                subscriptionId = snapshot.subscriptionId,
                amtelSimNotOnDevice = snapshot.amtelSimNotOnDevice,
                overlayEnabled = snapshot.overlayEnabled
            )
            refreshReadiness()
        }.launchIn(viewModelScope)

        // Day rollover: today's counters must not keep showing yesterday's window.
        viewModelScope.launch {
            while (true) {
                delay(millisUntilNextMidnight(System.currentTimeMillis()) + 1_000L)
                dayStart.value = startOfDay()
            }
        }

        viewModelScope.launch {
            dayStart.collectLatest { start ->
                combine(
                    transactionRepository.observeTodayStats(start),
                    amtelSalesEventRepository.observeTodaySales(start)
                ) { stats, sales -> stats to sales }
                    .collect { (stats, sales) ->
                        _state.value = _state.value.copy(
                            todayRecharges = stats.todayRecharges,
                            todayTotal = stats.todayTotal,
                            pendingCount = stats.pendingCount,
                            failedCount = stats.failedCount,
                            todaySales = sales
                        )
                    }
            }
        }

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

        // What changed since the last time this phone looked at the Dashboard. The timestamp is
        // advanced immediately, so the strip appears once per visit, not on every recomposition.
        viewModelScope.launch {
            val accountId = sessionStore.get()?.accountId ?: "anonymous"
            val prefs = application.getSharedPreferences(VISIT_PREFERENCES, Context.MODE_PRIVATE)
            val key = "${KEY_LAST_VISIT_AT}_$accountId"
            val lastVisitAt = prefs.getLong(key, 0L)
            if (lastVisitAt > 0L) {
                val stats = transactionRepository.getSinceStats(lastVisitAt)
                val unknownPayments = unknownPaymentRepository.countActiveSince(lastVisitAt)
                if (stats.total > 0 || unknownPayments > 0) {
                    _state.value = _state.value.copy(
                        sinceLastVisit = SinceLastVisit(
                            at = lastVisitAt,
                            recharges = stats.total,
                            confirmedRecharges = stats.confirmed,
                            unknownPayments = unknownPayments
                        )
                    )
                }
            }
            prefs.edit().putLong(key, System.currentTimeMillis()).apply()
        }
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

    fun dismissSinceLastVisit() {
        _state.value = _state.value.copy(sinceLastVisit = null)
    }

    fun refreshSinceLastVisit() {
        val current = _state.value.sinceLastVisit ?: return
        viewModelScope.launch {
            val stats = transactionRepository.getSinceStats(current.at)
            val unknownPayments = unknownPaymentRepository.countActiveSince(current.at)
            if (stats.total > 0 || unknownPayments > 0) {
                _state.value = _state.value.copy(
                    sinceLastVisit = current.copy(
                        recharges = stats.total,
                        confirmedRecharges = stats.confirmed,
                        unknownPayments = unknownPayments
                    )
                )
            } else {
                _state.value = _state.value.copy(sinceLastVisit = null)
            }
        }
    }

    /**
     * Opens the Amtel top-up menu for a low EVC balance. This is a manual action, so it does not
     * depend on the automation master switch, but it still needs an Amtel SIM and the same
     * signed-in USSD gate as every other USSD request.
     */
    fun topUpAmtel() {
        val current = _state.value
        if (current.topUpInProgress) return
        if (current.subscriptionId < 0 || current.amtelSimNotOnDevice) {
            _state.value = current.copy(topUpMessage = "Select the Amtel SIM in Settings first")
            return
        }
        _state.value = current.copy(topUpInProgress = true, topUpMessage = null)
        viewModelScope.launch {
            val result = ussdDispatcher.dispatch(
                ussdCode = AMTEL_TOP_UP_USSD,
                subscriptionId = current.subscriptionId,
                silent = false
            )
            val message = result.exceptionOrNull()?.message
                ?: if (result.isFailure) "Could not open the top-up menu" else null
            _state.value = _state.value.copy(topUpInProgress = false, topUpMessage = message)
            if (message != null) {
                delay(5_000)
                if (_state.value.topUpMessage == message) {
                    _state.value = _state.value.copy(topUpMessage = null)
                }
            }
        }
    }

    /** Re-reads runtime permission/battery/overlay state when the app returns to the foreground. */
    fun refreshReadiness() {
        val current = _state.value
        _state.value = current.copy(
            readiness = readinessProvider.evaluate(
                masterSwitchOn = current.masterSwitchOn,
                subscriptionId = current.subscriptionId,
                amtelSimNotOnDevice = current.amtelSimNotOnDevice,
                overlayEnabled = current.overlayEnabled
            )
        )
    }

    private fun startOfDay(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun millisUntilNextMidnight(now: Long): Long {
        val next = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return (next - now).coerceAtLeast(1_000L)
    }

    data class DashboardState(
        val masterSwitchOn: Boolean = false,
        val evcBalance: Double? = null,
        val todayRecharges: Int = 0,
        val todayTotal: Double = 0.0,
        val todaySales: Double = 0.0,
        val pendingCount: Int = 0,
        val failedCount: Int = 0,
        val actionNeededCount: Int = 0,
        val subscriptionId: Int = -1,
        val amtelSimNotOnDevice: Boolean = false,
        val overlayEnabled: Boolean = true,
        val readiness: AutomationReadiness = AutomationReadiness.UNCHECKED,
        val internetAvailable: Boolean = false,
        val accountSignedIn: Boolean = false,
        val queueLength: Int = 0,
        val lastSuccessfulRecharge: TransactionRepository.LastSuccessfulRecharge? = null,
        val walletBalances: List<WalletBalance> = emptyList(),
        val walletBalancesLoaded: Boolean = false,
        val walletBalancesError: String? = null,
        val sinceLastVisit: SinceLastVisit? = null,
        val topUpInProgress: Boolean = false,
        val topUpMessage: String? = null
    )

    data class SinceLastVisit(
        val at: Long,
        val recharges: Int,
        val confirmedRecharges: Int,
        val unknownPayments: Int
    )

    private data class ReadinessSettings(
        val masterSwitchOn: Boolean,
        val subscriptionId: Int,
        val amtelSimNotOnDevice: Boolean,
        val overlayEnabled: Boolean
    )

    private companion object {
        const val VISIT_PREFERENCES = "dashboard_visits"
        const val KEY_LAST_VISIT_AT = "last_visit_at"
    }
}
