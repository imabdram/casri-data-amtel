package com.amtel.autorecharge.presentation.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.components.SyncPullToRefresh
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.theme.CasriSpacing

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
        ) {
            CasriScreenHeader(
                title = "Account",
                subtitle = "Online access is optional; local recharge keeps working offline.",
                trailing = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
            when {
                !state.signedIn -> SignInContent(state, viewModel)
                state.session?.passwordChangeRequired == true -> PasswordChangeContent(state, viewModel)
                else -> SignedInContent(state, viewModel)
            }
        }

        if (state.showAccountSwitchConfirmation) {
            AlertDialog(
                onDismissRequest = viewModel::cancelAccountSwitch,
                title = { Text("Switch operator account?") },
                text = {
                    Text(
                        if (state.pendingOutboxCount > 0) {
                            "Switching clears this phone's customer, transaction, and payment history, including ${state.pendingOutboxCount} unsynced customer change(s). Device settings remain. Finish any active or awaiting-confirmation recharge first."
                        } else {
                            "Switching clears this phone's customer, transaction, and payment history. Device settings remain. Finish any active or awaiting-confirmation recharge first."
                        }
                    )
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmAccountSwitch) { Text("Clear and switch") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::cancelAccountSwitch) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun SignInContent(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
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
            .padding(bottom = CasriSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
    ) {
        if (!state.online) {
            CasriBanner(
                message = "You are offline. Sign-in needs internet, but local recharge keeps working.",
                tone = CasriBannerTone.WARNING
            )
        }
        if (!state.apiConfigured) {
            CasriBanner(
                message = "Online service URL is not configured in this app build. Offline app functions are unaffected.",
                tone = CasriBannerTone.INFO
            )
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
                Text("Sign in", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "Sign in to sync customer records across your authorized phones. Local recharge still works offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Username or email") },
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
                label = "Password",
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
                text = if (state.busy) "Signing in…" else "Sign in",
                onClick = { submit() },
                enabled = state.apiConfigured && state.online && !state.busy,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(CasriSpacing.Compact))
    }
}

@Composable
private fun PasswordChangeContent(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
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
            .padding(bottom = CasriSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
    ) {
        if (!state.online) {
            CasriBanner(
                message = "You are offline. Password changes need internet.",
                tone = CasriBannerTone.WARNING
            )
        }
        CasriCard {
            Text("Set your password", style = MaterialTheme.typography.titleMedium)
            Text(
                "Your account uses an initial password. Choose a new one before syncing customers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            AccountPasswordField(
                value = currentPassword,
                onValueChange = { currentPassword = it },
                label = "Current or initial password",
                visible = currentVisible,
                onToggleVisibility = { currentVisible = !currentVisible },
                error = errors.current
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            AccountPasswordField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = "New password (10+ characters)",
                visible = newVisible,
                onToggleVisibility = { newVisible = !newVisible },
                error = errors.new
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            AccountPasswordField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = "Confirm new password",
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
                text = if (state.busy) "Updating…" else "Set password",
                onClick = { submit() },
                enabled = state.online && !state.busy,
                modifier = Modifier.fillMaxWidth()
            )
        }
        CasriSecondaryButton(
            text = "Sign out",
            onClick = viewModel::signOut,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(CasriSpacing.Compact))
    }
}

@Composable
private fun SignedInContent(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
    SyncPullToRefresh(state = state.syncState, onRefresh = viewModel::syncNow) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CasriSpacing.Section)
                .padding(bottom = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
        ) {
            if (state.syncState.status == CustomerSyncStatus.NEEDS_ATTENTION) {
                CasriBanner(message = state.syncState.message, tone = CasriBannerTone.WARNING)
            }

            AccountDetailsCard(state, viewModel)
            ThisPhoneCard(state, viewModel)
            CustomerSyncCard(state, viewModel)
            Spacer(Modifier.height(CasriSpacing.Compact))
        }
    }
}

@Composable
private fun AccountDetailsCard(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
    val session = state.session
    CasriCard {
        Text("Account", style = MaterialTheme.typography.titleMedium)
        DetailLine("Username", session?.username ?: "Unknown")
        DetailLine("Email", session?.email ?: "Unknown")
        DetailLine(
            "Status",
            when {
                session?.passwordChangeRequired == true -> "Password change required"
                state.syncState.status == CustomerSyncStatus.NEEDS_ATTENTION -> "Needs attention"
                else -> "Active"
            }
        )
        state.message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        state.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(CasriSpacing.Tight))
        CasriSecondaryButton(
            text = "Sign out",
            onClick = viewModel::signOut,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ThisPhoneCard(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
    val session = state.session
    val enrolled = !session?.deviceId.isNullOrBlank()
    val needsAttention = state.syncState.status == CustomerSyncStatus.NEEDS_ATTENTION
    val deviceStatus = when {
        needsAttention -> "Needs attention"
        enrolled -> "Enrolled"
        else -> "Not enrolled"
    }
    CasriCard {
        Text("This phone", style = MaterialTheme.typography.titleMedium)
        DetailLine("Device status", deviceStatus)
        Text(
            "This phone is registered separately. SIM selections and local data stay on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if ((!enrolled || needsAttention) && session?.passwordChangeRequired != true) {
            Spacer(Modifier.height(CasriSpacing.Tight))
            CasriSecondaryButton(
                text = if (state.busy) "Registering…" else "Re-enroll this phone",
                onClick = viewModel::reEnrollDevice,
                enabled = state.online && !state.busy,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CustomerSyncCard(state: AccountViewModel.AccountState, viewModel: AccountViewModel) {
    val sync = state.syncState
    val syncing = sync.status == CustomerSyncStatus.SYNCING
    CasriCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Customer sync",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            if (syncing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                IconButton(
                    onClick = viewModel::syncNow,
                    enabled = sync.canSync && !syncing
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Sync now")
                }
            }
        }
        DetailLine("Sync status", sync.status.label())
        Text(
            sync.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DetailLine("Pending", "${sync.pendingCount} customer change(s)")
        sync.lastSuccessfulSyncAt?.let { lastSync ->
            DetailLine("Last synced", formatDateTime(lastSync))
        }
        Spacer(Modifier.height(CasriSpacing.Tight))
        CasriPrimaryButton(
            text = if (syncing) "Syncing…" else "Sync now",
            onClick = viewModel::syncNow,
            enabled = sync.canSync && !syncing,
            modifier = Modifier.fillMaxWidth()
        )
        if (sync.status == CustomerSyncStatus.NEEDS_ATTENTION) {
            TextButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth()) {
                Text("Sign in again")
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = MaterialTheme.typography.bodySmall)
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
                    contentDescription = if (visible) "Hide password" else "Show password"
                )
            }
        }
    )
}

private fun CustomerSyncStatus.label(): String = when (this) {
    CustomerSyncStatus.OFFLINE -> "Offline"
    CustomerSyncStatus.PENDING -> "Pending"
    CustomerSyncStatus.SYNCING -> "Syncing"
    CustomerSyncStatus.SYNCED -> "Synced"
    CustomerSyncStatus.NEEDS_ATTENTION -> "Needs attention"
}
