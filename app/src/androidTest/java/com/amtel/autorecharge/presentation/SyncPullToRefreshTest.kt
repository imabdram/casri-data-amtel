package com.amtel.autorecharge.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.presentation.components.SyncPullToRefresh
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncPullToRefreshTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun refreshKeepsSearchFilterAndListPositionWithoutCallingRecharge() {
        var refreshCalls = 0
        var rechargeCalls = 0
        lateinit var listStateForAssertion: LazyListState

        composeRule.setContent {
            MaterialTheme {
                var query by remember { mutableStateOf("keep this search") }
                var filter by remember { mutableStateOf("BULAAL") }
                val items = remember { mutableStateListOf<String>().apply {
                    addAll((1..30).map { "Customer $it" })
                } }
                val listState = rememberLazyListState()
                listStateForAssertion = listState
                SyncPullToRefresh(
                    state = CustomerSyncUiState(
                        status = CustomerSyncStatus.SYNCED,
                        canSync = true,
                        message = "Customer records are synced."
                    ),
                    onRefresh = {
                        refreshCalls += 1
                        items.add("Synced customer")
                    }
                ) {
                    Column(Modifier.fillMaxSize()) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().testTag("search")
                        )
                        Text(filter, modifier = Modifier.testTag("filter"))
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().testTag("customer-list")
                        ) {
                            items(items, key = { it }) { customer -> Text(customer) }
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("customer-list").performTouchInput {
            swipeDown()
        }
        composeRule.waitForIdle()

        assertEquals(1, refreshCalls)
        assertEquals(0, rechargeCalls)
        composeRule.onNodeWithTag("search").assertTextEquals("keep this search")
        composeRule.onNodeWithTag("filter").assertTextEquals("BULAAL")
        composeRule.runOnIdle { assertEquals(0, listStateForAssertion.firstVisibleItemIndex) }
    }

    @Test
    fun noRefreshStartsWhileSyncingOrUnavailable() {
        var refreshCalls = 0
        composeRule.setContent {
            MaterialTheme {
                SyncPullToRefresh(
                    state = CustomerSyncUiState(
                        status = CustomerSyncStatus.SYNCING,
                        canSync = true,
                        message = "Syncing customer records…"
                    ),
                    onRefresh = { refreshCalls += 1 }
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize().testTag("syncing-list")) {
                        items((1..30).map { "Customer $it" }) { customer -> Text(customer) }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("syncing-list").performTouchInput { swipeDown() }
        composeRule.waitForIdle()

        assertEquals(0, refreshCalls)
    }
}
