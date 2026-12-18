package com.amtel.autorecharge.presentation.onboarding

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.amtel.autorecharge.R

/** Decides whether the optional sign-in prompt may be shown after onboarding. Never forces sign-in. */
object AccountPromptEligibility {
    fun shouldOffer(
        apiConfigured: Boolean,
        signedIn: Boolean,
        passwordChangeRequired: Boolean,
        promptSeen: Boolean
    ): Boolean = apiConfigured && !signedIn && !passwordChangeRequired && !promptSeen
}

/** One-time optional sign-in prompt shown after first-run onboarding for installs that are still signed out. */
@Composable
fun AccountSignInPromptDialog(
    onSignIn: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text(stringResource(R.string.onboarding_account_title)) },
        text = {
            Text(stringResource(R.string.onboarding_account_body))
        },
        confirmButton = {
            TextButton(onClick = onSignIn) { Text(stringResource(R.string.common_sign_in)) }
        },
        dismissButton = {
            TextButton(onClick = onLater) { Text(stringResource(R.string.onboarding_account_later)) }
        }
    )
}
