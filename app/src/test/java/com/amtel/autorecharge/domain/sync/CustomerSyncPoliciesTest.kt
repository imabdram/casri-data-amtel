package com.amtel.autorecharge.domain.sync

import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.domain.repository.SyncAttentionKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerSyncPoliciesTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `refresh is due when never synced and sync is available`() {
        val state = CustomerSyncUiState(canSync = true, status = CustomerSyncStatus.PENDING)
        assertTrue(CustomerSyncRefreshPolicy.shouldRefresh(state, now))
    }

    @Test
    fun `refresh is due again after the stale window`() {
        val state = CustomerSyncUiState(
            canSync = true,
            status = CustomerSyncStatus.SYNCED,
            lastSuccessfulSyncAt = now - CustomerSyncRefreshPolicy.STALE_AFTER_MS
        )
        assertTrue(CustomerSyncRefreshPolicy.shouldRefresh(state, now))
    }

    @Test
    fun `recent sync is not refreshed again`() {
        val state = CustomerSyncUiState(
            canSync = true,
            status = CustomerSyncStatus.SYNCED,
            lastSuccessfulSyncAt = now - 5_000
        )
        assertFalse(CustomerSyncRefreshPolicy.shouldRefresh(state, now))
    }

    @Test
    fun `offline or unavailable sync is never refreshed`() {
        assertFalse(
            CustomerSyncRefreshPolicy.shouldRefresh(
                CustomerSyncUiState(canSync = false, status = CustomerSyncStatus.OFFLINE),
                now
            )
        )
    }

    @Test
    fun `already syncing is not refreshed again`() {
        val state = CustomerSyncUiState(
            canSync = true,
            status = CustomerSyncStatus.SYNCING,
            lastSuccessfulSyncAt = null
        )
        assertFalse(CustomerSyncRefreshPolicy.shouldRefresh(state, now))
    }

    @Test
    fun `local mutation triggers an upload when online and eligible`() {
        assertTrue(CustomerSyncTriggerPolicy.shouldTriggerUpload(pending = 1, online = true, sessionEligible = true))
    }

    @Test
    fun `offline mutation stays retryable instead of starting an upload`() {
        assertFalse(CustomerSyncTriggerPolicy.shouldTriggerUpload(pending = 1, online = false, sessionEligible = true))
    }

    @Test
    fun `nothing pending or no eligible session does not trigger`() {
        assertFalse(CustomerSyncTriggerPolicy.shouldTriggerUpload(pending = 0, online = true, sessionEligible = true))
        assertFalse(CustomerSyncTriggerPolicy.shouldTriggerUpload(pending = 3, online = true, sessionEligible = false))
    }

    @Test
    fun `pull continues only for a full page that advanced the cursor`() {
        assertTrue(CustomerSyncPullPolicy.hasMore(500, 500, previousCursor = 10, newCursor = 510))
        assertFalse(CustomerSyncPullPolicy.hasMore(499, 500, previousCursor = 10, newCursor = 509))
        // A server that returns a full page without advancing must not loop forever.
        assertFalse(CustomerSyncPullPolicy.hasMore(500, 500, previousCursor = 10, newCursor = 10))
        assertFalse(CustomerSyncPullPolicy.hasMore(500, 500, previousCursor = 10, newCursor = 9))
        assertFalse(CustomerSyncPullPolicy.hasMore(0, 500, previousCursor = 10, newCursor = 10))
    }

    @Test
    fun `manual retry can re-check every attention reason except missing configuration`() {
        for (kind in SyncAttentionKind.entries - SyncAttentionKind.CONFIGURATION) {
            assertTrue(kind.name, SyncAttentionRecoveryPolicy.canRetry(kind, allowRetry = true))
            assertFalse(kind.name, SyncAttentionRecoveryPolicy.canRetry(kind, allowRetry = false))
        }
        assertFalse(SyncAttentionRecoveryPolicy.canRetry(SyncAttentionKind.CONFIGURATION, allowRetry = true))
        assertFalse(SyncAttentionRecoveryPolicy.canRetry(null, allowRetry = true))
    }

    @Test
    fun `session change clears all attention reasons except missing configuration`() {
        for (kind in SyncAttentionKind.entries - SyncAttentionKind.CONFIGURATION) {
            assertTrue(kind.name, SyncAttentionRecoveryPolicy.clearsOnSessionChange(kind))
        }
        assertFalse(SyncAttentionRecoveryPolicy.clearsOnSessionChange(SyncAttentionKind.CONFIGURATION))
        assertFalse(SyncAttentionRecoveryPolicy.clearsOnSessionChange(null))
    }
}
