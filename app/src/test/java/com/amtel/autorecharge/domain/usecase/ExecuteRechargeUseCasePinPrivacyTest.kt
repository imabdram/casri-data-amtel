package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.testing.FakeRechargeQueue
import com.amtel.autorecharge.testing.FakeRechargeSettings
import com.amtel.autorecharge.testing.FakeTransactionRepository
import com.amtel.autorecharge.testing.SYNTHETIC_PIN
import com.amtel.autorecharge.testing.allFieldValues
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ExecuteRechargeUseCasePinPrivacyTest {

    @Test
    fun `configured pin is never persisted or queued in raw form`() = runTest {
        val repository = FakeTransactionRepository()
        val queue = FakeRechargeQueue()
        val settings = FakeRechargeSettings(pin = SYNTHETIC_PIN)
        val useCase = ExecuteRechargeUseCase(repository, queue, settings)
        val customer = CustomerEntity(
            id = 7L,
            name = "Test Customer",
            payingNumber = "0711111111",
            rechargeNumber = "717277574",
            plan = PlanType.BULAAL
        )

        val id = useCase(customer, 2.5)

        val stored = repository.inserted.single { it.id == id }
        assertEquals("*918*717277574*2*5*PIN#", stored.ussdCode)
        assertFalse(stored.ussdCode.contains(SYNTHETIC_PIN))
        assertFalse(stored.allFieldValues().contains(SYNTHETIC_PIN))

        val queued = queue.requests.single { it.transactionId == id }
        assertEquals(stored.ussdCode, queued.ussdCode)
        assertFalse(queued.ussdCode.contains(SYNTHETIC_PIN))
    }

    @Test
    fun `explicit customer id is stored instead of the placeholder entity id`() = runTest {
        val repository = FakeTransactionRepository()
        val queue = FakeRechargeQueue()
        val useCase = ExecuteRechargeUseCase(repository, queue, FakeRechargeSettings())
        val customer = CustomerEntity(
            id = 0L,
            name = "Test Customer",
            payingNumber = "0711111111",
            rechargeNumber = "717277574",
            plan = PlanType.BULAAL
        )

        val id = useCase(customer, 2.5, customerId = 42L)

        assertEquals(42L, repository.inserted.single { it.id == id }.customerId)
    }
}
