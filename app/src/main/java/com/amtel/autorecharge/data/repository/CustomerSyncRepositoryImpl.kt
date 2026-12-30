package com.amtel.autorecharge.data.repository

import androidx.room.withTransaction
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncStateEntity
import com.amtel.autorecharge.data.online.ConnectivityMonitor
import com.amtel.autorecharge.data.online.CustomerSyncClient
import com.amtel.autorecharge.data.online.CustomerSyncAttentionMessages
import com.amtel.autorecharge.data.online.CustomerSyncConfigurationException
import com.amtel.autorecharge.data.online.CustomerSyncHttpException
import com.amtel.autorecharge.data.online.OnlineAuthRepository
import com.amtel.autorecharge.data.online.OnlineSession
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.data.online.CustomerSyncWorkScheduler
import com.amtel.autorecharge.data.online.SyncAttention
import com.amtel.autorecharge.domain.repository.CustomerSyncRepository
import com.amtel.autorecharge.domain.repository.CustomerSyncAttempt
import com.amtel.autorecharge.domain.repository.CustomerSyncStatus
import com.amtel.autorecharge.domain.repository.CustomerSyncUiState
import com.amtel.autorecharge.domain.sync.CustomerSyncPullPolicy
import com.amtel.autorecharge.domain.sync.CustomerSyncTriggerPolicy
import com.amtel.autorecharge.domain.sync.SyncAttentionRecoveryPolicy
import com.amtel.autorecharge.data.sync.SyncUploadPlanner
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Singleton
class CustomerSyncRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val sessionStore: OnlineSessionStore,
    private val connectivityMonitor: ConnectivityMonitor,
    private val workScheduler: CustomerSyncWorkScheduler,
    private val authRepository: OnlineAuthRepository,
    private val wipeCoordinator: AccountWipeCoordinator
) : CustomerSyncRepository {
    private val outboxDao = database.customerSyncOutboxDao()
    private val stateDao = database.customerSyncStateDao()
    private val roomApplier = CustomerSyncRoomApplier(database)
    private val accountSwitchCleaner = CustomerAccountSwitchCleaner(database)
    private val client = CustomerSyncClient()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(CustomerSyncUiState())
    private val _isRunning = MutableStateFlow(false)
    private val _attention = MutableStateFlow<SyncAttention?>(null)
    private val _syncError = MutableStateFlow<String?>(null)
    private var lastSessionIdentity: String? = sessionStore.get()?.identityKey()
    private var lastOnline: Boolean = connectivityMonitor.online.value
    private val _remoteEventsRemain = MutableStateFlow(false)
    private val syncLock = kotlinx.coroutines.sync.Mutex()
    override val state: StateFlow<CustomerSyncUiState> = _state

    init {
        scope.launch {
            combine(
                outboxDao.observeCount(),
                stateDao.observe(),
                connectivityMonitor.online,
                sessionStore.session,
                _isRunning,
                _attention,
                _remoteEventsRemain,
                _syncError,
                outboxDao.observeBlockedCount()
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val pending = values[0] as Int
                @Suppress("UNCHECKED_CAST")
                val syncState = values[1] as CustomerSyncStateEntity?
                @Suppress("UNCHECKED_CAST")
                val online = values[2] as Boolean
                @Suppress("UNCHECKED_CAST")
                val session = values[3] as com.amtel.autorecharge.data.online.OnlineSession?
                @Suppress("UNCHECKED_CAST")
                val running = values[4] as Boolean
                @Suppress("UNCHECKED_CAST")
                val attention = values[5] as SyncAttention?
                @Suppress("UNCHECKED_CAST")
                val hasMoreRemote = values[6] as Boolean
                @Suppress("UNCHECKED_CAST")
                val syncError = values[7] as String?
                @Suppress("UNCHECKED_CAST")
                val blocked = values[8] as Int
                val eligibleSession = session?.takeIf {
                    !it.passwordChangeRequired && it.deviceId.isNotBlank() &&
                        syncState != null && syncState.accountId == it.accountId && syncState.deviceId == it.deviceId
                }
                val message = when {
                    attention != null -> attention.message
                    blocked > 0 -> "Some saved changes could not be uploaded. They are kept on this phone; tap Sync to retry after updating the app."
                    syncError != null -> syncError
                    !online -> "Waiting for connection. Saved records remain available on this phone."
                    eligibleSession == null -> "Sign in to an active account to sync records."
                    running -> "Syncing records…"
                    pending > 0 -> "Saved on this phone. Changes are waiting to upload."
                    hasMoreRemote -> "Downloading updates…"
                    syncState?.lastSuccessfulSyncAt != null -> "Records are synced."
                    else -> "Ready to sync records."
                }
                val status = when {
                    attention != null -> CustomerSyncStatus.NEEDS_ATTENTION
                    syncError != null -> CustomerSyncStatus.PENDING
                    !online || eligibleSession == null -> CustomerSyncStatus.OFFLINE
                    running -> CustomerSyncStatus.SYNCING
                    pending > 0 || hasMoreRemote -> CustomerSyncStatus.PENDING
                    syncState?.lastSuccessfulSyncAt != null -> CustomerSyncStatus.SYNCED
                    else -> CustomerSyncStatus.PENDING
                }
                CustomerSyncUiState(
                    status = status,
                    pendingCount = pending,
                    blockedCount = blocked,
                    lastSuccessfulSyncAt = syncState?.lastSuccessfulSyncAt,
                    canSync = online && eligibleSession != null && attention == null,
                    attentionKind = attention?.kind,
                    message = message
                )
            }.collect { _state.value = it }
        }
        scope.launch {
            sessionStore.session.collect { session ->
                val identity = session?.identityKey()
                if (identity != lastSessionIdentity) {
                    lastSessionIdentity = identity
                    // A new sign-in, device registration, or sign-out invalidates the old
                    // attention reason. A configuration error cannot change at runtime.
                    if (SyncAttentionRecoveryPolicy.clearsOnSessionChange(_attention.value?.kind)) {
                        _attention.value = null
                    }
                    _syncError.value = null
                }
            }
        }
        scope.launch {
            combine(connectivityMonitor.online, sessionStore.session) { online, session ->
                online to session
            }.collect { (online, session) ->
                // A regained connection should retry immediately instead of waiting out the
                // backoff accumulated while offline.
                if (online && !lastOnline) outboxDao.resetRetryBackoff()
                lastOnline = online
                if (!online || session == null || session.passwordChangeRequired || session.deviceId.isBlank()) return@collect
                if (stateDao.get() == null) activateAccount(session.accountId, session.deviceId)
                syncAutomatically()
            }
        }
        scope.launch {
            combine(outboxDao.observeCount(), sessionStore.session) { pending, session ->
                pending to session
            }.collect { (pending, session) ->
                if (session != null && !session.passwordChangeRequired && session.deviceId.isNotBlank()) {
                    if (pending > 0 || stateDao.get() == null) workScheduler.enqueueSync()
                    // Immediate foreground upload after a local mutation; WorkManager stays the
                    // offline/background fallback. The sync mutex rejects duplicate concurrent runs.
                    if (CustomerSyncTriggerPolicy.shouldTriggerUpload(
                            pending = pending,
                            online = connectivityMonitor.online.value,
                            sessionEligible = true
                        )
                    ) {
                        syncAutomatically()
                    }
                }
            }
        }
    }

    override suspend fun syncNow(): CustomerSyncAttempt =
        withContext(Dispatchers.IO) {
            // An explicit/manual sync skips backoff and may re-check a recoverable attention
            // state. Quarantined events stay quarantined until the user asks to retry them.
            outboxDao.resetRetryBackoff()
            performSync(ignoreBackoff = true, allowAttentionRecovery = true)
        }

    override suspend fun retryBlockedEvents(): CustomerSyncAttempt =
        withContext(Dispatchers.IO) {
            // Explicit recovery for events quarantined by a permanent rejection. An event
            // that is still invalid is isolated and blocked again.
            outboxDao.requeueBlocked()
            outboxDao.resetRetryBackoff()
            performSync(ignoreBackoff = true, allowAttentionRecovery = true)
        }

    override suspend fun syncInBackground(): CustomerSyncAttempt =
        withContext(Dispatchers.IO) { performSync(ignoreBackoff = false) }

    override suspend fun resyncEverything(): CustomerSyncAttempt =
        withContext(Dispatchers.IO) {
            // Reset the cursor and run the pull under one lock so another sync cannot slip in
            // between and leave the cursor rewound with no pull running.
            performSync(ignoreBackoff = true, allowAttentionRecovery = true, resetCursor = true)
        }

    override suspend fun pendingCount(): Int = outboxDao.count()

    override suspend fun accountDataOwner(): String? = stateDao.get()?.accountId

    override suspend fun activateAccount(accountId: String, deviceId: String) {
        database.withTransaction {
            val current = stateDao.get()
            check(current == null || current.accountId == accountId) {
                "Customer data belongs to another account. Confirm the account switch first."
            }
            stateDao.save(
                CustomerSyncStateEntity(
                    accountId = accountId,
                    deviceId = deviceId,
                    cursor = current?.cursor ?: 0,
                    lastSuccessfulSyncAt = current?.lastSuccessfulSyncAt
                )
            )
        }
        _attention.value = null
        _syncError.value = null
    }

    override suspend fun switchAccount(accountId: String, deviceId: String) {
        syncLock.withLock {
            accountSwitchCleaner.clearForAccountSwitch(accountId, deviceId)
            _attention.value = null
            _syncError.value = null
            _remoteEventsRemain.value = false
        }
    }

    private suspend fun syncAutomatically() {
        performSync(ignoreBackoff = false)
    }

    private suspend fun performSync(
        ignoreBackoff: Boolean,
        allowAttentionRecovery: Boolean = false,
        resetCursor: Boolean = false
    ): CustomerSyncAttempt {
        if (!syncLock.tryLock()) return CustomerSyncAttempt.ALREADY_RUNNING
        try {
            var session = sessionStore.get() ?: return CustomerSyncAttempt.NOT_READY
            if (!connectivityMonitor.online.value) return CustomerSyncAttempt.RETRY
            if (session.passwordChangeRequired || session.deviceId.isBlank()) return CustomerSyncAttempt.NOT_READY
            var syncState = stateDao.get()
            if (syncState == null || syncState.accountId != session.accountId || syncState.deviceId != session.deviceId) {
                return CustomerSyncAttempt.NOT_READY
            }
            val attention = _attention.value
            if (attention != null) {
                if (!SyncAttentionRecoveryPolicy.canRetry(attention.kind, allowAttentionRecovery)) {
                    return CustomerSyncAttempt.NEEDS_ATTENTION
                }
                // A manual retry re-checks the server. The same failure is reported again,
                // but a fixed session/device/account can recover without restarting the app.
                _attention.value = null
                _syncError.value = null
            }
            if (resetCursor) {
                // Uploads and local rows are untouched; the server replays full history.
                syncState = syncState.copy(cursor = 0)
                stateDao.save(syncState)
            }
            _isRunning.value = true
            val backoffNow = if (ignoreBackoff) Long.MAX_VALUE else System.currentTimeMillis()
            var cursor = syncState.cursor
            var deviceRecoveryAttempted = false
            while (true) {
                val batch = outboxDao.getReady(backoffNow, MAX_UPLOAD_EVENTS)
                val planner = SyncUploadPlanner(batch)
                var pullOnlySent = false
                while (true) {
                    val plannedSegment = planner.nextSegment()
                    // A fresh install has an empty outbox. It still needs one request to pull
                    // remote history, so an empty batch is sent once as a pull-only request.
                    val pullOnly = plannedSegment == null && batch.isEmpty() && !pullOnlySent
                    if (plannedSegment == null && !pullOnly) break
                    if (pullOnly) pullOnlySent = true
                    val segment = plannedSegment ?: emptyList()
                    val response = try {
                        client.post(
                            sessionToken = session.sessionCookies,
                            deviceId = session.deviceId,
                            cursor = cursor,
                            outbox = segment
                        )
                    } catch (failure: CustomerSyncHttpException) {
                        when (failure.statusCode) {
                            400 -> {
                                if (segment.isEmpty() ||
                                    failure.errorCode == CustomerSyncAttentionMessages.INVALID_REQUEST_CODE
                                ) {
                                    // The request itself is malformed (device, cursor, shape), so
                                    // no event is to blame and nothing may be quarantined.
                                    flagAttention(CustomerSyncAttentionMessages.forCode(failure.errorCode, 400))
                                    return CustomerSyncAttempt.NEEDS_ATTENTION
                                }
                                // The server validates the whole batch. Isolate the invalid
                                // event instead of wedging every later event behind it.
                                val blocked = planner.onRejected()
                                if (blocked != null) {
                                    outboxDao.markBlocked(listOf(blocked.eventId))
                                }
                                continue
                            }
                            401, 403, 409 -> {
                                // A removed device is terminal: stop everything and erase the
                                // phone instead of letting it register itself again.
                                if (failure.statusCode == 409 &&
                                    failure.errorCode == CustomerSyncAttentionMessages.DEVICE_REVOKED_CODE
                                ) {
                                    flagAttention(
                                        CustomerSyncAttentionMessages.forCode(
                                            failure.errorCode,
                                            failure.statusCode
                                        )
                                    )
                                    wipeCoordinator.requestDeviceRemovalWipe()
                                    return CustomerSyncAttempt.NEEDS_ATTENTION
                                }
                                // An unregistered device can often be re-established with
                                // the existing session. Do it once, then retry the same segment.
                                if (failure.statusCode == 409 && !deviceRecoveryAttempted &&
                                    recoverDeviceRegistration()
                                ) {
                                    deviceRecoveryAttempted = true
                                    session = sessionStore.get() ?: return CustomerSyncAttempt.NOT_READY
                                    cursor = stateDao.get()?.cursor ?: cursor
                                    continue
                                }
                                flagAttention(
                                    CustomerSyncAttentionMessages.forCode(
                                        failure.errorCode,
                                        failure.statusCode
                                    )
                                )
                                return CustomerSyncAttempt.NEEDS_ATTENTION
                            }
                            else -> {
                                scheduleRetry(batch)
                                return CustomerSyncAttempt.RETRY
                            }
                        }
                    } catch (failure: CustomerSyncConfigurationException) {
                        flagAttention(
                            CustomerSyncAttentionMessages.configuration(
                                failure.message ?: CustomerSyncAttentionMessages.CONFIGURATION
                            )
                        )
                        return CustomerSyncAttempt.NEEDS_ATTENTION
                    } catch (_: Exception) {
                        scheduleRetry(batch)
                        return CustomerSyncAttempt.RETRY
                    }
                    val oldCursor = cursor
                    try {
                        roomApplier.applyResponse(
                            acknowledgedEventIds = segment.map { it.eventId },
                            events = response.events,
                            cursor = response.cursor,
                            localDeviceId = session.deviceId
                        )
                    } catch (_: Exception) {
                        scheduleRetry(batch)
                        return CustomerSyncAttempt.RETRY
                    }
                    cursor = response.cursor
                    if (plannedSegment != null) planner.onUploaded()
                    val moreRemoteEvents = CustomerSyncPullPolicy.hasMore(
                        returnedEvents = response.events.size,
                        maxReturnedEvents = MAX_RETURNED_EVENTS,
                        previousCursor = oldCursor,
                        newCursor = cursor
                    )
                    _remoteEventsRemain.value = moreRemoteEvents
                    _syncError.value = null
                }
                scheduleNextPendingRetry()
                if (_remoteEventsRemain.value) continue
                if (batch.isNotEmpty()) continue
                break
            }
            scheduleNextPendingRetry()
            return CustomerSyncAttempt.SUCCESS
        } finally {
            _isRunning.value = false
            syncLock.unlock()
        }
    }

    /**
     * Re-registers this installation using the current session. It only succeeds while the
     * session is still valid; an expired session is surfaced as an authentication error.
     */
    private suspend fun recoverDeviceRegistration(): Boolean {
        val current = sessionStore.get() ?: return false
        val prepared = authRepository.prepareSession(current).getOrNull() ?: return false
        if (prepared.accountId != current.accountId) return false
        sessionStore.save(prepared)
        activateAccount(prepared.accountId, prepared.deviceId)
        return true
    }

    private fun flagAttention(attention: SyncAttention) {
        // A needs-attention reason replaces any earlier transient error; leaving both would
        // let stale error text linger in the UI state after recovery.
        _syncError.value = null
        _attention.value = attention
    }

    private suspend fun scheduleRetry(batch: List<CustomerSyncOutboxEntity>) {
        val attempts = (batch.maxOfOrNull { it.attempts } ?: 0) + 1
        val baseDelay = (RETRY_BASE_DELAY_MS * (1L shl (attempts - 1).coerceAtMost(16)))
            .coerceAtMost(RETRY_MAX_DELAY_MS)
        val jitter = Random.nextLong(0, (baseDelay / 5).coerceAtLeast(1))
        if (batch.isNotEmpty()) {
            outboxDao.scheduleRetry(batch.map { it.eventId }, System.currentTimeMillis() + baseDelay + jitter)
        }
        _syncError.value = "Sync could not finish. Local changes remain on this phone and will be retried."
        _remoteEventsRemain.value = false
        scope.launch {
            delay(baseDelay + jitter)
            if (connectivityMonitor.online.value) syncAutomatically()
        }
    }

    private suspend fun scheduleNextPendingRetry() {
        if (outboxDao.count() == 0) return
        val nextAttemptAt = outboxDao.nextAttemptAt() ?: return
        val delayMillis = (nextAttemptAt - System.currentTimeMillis()).coerceAtLeast(1_000)
        scope.launch {
            delay(delayMillis)
            if (connectivityMonitor.online.value) syncAutomatically()
        }
    }

    companion object {
        private const val MAX_UPLOAD_EVENTS = 250
        private const val MAX_RETURNED_EVENTS = 500
        private const val RETRY_BASE_DELAY_MS = 30_000L
        private const val RETRY_MAX_DELAY_MS = 6 * 60 * 60 * 1000L
    }
}

/** Changes whenever sign-in, device registration, or account identity changes. */
private fun OnlineSession.identityKey(): String =
    "$accountId|$deviceId|${sessionCookies.hashCode()}|$passwordChangeRequired"

@Module
@InstallIn(SingletonComponent::class)
abstract class CustomerSyncRepositoryModule {
    @Binds
    @Singleton
    abstract fun bindCustomerSyncRepository(impl: CustomerSyncRepositoryImpl): CustomerSyncRepository
}
