package com.amtel.autorecharge.presentation

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.presentation.navigation.AppNavHost
import com.amtel.autorecharge.presentation.navigation.Screen
import com.amtel.autorecharge.presentation.onboarding.AccountPromptEligibility
import com.amtel.autorecharge.presentation.onboarding.AccountSignInPromptDialog
import com.amtel.autorecharge.presentation.onboarding.OnboardingStatus
import com.amtel.autorecharge.presentation.onboarding.PermissionOnboardingScreen
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import com.amtel.autorecharge.presentation.theme.ThemeViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var sessionStore: OnlineSessionStore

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
                val context = LocalContext.current
                val navController = rememberNavController()
                val signedIn by sessionStore.signedIn.collectAsStateWithLifecycle()
                val preferences = remember {
                    context.getSharedPreferences(ONBOARDING_PREFERENCES, Context.MODE_PRIVATE)
                }
                var permissionsDone by rememberSaveable {
                    mutableStateOf(preferences.getBoolean(ONBOARDING_COMPLETED_KEY, false))
                }
                var accountPromptSeen by rememberSaveable {
                    mutableStateOf(preferences.getBoolean(ACCOUNT_PROMPT_SEEN_KEY, false))
                }
                val markAccountPromptSeen = {
                    preferences.edit().putBoolean(ACCOUNT_PROMPT_SEEN_KEY, true).apply()
                    accountPromptSeen = true
                }
                val offerAccountPrompt = permissionsDone &&
                    AccountPromptEligibility.shouldOffer(
                        apiConfigured = BuildConfig.ONLINE_API_BASE_URL.isNotBlank(),
                        signedIn = signedIn,
                        passwordChangeRequired = sessionStore.get()?.passwordChangeRequired == true,
                        promptSeen = accountPromptSeen
                    )
                Box {
                    AppNavHost(navController = navController)
                    if (!permissionsDone) {
                        PermissionOnboardingHost(
                            onFinished = {
                                preferences.edit()
                                    .putBoolean(ONBOARDING_COMPLETED_KEY, true)
                                    .apply()
                                permissionsDone = true
                            }
                        )
                    } else if (offerAccountPrompt) {
                        AccountSignInPromptDialog(
                            onSignIn = {
                                markAccountPromptSeen()
                                navController.navigate(Screen.Account.route)
                            },
                            onLater = markAccountPromptSeen
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val ONBOARDING_PREFERENCES = "startup_permission_request"
        const val ONBOARDING_COMPLETED_KEY = "completed"
        const val ACCOUNT_PROMPT_SEEN_KEY = "account_prompt_seen"
    }
}

/**
 * Hosts the first-run onboarding: reads the current Android state, wires user-triggered
 * launchers, and refreshes after permission dialogs or a return from system settings.
 */
@Composable
private fun PermissionOnboardingHost(onFinished: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(readOnboardingStatus(context)) }
    val refresh = { status = readOnboardingStatus(context) }

    val smsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh() }
    val phoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh() }
    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh() }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PermissionOnboardingScreen(
        status = status,
        onRequestSms = {
            smsLauncher.launch(
                arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
            )
        },
        onRequestPhone = {
            phoneLauncher.launch(
                arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)
            )
        },
        onRequestNotifications = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onOpenBatterySettings = { openBatterySettings(context) },
        onContinueLater = onFinished,
        onFinish = onFinished
    )
}

private fun readOnboardingStatus(context: Context): OnboardingStatus {
    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    val powerManager = context.getSystemService(PowerManager::class.java)
    val notificationsRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    return OnboardingStatus(
        smsGranted = granted(Manifest.permission.RECEIVE_SMS) &&
            granted(Manifest.permission.READ_SMS),
        phoneGranted = granted(Manifest.permission.CALL_PHONE) &&
            granted(Manifest.permission.READ_PHONE_STATE),
        notificationsRequired = notificationsRequired,
        notificationsGranted = !notificationsRequired ||
            granted(Manifest.permission.POST_NOTIFICATIONS),
        batteryOptimizationIgnored =
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
    )
}

private fun openBatterySettings(context: Context) {
    val requestIntent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}")
    )
    try {
        context.startActivity(requestIntent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}
