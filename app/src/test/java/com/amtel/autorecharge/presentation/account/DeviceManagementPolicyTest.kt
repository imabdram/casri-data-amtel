package com.amtel.autorecharge.presentation.account

import com.amtel.autorecharge.data.online.OnlineDevice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceManagementPolicyTest {

    private fun device(id: String) = OnlineDevice(
        id = id,
        displayName = "samsung SM-A5660",
        appVersion = "1.0.0",
        amtelSendReady = false,
        sahalSmsReady = true,
        mycashSmsReady = true,
        evcSmsReady = true,
        lastSeenAt = null,
        createdAt = null
    )

    private val current = device("a0000000-0000-4000-8000-000000000001")
    private val other = device("b0000000-0000-4000-8000-000000000002")

    @Test
    fun identifiesCurrentDevice() {
        assertTrue(DeviceManagementPolicy.isCurrentDevice(current, current.id))
        assertFalse(DeviceManagementPolicy.isCurrentDevice(other, current.id))
        assertFalse(DeviceManagementPolicy.isCurrentDevice(current, null))
    }

    @Test
    fun currentDeviceMustBeInTheLoadedList() {
        assertTrue(DeviceManagementPolicy.currentDeviceRegistered(listOf(current, other), current.id))
        assertFalse(DeviceManagementPolicy.currentDeviceRegistered(listOf(other), current.id))
    }

    @Test
    fun twoDeviceLimitCannotRegisterAThird() {
        assertFalse(DeviceManagementPolicy.limitReached(1))
        assertTrue(DeviceManagementPolicy.limitReached(2))
        assertTrue(DeviceManagementPolicy.limitReached(3))
    }

    @Test
    fun currentDeviceCanNeverBeRemoved() {
        assertFalse(DeviceManagementPolicy.canRemoveDevice(current, current.id, online = true, busy = false))
        assertTrue(DeviceManagementPolicy.canRemoveDevice(other, current.id, online = true, busy = false))
    }

    @Test
    fun removalNeedsNetworkAndIdleState() {
        assertFalse(DeviceManagementPolicy.canRemoveDevice(other, current.id, online = false, busy = false))
        assertFalse(DeviceManagementPolicy.canRemoveDevice(other, current.id, online = true, busy = true))
    }
}
