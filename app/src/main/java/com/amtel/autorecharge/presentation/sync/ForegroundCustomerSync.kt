package com.amtel.autorecharge.presentation.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.sync.CustomerSyncRefreshPolicy
import kotlinx.coroutines.launch

/**
 * Pulls customer changes when the app becomes visible again.
 *
 * This is a bounded foreground refresh, not background polling: it runs once per resume and only
 * when the last successful sync is stale. The repository's mutex rejects overlapping runs.
 */
@Composable
fun ForegroundCustomerSync(repository: CustomerSyncRepository) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                CustomerSyncRefreshPolicy.shouldRefresh(
                    repository.state.value,
                    System.currentTimeMillis()
                )
            ) {
                scope.launch { repository.syncNow() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
