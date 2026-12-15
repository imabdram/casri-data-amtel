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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
                        }
                        CasriPrimaryButton(text = "Sign out", onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    CasriCard {
                        Text("Sign in for online access", style = MaterialTheme.typography.titleMedium)
                        Text("Enter your username or email and password.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        CasriBanner(message = "Customer sync is being prepared. Your customer and recharge data stays on this phone until sync is enabled.", tone = CasriBannerTone.INFO)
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
    }
}
