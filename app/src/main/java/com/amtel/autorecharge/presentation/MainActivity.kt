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
import android.os.SystemClock
import android.provider.Settings
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.SimSubscriptionReader
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.ussd.AmtelPinRules
import com.amtel.autorecharge.presentation.navigation.AppNavHost
import com.amtel.autorecharge.presentation.navigation.Screen
import com.amtel.autorecharge.presentation.account.AccountViewModel
import com.amtel.autorecharge.presentation.onboarding.AccountPromptEligibility
import com.amtel.autorecharge.presentation.onboarding.AccountSignInPromptDialog
import com.amtel.autorecharge.presentation.onboarding.FirstRunAccessPolicy
import com.amtel.autorecharge.presentation.onboarding.FirstRunSignInScreen
import com.amtel.autorecharge.presentation.onboarding.OnboardingSetupState
import com.amtel.autorecharge.presentation.onboarding.OnboardingSimOption
import com.amtel.autorecharge.presentation.onboarding.OnboardingStatus
import com.amtel.autorecharge.presentation.onboarding.PermissionOnboardingScreen
import com.amtel.autorecharge.service.UssdDialogAccessibility
import com.amtel.autorecharge.presentation.sync.ForegroundCustomerSync
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import com.amtel.autorecharge.presentation.theme.CasriMotion
import com.amtel.autorecharge.presentation.theme.ThemeViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var sessionStore: OnlineSessionStore

    @Inject
    lateinit var settings: SettingsDataStore

    @Inject
    lateinit var customerSyncRepository: CustomerSyncRepository

    @Inject
    lateinit var authRepository: com.amtel.autorecharge.data.online.OnlineAuthRepository

    /** Refreshed for every touch or key event so the inactivity timer restarts. */
    private var lastInteractionAtMs = SystemClock.elapsedRealtime()

    override fun onUserInteraction() {
        super.onUserInteraction()
        lastInteractionAtMs = SystemClock.elapsedRealtime()
    }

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
                ForegroundCustomerSync(customerSyncRepository)
                val context = LocalContext.current
                val navController = rememberNavController()
                val signedIn by sessionStore.signedIn.collectAsStateWithLifecycle()
                val session by sessionStore.session.collectAsStateWithLifecycle()
                val appLockPinValue by settings.appLockPin.collectAsStateWithLifecycle(
                    initialValue = APP_LOCK_PIN_NOT_LOADED
                )
                // Null until the stored PIN has actually been read, so a cold start can never
                // briefly treat the app as unlocked before DataStore emits.
                val appLockPin = appLockPinValue.takeIf { it != APP_LOCK_PIN_NOT_LOADED }
                val appLockEnabled by settings.appLockEnabled.collectAsStateWithLifecycle(initialValue = true)
                val appLockBiometrics by settings.appLockBiometrics.collectAsStateWithLifecycle(initialValue = false)
                val appLockTimeoutMs by settings.appLockTimeoutMs.collectAsStateWithLifecycle(
                    initialValue = SettingsDataStore.DEFAULT_APP_LOCK_TIMEOUT_MS
                )
                val preferences = remember {
                    context.getSharedPreferences(ONBOARDING_PREFERENCES, Context.MODE_PRIVATE)
                }
                var permissionsDone by rememberSaveable {
                    mutableStateOf(preferences.getBoolean(ONBOARDING_COMPLETED_KEY, false))
                }
                var accountPromptSeen by rememberSaveable {
                    mutableStateOf(preferences.getBoolean(ACCOUNT_PROMPT_SEEN_KEY, false))
                }
                var pinSkipped by rememberSaveable {
                    mutableStateOf(preferences.getBoolean(PIN_SKIPPED_KEY, false))
                }
                var appUnlocked by rememberSaveable { mutableStateOf(false) }
                var lockStateInitialized by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(appLockPin) {
                    if (lockStateInitialized) return@LaunchedEffect
                    val initialUnlocked = AppLockTimeout.initialUnlocked(appLockPin)
                        ?: return@LaunchedEffect
                    appUnlocked = initialUnlocked
                    lockStateInitialized = true
                }
                val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, appLockPin, appLockTimeoutMs) {
                    val observer = LifecycleEventObserver { _, event ->
                        // Leaving the app does not lock it: the inactivity timeout does. This
                        // check covers the time spent in the background, in case the process
                        // was frozen and the foreground timer did not run.
                        if (event == Lifecycle.Event.ON_RESUME &&
                            appLockPin?.isNotBlank() == true &&
                            appUnlocked &&
                            AppLockTimeout.isExpired(
                                lastInteractionAtMs,
                                SystemClock.elapsedRealtime(),
                                appLockTimeoutMs
                            )
                        ) {
                            appUnlocked = false
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                val unlock = {
                    // An unlock can happen without a touch (biometrics), so restart the timer.
                    lastInteractionAtMs = SystemClock.elapsedRealtime()
                    appUnlocked = true
                }
                LaunchedEffect(appLockPin, appUnlocked, appLockTimeoutMs) {
                    val pin = appLockPin ?: return@LaunchedEffect
                    if (pin.isBlank() || !appUnlocked) return@LaunchedEffect
                    while (true) {
                        delay(INACTIVITY_CHECK_INTERVAL_MS)
                        if (AppLockTimeout.isExpired(
                                lastInteractionAtMs,
                                SystemClock.elapsedRealtime(),
                                appLockTimeoutMs
                            )
                        ) {
                            appUnlocked = false
                            break
                        }
                    }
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
                val requiresFirstRunSignIn = FirstRunAccessPolicy.requiresSignIn(
                    onboardingCompleted = permissionsDone,
                    signedIn = signedIn,
                    passwordChangeRequired = session?.passwordChangeRequired == true
                )
                Box {
                    val pin = appLockPin
                    val locked = pin != null &&
                        AppLockTimeout.shouldShowLock(pin, appUnlocked, enabled = appLockEnabled)
                    if (locked) {
                        AppLockScreen(
                            expectedPin = pin,
                            biometricsEnabled = appLockBiometrics,
                            onBiometric = { launchBiometricPrompt(unlock) },
                            onUnlocked = unlock,
                            onVerifyCredentials = { identifier, password ->
                                authRepository.signIn(identifier, password).map { }
                            }
                        )
                    } else if (requiresFirstRunSignIn) {
                        // First run must sign in before the setup checklist or the app is usable.
                        FirstRunSignInScreen(viewModel = hiltViewModel<AccountViewModel>())
                    } else {
                        UnlockArrival {
                            AppNavHost(navController = navController)
                        }
                    }
                    if (locked) {
                        // The lock screen intentionally covers onboarding and navigation.
                    } else if (requiresFirstRunSignIn) {
                        // The sign-in gate intentionally covers onboarding until it succeeds.
                    } else if (!permissionsDone) {
                        PermissionOnboardingHost(
                            settings = settings,
                            pinSkipped = pinSkipped,
                            onPinSkipped = {
                                preferences.edit().putBoolean(PIN_SKIPPED_KEY, true).apply()
                                pinSkipped = true
                            },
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
        const val PIN_SKIPPED_KEY = "pin_skipped"
        const val INACTIVITY_CHECK_INTERVAL_MS = 1_000L

        /** Sentinel that can never be a real PIN, used until DataStore emits the stored value. */
        const val APP_LOCK_PIN_NOT_LOADED = "\u0000"
    }

    private fun launchBiometricPrompt(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
        })
        // Accept strong or weak biometrics so face-only devices can unlock too; the PIN
        // remains available through the negative button.
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
        val canAuthenticate = BiometricManager.from(this).canAuthenticate(authenticators)
        if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS) {
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock casri data amtel")
                .setSubtitle("Use your fingerprint or face to continue")
                .setAllowedAuthenticators(authenticators)
                .setNegativeButtonText("Use PIN")
                .build()
            prompt.authenticate(info)
        }
    }
}

/**
 * Settles the app into place after unlock: a short fade and an 8dp rise. The lock screen itself
 * is never animated, only the content that appears once the PIN or biometric succeeds.
 */
@Composable
private fun UnlockArrival(content: @Composable () -> Unit) {
    val rise = with(LocalDensity.current) { 8.dp.roundToPx() }
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(tween(CasriMotion.StandardMs, easing = CasriMotion.Curve)) +
            slideInVertically(
                animationSpec = tween(CasriMotion.StandardMs, easing = CasriMotion.Curve),
                initialOffsetY = { rise }
            )
    ) {
        content()
    }
}

@Composable
private fun AppLockScreen(
    expectedPin: String,
    biometricsEnabled: Boolean,
    onBiometric: () -> Unit,
    onUnlocked: () -> Unit,
    onVerifyCredentials: suspend (identifier: String, password: String) -> Result<Unit>
) {
    // Secret text stays out of saved instance state; it is lost on process death by design.
    var enteredPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var recovering by rememberSaveable { mutableStateOf(false) }
    var identifier by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var credentialError by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // A stored PIN that cannot be decrypted is never treated as "no PIN": the lock stays.
    val pinUnreadable = expectedPin == SettingsDataStore.APP_LOCK_PIN_UNREADABLE
    LaunchedEffect(biometricsEnabled) {
        if (biometricsEnabled) onBiometric()
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(16.dp))
            if (recovering) {
                Text("Sign in to unlock", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (pinUnreadable) "Sign in to unlock, then set a new app PIN in Settings."
                    else "Enter your account credentials to continue. Your app PIN stays unchanged.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(
                    value = identifier,
                    onValueChange = { identifier = it; credentialError = null },
                    label = { Text("Email or username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; credentialError = null },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                val canSubmit = identifier.isNotBlank() && password.isNotBlank() && !verifying
                Button(
                    onClick = {
                        if (identifier.isBlank() || password.isBlank()) return@Button
                        verifying = true
                        credentialError = null
                        scope.launch {
                            val result = onVerifyCredentials(identifier.trim(), password)
                            verifying = false
                            result
                                .onSuccess { onUnlocked() }
                                .onFailure {
                                    credentialError = it.message ?: "Sign-in failed. Check your details and try again."
                                }
                        }
                    },
                    enabled = canSubmit,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (verifying) "Signing in…" else "Sign in & unlock") }
                if (credentialError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = credentialError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(
                    onClick = {
                        recovering = false
                        password = ""
                        credentialError = null
                    }
                ) { Text("Back to PIN") }
            } else {
                Text("App locked", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (pinUnreadable) "The saved app PIN could not be read. Use \"Forgot PIN?\" to sign in and unlock, then set a new PIN."
                    else "Enter your app PIN to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
                if (!pinUnreadable) {
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { enteredPin = it.filter(Char::isDigit); error = false },
                        label = { Text("App PIN") },
                        singleLine = true,
                        isError = error,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (enteredPin.isBlank()) return@Button
                            if (enteredPin == expectedPin) onUnlocked() else error = true
                        },
                        enabled = enteredPin.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Unlock") }
                }
                if (biometricsEnabled) {
                    TextButton(onClick = onBiometric) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = null)
                        Spacer(Modifier.padding(start = 6.dp))
                        Text("Use biometrics")
                    }
                }
                if (error) {
                    Text("Incorrect PIN.", color = MaterialTheme.colorScheme.error)
                }
                TextButton(
                    onClick = {
                        recovering = true
                        credentialError = null
                    }
                ) { Text("Forgot PIN?") }
            }
        }
    }
}

