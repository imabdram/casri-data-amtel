package com.amtel.autorecharge.data.online

import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.usecase.RemoteRechargeForwarder
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends this phone's matched payment to another registered phone that reports an Amtel SIM.
 * The target phone claims the request and re-validates the transaction before USSD.
 */
@Singleton
class RemoteRechargeForwarderImpl @Inject constructor(
    private val authRepository: OnlineAuthRepository,
    private val sessionStore: OnlineSessionStore,
    private val connectivityMonitor: ConnectivityMonitor,
    private val settings: SettingsDataStore
) : RemoteRechargeForwarder {

    override suspend fun prefersAnotherDevice(): Boolean {
        val preferred = settings.preferredRechargeDeviceId.first()
        if (preferred.isBlank()) return false
        val session = sessionStore.get() ?: return false
        return preferred != session.deviceId
    }

    override suspend fun forward(transaction: TransactionEntity): Boolean {
        val session = sessionStore.get() ?: return false
        if (session.passwordChangeRequired || session.deviceId.isBlank()) return false
        if (!connectivityMonitor.online.value) return false
        val devices = authRepository.listDevices().getOrElse { return false }
        val candidates = devices.devices
            .filter { it.id != session.deviceId && it.amtelSendReady }
        val preferred = settings.preferredRechargeDeviceId.first()
        val target = if (preferred.isNotBlank()) {
            candidates.firstOrNull { it.id == preferred }
        } else {
            candidates.maxByOrNull { it.lastSeenAt ?: 0L }
        } ?: return false
        return authRepository.requestRemoteRecharge(
            targetDeviceId = target.id,
            transactionSyncId = transaction.syncId,
            expectedUpdatedAt = transaction.updatedAt,
            idempotencyKey = java.util.UUID.randomUUID().toString()
        ).isSuccess
    }
}
