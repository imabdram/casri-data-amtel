package com.amtel.autorecharge.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.online.ConnectivityMonitor
import com.amtel.autorecharge.data.online.OnlineAuthRepository
import com.amtel.autorecharge.data.online.OnlineSessionStore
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
    connectivityMonitor: ConnectivityMonitor
) : ViewModel() {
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
    }

    fun signIn(identifier: String, password: String) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, error = null, message = null)
            authRepository.signIn(identifier, password)
                .onSuccess { session ->
                    _state.value = _state.value.copy(
                        busy = false,
                        signedIn = true,
                        session = session,
                        message = if (session.passwordChangeRequired) "Change your initial password before continuing." else "Signed in. This phone is registered to the account."
                    )
                }
                .onFailure { failure ->
                    _state.value = _state.value.copy(
                        busy = false,
                        error = failure.message ?: "Sign-in failed. Try again when online."
                    )
                }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, error = null, message = null)
            authRepository.changePassword(currentPassword, newPassword)
                .onSuccess { session ->
                    _state.value = _state.value.copy(busy = false, signedIn = true, session = session, message = "Password changed. This phone is registered to the account.")
                }
                .onFailure { failure ->
                    _state.value = _state.value.copy(busy = false, error = failure.message ?: "Password change failed. Try again.")
                }
        }
    }

    fun signOut() {
        authRepository.signOut()
        _state.value = _state.value.copy(signedIn = false, session = null, message = "Signed out. Local app data is unchanged.", error = null)
    }

    data class AccountState(
        val apiConfigured: Boolean = false,
        val online: Boolean = false,
        val signedIn: Boolean = false,
        val busy: Boolean = false,
        val session: com.amtel.autorecharge.data.online.OnlineSession? = null,
        val error: String? = null,
        val message: String? = null
    )
}
