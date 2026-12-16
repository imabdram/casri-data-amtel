package com.amtel.autorecharge.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.online.ConnectivityMonitor
import com.amtel.autorecharge.data.online.OnlineAuthRepository
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.data.online.OnlineSession
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val authRepository: OnlineAuthRepository,
    private val sessionStore: OnlineSessionStore,
    connectivityMonitor: ConnectivityMonitor,
    private val syncRepository: CustomerSyncRepository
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
                    if (switchAccount) {
                        syncRepository.switchAccount(prepared.accountId, prepared.deviceId)
                    } else {
                        syncRepository.activateAccount(prepared.accountId, prepared.deviceId)
                    }
                    authRepository.saveSession(prepared)
                    _state.value = _state.value.copy(
                        busy = false,
                        signedIn = true,
                        session = prepared,
                        pendingOutboxCount = 0,
                        message = if (prepared.passwordChangeRequired) {
                            "Change your initial password before continuing."
                        } else {
                            "Signed in. Customer sync is ready on this phone."
                        },
                        error = null
                    )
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
                        message = "Password changed. This phone is registered to the account."
                    )
                } catch (failure: Exception) {
                    _state.value = _state.value.copy(busy = false, error = failure.message ?: "Could not prepare customer sync.")
                }
            } else {
                _state.value = _state.value.copy(
                    busy = false,
                    error = result.exceptionOrNull()?.message ?: "Password change failed. Try again."
                )
            }
        }
    }

    fun signOut() {
        authRepository.signOut()
        _state.value = _state.value.copy(signedIn = false, session = null, message = "Signed out. Local app data is unchanged.", error = null)
    }

    fun syncNow() {
        val current = _state.value
        if (current.syncState.status == CustomerSyncStatus.SYNCING || !current.syncState.canSync) return
        viewModelScope.launch { syncRepository.syncNow() }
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
        val error: String? = null,
        val message: String? = null
    )
}
