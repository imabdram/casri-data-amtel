package com.amtel.autorecharge.domain.ussd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimSelectionPolicyTest {

    private val sim1 = DetectedSim(subscriptionId = 11, slotIndex = 0, displayName = "Hormuud")
    private val sim2 = DetectedSim(subscriptionId = 22, slotIndex = 1, displayName = "Telesom")

    @Test
    fun `Amtel SIM detected means this phone can send`() {
        assertTrue(SimSelectionPolicy.isAmtelSendReady(11, false, listOf(sim1, sim2)))
        assertTrue(SimSelectionPolicy.amtelDetected(11, false, listOf(sim1, sim2)))
    }

    @Test
    fun `no Amtel SIM detected means this phone cannot send`() {
        assertFalse(SimSelectionPolicy.isAmtelSendReady(-1, false, listOf(sim1, sim2)))
        assertFalse(SimSelectionPolicy.isAmtelSendReady(11, true, listOf(sim1, sim2)))
        assertFalse(SimSelectionPolicy.amtelDetected(-1, false, listOf(sim1, sim2)))
    }

    @Test
    fun `Both SIMs is only offered when no Amtel SIM is detected`() {
        assertFalse(SimSelectionPolicy.showBothSimsOption(amtelDetected = true))
        assertTrue(SimSelectionPolicy.showBothSimsOption(amtelDetected = false))
    }

    @Test
    fun `Not on this phone keeps SMS monitoring enabled`() {
        assertTrue(SimSelectionPolicy.acceptsPaymentSms(PaymentSmsSource.NOT_ON_DEVICE, 11))
        assertTrue(SimSelectionPolicy.acceptsPaymentSms(PaymentSmsSource.NOT_ON_DEVICE, 22))
        assertTrue(SimSelectionPolicy.acceptsPaymentSms(PaymentSmsSource.NOT_ON_DEVICE, -1))
    }

    @Test
    fun `Both SIMs accepts either detected SIM`() {
        assertTrue(SimSelectionPolicy.acceptsPaymentSms(PaymentSmsSource.BOTH_SIMS, 11))
        assertTrue(SimSelectionPolicy.acceptsPaymentSms(PaymentSmsSource.BOTH_SIMS, 22))
    }

    @Test
    fun `specific source filters by subscription ID`() {
        assertTrue(SimSelectionPolicy.acceptsPaymentSms(11, 11))
        assertFalse(SimSelectionPolicy.acceptsPaymentSms(11, 22))
    }

    @Test
    fun `SIM removal makes a stored Amtel ID not ready`() {
        assertFalse(SimSelectionPolicy.isAmtelSendReady(11, false, listOf(sim2)))
    }

    @Test
    fun `slot changes do not change the selected subscription identity`() {
        val moved = sim1.copy(slotIndex = 1)
        assertTrue(SimSelectionPolicy.isAmtelSendReady(11, false, listOf(moved, sim2.copy(slotIndex = 0))))
    }

    @Test
    fun `default payment source uses the subscription ID not the slot`() {
        assertEquals(11, SimSelectionPolicy.defaultPaymentSource(11, amtelDetected = true))
        assertEquals(PaymentSmsSource.BOTH_SIMS, SimSelectionPolicy.defaultPaymentSource(11, amtelDetected = false))
    }

    @Test
    fun `labels use the detected SIM name and slot number`() {
        assertEquals("Hormuud — SIM 1", sim1.label)
        assertEquals("Telesom — SIM 2", sim2.label)
    }

    @Test
    fun `only the SIM-owning device is send-ready`() {
        assertTrue(SimSelectionPolicy.isAmtelSendReady(11, false, listOf(sim1)))
        assertFalse(SimSelectionPolicy.isAmtelSendReady(22, false, listOf(sim1)))
    }
}
