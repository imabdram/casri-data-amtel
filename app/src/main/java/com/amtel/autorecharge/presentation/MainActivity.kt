package com.amtel.autorecharge.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.presentation.navigation.AppNavHost
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import com.amtel.autorecharge.presentation.theme.ThemeViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by hiltViewModel<ThemeViewModel>()
                .themeMode
                .collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                SettingsDataStore.ThemeMode.LIGHT -> false
                SettingsDataStore.ThemeMode.DARK -> true
                SettingsDataStore.ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            CasriDataAmtelTheme(darkTheme = darkTheme) {
                PermissionStartupRequest()
                AppNavHost()
            }
        }
    }
}

@Composable
private fun PermissionStartupRequest() {
    val context = LocalContext.current
    val activity = context as? ComponentActivity ?: return
    val preferences = remember {
        context.getSharedPreferences("startup_permission_request", 0)
    }
    var completed by rememberSaveable {
        mutableStateOf(preferences.getBoolean("completed", false))
    }
    val permissions = remember {
        buildList {
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            if (android.os.Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    var permissionIndex by rememberSaveable { mutableIntStateOf(0) }
    var batteryPromptStarted by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionIndex++
    }

    LaunchedEffect(completed, permissionIndex) {
        if (completed) return@LaunchedEffect
        while (permissionIndex < permissions.size &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                permissions[permissionIndex]
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            permissionIndex++
        }
        if (permissionIndex < permissions.size) {
            permissionLauncher.launch(permissions[permissionIndex])
            return@LaunchedEffect
        }
        val criticalPermissionsGranted = permissions.all { permission ->
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }
        if (!criticalPermissionsGranted) return@LaunchedEffect
        if (!batteryPromptStarted) {
            batteryPromptStarted = true
            preferences.edit().putBoolean("completed", true).apply()
            completed = true
            val power = context.getSystemService(PowerManager::class.java)
            if (!power.isIgnoringBatteryOptimizations(context.packageName)) {
                activity.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                )
            }
        }
    }
}
