package com.amtel.autorecharge.presentation.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.data.local.SettingsDataStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                viewModel.loadSubscriptions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.export(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.import(it) } }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refreshPermissions() }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Version ${state.versionName} (${state.versionCode})", style = MaterialTheme.typography.labelSmall)

            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                OutlinedTextField(
                    value = state.simList.find { it.id == state.subscriptionId }?.label ?: "Select Amtel SIM",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Amtel SIM") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    state.simList.forEach { sim ->
                        DropdownMenuItem(
                            text = { Text(sim.label) },
                            onClick = {
                                viewModel.setSubscriptionId(sim.id)
                                expanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.pin,
                onValueChange = viewModel::setPin,
                label = { Text("Amtel PIN") },
                supportingText = { Text("Leave empty to dial USSD without PIN") },
                modifier = Modifier.fillMaxWidth()
            )

            Column {
                Text("USSD Delay: ${state.ussdDelayMs / 1000}s", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = state.ussdDelayMs.toFloat(),
                    onValueChange = { viewModel.setUssdDelay(it.toInt()) },
                    valueRange = 3000f..15000f,
                    steps = 11
                )
            }

            Column {
                Text(
                    "Manual review window: ${state.externalReviewWindowMs / 60000} min",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    "A matching external recharge pauses automatic sending for review.",
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(
                    value = state.externalReviewWindowMs.toFloat() / 60000f,
                    onValueChange = { viewModel.setExternalReviewWindow((it * 60000f).toInt()) },
                    valueRange = 5f..60f,
                    steps = 10
                )
            }

            SenderField("SAHAL senders", state.sahalSenders, viewModel::setSahalSenders)
            SenderField("MYCASH senders", state.mycashSenders, viewModel::setMycashSenders)
            SenderField("Amtel confirm senders", state.amtelConfirmSenders, viewModel::setAmtelConfirmSenders)
            SenderField("EVC senders", state.evcSenders, viewModel::setEvcSenders)

            Column {
                Text("Theme", style = MaterialTheme.typography.labelMedium)
                SettingsDataStore.ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = state.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) }
                        )
                        Text(mode.name)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { exportLauncher.launch("casri_data_amtel_backup.json") }) {
                    Text("Export Backup")
                }
                Button(onClick = { importLauncher.launch(arrayOf("application/json")) }) {
                    Text("Import Backup")
                }
            }

            Column {
                Text("Permissions", style = MaterialTheme.typography.labelMedium)
                state.permissions.forEach { (permission, granted) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(permission.removePrefix("android.permission."))
                        Text(if (granted) "Granted" else "Denied")
                    }
                }
                Button(
                    onClick = {
                        val permissions = mutableListOf(
                            Manifest.permission.RECEIVE_SMS,
                            Manifest.permission.READ_SMS,
                            Manifest.permission.CALL_PHONE,
                            Manifest.permission.READ_PHONE_STATE
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        permissionLauncher.launch(permissions.toTypedArray())
                    }
                ) {
                    Text("Request Permissions")
                }

                Text(
                    "Overlay permission: ${if (state.overlayPermissionGranted) "Granted" else "Required for the recharge countdown"}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (!state.overlayPermissionGranted) {
                    Button(onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }) {
                        Text("Enable Overlay Permission")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Battery optimization: ${if (state.batteryOptimized) "Enabled" else "Disabled"}")
                TextButton(onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                }) {
                    Text("Disable")
                }
            }
        }
    }
}

@Composable
private fun SenderField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = { Text("Comma-separated sender IDs") },
        modifier = Modifier.fillMaxWidth()
    )
}
