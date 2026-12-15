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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.presentation.components.CasriBanner
import com.amtel.autorecharge.presentation.components.CasriBannerTone
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus

@Composable
fun AccountScreen(viewModel: AccountViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    LaunchedEffect(state.session?.passwordChangeRequired) {
        if (state.session?.passwordChangeRequired == false) {
            currentPassword = ""
            newPassword = ""
            confirmPassword = ""
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CasriScreenHeader(
                title = "Account and sync",
                subtitle = "Online access is optional; local recharge keeps working offline.",
                trailing = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CasriCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(if (state.online) Icons.Outlined.Lock else Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(if (state.online) "Internet available" else "Offline", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (state.signedIn) "Signed in as ${state.session?.username ?: "operator"}"
                                else "Your customers and recharge workflows remain available locally.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                state.error?.let { CasriBanner(message = it, tone = CasriBannerTone.WARNING) }
                state.message?.let { CasriBanner(message = it, tone = CasriBannerTone.SUCCESS) }

                if (state.signedIn) {
                    CasriCard {
                        Text(state.session?.username ?: "Operator account", style = MaterialTheme.typography.titleMedium)
                        Text(state.session?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        if (state.session?.passwordChangeRequired == true) {
                            Text("Change the initial password before continuing.", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(value = currentPassword, onValueChange = { currentPassword = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Initial password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = newPassword, onValueChange = { newPassword = it }, modifier = Modifier.fillMaxWidth(), label = { Text("New password (12+ characters)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Confirm new password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            Spacer(Modifier.height(12.dp))
                            CasriPrimaryButton(
                                text = if (state.busy) "Updating…" else "Change password",
                                onClick = { if (newPassword == confirmPassword) viewModel.changePassword(currentPassword, newPassword) },
                                enabled = state.online && !state.busy && currentPassword.isNotBlank() && newPassword.length >= 12 && confirmPassword == newPassword,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text("This phone is enrolled separately. Its SIM selections stay on this device.", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Sync status: ${state.syncState.status.label()}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = state.syncState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${state.syncState.pendingCount} customer change(s) pending",
                                style = MaterialTheme.typography.bodySmall
                            )
                            state.syncState.lastSuccessfulSyncAt?.let { lastSync ->
                                Text(
                                    text = "Last synced: ${formatDateTime(lastSync)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            CasriPrimaryButton(
                                text = if (state.syncState.status == CustomerSyncStatus.SYNCING) "Syncing…" else "Sync now",
                                onClick = viewModel::syncNow,
                                enabled = state.syncState.canSync && state.syncState.status != CustomerSyncStatus.SYNCING,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (state.syncState.status == CustomerSyncStatus.NEEDS_ATTENTION) {
                                TextButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth()) {
                                    Text("Sign in again")
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        CasriPrimaryButton(text = "Sign out", onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    CasriCard {
                        Text("Sign in for online access", style = MaterialTheme.typography.titleMedium)
                        Text("Enter your username or email and password.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Sync status: ${state.syncState.status.label()} · ${state.syncState.pendingCount} pending",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = state.syncState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        CasriBanner(message = "Customer records stay on this phone until you sign in. Local recharge works without internet.", tone = CasriBannerTone.INFO)
                        Spacer(Modifier.height(12.dp))
                        if (!state.apiConfigured) {
                            CasriBanner(message = "Online service URL is not configured in this app build. Offline app functions are unaffected.", tone = CasriBannerTone.INFO)
                            Spacer(Modifier.height(12.dp))
                        }
                        OutlinedTextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Username or email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation()
                        )
                        Spacer(Modifier.height(14.dp))
                        CasriPrimaryButton(
                            text = if (state.busy) "Signing in…" else "Sign in",
                            onClick = { viewModel.signIn(identifier, password) },
                            enabled = state.apiConfigured && state.online && !state.busy && identifier.isNotBlank() && password.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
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

private fun CustomerSyncStatus.label(): String = when (this) {
    CustomerSyncStatus.OFFLINE -> "Offline"
    CustomerSyncStatus.PENDING -> "Pending"
    CustomerSyncStatus.SYNCING -> "Syncing"
    CustomerSyncStatus.SYNCED -> "Synced"
    CustomerSyncStatus.NEEDS_ATTENTION -> "Needs attention"
}
