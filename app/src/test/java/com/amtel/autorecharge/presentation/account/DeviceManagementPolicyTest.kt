package com.amtel.autorecharge.presentation.account

import com.amtel.autorecharge.data.online.OnlineDevice
import org.junit.Assert.assertEquals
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
    fun currentDeviceCanNeverBeRemoved() {
        assertFalse(DeviceManagementPolicy.canRemoveDevice(current, current.id, online = true, busy = false))
        assertTrue(DeviceManagementPolicy.canRemoveDevice(other, current.id, online = true, busy = false))
    }

    @Test
    fun removalNeedsNetworkAndIdleState() {
        assertFalse(DeviceManagementPolicy.canRemoveDevice(other, current.id, online = false, busy = false))
        assertFalse(DeviceManagementPolicy.canRemoveDevice(other, current.id, online = true, busy = true))
    }

    @Test
    fun displayListPutsRegisteredCurrentDeviceFirst() {
        val items = DeviceManagementPolicy.devicesForDisplay(
            devices = listOf(other, current),
            currentDeviceId = current.id,
            currentDeviceName = "local phone",
            currentAppVersion = "9.9.9"
        )

        assertEquals(2, items.size)
        assertTrue(items.first().isCurrent)
        assertEquals(current, items.first().device)
        assertFalse(items[1].isCurrent)
    }

    @Test
    fun displayListIncludesThisPhoneWhenUnregistered() {
        val items = DeviceManagementPolicy.devicesForDisplay(
            devices = listOf(other),
            currentDeviceId = current.id,
            currentDeviceName = "samsung SM-A566",
            currentAppVersion = "1.2.3"
        )

        assertEquals(2, items.size)
        assertTrue(items.first().isCurrent)
        assertEquals(current.id, items.first().device.id)
        assertEquals("samsung SM-A566", items.first().device.displayName)
        assertEquals("1.2.3", items.first().device.appVersion)
        assertFalse(items[1].isCurrent)
    }

    @Test
    fun displayListIncludesThisPhoneWhenDeviceIdIsBlank() {
        val items = DeviceManagementPolicy.devicesForDisplay(
            devices = listOf(other),
            currentDeviceId = null,
            currentDeviceName = "local phone",
            currentAppVersion = "1.0.0"
        )

        assertEquals(2, items.size)
        assertTrue(items.first().isCurrent)
        assertEquals("", items.first().device.id)
    }

    @Test
    fun displayListSortsOtherDevicesByName() {
        val alpha = other.copy(id = "c0000000-0000-4000-8000-000000000003", displayName = "Alpha phone")
        val zulu = other.copy(id = "d0000000-0000-4000-8000-000000000004", displayName = "Zulu phone")

        val items = DeviceManagementPolicy.devicesForDisplay(
            devices = listOf(zulu, alpha),
            currentDeviceId = current.id,
            currentDeviceName = "local phone",
            currentAppVersion = "1.0.0"
        )

        assertEquals(listOf("Alpha phone", "Zulu phone"), items.drop(1).map { it.device.displayName })
    }

    @Test
    fun displayListDoesNotDuplicateCurrentDevice() {
        val items = DeviceManagementPolicy.devicesForDisplay(
            devices = listOf(current, other),
            currentDeviceId = current.id,
            currentDeviceName = "local phone",
            currentAppVersion = "1.0.0"
        )

        assertEquals(2, items.size)
        assertEquals(1, items.count { it.device.id == current.id })
    }
}
