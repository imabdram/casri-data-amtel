package com.amtel.autorecharge.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.presentation.theme.CasriMotion
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import kotlinx.coroutines.delay

/**
 * Pull-to-refresh around a screen plus the sync notification.
 *
 * The notification is anchored to the bottom, so it never draws under the status bar or over
 * the screen title, and it respects the navigation-bar inset in gesture and 3-button modes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncPullToRefresh(
    state: CustomerSyncUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val latestState by rememberUpdatedState(state)
    val latestOnRefresh by rememberUpdatedState(onRefresh)
    // Stable lambda: the pull state is remembered on its identity, and it reads the newest state.
    val enabled = remember {
        { latestState.canSync && latestState.status != CustomerSyncStatus.SYNCING }
    }
    val pullState = rememberPullToRefreshState(
        PullToRefreshDefaults.PositionalThreshold,
        enabled
    )

    // One refresh at a time: the gesture is ignored while a sync runs, and the indicator
    // stays visible until that sync settles.
    LaunchedEffect(pullState.isRefreshing) {
        if (!pullState.isRefreshing) return@LaunchedEffect
        if (latestState.canSync && latestState.status != CustomerSyncStatus.SYNCING) {
            latestOnRefresh()
        }
        delay(300)
        while (latestState.status == CustomerSyncStatus.SYNCING) delay(100)
        delay(1_000)
        pullState.endRefresh()
    }

    var dismissed by remember { mutableStateOf(false) }
    LaunchedEffect(state.status, state.message) { dismissed = false }
    val showNotification = (
        pullState.isRefreshing || state.status == CustomerSyncStatus.SYNCING
        ) && !dismissed

    Box(modifier = modifier.fillMaxSize().nestedScroll(pullState.nestedScrollConnection)) {
        content()

        PullToRefreshContainer(
            state = pullState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )

        AnimatedVisibility(
            visible = showNotification,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = CasriSpacing.Section, vertical = CasriSpacing.Compact),
            enter = fadeIn(tween(CasriMotion.FastMs, easing = CasriMotion.Curve)) +
                slideInVertically(
                    animationSpec = tween(CasriMotion.FastMs, easing = CasriMotion.Curve),
                    initialOffsetY = { it / 4 }
                ),
            exit = fadeOut(tween(CasriMotion.FastMs, easing = CasriMotion.Curve)) +
                slideOutVertically(
                    animationSpec = tween(CasriMotion.FastMs, easing = CasriMotion.Curve),
                    targetOffsetY = { it / 4 }
                )
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                tonalElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.status == CustomerSyncStatus.SYNCING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.inverseOnSurface
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                    )
                    IconButton(onClick = { dismissed = true }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss notification"
                        )
                    }
                }
            }
        }
    }
}
