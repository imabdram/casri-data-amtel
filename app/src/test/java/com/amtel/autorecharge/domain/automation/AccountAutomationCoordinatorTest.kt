package com.amtel.autorecharge.domain.automation

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountAutomationCoordinatorTest {

    private class FakeSwitch(
        private var enabled: Boolean,
        private val log: MutableList<String>
    ) : AutomaticRechargeSwitch {
        var failure: Throwable? = null

        override suspend fun setMasterSwitch(enabled: Boolean) {
            log += "switch:$enabled"
            failure?.let { throw it }
            this.enabled = enabled
        }

        fun isEnabled(): Boolean = enabled
    }

    private class FakeService(private val log: MutableList<String>) : RechargeServiceControl {
        override fun stop() {
            log += "stop"
        }
    }

    private class FakeSession(private val log: MutableList<String>) : OnlineSessionClearer {
        override fun clear() {
            log += "clear"
        }
    }

    @Test
    fun signOut_turnsAutomationOffBeforeStoppingAndClearing() = runTest {
        val log = mutableListOf<String>()
        val switch = FakeSwitch(enabled = true, log)
        val coordinator = AccountAutomationCoordinator(switch, FakeService(log), FakeSession(log))

        val result = coordinator.signOut()

        assertTrue(result.isSuccess)
        assertEquals(listOf("switch:false", "stop", "clear"), log)
        assertEquals(false, switch.isEnabled())
    }

    @Test
    fun signOut_persistsOffEvenWhenAutomationIsAlreadyOff() = runTest {
        val log = mutableListOf<String>()
        val switch = FakeSwitch(enabled = false, log)
        val coordinator = AccountAutomationCoordinator(switch, FakeService(log), FakeSession(log))

        val result = coordinator.signOut()

        assertTrue(result.isSuccess)
        assertEquals(listOf("switch:false", "stop", "clear"), log)
    }

    @Test
    fun signOut_keepsSessionAndServiceWhenPersistingOffFails() = runTest {
        val log = mutableListOf<String>()
        val switch = FakeSwitch(enabled = true, log).apply {
            failure = IllegalStateException("settings unavailable")
        }
        val coordinator = AccountAutomationCoordinator(switch, FakeService(log), FakeSession(log))

        val result = coordinator.signOut()

        assertTrue(result.isFailure)
        // The attempt happened, but nothing after it: the session stays signed in.
        assertEquals(listOf("switch:false"), log)
        assertEquals(true, switch.isEnabled())
    }

    @Test
    fun signIn_doesNotReEnableAutomation() = runTest {
        val log = mutableListOf<String>()
        val switch = FakeSwitch(enabled = true, log)
        val coordinator = AccountAutomationCoordinator(switch, FakeService(log), FakeSession(log))
        coordinator.signOut()
        log.clear()

        coordinator.signIn()

        assertTrue("Sign-in must not write the master switch", log.isEmpty())
        assertEquals(false, switch.isEnabled())
    }
}
