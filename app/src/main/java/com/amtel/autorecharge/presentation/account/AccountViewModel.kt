package com.amtel.autorecharge.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.online.ConnectivityMonitor
import com.amtel.autorecharge.data.online.OnlineAuthRepository
import com.amtel.autorecharge.data.online.OnlineDevice
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.data.online.OnlineSession
import com.amtel.autorecharge.domain.automation.AccountAutomationCoordinator
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val authRepository: OnlineAuthRepository,
    private val sessionStore: OnlineSessionStore,
    connectivityMonitor: ConnectivityMonitor,
    private val syncRepository: CustomerSyncRepository,
    private val settings: SettingsDataStore,
    private val transactionRepository: TransactionRepository,
    private val automationCoordinator: AccountAutomationCoordinator
) : ViewModel() {
    private var candidateAccountSwitch: OnlineSession? = null
    private val _state = MutableStateFlow(
        AccountState(
            apiConfigured = BuildConfig.ONLINE_API_BASE_URL.isNotBlank(),
            signedIn = sessionStore.signedIn.value,
            session = sessionStore.get()
        )
    )
    val state: StateFlow<AccountState> = _state

    init {
        connectivityMonitor.online.onEach { online ->
            _state.value = _state.value.copy(online = online)
        }.launchIn(viewModelScope)
        sessionStore.signedIn.onEach { signedIn ->
            _state.value = _state.value.copy(signedIn = signedIn, session = sessionStore.get())
        }.launchIn(viewModelScope)
        syncRepository.state.onEach { syncState ->
            _state.value = _state.value.copy(syncState = syncState)
        }.launchIn(viewModelScope)
        settings.masterSwitch.onEach { masterSwitchOn ->
            _state.value = _state.value.copy(masterSwitchOn = masterSwitchOn)
        }.launchIn(viewModelScope)
        settings.wipeReason.onEach { reason ->
            _state.value = _state.value.copy(wipeReason = reason)
        }.launchIn(viewModelScope)
        sessionStore.session.value?.takeIf { !it.passwordChangeRequired && it.deviceId.isNotBlank() }?.let { session ->
            viewModelScope.launch {
                if (syncRepository.accountDataOwner() == null) {
                    syncRepository.activateAccount(session.accountId, session.deviceId)
                }
            }
        }
    }

    fun signIn(identifier: String, password: String) {
        if (_state.value.busy) return
        viewModelScope.launch {
            // A pending device-removal wipe would erase whatever this sign-in restores.
            if (settings.pendingWipe.first()) {
                _state.value = _state.value.copy(
                    error = "This phone is being reset. Wait for it to finish, then sign in."
                )
                return@launch
            }
            _state.value = _state.value.copy(busy = true, error = null, message = null)
            val result = authRepository.signIn(identifier, password)
            if (result.isSuccess) {
                val session = result.getOrThrow()
                try {
                    val owner = syncRepository.accountDataOwner()
                    if (owner != null && owner != session.accountId) {
                        candidateAccountSwitch = session
                        _state.value = _state.value.copy(
                            busy = false,
                            showAccountSwitchConfirmation = true,
                            pendingOutboxCount = syncRepository.pendingCount(),
                            error = null
                        )
                    } else {
                        activateSession(session, switchAccount = false)
                    }
                } catch (failure: Exception) {
                    _state.value = _state.value.copy(
                        busy = false,
                        error = failure.message ?: "Sign-in failed. Try again when online."
                    )
                }
            } else {
                val failure = result.exceptionOrNull()
                _state.value = _state.value.copy(
                    busy = false,
                    error = failure?.message ?: "Sign-in failed. Try again when online."
                )
            }
        }
    }

    fun confirmAccountSwitch() {
        val candidate = candidateAccountSwitch ?: return
        candidateAccountSwitch = null
        _state.value = _state.value.copy(
            showAccountSwitchConfirmation = false,
            busy = true,
            error = null,
            message = null
        )
        activateSession(candidate, switchAccount = true)
    }

    fun cancelAccountSwitch() {
        candidateAccountSwitch = null
        _state.value = _state.value.copy(
            showAccountSwitchConfirmation = false,
            pendingOutboxCount = 0,
            error = null,
            message = "Account switch cancelled. Existing local data was kept."
        )
    }

    private fun activateSession(candidate: OnlineSession, switchAccount: Boolean) {
        viewModelScope.launch {
                val result = authRepository.prepareSession(candidate)
                if (result.isFailure) {
                    _state.value = _state.value.copy(
                        busy = false,
                        error = result.exceptionOrNull()?.message ?: "Sign-in could not be completed."
                    )
                    return@launch
                }
                val prepared = result.getOrThrow()
                try {
                    // A forced password change has no registered device yet. Keep sync state
                    // untouched until registration succeeds after the password is changed.
                    if (!prepared.passwordChangeRequired) {
                        if (switchAccount) {
                            syncRepository.switchAccount(prepared.accountId, prepared.deviceId)
                        } else {
                            syncRepository.activateAccount(prepared.accountId, prepared.deviceId)
                        }
                    }
                    authRepository.saveSession(prepared)
                    // A successful sign-in is the only thing that clears a post-removal notice.
                    settings.setWipeReason(null)
                    // Signing in never re-enables automatic recharge; the switch
                    // stays OFF until the operator turns it on explicitly.
                    automationCoordinator.signIn()
                    _state.value = _state.value.copy(
                        busy = false,
                        signedIn = true,
                        session = prepared,
                        pendingOutboxCount = 0,
                        devices = emptyList(),
                        devicesLoaded = false,
                        devicesError = null,
                        devicePendingRemoval = null,
                        showRegisterDeviceInfo = false,
                        message = if (prepared.passwordChangeRequired) {
                            "Change your initial password before continuing."
                        } else {
                            "Signed in. Customer sync is ready on this phone."
                        },
                        error = null
                    )
                    if (!prepared.passwordChangeRequired) {
                        refreshDevices()
                        // Re-check sync immediately instead of leaving an old attention state.
                        syncRepository.syncNow()
                    }
                } catch (failure: Exception) {
                    _state.value = _state.value.copy(
                        busy = false,
                        error = failure.message ?: "Could not prepare customer sync for this account."
                    )
                }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, error = null, message = null)
            val result = authRepository.changePassword(currentPassword, newPassword)
            if (result.isSuccess) {
                val session = result.getOrThrow()
                try {
                    syncRepository.activateAccount(session.accountId, session.deviceId)
                    _state.value = _state.value.copy(
                        busy = false,
                        signedIn = true,
                        session = session,
                        showPasswordChange = false,
                        message = "Password changed. This phone is registered to the account."
                    )
                    refreshDevices()
                    syncRepository.syncNow()
                } catch (failure: Exception) {
                    _state.value = _state.value.copy(busy = false, error = failure.message ?: "Could not prepare customer sync.")
                }
            } else {
                // The server password may already have changed before device registration
                // failed. Leave the forced-change screen so the operator can retry registration
                // instead of re-submitting a now-invalid initial password.
                val changedSession = authRepository.currentSession?.takeUnless { it.passwordChangeRequired }
                _state.value = _state.value.copy(
                    busy = false,
                    signedIn = changedSession != null || _state.value.signedIn,
                    session = changedSession ?: _state.value.session,
                    showPasswordChange = changedSession == null && _state.value.showPasswordChange,
                    error = changedSession?.let {
                        "Password changed, but this phone could not be registered yet. " +
                            (result.exceptionOrNull()?.message ?: "Try registering this device again.")
                    } ?: result.exceptionOrNull()?.message ?: "Password change failed. Try again."
                )
            }
        }
    }

    /** Confirms first when sign-out changes automation or leaves work in flight. */
    fun requestSignOut() {
        if (_state.value.busy) return
        viewModelScope.launch {
            val work = SignOutWorkSummary(
                queued = transactionRepository.getQueued().size,
                sending = transactionRepository.getSending().size,
                awaitingConfirmation = transactionRepository.getSent().size
            )
            val current = _state.value
            if (SignOutPromptPolicy.shouldConfirm(current.masterSwitchOn, work, current.syncState.pendingCount)) {
                _state.value = current.copy(showSignOutConfirmation = true, signOutWork = work)
            } else {
                performSignOut()
            }
        }
    }

    fun cancelSignOut() {
        _state.value = _state.value.copy(
            showSignOutConfirmation = false,
            signOutWork = SignOutWorkSummary()
        )
    }

    fun confirmSignOut() {
        if (_state.value.busy) return
        viewModelScope.launch { performSignOut() }
    }

    /**
     * Persists automatic recharge OFF, stops the automation service, then clears the
     * session. Local data (customers, history, SMS records, settings, outbox) is kept.
     */
    private suspend fun performSignOut() {
        _state.value = _state.value.copy(
            busy = true,
            showSignOutConfirmation = false,
            error = null,
            message = null
        )
        val result = automationCoordinator.signOut()
        if (result.isFailure) {
            // Keep the session when the switch could not be persisted OFF:
            // automation must never outlive the account it belongs to.
            _state.value = _state.value.copy(
                busy = false,
                error = "Could not turn off automatic recharge, so you are still signed in. Try again."
            )
            return
        }
        _state.value = _state.value.copy(
            busy = false,
            signedIn = false,
            session = null,
            showPasswordChange = false,
            devices = emptyList(),
            devicesLoaded = false,
            devicesError = null,
            devicePendingRemoval = null,
            showRegisterDeviceInfo = false,
            signOutWork = SignOutWorkSummary(),
            masterSwitchOn = false,
            message = "Signed out. Automatic recharge was turned off. Local app data is unchanged.",
            error = null
        )
    }

    fun syncNow() {
        val current = _state.value
        if (current.syncState.status == CustomerSyncStatus.SYNCING) return
        // A needs-attention state is retryable from here: the repository re-checks the server
        // instead of staying blocked for the rest of the process.
        if (!current.syncState.canSync && current.syncState.attentionKind == null) return
        viewModelScope.launch { syncRepository.syncNow() }
    }

    /** Explicitly retries events quarantined after a permanent rejection. */
    fun retryBlockedEvents() {
        if (_state.value.syncState.status == CustomerSyncStatus.SYNCING) return
        viewModelScope.launch { syncRepository.retryBlockedEvents() }
    }

    /** Re-pulls the full account history; local data and pending changes are kept. */
    fun resyncEverything() {
        if (_state.value.syncState.status == CustomerSyncStatus.SYNCING) return
        viewModelScope.launch { syncRepository.resyncEverything() }
    }

    /**
     * Loads the account's registered devices. This is server-owned data; the card keeps the
     * previous list visible while offline instead of pretending a local SIM setting is a device.
     */
    fun refreshDevices() {
        val current = _state.value
        val session = current.session ?: return
        if (!current.signedIn || !current.online || session.passwordChangeRequired ||
            session.deviceId.isBlank() || current.devicesLoading
        ) return
        viewModelScope.launch {
            _state.value = _state.value.copy(devicesLoading = true, devicesError = null)
            authRepository.listDevices()
                .onSuccess { list ->
                    _state.value = _state.value.copy(
                        devices = list.devices,
                        devicesLoading = false,
                        devicesLoaded = true,
                        devicesError = null
                    )
                }
                .onFailure { failure ->
                    _state.value = _state.value.copy(
                        devicesLoading = false,
                        devicesLoaded = true,
                        devicesError = failure.message ?: "Could not load account devices."
                    )
                }
        }
    }

    fun requestRemoveDevice(device: OnlineDevice) {
        val current = _state.value
        if (!DeviceManagementPolicy.canRemoveDevice(
                device,
                current.session?.deviceId,
                current.online,
                current.busy
            )
        ) return
        _state.value = current.copy(devicePendingRemoval = device, error = null)
    }

    fun cancelRemoveDevice() {
        _state.value = _state.value.copy(devicePendingRemoval = null)
    }

    fun confirmRemoveDevice() {
        val target = _state.value.devicePendingRemoval ?: return
        val current = _state.value
        if (current.busy) return
        if (!current.online) {
            _state.value = current.copy(error = "Connect to the internet to remove a device.")
            return
        }
        if (target.id == current.session?.deviceId) {
            _state.value = current.copy(
                devicePendingRemoval = null,
                error = "The phone you are using cannot remove itself."
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, error = null, message = null)
            val result = authRepository.revokeDevice(target.id)
            if (result.isSuccess) {
                _state.value = _state.value.copy(
                    busy = false,
                    devicePendingRemoval = null,
                    devices = _state.value.devices.filterNot { it.id == target.id },
                    message = "Device removed from this account. Its local recharge records and SIM settings were not changed."
                )
                refreshDevices()
            } else {
                _state.value = _state.value.copy(
                    busy = false,
                    error = result.exceptionOrNull()?.message ?: "Could not remove the device."
                )
            }
        }
    }

    fun showRegisterDeviceInfo() {
        _state.value = _state.value.copy(showRegisterDeviceInfo = true)
    }

    fun dismissRegisterDeviceInfo() {
        _state.value = _state.value.copy(showRegisterDeviceInfo = false)
    }

    /** Opens the password form on demand, not only when the account requires an initial change. */
    fun startPasswordChange() {
        _state.value = _state.value.copy(showPasswordChange = true, error = null, message = null)
    }

    fun cancelPasswordChange() {
        _state.value = _state.value.copy(showPasswordChange = false, error = null, message = null)
    }

    /** Re-registers this phone using the existing prepareSession/register-device flow. */
    fun reEnrollDevice() {
        val current = _state.value
        val session = current.session ?: return
        if (current.busy || session.passwordChangeRequired) return
        viewModelScope.launch {
            _state.value = current.copy(busy = true, error = null, message = null)
            val result = authRepository.prepareSession(session)
            if (result.isFailure) {
                _state.value = _state.value.copy(
                    busy = false,
                    error = result.exceptionOrNull()?.message ?: "Could not re-enroll this phone."
                )
                return@launch
            }
            val prepared = result.getOrThrow()
            try {
                syncRepository.activateAccount(prepared.accountId, prepared.deviceId)
                authRepository.saveSession(prepared)
                _state.value = _state.value.copy(
                    busy = false,
                    session = prepared,
                    message = "This phone is registered to the account.",
                    error = null
                )
                refreshDevices()
                syncRepository.syncNow()
            } catch (failure: Exception) {
                _state.value = _state.value.copy(
                    busy = false,
                    error = failure.message ?: "Could not prepare customer sync for this phone."
                )
            }
        }
    }

    data class AccountState(
        val apiConfigured: Boolean = false,
        val online: Boolean = false,
        val signedIn: Boolean = false,
        val busy: Boolean = false,
        val session: com.amtel.autorecharge.data.online.OnlineSession? = null,
        val syncState: CustomerSyncUiState = CustomerSyncUiState(),
        val showAccountSwitchConfirmation: Boolean = false,
        val pendingOutboxCount: Int = 0,
        val devices: List<OnlineDevice> = emptyList(),
        val devicesLoading: Boolean = false,
        val devicesLoaded: Boolean = false,
        val devicesError: String? = null,
        val devicePendingRemoval: OnlineDevice? = null,
        val showRegisterDeviceInfo: Boolean = false,
        val showPasswordChange: Boolean = false,
        val masterSwitchOn: Boolean = false,
        val signOutWork: SignOutWorkSummary = SignOutWorkSummary(),
        val showSignOutConfirmation: Boolean = false,
        val wipeReason: String? = null,
        val error: String? = null,
        val message: String? = null
    )
}
