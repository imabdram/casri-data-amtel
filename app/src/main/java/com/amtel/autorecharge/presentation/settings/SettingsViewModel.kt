package com.amtel.autorecharge.presentation.settings

import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.usecase.ExportImportBackupUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val application: Application,
    private val settings: SettingsDataStore,
    private val backupUseCase: ExportImportBackupUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state

    init {
        settings.amtelPin
            .onEach { _state.value = _state.value.copy(pin = it) }
            .launchIn(viewModelScope)
        settings.amtelSubscriptionId
            .onEach { _state.value = _state.value.copy(subscriptionId = it) }
            .launchIn(viewModelScope)
        settings.ussdDelayMs
            .onEach { _state.value = _state.value.copy(ussdDelayMs = it) }
            .launchIn(viewModelScope)
        settings.sahalSenders
            .onEach { _state.value = _state.value.copy(sahalSenders = it.joinToString(",")) }
            .launchIn(viewModelScope)
        settings.mycashSenders
            .onEach { _state.value = _state.value.copy(mycashSenders = it.joinToString(",")) }
            .launchIn(viewModelScope)
        settings.amtelConfirmSenders
            .onEach { _state.value = _state.value.copy(amtelConfirmSenders = it.joinToString(",")) }
            .launchIn(viewModelScope)
        settings.evcSenders
            .onEach { _state.value = _state.value.copy(evcSenders = it.joinToString(",")) }
            .launchIn(viewModelScope)
        settings.themeMode
            .onEach { _state.value = _state.value.copy(themeMode = it) }
            .launchIn(viewModelScope)
        _state.value = _state.value.copy(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE
        )
    }

    fun refreshPermissions() {
        val permissions = listOf(
            android.Manifest.permission.RECEIVE_SMS,
            android.Manifest.permission.READ_SMS,
            android.Manifest.permission.CALL_PHONE,
            android.Manifest.permission.READ_PHONE_STATE,
            android.Manifest.permission.POST_NOTIFICATIONS
        )
        val granted = permissions.associateWith {
            ContextCompat.checkSelfPermission(application, it) == PackageManager.PERMISSION_GRANTED
        }
        val powerManager = application.getSystemService(Application.POWER_SERVICE) as PowerManager
        val ignored = powerManager.isIgnoringBatteryOptimizations(application.packageName)
        _state.value = _state.value.copy(
            permissions = granted,
            batteryOptimized = !ignored
        )
    }

    fun loadSubscriptions() {
        if (ContextCompat.checkSelfPermission(application, android.Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val subscriptionManager = application.getSystemService(SubscriptionManager::class.java)
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            subscriptionManager.activeSubscriptionInfoList?.map {
                SimInfo(it.subscriptionId, "SIM ${it.subscriptionId} - ${it.carrierName}")
            } ?: emptyList()
        } else emptyList()
        _state.value = _state.value.copy(simList = list)
    }

    fun setPin(pin: String) {
        viewModelScope.launch { settings.setAmtelPin(pin) }
    }

    fun setSubscriptionId(id: Int) {
        viewModelScope.launch { settings.setAmtelSubscriptionId(id) }
    }

    fun setUssdDelay(delay: Int) {
        viewModelScope.launch { settings.setUssdDelayMs(delay) }
    }

    fun setSahalSenders(value: String) {
        viewModelScope.launch { settings.setSahalSenders(value.split(",").map { it.trim() }) }
    }

    fun setMycashSenders(value: String) {
        viewModelScope.launch { settings.setMycashSenders(value.split(",").map { it.trim() }) }
    }

    fun setAmtelConfirmSenders(value: String) {
        viewModelScope.launch { settings.setAmtelConfirmSenders(value.split(",").map { it.trim() }) }
    }

    fun setEvcSenders(value: String) {
        viewModelScope.launch { settings.setEvcSenders(value.split(",").map { it.trim() }) }
    }

    fun setThemeMode(mode: SettingsDataStore.ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            backupUseCase.export(uri)
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            backupUseCase.import(uri)
        }
    }

    data class SettingsState(
        val pin: String = "",
        val subscriptionId: Int = -1,
        val ussdDelayMs: Int = 6000,
        val sahalSenders: String = "",
        val mycashSenders: String = "",
        val amtelConfirmSenders: String = "",
        val evcSenders: String = "",
        val themeMode: SettingsDataStore.ThemeMode = SettingsDataStore.ThemeMode.SYSTEM,
        val permissions: Map<String, Boolean> = emptyMap(),
        val batteryOptimized: Boolean = false,
        val simList: List<SimInfo> = emptyList(),
        val versionName: String = "",
        val versionCode: Int = 0
    )

    data class SimInfo(val id: Int, val label: String)
}
