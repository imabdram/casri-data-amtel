package com.amtel.autorecharge.presentation.settings

import android.app.Activity
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.SimSubscriptionReader
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.data.repository.CustomerCsvFileReader
import com.amtel.autorecharge.data.update.AppUpdate
import com.amtel.autorecharge.data.update.GithubReleaseUpdateChecker
import com.amtel.autorecharge.data.update.UpdateCheckResult
import com.amtel.autorecharge.domain.automation.AutomationReadiness
import com.amtel.autorecharge.domain.customerimport.CsvFileError
import com.amtel.autorecharge.domain.customerimport.CustomerCsvExporter
import com.amtel.autorecharge.domain.customerimport.CustomerCsvImportResult
import com.amtel.autorecharge.domain.customerimport.CustomerCsvParseResult
import com.amtel.autorecharge.domain.customerimport.CustomerCsvPreview
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.usecase.CustomerCsvImportUseCase
import com.amtel.autorecharge.domain.usecase.ExportImportBackupUseCase
import com.amtel.autorecharge.domain.ussd.AmtelPinRules
import com.amtel.autorecharge.domain.ussd.DetectedSim
import com.amtel.autorecharge.domain.ussd.SimSelectionPolicy
import com.amtel.autorecharge.service.AndroidAutomationReadiness
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val application: Application,
    private val settings: SettingsDataStore,
    private val readinessProvider: AndroidAutomationReadiness,
    private val sessionStore: OnlineSessionStore,
    private val backupUseCase: ExportImportBackupUseCase,
    private val csvImportUseCase: CustomerCsvImportUseCase,
    private val customerRepository: CustomerRepository,
    private val csvFileReader: CustomerCsvFileReader,
    private val updateChecker: GithubReleaseUpdateChecker
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state
    private val pendingWrites = mutableMapOf<String, Job>()
    private var csvPreviewJob: Job? = null

    init {
        settings.amtelPin
            .onEach {
                _state.value = _state.value.copy(
                    pin = it,
                    pinError = AmtelPinRules.validationError(it)
                )
            }
            .launchIn(viewModelScope)
        settings.appLockPin
            .onEach {
                val unreadable = it == SettingsDataStore.APP_LOCK_PIN_UNREADABLE
                _state.value = _state.value.copy(
                    appLockPin = if (unreadable) "" else it,
                    appLockPinError = if (unreadable) "The saved app lock PIN could not be read. Set a new PIN." else null
                )
            }
            .launchIn(viewModelScope)
        settings.appLockEnabled
            .onEach { _state.value = _state.value.copy(appLockEnabled = it) }
            .launchIn(viewModelScope)
        settings.appLockBiometrics
            .onEach { _state.value = _state.value.copy(appLockBiometrics = it) }
            .launchIn(viewModelScope)
        settings.appLockTimeoutMs
            .onEach { _state.value = _state.value.copy(appLockTimeoutMs = it) }
            .launchIn(viewModelScope)
        settings.amtelSubscriptionId
            .onEach {
                _state.value = _state.value.copy(subscriptionId = it)
                updateAmtelDetection()
                refreshReadiness()
            }
            .launchIn(viewModelScope)
        settings.amtelSimNotOnDevice
            .onEach {
                _state.value = _state.value.copy(amtelSimNotOnDevice = it)
                updateAmtelDetection()
                refreshReadiness()
            }
            .launchIn(viewModelScope)
        settings.paymentSmsSubscriptionId
            .onEach { _state.value = _state.value.copy(paymentSmsSubscriptionId = it) }
            .launchIn(viewModelScope)
        settings.ussdDelayMs
            .onEach { _state.value = _state.value.copy(ussdDelayMs = it) }
            .launchIn(viewModelScope)
        settings.externalReviewWindowMs
            .onEach { _state.value = _state.value.copy(externalReviewWindowMs = it) }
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
        settings.lastBackupAt
            .onEach { _state.value = _state.value.copy(lastBackupAt = it) }
            .launchIn(viewModelScope)
        settings.overlayEnabled
            .onEach {
                _state.value = _state.value.copy(overlayEnabled = it)
                refreshReadiness()
            }
            .launchIn(viewModelScope)
        settings.overlayCountdownSeconds
            .onEach { _state.value = _state.value.copy(overlayCountdownSeconds = it) }
            .launchIn(viewModelScope)
        settings.autoRetryAfterCallInterrupt
            .onEach { _state.value = _state.value.copy(autoRetryAfterCallInterrupt = it) }
            .launchIn(viewModelScope)
        settings.masterSwitch
            .onEach {
                _state.value = _state.value.copy(masterSwitchOn = it)
                refreshReadiness()
            }
            .launchIn(viewModelScope)
        sessionStore.signedIn
            .onEach { signedIn ->
                _state.value = _state.value.copy(
                    accountSignedIn = signedIn,
                    accountUsername = sessionStore.get()?.username,
                    accountFullName = sessionStore.get()?.fullName
                )
            }
            .launchIn(viewModelScope)
        _state.value = _state.value.copy(
            accountSignedIn = sessionStore.signedIn.value,
            accountUsername = sessionStore.get()?.username,
            accountFullName = sessionStore.get()?.fullName
        )
        _state.value = _state.value.copy(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE
        )
    }

    /**
     * Reads the real Android runtime state for each permission.
     *
     * - granted -> [PermissionStatus.GRANTED]
     * - denied but the system will show the rationale again -> [PermissionStatus.DENIED]
     * - denied and the rationale is suppressed (e.g. "Don't ask again") ->
     *   [PermissionStatus.PERMANENTLY_DENIED]
     */
    fun refreshPermissions(activity: Activity) {
        val permissions = listOf(
            android.Manifest.permission.RECEIVE_SMS,
            android.Manifest.permission.READ_SMS,
            android.Manifest.permission.CALL_PHONE,
            android.Manifest.permission.READ_PHONE_STATE,
            android.Manifest.permission.POST_NOTIFICATIONS
        )
        val statuses = permissions.associateWith { permission ->
            when {
                ContextCompat.checkSelfPermission(application, permission) ==
                    PackageManager.PERMISSION_GRANTED -> PermissionStatus.GRANTED

                ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) ->
                    PermissionStatus.DENIED

                else -> PermissionStatus.PERMANENTLY_DENIED
            }
        }
        val powerManager = application.getSystemService(Application.POWER_SERVICE) as PowerManager
        val ignored = powerManager.isIgnoringBatteryOptimizations(application.packageName)
        _state.value = _state.value.copy(
            permissions = statuses,
            batteryOptimized = !ignored,
            overlayPermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                    Settings.canDrawOverlays(application),
            ussdDialogAccessibilityEnabled =
                com.amtel.autorecharge.service.UssdDialogAccessibility.isEnabled(application)
        )
        refreshReadiness()
    }

    /** Evaluates the shared readiness model from the current settings and runtime state. */
    private fun refreshReadiness() {
        val current = _state.value
        _state.value = current.copy(
            automationReadiness = readinessProvider.evaluate(
                masterSwitchOn = current.masterSwitchOn,
                subscriptionId = current.subscriptionId,
                amtelSimNotOnDevice = current.amtelSimNotOnDevice,
                overlayEnabled = current.overlayEnabled
            )
        )
    }

    fun loadSubscriptions() {
        val list = SimSubscriptionReader.read(application)

        _state.value = _state.value.copy(simList = list)
        updateAmtelDetection()
        refreshReadiness()

    }

    private fun updateAmtelDetection() {
        val current = _state.value
        _state.value = current.copy(
            amtelSimDetected = SimSelectionPolicy.amtelDetected(
                current.subscriptionId,
                current.amtelSimNotOnDevice,
                current.simList
            )
        )
    }

    fun setPin(pin: String) {
        val error = AmtelPinRules.validationError(pin)
        _state.value = _state.value.copy(pin = pin, pinError = error)
        scheduleWrite("pin") {
            if (AmtelPinRules.validationError(pin) == null) {
                settings.setAmtelPin(pin)
            }
        }
    }

    fun setAppLockPin(pin: String) {
        val error = AmtelPinRules.validationError(pin)
        _state.value = _state.value.copy(appLockPin = pin, appLockPinError = error)
        scheduleWrite("appLockPin") {
            if (AmtelPinRules.validationError(pin) == null) {
                settings.setAppLockPin(pin)
                if (pin.isBlank()) settings.setAppLockBiometrics(false)
            }
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(appLockEnabled = enabled)
        viewModelScope.launch { settings.setAppLockEnabled(enabled) }
    }

    fun setAppLockBiometrics(enabled: Boolean) {
        viewModelScope.launch { settings.setAppLockBiometrics(enabled) }
    }

    fun setAppLockTimeout(timeoutMs: Long) {
        _state.value = _state.value.copy(appLockTimeoutMs = timeoutMs)
        viewModelScope.launch { settings.setAppLockTimeoutMs(timeoutMs) }
    }

    fun setSubscriptionId(id: Int) {
        // Only a SIM currently reported by Android can become the Amtel sending SIM.
        if (_state.value.simList.none { it.subscriptionId == id }) return
        viewModelScope.launch {
            settings.setAmtelSubscriptionId(id)
        }
    }

    fun setAmtelSimNotOnDevice(notOnDevice: Boolean) {
        viewModelScope.launch { settings.setAmtelSimNotOnDevice(notOnDevice) }
    }

    fun setPaymentSmsSubscriptionId(id: Int) {
        viewModelScope.launch { settings.setPaymentSmsSubscriptionId(id) }
    }

    fun setUssdDelay(delay: Int) {
        _state.value = _state.value.copy(ussdDelayMs = delay)
        scheduleWrite("ussdDelay") { settings.setUssdDelayMs(delay) }
    }

    fun setExternalReviewWindow(windowMs: Int) {
        _state.value = _state.value.copy(externalReviewWindowMs = windowMs)
        scheduleWrite("reviewWindow") { settings.setExternalReviewWindowMs(windowMs) }
    }

    fun setSahalSenders(value: String) {
        _state.value = _state.value.copy(sahalSenders = value)
        scheduleWrite("sahalSenders") { settings.setSahalSenders(value.split(",").map { it.trim() }) }
    }

    fun setMycashSenders(value: String) {
        _state.value = _state.value.copy(mycashSenders = value)
        scheduleWrite("mycashSenders") { settings.setMycashSenders(value.split(",").map { it.trim() }) }
    }

    fun setAmtelConfirmSenders(value: String) {
        _state.value = _state.value.copy(amtelConfirmSenders = value)
        scheduleWrite("amtelConfirmSenders") { settings.setAmtelConfirmSenders(value.split(",").map { it.trim() }) }
    }

    fun setEvcSenders(value: String) {
        _state.value = _state.value.copy(evcSenders = value)
        scheduleWrite("evcSenders") { settings.setEvcSenders(value.split(",").map { it.trim() }) }
    }

    fun setThemeMode(mode: SettingsDataStore.ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setOverlayEnabled(enabled) }
    }

    fun setOverlayCountdownSeconds(seconds: Int) {
        _state.value = _state.value.copy(overlayCountdownSeconds = seconds)
        viewModelScope.launch { settings.setOverlayCountdownSeconds(seconds) }
    }

    fun setAutoRetryAfterCallInterrupt(enabled: Boolean) {
        _state.value = _state.value.copy(autoRetryAfterCallInterrupt = enabled)
        viewModelScope.launch { settings.setAutoRetryAfterCallInterrupt(enabled) }
    }

    private fun scheduleWrite(key: String, write: suspend () -> Unit) {
        pendingWrites[key]?.cancel()
        pendingWrites[key] = viewModelScope.launch {
            delay(250)
            write()
            _state.value = _state.value.copy(lastSavedAt = System.currentTimeMillis())
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            val result = backupUseCase.export(uri)
            if (result.isSuccess) {
                settings.setLastBackupAt(System.currentTimeMillis())
            }
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            backupUseCase.import(uri)
        }
    }

    /** Writes every customer as CSV in the same shape the importer accepts. */
    fun exportCustomersCsv(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val csv = CustomerCsvExporter.toCsv(customerRepository.getAll().first())
                application.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(csv.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Could not open output stream")
            }
        }
    }

    fun previewCsvImport(uri: Uri) {
        if (_state.value.csvPreviewLoading) return
        _state.value = _state.value.copy(
            csvPreviewLoading = true,
            csvPreview = null,
            csvFileError = null,
            csvImportResult = null
        )
        csvPreviewJob?.cancel()
        csvPreviewJob = viewModelScope.launch {
            val text = csvFileReader.read(uri).getOrElse { error ->
                _state.value = _state.value.copy(
                    csvPreviewLoading = false,
                    csvFileError = CustomerCsvParseResult.Failure(
                        error = CsvFileError.UNREADABLE_FILE,
                        detail = error.message
                    )
                )
                return@launch
            }
            when (val result = csvImportUseCase.preview(text)) {
                is CustomerCsvParseResult.Success -> _state.value = _state.value.copy(
                    csvPreviewLoading = false,
                    csvPreview = result.preview
                )
                is CustomerCsvParseResult.Failure -> _state.value = _state.value.copy(
                    csvPreviewLoading = false,
                    csvFileError = result
                )
            }
        }
    }

    fun confirmCsvImport() {
        val preview = _state.value.csvPreview ?: return
        if (_state.value.csvImporting) return
        _state.value = _state.value.copy(csvImporting = true)
        viewModelScope.launch {
            val result = csvImportUseCase.commit(preview)
            _state.value = _state.value.copy(
                csvImporting = false,
                csvPreview = null,
                csvImportResult = result
            )
        }
    }

    fun dismissCsvImport() {
        csvPreviewJob?.cancel()
        csvPreviewJob = null
        _state.value = _state.value.copy(
            csvPreviewLoading = false,
            csvPreview = null,
            csvFileError = null,
            csvImporting = false,
            csvImportResult = null
        )
    }

    fun checkForUpdates() {
        if (_state.value.updateChecking) return
        _state.value = _state.value.copy(updateChecking = true, updateMessage = null, availableUpdate = null)
        viewModelScope.launch {
            when (val result = updateChecker.check()) {
                is UpdateCheckResult.UpToDate -> _state.value = _state.value.copy(
                    updateChecking = false,
                    updateMessage = "Current version ${result.currentVersion}; latest release " +
                        "is ${result.latestVersion}. You are up to date."
                )
                is UpdateCheckResult.Available -> _state.value = _state.value.copy(
                    updateChecking = false, availableUpdate = result.update,
                    updateMessage = "Current version ${BuildConfig.VERSION_NAME}; " +
                        "version ${result.update.versionName} is available."
                )
                is UpdateCheckResult.Failed -> _state.value = _state.value.copy(
                    updateChecking = false, updateMessage = result.message
                )
            }
        }
    }

    fun downloadUpdate(update: AppUpdate) = updateChecker.openDownload(update.apkUrl)

    data class SettingsState(
        val pin: String = "",
        val appLockPin: String = "",
        val appLockPinError: String? = null,
        val appLockEnabled: Boolean = true,
        val appLockBiometrics: Boolean = false,
        val appLockTimeoutMs: Long = SettingsDataStore.DEFAULT_APP_LOCK_TIMEOUT_MS,
        val subscriptionId: Int = -1,
        val amtelSimNotOnDevice: Boolean = false,
        val paymentSmsSubscriptionId: Int = SettingsDataStore.PAYMENT_SMS_BOTH_SIMS,
        val ussdDelayMs: Int = 6000,
        val externalReviewWindowMs: Int = SettingsDataStore.DEFAULT_EXTERNAL_REVIEW_WINDOW_MS,
        val sahalSenders: String = "",
        val mycashSenders: String = "",
        val amtelConfirmSenders: String = "",
        val evcSenders: String = "",
        val themeMode: SettingsDataStore.ThemeMode = SettingsDataStore.ThemeMode.SYSTEM,
        val permissions: Map<String, PermissionStatus> = emptyMap(),
        val batteryOptimized: Boolean = false,
        val overlayPermissionGranted: Boolean = false,
        val ussdDialogAccessibilityEnabled: Boolean = false,
        val simList: List<DetectedSim> = emptyList(),
        val amtelSimDetected: Boolean = false,
        val versionName: String = "",
        val versionCode: Int = 0,
        val lastSavedAt: Long? = null,
        val lastBackupAt: Long? = null,
        val overlayEnabled: Boolean = true,
        val overlayCountdownSeconds: Int = SettingsDataStore.DEFAULT_OVERLAY_COUNTDOWN_SECONDS,
        val autoRetryAfterCallInterrupt: Boolean = false,
        val masterSwitchOn: Boolean = false,
        val accountSignedIn: Boolean = false,
        val accountUsername: String? = null,
        val accountFullName: String? = null,
        val automationReadiness: AutomationReadiness = AutomationReadiness.UNCHECKED,
        val updateChecking: Boolean = false,
        val updateMessage: String? = null,
        val availableUpdate: AppUpdate? = null,
        val pinError: String? = null,
        val csvPreviewLoading: Boolean = false,
        val csvPreview: CustomerCsvPreview? = null,
        val csvFileError: CustomerCsvParseResult.Failure? = null,
        val csvImporting: Boolean = false,
        val csvImportResult: CustomerCsvImportResult? = null,
        val onlineApiConfigured: Boolean = BuildConfig.ONLINE_API_BASE_URL.isNotBlank()
    )

    enum class PermissionStatus {
        GRANTED,
        DENIED,
        PERMANENTLY_DENIED
    }
}
