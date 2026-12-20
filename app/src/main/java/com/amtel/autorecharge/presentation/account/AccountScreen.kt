package com.amtel.autorecharge.presentation.account

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.R
import com.amtel.autorecharge.data.online.OnlineDevice
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.SyncAttentionKind
import com.amtel.autorecharge.presentation.components.CasriAvatar
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriDangerButton
import com.amtel.autorecharge.presentation.components.CasriMutedCard
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriReadiness
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.components.CasriStatusPill
import com.amtel.autorecharge.presentation.components.SyncPullToRefresh
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.theme.CasriSpacing

private const val DAY_MS = 24 * 60 * 60 * 1000L

@Composable
fun AccountScreen(viewModel: AccountViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // The app draws edge-to-edge; Account is a detail screen nested in the
                // host Scaffold, so it must claim the status-bar inset itself.
                .statusBarsPadding()
                // Account hides the host bottom bar, so it also owns the navigation inset.
                .navigationBarsPadding()
                // Keep form fields above the keyboard instead of letting it cover them.
                .imePadding()
        ) {
            CasriScreenHeader(
                title = stringResource(R.string.account_title),
                subtitle = stringResource(R.string.account_subtitle),
                leading = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                }
            )
            Box(modifier = Modifier.weight(1f)) {
                when {
                    !state.signedIn -> SignInContent(state, viewModel)
                    state.session?.passwordChangeRequired == true || state.showPasswordChange ->
                        PasswordChangeContent(state, viewModel)
                    else -> SignedInContent(state, viewModel)
                }
            }
        }

        if (state.showAccountSwitchConfirmation) {
            AlertDialog(
                onDismissRequest = viewModel::cancelAccountSwitch,
                title = { Text("Switch operator account?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                        Text("Switching clears this phone's customer, transaction, and payment history. Device settings remain. Finish any active or awaiting-confirmation recharge first.")
                        if (state.pendingOutboxCount > 0) {
                            Text(
                                pluralStringResource(
                                    R.plurals.account_switch_pending_upload_warning,
                                    state.pendingOutboxCount,
                                    state.pendingOutboxCount
                                ),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmAccountSwitch) { Text("Clear and switch") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::cancelAccountSwitch) { Text("Cancel") }
                }
            )
        }

        if (state.showRegisterDeviceInfo) {
            AlertDialog(
                onDismissRequest = viewModel::dismissRegisterDeviceInfo,
                title = { Text(stringResource(R.string.account_devices_register_title)) },
                text = { Text(stringResource(R.string.account_devices_register_body)) },
                confirmButton = {
                    TextButton(onClick = viewModel::dismissRegisterDeviceInfo) {
                        Text(stringResource(R.string.common_ok))
                    }
                }
            )
        }

        state.devicePendingRemoval?.let { device ->
            AlertDialog(
                onDismissRequest = viewModel::cancelRemoveDevice,
                title = { Text(stringResource(R.string.account_devices_remove_title, device.displayName)) },
                text = { Text(stringResource(R.string.account_devices_remove_body)) },
                confirmButton = {
                    CasriDangerButton(
                        text = stringResource(R.string.account_devices_remove_confirm),
                        onClick = viewModel::confirmRemoveDevice,
                        enabled = state.online && !state.busy
                    )
                },
                dismissButton = {
                    TextButton(onClick = viewModel::cancelRemoveDevice) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }

        if (state.showSignOutConfirmation) {
            val work = state.signOutWork
            AlertDialog(
                onDismissRequest = viewModel::cancelSignOut,
                title = { Text(if (work.hasUnstoppableWork) "Sign out with recharge in progress?" else "Sign out?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                        Text("Automatic recharge will be turned off. You can turn it back on after signing in.")
                        if (work.sending > 0) {
                            Text("${work.sending} recharge(s) are being sent right now and cannot be cancelled. Check the Amtel account before retrying.")
                        }
                        if (work.awaitingConfirmation > 0) {
                            Text("${work.awaitingConfirmation} recharge(s) were sent and are waiting for the Amtel confirmation. Do not retry them.")
                        }
                        if (work.queued > 0) {
                            Text("${work.queued} queued recharge(s) will not be sent.")
                        }
                        if (state.syncState.pendingCount > 0) {
                            Text(
                                pluralStringResource(
                                    R.plurals.account_sign_out_pending_upload_warning,
                                    state.syncState.pendingCount,
                                    state.syncState.pendingCount
                                )
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = viewModel::confirmSignOut,
                        enabled = !state.busy
                    ) {
                        Text(stringResource(R.string.common_sign_out))
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::cancelSignOut) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }
    }
}

@Composable
internal fun SignInContent(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    val errors = if (attempted) {
        AccountFormValidation.signIn(identifier, password)
    } else {
        AccountFormValidation.SignInErrors()
    }

    fun submit() {
        attempted = true
        val checked = AccountFormValidation.signIn(identifier, password)
        if (!checked.hasErrors) viewModel.signIn(identifier.trim(), password)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CasriSpacing.Section)
            .padding(top = CasriSpacing.Tight, bottom = CasriSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
    ) {
        if (!state.online) {
            CasriBanner(
                message = stringResource(R.string.account_offline_sign_in),
                tone = CasriBannerTone.WARNING
            )
        }
        if (!state.apiConfigured) {
            CasriBanner(
                message = stringResource(R.string.account_online_unavailable),
                tone = CasriBannerTone.INFO
            )
        }
        state.wipeReason?.let { reason ->
            CasriBanner(message = reason, tone = CasriBannerTone.WARNING)
        }
        if (state.syncState.status == CustomerSyncStatus.NEEDS_ATTENTION) {
            CasriBanner(message = state.syncState.message, tone = CasriBannerTone.WARNING)
        }

        CasriCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (state.online) Icons.Outlined.Lock else Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.size(CasriSpacing.Tight))
                Text(stringResource(R.string.account_sign_in_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                stringResource(R.string.account_sign_in_explainer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.account_username_or_email)) },
                singleLine = true,
                isError = errors.identifier != null,
                supportingText = errors.identifier?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            AccountPasswordField(
                value = password,
                onValueChange = { password = it },
                label = stringResource(R.string.account_password),
                visible = passwordVisible,
                onToggleVisibility = { passwordVisible = !passwordVisible },
                error = errors.password,
                imeAction = ImeAction.Done,
                onDone = { submit() }
            )
            state.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(CasriSpacing.Tight))
            CasriPrimaryButton(
                text = stringResource(if (state.busy) R.string.account_signing_in else R.string.common_sign_in),
                onClick = { submit() },
                enabled = state.apiConfigured && state.online && !state.busy,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(CasriSpacing.Compact))
    }
}

@Composable
internal fun PasswordChangeContent(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
    val required = state.session?.passwordChangeRequired == true
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var currentVisible by remember { mutableStateOf(false) }
    var newVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    val errors = if (attempted) {
        AccountFormValidation.passwordChange(currentPassword, newPassword, confirmPassword)
    } else {
        AccountFormValidation.PasswordChangeErrors()
    }

    fun submit() {
        attempted = true
        val checked = AccountFormValidation.passwordChange(currentPassword, newPassword, confirmPassword)
        if (!checked.hasErrors) viewModel.changePassword(currentPassword, newPassword)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CasriSpacing.Section)
            .padding(top = CasriSpacing.Tight, bottom = CasriSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
    ) {
        if (!state.online) {
            CasriBanner(
                message = stringResource(R.string.account_offline_password),
                tone = CasriBannerTone.WARNING
            )
        }
        CasriCard {
            Text(
                stringResource(
                    if (required) R.string.account_set_password_title
                    else R.string.account_change_password_title
                ),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                stringResource(
                    if (required) R.string.account_set_password_explainer
                    else R.string.account_change_password_explainer
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            AccountPasswordField(
                value = currentPassword,
                onValueChange = { currentPassword = it },
                label = stringResource(R.string.account_current_password),
                visible = currentVisible,
                onToggleVisibility = { currentVisible = !currentVisible },
                error = errors.current
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            AccountPasswordField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = stringResource(R.string.account_new_password),
                visible = newVisible,
                onToggleVisibility = { newVisible = !newVisible },
                error = errors.new
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            AccountPasswordField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = stringResource(R.string.account_confirm_password),
                visible = confirmVisible,
                onToggleVisibility = { confirmVisible = !confirmVisible },
                error = errors.confirm,
                imeAction = ImeAction.Done,
                onDone = { submit() }
            )
            state.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(CasriSpacing.Tight))
            CasriPrimaryButton(
                text = stringResource(if (state.busy) R.string.account_updating else R.string.account_set_password_action),
                onClick = { submit() },
                enabled = state.online && !state.busy,
                modifier = Modifier.fillMaxWidth()
            )
        }
        CasriSecondaryButton(
            text = stringResource(if (required) R.string.common_sign_out else R.string.common_cancel),
            onClick = if (required) viewModel::requestSignOut else viewModel::cancelPasswordChange,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(CasriSpacing.Compact))
    }
}

@Composable
private fun SignedInContent(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
    LaunchedEffect(state.signedIn, state.online, state.session?.deviceId) {
        viewModel.refreshDevices()
    }
    SyncPullToRefresh(state = state.syncState, onRefresh = viewModel::syncNow) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CasriSpacing.Section)
                .padding(top = CasriSpacing.Tight, bottom = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
        ) {
            if (state.syncState.status == CustomerSyncStatus.NEEDS_ATTENTION) {
                CasriBanner(message = state.syncState.message, tone = CasriBannerTone.WARNING)
            }

            AccountDetailsCard(state)
            CustomerSyncCard(state, viewModel)
            DevicesCard(
                state = state,
                viewModel = viewModel
            )
            TextButton(
                onClick = viewModel::startPasswordChange,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.account_change_password_title))
            }
            TextButton(
                onClick = viewModel::requestSignOut,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.common_sign_out))
            }
            Spacer(Modifier.height(CasriSpacing.Compact))
        }
    }
}

