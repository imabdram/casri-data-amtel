package com.amtel.autorecharge.presentation.account

import com.amtel.autorecharge.data.online.OnlineDevice

/**
 * Pure device-management rules shared by the Account UI and its tests.
 *
 * Account device registration is a server record. It is deliberately separate from the SIM
 * selections and recharge data stored on this phone.
 */
object DeviceManagementPolicy {

    const val MAX_DEVICES = 2

    fun isCurrentDevice(device: OnlineDevice, currentDeviceId: String?): Boolean =
        !currentDeviceId.isNullOrBlank() && device.id == currentDeviceId

    fun currentDeviceRegistered(devices: List<OnlineDevice>, currentDeviceId: String?): Boolean =
        devices.any { isCurrentDevice(it, currentDeviceId) }

    fun limitReached(deviceCount: Int, limit: Int = MAX_DEVICES): Boolean =
        deviceCount >= limit

    fun canRemoveDevice(
        device: OnlineDevice,
        currentDeviceId: String?,
        online: Boolean,
        busy: Boolean
    ): Boolean = online && !busy && !isCurrentDevice(device, currentDeviceId)
}
