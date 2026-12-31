package com.amtel.autorecharge.presentation.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.R
import com.amtel.autorecharge.data.local.AmtelSimReadiness
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.ussd.PaymentSmsSource
import com.amtel.autorecharge.domain.ussd.SimSelectionPolicy
import com.amtel.autorecharge.data.update.AppUpdate
import com.amtel.autorecharge.domain.automation.AutomationReadinessStatus
import com.amtel.autorecharge.presentation.components.BackgroundOperationGuidance
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.components.CasriSegment
import com.amtel.autorecharge.presentation.components.CasriSegmentedControl
import com.amtel.autorecharge.presentation.components.SettingsSection
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.theme.CasriSizes
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import com.amtel.autorecharge.presentation.theme.CasriTheme
import kotlin.math.roundToInt

private data class PermissionUi(
    val permission: String,
    val title: String,
    val description: String,
    val why: String,
    val icon: ImageVector
)

private val permissionItems = buildList {
    add(
        PermissionUi(
            permission = Manifest.permission.RECEIVE_SMS,
            title = "Receive SMS",
            description = "Allows the app to receive recharge confirmation messages.",
            why = "Detects incoming recharge and payment notifications.",
            icon = Icons.AutoMirrored.Outlined.Message
        )
    )
    add(
        PermissionUi(
            permission = Manifest.permission.READ_SMS,
            title = "Read SMS",
            description = "Allows the app to read supported recharge messages.",
            why = "Identifies recharge amounts, phone numbers, and transaction status.",
            icon = Icons.Outlined.MailOutline
        )
    )
    add(
        PermissionUi(
            permission = Manifest.permission.CALL_PHONE,
            title = "Make phone calls",
            description = "Allows the app to initiate USSD operations.",
            why = "Sends recharge requests using your selected Amtel SIM.",
            icon = Icons.Outlined.Phone
        )
    )
    add(
        PermissionUi(
            permission = Manifest.permission.READ_PHONE_STATE,
            title = "Read phone status",
            description = "Allows the app to identify the selected SIM and monitor SIM availability.",
            why = "Helps ensure recharge requests use the correct SIM.",
            icon = Icons.Outlined.Smartphone
        )
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(
            PermissionUi(
                permission = Manifest.permission.POST_NOTIFICATIONS,
                title = "Notifications",
                description = "Allows the app to show recharge updates and important alerts.",
                why = "Keeps you informed about recharge activity and automation status.",
                icon = Icons.Outlined.Notifications
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAccount: () -> Unit = {},
    onOpenDebt: () -> Unit = {},
    reselectSignal: Long = 0L
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context as? Activity }
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()

    // Tapping the Settings tab again returns the page to its top.
    var handledReselect by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(reselectSignal) {
        if (reselectSignal > handledReselect) {
            handledReselect = reselectSignal
            scrollState.animateScrollTo(0)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                activity?.let(viewModel::refreshPermissions)
                viewModel.loadSubscriptions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.loadSubscriptions()
    }

    LaunchedEffect(state.lastSavedAt) {
        if (state.lastSavedAt != null) {
            snackbarHostState.showSnackbar("Changes saved")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.export(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.import(it) } }

    val csvImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.previewCsvImport(it) } }

    val csvSampleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { sampleUri ->
            context.contentResolver.openOutputStream(sampleUri)?.use { output ->
                output.write(CUSTOMER_CSV_SAMPLE.toByteArray(Charsets.UTF_8))
            }
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(viewModel::exportCustomersCsv) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { activity?.let(viewModel::refreshPermissions) }

    fun launchPermissions(permissions: List<String>) {
        if (permissions.isNotEmpty()) {
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    fun requestAllMissing() {
        launchPermissions(permissionItems.map { it.permission }.filter { permission ->
            state.permissions[permission] != SettingsViewModel.PermissionStatus.GRANTED
        })
    }

    fun openAppSettings() {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        )
    }

    fun openOverlaySettings() {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        )
    }

    fun openAccessibilitySettings() {
        try {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: android.content.ActivityNotFoundException) {
            openAppSettings()
        }
    }

    fun openBatterySettings(): Boolean =
        com.amtel.autorecharge.presentation.components.BatterySettingsLauncher.open(context)

    var simMenuExpanded by remember { mutableStateOf(false) }
    var paymentSimMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            CasriScreenHeader(
                title = "Settings"
                            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = CasriSpacing.Section)
                    .padding(bottom = CasriSpacing.Hero),
                verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
            ) {
                SettingsSection(
                    title = state.accountFullName?.takeIf { state.accountSignedIn && it.isNotBlank() }
                        ?: stringResource(R.string.settings_online_account_title),
                    icon = Icons.Outlined.Person,
                    collapsible = false
                ) {
                    if (!state.onlineApiConfigured) {
                        CasriBanner(
                            message = stringResource(R.string.settings_online_unavailable),
                            tone = CasriBannerTone.WARNING
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Person, contentDescription = null)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.accountSignedIn) {
                                    state.accountFullName?.takeIf { it.isNotBlank() }
                                        ?: state.accountUsername
                                        ?: stringResource(R.string.settings_operator_fallback)
                                } else {
                                    stringResource(R.string.settings_online_signed_out)
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (state.accountSignedIn && !state.accountUsername.isNullOrBlank()) {
                                    "@${state.accountUsername}"
                                } else {
                                    stringResource(R.string.settings_online_optional)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    CasriPrimaryButton(
                        text = stringResource(if (state.accountSignedIn) R.string.settings_online_manage else R.string.common_sign_in),
                        onClick = onOpenAccount,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                CasriCard(contentPadding = PaddingValues(CasriSpacing.Screen)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_debt_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.settings_debt_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenDebt) {
                            Text(stringResource(R.string.settings_debt_action))
                        }
                    }
                }
                SettingsSection(
                    title = "SIM Cards",
                    icon = Icons.Outlined.SimCard,
                    subtitle = "Amtel SIM, payment SMS source, and Amtel PIN",
                    initiallyExpanded = false
                ) {
                    SimCardContent(
                        state = state,
                        menuExpanded = simMenuExpanded,
                        onMenuExpandedChange = {
                            if (it) viewModel.loadSubscriptions()
                            simMenuExpanded = it
                        },
                        onSelectSim = viewModel::setSubscriptionId,
                        onNotOnDeviceChange = viewModel::setAmtelSimNotOnDevice
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    PaymentSmsSimContent(
                        state = state,
                        menuExpanded = paymentSimMenuExpanded,
                        onMenuExpandedChange = {
                            if (it) viewModel.loadSubscriptions()
                            paymentSimMenuExpanded = it
                        },
                        onSelectSim = viewModel::setPaymentSmsSubscriptionId
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    PinSectionContent(
                        pin = state.pin,
                        pinError = state.pinError,
                        onPinChange = viewModel::setPin
                    )
                }
                SettingsSection(
                    title = "App lock",
                    icon = Icons.Outlined.Lock,
                    subtitle = "Require a PIN when opening the app",
                    initiallyExpanded = false
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App lock", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (state.appLockPin.isBlank()) {
                                    "Set a PIN below to turn on the app lock."
                                } else {
                                    "Ask for the PIN when the app opens."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.appLockEnabled && state.appLockPin.isNotBlank(),
                            onCheckedChange = viewModel::setAppLockEnabled,
                            enabled = state.appLockPin.isNotBlank()
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    PinSectionContent(
                        pin = state.appLockPin,
                        pinError = state.appLockPinError,
                        onPinChange = viewModel::setAppLockPin,
                        label = "App lock PIN",
                        emptyHelp = "Leave empty to disable the app lock."
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use biometrics", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Use fingerprint or face unlock when supported. PIN remains available.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.appLockBiometrics,
                            onCheckedChange = viewModel::setAppLockBiometrics,
                            enabled = state.appLockPin.isNotBlank() && state.appLockEnabled
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Lock after inactivity",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            ValueBadge(formatAppLockTimeout(state.appLockTimeoutMs))
                        }
                        Text(
                            "The app locks when it stays open without interaction for this long. " +
                                "Leaving the app still locks it immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val timeoutOptions = SettingsDataStore.APP_LOCK_TIMEOUT_OPTIONS_MS
                        val selectedIndex = timeoutOptions
                            .indexOf(state.appLockTimeoutMs)
                            .coerceAtLeast(0)
                        var sliderIndex by remember(selectedIndex) {
                            mutableStateOf(selectedIndex.toFloat())
                        }
                        Slider(
                            value = sliderIndex,
                            onValueChange = { sliderIndex = it },
                            onValueChangeFinished = {
                                val index = sliderIndex.roundToInt().coerceIn(timeoutOptions.indices)
                                viewModel.setAppLockTimeout(timeoutOptions[index])
                            },
                            valueRange = 0f..(timeoutOptions.size - 1).toFloat(),
                            steps = (timeoutOptions.size - 2).coerceAtLeast(0),
                            enabled = state.appLockPin.isNotBlank() && state.appLockEnabled
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            SliderEdge(formatAppLockTimeout(timeoutOptions.first()))
                            Spacer(Modifier.weight(1f))
                            SliderEdge(formatAppLockTimeout(timeoutOptions.last()))
                        }
                    }
                }

                SettingsSection(
                    title = "Permissions & background",
                    icon = Icons.Outlined.Security,
                    subtitle = "App permissions, overlay, and battery optimization",
                    initiallyExpanded = false
                ) {
                    PermissionsContent(
                        state = state,
                        onAllow = { launchPermissions(listOf(it)) },
                        onOpenSettings = ::openAppSettings,
                        onRequestAll = ::requestAllMissing
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    BackgroundOperationContent(
                        state = state,
                        onOverlayEnabledChange = viewModel::setOverlayEnabled,
                        onOpenOverlaySettings = ::openOverlaySettings,
                        onOpenAccessibilitySettings = ::openAccessibilitySettings,
                        onOpenBatterySettings = ::openBatterySettings
                    )
                }

                SettingsSection(
                    title = "Overlay countdown",
                    icon = Icons.Outlined.Tune,
                    subtitle = "Seconds to cancel before a recharge is sent",
                    initiallyExpanded = false
                ) {
                    CasriSegmentedControl(
                        options = SettingsDataStore.OVERLAY_COUNTDOWN_OPTIONS_SECONDS.map { seconds ->
                            CasriSegment(
                                value = seconds,
                                label = if (seconds == 0) "Off" else "$seconds s"
                            )
                        },
                        selected = state.overlayCountdownSeconds,
                        onSelect = viewModel::setOverlayCountdownSeconds,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = when (state.overlayCountdownSeconds) {
                            0 -> "No countdown: the recharge is sent immediately after it is queued."
                            5 -> "The overlay shows for 5 seconds and can be cancelled in that time."
                            else -> "The overlay shows for 10 seconds and can be cancelled in that time."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "The overlay itself is turned on or off under Permissions & background.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                RechargeAutomationSection(state = state, viewModel = viewModel)

                BackupSection(
                    state = state,
                    onExport = { exportLauncher.launch("casri_data_amtel_backup.json") },
                    onImport = { importLauncher.launch(arrayOf("application/json")) }
                )

                CustomerImportSection(
                    onImport = {
                        csvImportLauncher.launch(
                            arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/csv")
                        )
                    },
                    onDownloadSample = { csvSampleLauncher.launch("customers_sample.csv") },
                    onExport = { csvExportLauncher.launch("customers.csv") }
                )

                AppearanceSection(state = state, viewModel = viewModel)

                AppInfoSection(
                    state = state,
                    onCheckForUpdates = viewModel::checkForUpdates,
                    onDownloadUpdate = viewModel::downloadUpdate
                )
            }
        }
    }

    if (state.csvPreviewLoading || state.csvPreview != null ||
        state.csvFileError != null || state.csvImportResult != null
    ) {
        CustomerCsvImportDialog(
            loading = state.csvPreviewLoading,
            preview = state.csvPreview,
            fileError = state.csvFileError,
            importing = state.csvImporting,
            result = state.csvImportResult,
            onConfirm = viewModel::confirmCsvImport,
            onDismiss = viewModel::dismissCsvImport
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimCardContent(
    state: SettingsViewModel.SettingsState,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onSelectSim: (Int) -> Unit,
    onNotOnDeviceChange: (Boolean) -> Unit
) {
    val selectedSim = state.simList.find { it.subscriptionId == state.subscriptionId }
    val detectedIds = state.simList.map { it.subscriptionId }.toSet()
    val readiness = AmtelSimReadiness.status(
        state.subscriptionId,
        state.amtelSimNotOnDevice,
        detectedIds
    )
    val canSend = SimSelectionPolicy.isAmtelSendReady(
        state.subscriptionId,
        state.amtelSimNotOnDevice,
        state.simList
    )

    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
        ExposedDropdownMenuBox(
            expanded = menuExpanded,
            onExpandedChange = onMenuExpandedChange,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = when {
                    state.amtelSimNotOnDevice -> "Not on this phone"
                    selectedSim != null -> selectedSim.label
                    state.subscriptionId >= 0 -> "Selected SIM is no longer detected"
                    else -> "Select Amtel SIM"
                },
                onValueChange = {},
                readOnly = true,
                label = { Text("Amtel SIM") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor()
            )
            ExposedDropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { onMenuExpandedChange(false) }
            ) {
                if (state.simList.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No SIM detected. Allow phone access.") },
                        onClick = { onMenuExpandedChange(false) }
                    )
                }
                state.simList.forEach { sim ->
                    DropdownMenuItem(
                        text = { Text(sim.label) },
                        onClick = {
                            onSelectSim(sim.subscriptionId)
                            onMenuExpandedChange(false)
                        }
                    )
                }
            }
        }

        Text(
            text = if (canSend) {
                "This phone can send Amtel recharges."
            } else {
                "This phone cannot send Amtel recharges: $readiness."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (canSend) CasriTheme.colors.success else CasriTheme.colors.warning
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Amtel SIM is not on this phone", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Recharges stay disabled, but SMS monitoring continues.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = state.amtelSimNotOnDevice,
                onCheckedChange = onNotOnDeviceChange
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentSmsSimContent(
    state: SettingsViewModel.SettingsState,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onSelectSim: (Int) -> Unit
) {
    val selected = state.simList.find { it.subscriptionId == state.paymentSmsSubscriptionId }
    val selectionLabel = when (state.paymentSmsSubscriptionId) {
        PaymentSmsSource.BOTH_SIMS -> "Both SIMs"
        PaymentSmsSource.NOT_ON_DEVICE -> "Not on this phone"
        else -> selected?.label ?: "Select payment SMS source"
    }
    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
        ExposedDropdownMenuBox(
            expanded = menuExpanded,
            onExpandedChange = onMenuExpandedChange,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectionLabel,
                onValueChange = {},
                readOnly = true,
                label = { Text("Payment SMS source") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor()
            )
            ExposedDropdownMenu(expanded = menuExpanded, onDismissRequest = { onMenuExpandedChange(false) }) {
                state.simList.forEach { sim ->
                    DropdownMenuItem(
                        text = { Text(sim.label) },
                        onClick = { onSelectSim(sim.subscriptionId); onMenuExpandedChange(false) }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Not on this phone") },
                    onClick = { onSelectSim(PaymentSmsSource.NOT_ON_DEVICE); onMenuExpandedChange(false) }
                )
                if (SimSelectionPolicy.showBothSimsOption(state.amtelSimDetected)) {
                    DropdownMenuItem(
                        text = { Text("Both SIMs") },
                        onClick = { onSelectSim(PaymentSmsSource.BOTH_SIMS); onMenuExpandedChange(false) }
                    )
                }
            }
        }
        Text(
            text = when {
                state.paymentSmsSubscriptionId == PaymentSmsSource.NOT_ON_DEVICE ->
                    "SMS monitoring stays active on this phone. The payment SIM is elsewhere."
                state.paymentSmsSubscriptionId == PaymentSmsSource.BOTH_SIMS ->
                    "Trusted payment messages from both SIMs are accepted."
                selected != null ->
                    "Payment messages are accepted from ${selected.label}."
                else ->
                    "The selected SIM is not currently available. SMS monitoring remains active."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionsContent(
    state: SettingsViewModel.SettingsState,
    onAllow: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onRequestAll: () -> Unit
) {
    val grantedCount = permissionItems.count {
        state.permissions[it.permission] == SettingsViewModel.PermissionStatus.GRANTED
    }
    val total = permissionItems.size
    val allGranted = grantedCount == total
    val anyPermanent = permissionItems.any {
        state.permissions[it.permission] == SettingsViewModel.PermissionStatus.PERMANENTLY_DENIED
    }

    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)) {
        val (tone: CasriBannerTone, summary: String) = when {
            allGranted -> CasriBannerTone.SUCCESS to "All permissions enabled."
            anyPermanent -> CasriBannerTone.ERROR to "Action required: some permissions are permanently disabled."
            else -> CasriBannerTone.WARNING to "$grantedCount of $total permissions enabled."
        }
        CasriBanner(
            tone = tone,
            message = summary,
            modifier = Modifier.padding(top = CasriSpacing.Compact)
        )

        val readiness = state.automationReadiness
        val readinessTone = when (readiness.status) {
            AutomationReadinessStatus.READY -> CasriBannerTone.SUCCESS
            AutomationReadinessStatus.PAUSED -> CasriBannerTone.INFO
            AutomationReadinessStatus.ACTION_NEEDED -> CasriBannerTone.WARNING
        }
        val readinessMessage = when (readiness.status) {
            AutomationReadinessStatus.READY ->
                "Automation readiness: Ready. Automatic recharge can run."
            AutomationReadinessStatus.PAUSED ->
                "Automation readiness: Paused. Turn on automatic recharge to run it."
            AutomationReadinessStatus.ACTION_NEEDED ->
                "Automation readiness: Action needed. Missing: ${
                    readiness.missing.joinToString { it.label }
                }."
        }
        CasriBanner(
            tone = readinessTone,
            message = readinessMessage,
            modifier = Modifier.padding(top = CasriSpacing.Tight)
        )

        permissionItems.forEachIndexed { index, item ->
            PermissionItem(
                item = item,
                status = state.permissions[item.permission]
                    ?: SettingsViewModel.PermissionStatus.PERMANENTLY_DENIED,
                onAllow = { onAllow(item.permission) },
                onOpenSettings = onOpenSettings
            )
            if (index < permissionItems.lastIndex) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
            }
        }

        if (!allGranted) {
            CasriPrimaryButton(
                text = "Enable Required Permissions",
                onClick = onRequestAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = CasriSpacing.Compact)
            )
        }
    }
}

@Composable
private fun PermissionItem(
    item: PermissionUi,
    status: SettingsViewModel.PermissionStatus,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(vertical = CasriSpacing.Compact),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(CasriSizes.IconSmall)
                )
            }
            Spacer(Modifier.width(CasriSpacing.Compact))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(CasriSpacing.Tight))
                    PermissionStatusChip(status)
                }
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.why,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
                when (status) {
                    SettingsViewModel.PermissionStatus.GRANTED -> Unit
                    SettingsViewModel.PermissionStatus.DENIED -> TextButton(
                        onClick = onAllow,
                        modifier = Modifier.padding(top = 2.dp)
                    ) { Text("Allow") }

                    SettingsViewModel.PermissionStatus.PERMANENTLY_DENIED -> TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.padding(top = 2.dp)
                    ) { Text("Open settings") }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusChip(status: SettingsViewModel.PermissionStatus) {
    val semantic = CasriTheme.colors
    val visual = when (status) {
        SettingsViewModel.PermissionStatus.GRANTED ->
            PermissionChipVisual(
                "Allowed", Icons.Default.CheckCircle, semantic.successContainer, semantic.success
            )

        SettingsViewModel.PermissionStatus.DENIED ->
            PermissionChipVisual(
                "Not allowed", Icons.Default.Warning,
                MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer
            )

        SettingsViewModel.PermissionStatus.PERMANENTLY_DENIED ->
            PermissionChipVisual(
                "Action required",
                Icons.Default.Warning,
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer
            )
    }
    Surface(
        shape = RoundedCornerShape(CasriSizes.PillCorner),
        color = visual.container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = visual.content,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = visual.label,
                style = MaterialTheme.typography.labelSmall,
                color = visual.content
            )
        }
    }
}

@Composable
internal fun PinSectionContent(
    pin: String,
    pinError: String?,
    onPinChange: (String) -> Unit,
    label: String = "Amtel PIN",
    emptyHelp: String = "Leave empty to dial USSD without PIN."
) {
    var localPin by remember { mutableStateOf(pin) }
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(pin, isFocused) {
        if (!isFocused) localPin = pin
    }
    var pinVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = localPin,
        onValueChange = {
            localPin = it
            onPinChange(it)
        },
        label = { Text(label) },
        singleLine = true,
        isError = pinError != null,
        visualTransformation = if (pinVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        trailingIcon = {
            IconButton(onClick = { pinVisible = !pinVisible }) {
                Icon(
                    imageVector = if (pinVisible) {
                        Icons.Outlined.VisibilityOff
                    } else {
                        Icons.Outlined.Visibility
                    },
                    contentDescription = if (pinVisible) "Hide PIN" else "Show PIN"
                )
            }
        },
        supportingText = {
            Text(pinError ?: emptyHelp)
        },
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
    )
}

@Composable
private fun RechargeAutomationSection(
    state: SettingsViewModel.SettingsState,
    viewModel: SettingsViewModel
) {
    SettingsSection(
        title = "Recharge timing",
        icon = Icons.Outlined.Tune,
        subtitle = "USSD delay and manual review window",
        initiallyExpanded = false
    ) {
        Column {

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "USSD delay",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                ValueBadge("${state.ussdDelayMs / 1000} seconds")
            }
            Text(
                text = "Waiting time before the next USSD action.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = state.ussdDelayMs.toFloat(),
                onValueChange = { viewModel.setUssdDelay(it.toInt()) },
                valueRange = 3000f..15000f,
                steps = 11
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                SliderEdge("3 s")
                Spacer(Modifier.weight(1f))
                SliderEdge("15 s")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Manual review window",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                ValueBadge("${state.externalReviewWindowMs / 60000} minutes")
            }
            Text(
                text = "Pause automatic recharges when this customer was recharged recently. Requests within this period need your approval.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = state.externalReviewWindowMs.toFloat() / 60000f,
                onValueChange = { viewModel.setExternalReviewWindow((it * 60000f).toInt()) },
                valueRange = 5f..60f,
                steps = 10
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                SliderEdge("5 min")
                Spacer(Modifier.weight(1f))
                SliderEdge("60 min")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = CasriSpacing.Tight)) {
                Text(
                    text = "Auto-retry after interrupted call",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = if (state.autoRetryAfterCallInterrupt) {
                        "After a call drops an active USSD, wait for the call to end and retry once. May recharge twice if the confirmation SMS is late."
                    } else {
                        "Safe default: mark dropped USSD as Check balance and move on. Calls before sending always wait and auto-send."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = state.autoRetryAfterCallInterrupt,
                onCheckedChange = viewModel::setAutoRetryAfterCallInterrupt
            )
        }
    }
}

@Composable
private fun BackupSection(
    state: SettingsViewModel.SettingsState,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    SettingsSection(
        title = "Data backup",
        icon = Icons.Outlined.CloudUpload,
        subtitle = "Save or restore app data.",
        initiallyExpanded = false
    ) {
        Text(
            text = if (state.lastBackupAt != null) {
                "Last backup: ${formatDateTime(state.lastBackupAt)}"
            } else {
                "No backup yet — export one to keep your data safe."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (state.lastBackupAt != null) CasriTheme.colors.success else CasriTheme.colors.warning
        )
        Row(horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)) {
            CasriPrimaryButton(
                text = "Export backup",
                onClick = onExport,
                icon = Icons.Outlined.CloudUpload,
                modifier = Modifier.weight(1f)
            )
            CasriSecondaryButton(
                text = "Import backup",
                onClick = onImport,
                icon = Icons.Outlined.CloudDownload,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CustomerImportSection(
    onImport: () -> Unit,
    onDownloadSample: () -> Unit,
    onExport: () -> Unit
) {
    SettingsSection(
        title = "Import customers",
        icon = Icons.Outlined.CloudDownload,
        subtitle = "Add customers from a CSV file.",
        initiallyExpanded = false
    ) {
        Text(
            text = stringResource(R.string.csv_import_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CasriPrimaryButton(
            text = stringResource(R.string.csv_import_action),
            onClick = onImport,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.align(Alignment.Start),
            horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            TextButton(onClick = onDownloadSample) {
                Text("Download sample")
            }
            TextButton(onClick = onExport) {
                Text("Export customers")
            }
        }
    }
}

private const val CUSTOMER_CSV_SAMPLE =
    "name,paying_number,recharge_number,plan,paying_number2,enabled\n" +
        "Example Customer,0612345678,0618765432,Bulaal,,true\n"

@Composable
private fun AppearanceSection(
    state: SettingsViewModel.SettingsState,
    viewModel: SettingsViewModel
) {
    SettingsSection(
        title = "Appearance",
        icon = Icons.Outlined.Palette,
        subtitle = "Customize how the application looks.",
        initiallyExpanded = false
    ) {
        val options = listOf(
            SettingsDataStore.ThemeMode.LIGHT to "Light",
            SettingsDataStore.ThemeMode.DARK to "Dark",
            SettingsDataStore.ThemeMode.SYSTEM to "System Default"
        )
        options.forEach { (mode, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = state.themeMode == mode,
                    onClick = { viewModel.setThemeMode(mode) }
                )
                Spacer(Modifier.width(CasriSpacing.Tight))
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun BackgroundOperationContent(
    state: SettingsViewModel.SettingsState,
    onOverlayEnabledChange: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenBatterySettings: () -> Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = CasriSpacing.Compact),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recharge countdown overlay",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Shows a 5-second cancel window before each recharge. Turn off to send recharges immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = state.overlayEnabled, onCheckedChange = onOverlayEnabledChange)
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            modifier = Modifier.padding(vertical = CasriSpacing.Compact)
        )

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Overlay permission",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                if (state.overlayPermissionGranted) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = CasriTheme.colors.success,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Allowed",
                        style = MaterialTheme.typography.labelMedium,
                        color = CasriTheme.colors.success
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Not allowed",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Text(
                text = "Required to display the recharge countdown over other apps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!state.overlayPermissionGranted) {
                TextButton(onClick = onOpenOverlaySettings) { Text("Enable Overlay Permission") }
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            modifier = Modifier.padding(vertical = CasriSpacing.Compact)
        )

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "USSD dialog confirmation (optional)",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                if (state.ussdDialogAccessibilityEnabled) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = CasriTheme.colors.success,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Enabled",
                        style = MaterialTheme.typography.labelMedium,
                        color = CasriTheme.colors.success
                    )
                } else {
                    Text(
                        text = "Optional",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "Reads the USSD result dialog to confirm a recharge before the SMS arrives, then clicks OK. It does nothing until the recharge queue arms a transaction.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onOpenAccessibilitySettings) {
                Text("Open accessibility settings")
            }
            Text(
                text = "Go to Android Settings → Accessibility → casri data amtel and enable the service.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            modifier = Modifier.padding(vertical = CasriSpacing.Compact)
        )

        BackgroundOperationGuidance(
            batteryExempt = !state.batteryOptimized,
            onOpenBatterySettings = onOpenBatterySettings
        )
    }
}

@Composable
private fun AppInfoSection(
    state: SettingsViewModel.SettingsState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (AppUpdate) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = CasriSpacing.Section),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "casri data amtel",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Version ${state.versionName}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        state.updateMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.availableUpdate != null) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = CasriSpacing.Tight)
            )
        }
        val availableUpdate = state.availableUpdate
        if (availableUpdate != null) {
            CasriPrimaryButton(
                text = "Download update",
                onClick = { onDownloadUpdate(availableUpdate) },
                modifier = Modifier.padding(top = CasriSpacing.Tight)
            )
        } else {
            CasriSecondaryButton(
                text = if (state.updateChecking) "Checking…" else "Check for updates",
                onClick = onCheckForUpdates,
                enabled = !state.updateChecking,
                modifier = Modifier.padding(top = CasriSpacing.Tight)
            )
            if (state.updateChecking) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(top = CasriSpacing.Tight).size(CasriSizes.IconSmall),
                    strokeWidth = 2.dp
                )
            }
        }
    }
}

@Composable
private fun ValueBadge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun SliderEdge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun formatAppLockTimeout(timeoutMs: Long): String {
    val totalSeconds = (timeoutMs / 1000).toInt()
    return when {
        totalSeconds < 60 -> "$totalSeconds seconds"
        totalSeconds % 60 == 0 -> {
            val minutes = totalSeconds / 60
            if (minutes == 1) "1 minute" else "$minutes minutes"
        }
        else -> "${totalSeconds / 60} min ${totalSeconds % 60} s"
    }
}

private data class PermissionChipVisual(
    val label: String,
    val icon: ImageVector,
    val container: Color,
    val content: Color
)
