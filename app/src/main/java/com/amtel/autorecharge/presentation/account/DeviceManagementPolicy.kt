package com.amtel.autorecharge.presentation.account

import com.amtel.autorecharge.data.online.OnlineDevice

/** One row in the Account devices list. The current phone is always present, even before it registers. */
data class AccountDeviceItem(
    val device: OnlineDevice,
    val isCurrent: Boolean
)

/**
 * Pure device-management rules shared by the Account UI and its tests.
 *
 * Account device registration is a server record. It is deliberately separate from the SIM
 * selections and recharge data stored on this phone.
 */
object DeviceManagementPolicy {

    fun isCurrentDevice(device: OnlineDevice, currentDeviceId: String?): Boolean =
        !currentDeviceId.isNullOrBlank() && device.id == currentDeviceId

    fun currentDeviceRegistered(devices: List<OnlineDevice>, currentDeviceId: String?): Boolean =
        devices.any { isCurrentDevice(it, currentDeviceId) }

    fun canRemoveDevice(
        device: OnlineDevice,
        currentDeviceId: String?,
        online: Boolean,
        busy: Boolean
    ): Boolean = online && !busy && !isCurrentDevice(device, currentDeviceId)

    /**
     * Builds the list shown in the Account screen. This phone is always the first row and is
     * marked current, using the server record when it exists and a local fallback otherwise, so
     * the operator can see which phone they are holding even while unregistered or offline.
     * Other devices follow, sorted by name.
     */
    fun devicesForDisplay(
        devices: List<OnlineDevice>,
        currentDeviceId: String?,
        currentDeviceName: String,
        currentAppVersion: String
    ): List<AccountDeviceItem> {
        val registeredCurrent = devices.firstOrNull { isCurrentDevice(it, currentDeviceId) }
        val current = registeredCurrent ?: OnlineDevice(
            id = currentDeviceId.orEmpty(),
            displayName = currentDeviceName,
            appVersion = currentAppVersion,
            amtelSendReady = false,
            sahalSmsReady = false,
            mycashSmsReady = false,
            evcSmsReady = false,
            lastSeenAt = null,
            createdAt = null
        )
        val others = devices
            .filterNot { it.id == current.id }
            .sortedBy { it.displayName.lowercase() }
        return listOf(AccountDeviceItem(current, isCurrent = true)) +
            others.map { AccountDeviceItem(it, isCurrent = false) }
    }
}
