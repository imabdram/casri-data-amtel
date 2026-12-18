package com.amtel.autorecharge.presentation.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.R
import com.amtel.autorecharge.presentation.account.AccountViewModel
import com.amtel.autorecharge.presentation.account.PasswordChangeContent
import com.amtel.autorecharge.presentation.account.SignInContent
import com.amtel.autorecharge.presentation.components.CasriScreenHeader

/**
 * First-run gate shown before the setup checklist. The app cannot be used until an account is
 * signed in and any required initial password change is completed.
 */
@Composable
fun FirstRunSignInScreen(viewModel: AccountViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .imePadding()
        ) {
            CasriScreenHeader(
                title = stringResource(R.string.first_run_sign_in_title),
                subtitle = stringResource(R.string.first_run_sign_in_subtitle)
            )
            Box(modifier = Modifier.weight(1f)) {
                when {
                    !state.signedIn -> SignInContent(state, viewModel)
                    state.session?.passwordChangeRequired == true || state.showPasswordChange ->
                        PasswordChangeContent(state, viewModel)
                }
            }
        }
    }
}
