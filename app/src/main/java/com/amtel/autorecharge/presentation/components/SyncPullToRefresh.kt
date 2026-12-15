package com.amtel.autorecharge.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SyncPullToRefresh(
    state: CustomerSyncUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val latestOnRefresh by rememberUpdatedState(onRefresh)
    val latestState by rememberUpdatedState(state)
    val threshold = with(LocalDensity.current) { 88.dp.toPx() }
    var distance by remember { mutableFloatStateOf(0f) }
    var showStatus by remember { mutableStateOf(false) }
    var gestureHandled by remember { mutableStateOf(false) }
    val connection = remember(threshold) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y <= 0f) {
                    if (available.y < 0f) {
                        distance = 0f
                        gestureHandled = false
                    }
                    return Offset.Zero
                }
                if (gestureHandled || latestState.status == CustomerSyncStatus.SYNCING) return Offset.Zero
                distance += available.y
                if (distance >= threshold) {
                    distance = 0f
                    gestureHandled = true
                    showStatus = true
                    if (latestState.canSync) latestOnRefresh()
                    scope.launch {
                        while (latestState.status == CustomerSyncStatus.SYNCING) delay(100)
                        delay(1_800)
                        showStatus = false
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                distance = 0f
                gestureHandled = false
                return Velocity.Zero
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().nestedScroll(connection)) {
        content()
        AnimatedVisibility(
            visible = showStatus || state.status == CustomerSyncStatus.SYNCING,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.status == CustomerSyncStatus.SYNCING) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