/**
 * Hosts the first-run onboarding: reads the current Android and stored settings state, wires
 * user-triggered launchers, and refreshes after permission dialogs or a return from settings.
 */
@Composable
private fun PermissionOnboardingHost(
    settings: SettingsDataStore,
    pinSkipped: Boolean,
    onPinSkipped: () -> Unit,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(readOnboardingStatus(context)) }
    var overlayGranted by remember { mutableStateOf(canDrawOverlays(context)) }
    var simOptions by remember { mutableStateOf(loadSimOptions(context)) }
    var pinDraft by remember { mutableStateOf("") }

    val amtelSubscriptionId by settings.amtelSubscriptionId
        .collectAsStateWithLifecycle(initialValue = -1)
    val amtelSimNotOnDevice by settings.amtelSimNotOnDevice
        .collectAsStateWithLifecycle(initialValue = false)
    val overlayEnabled by settings.overlayEnabled
        .collectAsStateWithLifecycle(initialValue = true)
    val savedPin by settings.amtelPin
        .collectAsStateWithLifecycle(initialValue = "")

    val refresh = {
        status = readOnboardingStatus(context)
        overlayGranted = canDrawOverlays(context)
        simOptions = loadSimOptions(context)
    }

    // The PIN field has no Save button: persist a valid draft after a short pause. The effect
    // restarts on each keystroke, so a partial PIN is never written.
    LaunchedEffect(pinDraft) {
        if (pinDraft.isEmpty() || AmtelPinRules.validationError(pinDraft) != null) return@LaunchedEffect
        delay(400)
        settings.setAmtelPin(pinDraft)
    }

    // Phone access can be granted from the system dialog or from Settings; reload whenever it
    // changes so the SIM choices do not stay stuck on the pre-permission empty list.
    LaunchedEffect(status.phoneGranted) {
        simOptions = loadSimOptions(context)
    }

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
        setup = OnboardingSetupState(
            overlayEnabled = overlayEnabled,
            overlayGranted = overlayGranted,
            amtelSubscriptionId = amtelSubscriptionId,
            amtelSimNotOnDevice = amtelSimNotOnDevice,
            pinConfigured = savedPin.isNotBlank(),
            pinSkipped = pinSkipped
        ),
        simOptions = simOptions,
        pinDraft = pinDraft,
        onPinDraftChange = { pinDraft = it },
        onSkipPin = {
            pinDraft = ""
            onPinSkipped()
        },
        onEnableOverlay = { openOverlaySettings(context) },
        onOpenAccessibilitySettings = { openAccessibilitySettings(context) },
        onReloadSims = { refresh() },
        onSelectAmtelSim = { id ->
            scope.launch { settings.setAmtelSubscriptionId(id) }
        },
        onAmtelNotOnDeviceChange = { notOnDevice ->
            scope.launch { settings.setAmtelSimNotOnDevice(notOnDevice) }
        },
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

private fun canDrawOverlays(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

private fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    )
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
    }
}

private fun openAccessibilitySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        )
    }
}

private fun loadSimOptions(context: Context): List<OnboardingSimOption> {
    return SimSubscriptionReader.read(context).map { sim ->
        OnboardingSimOption(sim.subscriptionId, sim.label)
    }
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
            powerManager.isIgnoringBatteryOptimizations(context.packageName),
        ussdDialogAccessibilityEnabled = UssdDialogAccessibility.isEnabled(context)
    )
}

private fun openBatterySettings(context: Context): Boolean =
    com.amtel.autorecharge.presentation.components.BatterySettingsLauncher.open(context)