@Composable
private fun AccountDetailsCard(state: AccountViewModel.AccountState) {
    val session = state.session
    val displayName = session?.fullName?.takeIf { it.isNotBlank() }
        ?: session?.username
        ?: stringResource(R.string.account_unknown)
    val passwordRequired = session?.passwordChangeRequired == true
    val needsAttention = state.syncState.status == CustomerSyncStatus.NEEDS_ATTENTION
    CasriCard {
        Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CasriAvatar(name = displayName, size = 44.dp)
                Spacer(Modifier.width(CasriSpacing.Tight))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        displayName,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "@${session?.username ?: stringResource(R.string.account_unknown)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CasriStatusPill(
                    text = when {
                        passwordRequired -> stringResource(R.string.account_status_password_required)
                        needsAttention -> stringResource(R.string.account_status_needs_attention)
                        else -> stringResource(R.string.account_status_active)
                    },
                    readiness = if (passwordRequired || needsAttention) {
                        CasriReadiness.NEEDS_ATTENTION
                    } else {
                        CasriReadiness.ALLOWED
                    }
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            DetailLine(
                stringResource(R.string.account_label_email),
                session?.email ?: stringResource(R.string.account_unknown)
            )
            state.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            state.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun DevicesCard(
    state: AccountViewModel.AccountState,
    viewModel: AccountViewModel
) {
    val session = state.session
    val currentDeviceId = session?.deviceId
    val needsAttention = state.syncState.status == CustomerSyncStatus.NEEDS_ATTENTION
    val syncing = state.syncState.status == CustomerSyncStatus.SYNCING
    val connectionLabel = when {
        syncing -> stringResource(R.string.account_sync_status_syncing)
        state.online -> stringResource(R.string.common_online)
        else -> stringResource(R.string.common_offline)
    }
    val connectionColor = when {
        syncing -> MaterialTheme.colorScheme.tertiary
        state.online -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }
    val currentRegistered = DeviceManagementPolicy.currentDeviceRegistered(
        state.devices,
        currentDeviceId
    )
    val thisDeviceName = remember {
        "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android device" }
    }
    val displayedDevices = DeviceManagementPolicy.devicesForDisplay(
        devices = state.devices,
        currentDeviceId = currentDeviceId,
        currentDeviceName = thisDeviceName,
        currentAppVersion = BuildConfig.VERSION_NAME
    )

    CasriCard {
        Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.account_devices_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (state.devicesLoaded) {
                    Text(
                        stringResource(R.string.account_devices_count, state.devices.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(CasriSpacing.Tight))
                }
                Text(
                    connectionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = connectionColor
                )
            }

            if (state.devicesLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        stringResource(R.string.account_devices_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!state.online) {
                Text(
                    stringResource(R.string.account_devices_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            state.devicesError?.let { error ->
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(
                    onClick = viewModel::refreshDevices,
                    enabled = state.online && !state.devicesLoading
                ) {
                    Text(stringResource(R.string.common_retry))
                }
            }

            if (state.devicesLoaded && state.devices.isEmpty() && state.devicesError == null) {
                Text(
                    stringResource(R.string.account_devices_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            displayedDevices.forEach { item ->
                DeviceRow(
                    device = item.device,
                    isCurrent = item.isCurrent,
                    registered = currentRegistered,
                    needsAttention = needsAttention,
                    canRemove = !item.isCurrent && DeviceManagementPolicy.canRemoveDevice(
                        item.device,
                        currentDeviceId,
                        state.online,
                        state.busy
                    ),
                    online = state.online,
                    onRemove = { viewModel.requestRemoveDevice(item.device) }
                )
            }

            if (!currentRegistered &&
                !state.devicesLoading &&
                state.devicesError == null &&
                (currentDeviceId.isNullOrBlank() || state.devicesLoaded)
            ) {
                Text(
                    stringResource(R.string.account_device_not_registered),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                CasriSecondaryButton(
                    text = stringResource(
                        if (state.busy) R.string.account_registering else R.string.account_device_register_this
                    ),
                    onClick = viewModel::reEnrollDevice,
                    enabled = state.online && !state.busy,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val otherDevices = displayedDevices.filter { !it.isCurrent && it.device.id.isNotBlank() }
            val preferredRechargeId = state.preferredRechargeDeviceId
                .takeIf { id -> otherDevices.any { it.device.id == id } }
                .orEmpty()
            if (otherDevices.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    stringResource(R.string.account_recharge_phone_title),
                    style = MaterialTheme.typography.titleSmall
                )
                RechargePhoneChoice(
                    label = stringResource(R.string.account_recharge_phone_automatic),
                    detail = stringResource(R.string.account_recharge_phone_automatic_detail),
                    selected = preferredRechargeId.isBlank(),
                    onClick = { viewModel.setPreferredRechargeDevice("") }
                )
                otherDevices.forEach { item ->
                    RechargePhoneChoice(
                        label = item.device.displayName,
                        detail = stringResource(
                            if (item.device.amtelSendReady) R.string.account_recharge_phone_ready
                            else R.string.account_recharge_phone_not_ready
                        ),
                        selected = preferredRechargeId == item.device.id,
                        onClick = { viewModel.setPreferredRechargeDevice(item.device.id) }
                    )
                }
                Text(
                    stringResource(R.string.account_recharge_phone_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            CasriSecondaryButton(
                text = stringResource(R.string.account_devices_register_another),
                onClick = viewModel::showRegisterDeviceInfo,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                stringResource(R.string.account_devices_scope_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RechargePhoneChoice(
    label: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(if (selected) "✓" else "○", color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(CasriSpacing.Tight))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text(label, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Start)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start
            )
        }
    }
}

@Composable
private fun DeviceRow(
    device: OnlineDevice,
    isCurrent: Boolean,
    registered: Boolean,
    needsAttention: Boolean,
    canRemove: Boolean,
    online: Boolean,
    onRemove: () -> Unit
) {
    val ready = device.amtelSendReady &&
        device.sahalSmsReady &&
        device.mycashSmsReady &&
        device.evcSmsReady
    // This phone's connectivity says nothing about the other devices, so only the current
    // device uses it; the others are judged by their last server contact.
    val stale = device.lastSeenAt?.let { System.currentTimeMillis() - it > DAY_MS } ?: true
    val statusText = when {
        isCurrent && !registered -> stringResource(R.string.account_device_not_registered_status)
        isCurrent && !online -> stringResource(R.string.account_device_offline)
        isCurrent && needsAttention -> stringResource(R.string.account_device_needs_attention)
        !isCurrent && stale -> stringResource(R.string.account_device_offline)
        ready -> stringResource(R.string.account_device_ready)
        else -> stringResource(R.string.account_device_needs_attention)
    }
    CasriMutedCard {
        Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Micro)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    device.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                if (isCurrent) {
                    Text(
                        stringResource(R.string.account_device_this),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                stringResource(R.string.account_device_app_version, device.appVersion),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DetailLine(stringResource(R.string.account_device_status), statusText)
            device.lastSeenAt?.let { lastSeen ->
                Text(
                    stringResource(R.string.account_device_last_active, formatDateTime(lastSeen)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isCurrent) {
                TextButton(onClick = onRemove, enabled = canRemove) {
                    Text(stringResource(R.string.account_device_remove))
                }
            }
        }
    }
}

@Composable
private fun CustomerSyncCard(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
    val sync = state.syncState
    val syncing = sync.status == CustomerSyncStatus.SYNCING
    CasriCard {
        Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.account_sync_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (syncing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            }
            DetailLine(stringResource(R.string.account_sync_status), sync.status.label())
            Text(
                sync.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DetailLine(
                stringResource(R.string.account_sync_pending),
                pluralStringResource(R.plurals.account_sync_pending_changes, sync.pendingCount, sync.pendingCount)
            )
            sync.lastSuccessfulSyncAt?.let { lastSync ->
                DetailLine(stringResource(R.string.account_sync_last), formatDateTime(lastSync))
            }
            CasriPrimaryButton(
                text = stringResource(if (syncing) R.string.common_syncing else R.string.common_sync_now),
                onClick = viewModel::syncNow,
                enabled = sync.canSync && !syncing,
                modifier = Modifier.fillMaxWidth()
            )
            if (sync.blockedCount > 0) {
                TextButton(onClick = viewModel::retryBlockedEvents, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.account_sync_retry_blocked))
                }
            }
            if (sync.status == CustomerSyncStatus.NEEDS_ATTENTION) {
                when (sync.attentionKind) {
                    SyncAttentionKind.DEVICE -> {
                        CasriSecondaryButton(
                            text = stringResource(R.string.account_device_register_this),
                            onClick = viewModel::reEnrollDevice,
                            enabled = state.online && !state.busy,
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Registration reuses the current session; if it expired, sign in again.
                        TextButton(onClick = viewModel::requestSignOut, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.account_sign_in_again))
                        }
                    }
                    SyncAttentionKind.PASSWORD_CHANGE -> TextButton(
                        onClick = viewModel::startPasswordChange,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.account_change_password_title))
                    }
                    SyncAttentionKind.ACCOUNT_ACCESS, SyncAttentionKind.CONFIGURATION -> Unit
                    SyncAttentionKind.AUTHENTICATION -> TextButton(
                        onClick = viewModel::requestSignOut,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.account_sign_in_again))
                    }
                    SyncAttentionKind.INVALID_REQUEST, null -> TextButton(
                        onClick = viewModel::syncNow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.common_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f)
        )
    }
}

/** Shared password field with a show/hide toggle and inline error text. */
@Composable
internal fun AccountPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {}
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = stringResource(
                        if (visible) R.string.common_hide_password else R.string.common_show_password
                    )
                )
            }
        }
    )
}

@Composable
private fun CustomerSyncStatus.label(): String = stringResource(
    when (this) {
        CustomerSyncStatus.OFFLINE -> R.string.account_sync_status_offline
        CustomerSyncStatus.PENDING -> R.string.account_sync_status_pending
        CustomerSyncStatus.SYNCING -> R.string.account_sync_status_syncing
        CustomerSyncStatus.SYNCED -> R.string.account_sync_status_synced
        CustomerSyncStatus.NEEDS_ATTENTION -> R.string.account_sync_status_needs_attention
    }
)
