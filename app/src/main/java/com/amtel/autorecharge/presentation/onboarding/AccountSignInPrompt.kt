package com.amtel.autorecharge.presentation.onboarding

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Decides whether the one-time optional sign-in prompt may be shown. Never forces sign-in. */
object AccountPromptEligibility {
    fun shouldOffer(
        apiConfigured: Boolean,
        signedIn: Boolean,
        passwordChangeRequired: Boolean,
        promptSeen: Boolean
    ): Boolean = apiConfigured && !signedIn && !passwordChangeRequired && !promptSeen
}

/** One-time optional sign-in prompt shown at the end of first-run onboarding. */
@Composable
fun AccountSignInPromptDialog(
    onSignIn: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text("Sign in to sync customers") },
        text = {
            Text(
                "Sync customer records across your authorized phones. " +
                    "You can keep using local recharge offline."
            )
        },
        confirmButton = {
            TextButton(onClick = onSignIn) { Text("Sign in") }
        },
        dismissButton = {
            TextButton(onClick = onLater) { Text("Later") }
        }
    )
}
