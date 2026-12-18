package com.amtel.autorecharge.domain.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncConflictPolicyTest {

    @Test
    fun `newer remote edit wins`() {
        assertTrue(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = 1_000, localVersion = 5, localSequence = 10,
                remoteUpdatedAt = 2_000, remoteVersion = 1, remoteSequence = 1
            )
        )
    }

    @Test
    fun `older remote edit loses so a local pending edit is preserved`() {
        assertFalse(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = 2_000, localVersion = 5, localSequence = 10,
                remoteUpdatedAt = 1_000, remoteVersion = 9, remoteSequence = 99
            )
        )
    }

    @Test
    fun `equal timestamps fall back to the higher entity version`() {
        assertTrue(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = 1_000, localVersion = 2, localSequence = 5,
                remoteUpdatedAt = 1_000, remoteVersion = 3, remoteSequence = 1
            )
        )
        assertFalse(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = 1_000, localVersion = 3, localSequence = 5,
                remoteUpdatedAt = 1_000, remoteVersion = 2, remoteSequence = 99
            )
        )
    }

    @Test
    fun `equal timestamps and versions fall back to the higher server sequence`() {
        assertTrue(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = 1_000, localVersion = 2, localSequence = 5,
                remoteUpdatedAt = 1_000, remoteVersion = 2, remoteSequence = 6
            )
        )
        assertFalse(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = 1_000, localVersion = 2, localSequence = 6,
                remoteUpdatedAt = 1_000, remoteVersion = 2, remoteSequence = 5
            )
        )
    }

    @Test
    fun `identical replayed event is idempotent`() {
        assertFalse(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = 1_000, localVersion = 2, localSequence = 5,
                remoteUpdatedAt = 1_000, remoteVersion = 2, remoteSequence = 5
            )
        )
    }

    @Test
    fun `remote delete with a newer timestamp wins over a local edit`() {
        val localEditAt = 1_000L
        val remoteDeleteAt = 2_000L
        assertTrue(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = localEditAt, localVersion = 3, localSequence = 4,
                remoteUpdatedAt = remoteDeleteAt, remoteVersion = 3, remoteSequence = 5
            )
        )
    }

    @Test
    fun `older remote delete loses against a newer local edit`() {
        assertFalse(
            SyncConflictPolicy.remoteWins(
                localUpdatedAt = 2_000, localVersion = 3, localSequence = 4,
                remoteUpdatedAt = 1_000, remoteVersion = 3, remoteSequence = 9
            )
        )
    }

    @Test
    fun `preserved local edit is rebased above the remote version`() {
        assertEquals(8, SyncConflictPolicy.rebasedVersion(7))
    }
}
