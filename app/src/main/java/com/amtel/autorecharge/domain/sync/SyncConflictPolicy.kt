package com.amtel.autorecharge.domain.sync

/**
 * Shared latest-edit-wins rule for every synchronized entity type.
 *
 * A remote event replaces local state only when it is newer:
 * 1. the higher `updatedAt` wins;
 * 2. on equal timestamps, the higher `entityVersion` wins;
 * 3. on equal versions, the higher server sequence wins.
 *
 * A fully identical event (same timestamp, version, and sequence) never wins, so
 * replayed or duplicated events are idempotent no-ops.
 */
object SyncConflictPolicy {

    fun remoteWins(
        localUpdatedAt: Long,
        localVersion: Int,
        localSequence: Long,
        remoteUpdatedAt: Long,
        remoteVersion: Int,
        remoteSequence: Long
    ): Boolean {
        if (remoteUpdatedAt != localUpdatedAt) return remoteUpdatedAt > localUpdatedAt
        if (remoteVersion != localVersion) return remoteVersion > localVersion
        return remoteSequence > localSequence
    }

    /**
     * When a local pending edit is preserved against a newer remote event, it is
     * rebased above the remote version so the next upload cannot lose the edit.
     */
    fun rebasedVersion(remoteVersion: Int): Int = remoteVersion + 1
}
