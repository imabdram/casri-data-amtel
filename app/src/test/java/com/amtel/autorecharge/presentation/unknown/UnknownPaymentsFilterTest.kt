package com.amtel.autorecharge.presentation.unknown

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnknownPaymentsFilterTest {

    private fun payment(
        id: Long,
        name: String,
        number: String,
        amount: Double,
        provider: String = "SAHAL",
        rawSms: String = "simulated",
        timestamp: Long = 0
    ) = UnknownPaymentEntity(
        id = id,
        uniqueKey = "test-$id",
        provider = provider,
        senderName = name,
        payingNumber = number,
        amount = amount,
        rawSms = rawSms,
        timestamp = timestamp
    )

    private fun customer(
        id: Long,
        name: String,
        payingNumber: String,
        payingNumber2: String? = null,
        rechargeNumber: String = "710000009",
        isEnabled: Boolean = true
    ) = CustomerEntity(
        id = id,
        name = name,
        payingNumber = payingNumber,
        payingNumber2 = payingNumber2,
        rechargeNumber = rechargeNumber,
        plan = PlanType.BULAAL,
        isEnabled = isEnabled
    )

    private val payments = listOf(
        payment(1, "Ali Hassan", "717000111", 5.25),
        payment(2, "Fadumo Mire", "717000222", 1.5, provider = "MYCASH"),
        payment(3, "Ali Nuur", "612000333", 10.0, provider = "EVC")
    )

    @Test
    fun `no query or provider keeps every payment`() {
        assertEquals(payments, filterUnknownPayments(payments, "", null))
    }

    @Test
    fun `search matches name number amount and provider label case-insensitively`() {
        assertEquals(listOf(payments[0], payments[2]), filterUnknownPayments(payments, "ali", null))
        assertEquals(listOf(payments[1]), filterUnknownPayments(payments, "717000222", null))
        assertEquals(listOf(payments[2]), filterUnknownPayments(payments, "\$10", null))
        assertEquals(listOf(payments[2]), filterUnknownPayments(payments, "evcplus", null))
    }

    @Test
    fun `provider filter is combined with the search`() {
        assertEquals(listOf(payments[1]), filterUnknownPayments(payments, "", "MyCash"))
        assertEquals(emptyList<UnknownPaymentEntity>(), filterUnknownPayments(payments, "ali", "MyCash"))
    }

    @Test
    fun `payer groups are newest first and keep each payer together`() {
        val newer = payment(5, "Ali Hassan", "717000111", 3.0, timestamp = 3_000)
        val other = payment(6, "Fadumo Mire", "717000222", 1.0, timestamp = 2_000)
        val older = payment(4, "Ali Hassan", "717000111", 2.0, timestamp = 1_000)

        val grouped = groupUnknownPaymentsByPayer(listOf(newer, other, older))

        assertEquals(listOf("717000111", "717000222"), grouped.map { it.first })
        assertEquals(listOf(5L, 4L), grouped.first().second.map { it.id })
    }

    @Test
    fun `no reason when no customer has the number`() {
        assertNull(unknownPaymentReason(payments[0], listOf(customer(1, "Other", "717000999"))))
    }

    @Test
    fun `owner is only a single enabled customer`() {
        val owner = customer(1, "Ali Hassan", "717000111")
        assertEquals(owner, unknownPaymentOwner(payments[0], listOf(owner)))
        assertNull(unknownPaymentOwner(payments[0], listOf(customer(1, "Ali Hassan", "717000111", isEnabled = false))))
        assertNull(unknownPaymentOwner(payments[0], listOf(customer(1, "Other", "717000999"))))
        assertNull(
            unknownPaymentOwner(
                payments[0],
                listOf(customer(1, "First", "717000111"), customer(2, "Second", "717000111"))
            )
        )
    }

    @Test
    fun `reason points at the customer that now owns the number`() {
        assertEquals(
            "This number now belongs to Ali Hassan",
            unknownPaymentReason(payments[0], listOf(customer(1, "Ali Hassan", "0717000111")))
        )
    }

    @Test
    fun `reason flags a disabled customer`() {
        assertEquals(
            "Ali Hassan has receiving payments off",
            unknownPaymentReason(payments[0], listOf(customer(1, "Ali Hassan", "717000111", isEnabled = false)))
        )
    }

    @Test
    fun `reason flags a shared number`() {
        val customers = listOf(
            customer(1, "First", "717000111"),
            customer(2, "Second", "717000111")
        )

        assertEquals(
            "This number is shared by 2 customers",
            unknownPaymentReason(payments[0], customers)
        )
    }

    @Test
    fun `reason matches the second payment number and the recharge number`() {
        assertEquals(
            "This number now belongs to Second Number",
            unknownPaymentReason(payments[0], listOf(customer(1, "Second Number", "717000999", payingNumber2 = "717000111")))
        )
        assertEquals(
            "This number now belongs to Recharge Number",
            unknownPaymentReason(payments[0], listOf(customer(1, "Recharge Number", "717000999", rechargeNumber = "717000111")))
        )
    }

    @Test
    fun `match is offered only for a customer with the same name`() {
        val customers = listOf(
            customer(1, "  ali   HASSAN ", "717000999"),
            customer(2, "Fadumo Mire", "717000888")
        )

        assertEquals(setOf(1L), matchableCustomerIds(listOf(payments[0]), customers))
        assertEquals(emptySet<Long>(), matchableCustomerIds(listOf(payments[2]), customers))
    }
}
