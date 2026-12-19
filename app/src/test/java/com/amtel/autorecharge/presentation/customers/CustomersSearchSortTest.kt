package com.amtel.autorecharge.presentation.customers

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.domain.model.PlanType
import org.junit.Assert.assertEquals
import org.junit.Test

/** Search normalization and list ordering for the Customers screen. */
class CustomersSearchSortTest {

    @Test
    fun `numeric search drops leading zero and country code like saved numbers`() {
        assertEquals("717102026", effectiveSearchQuery("0717102026"))
        assertEquals("717102026", effectiveSearchQuery("+252 71 710 2026"))
        assertEquals("717102026", effectiveSearchQuery("717102026"))
    }

    @Test
    fun `name search is left as typed`() {
        assertEquals("Jane Doe", effectiveSearchQuery("  Jane Doe "))
    }

    @Test
    fun `a lone zero is kept instead of matching everything`() {
        assertEquals("0", effectiveSearchQuery("0"))
    }

    private fun customer(id: Long, name: String, createdAt: Long) = CustomerEntity(
        id = id,
        name = name,
        payingNumber = "700000$id",
        rechargeNumber = "710000$id",
        plan = PlanType.BULAAL,
        createdAt = createdAt
    )

    private fun summary(id: Long, count: Int) = CustomerRechargeSummary(
        customerId = id,
        transactionCount = count,
        confirmedTotal = count * 100.0,
        lastTransactionAt = null
    )

    @Test
    fun `sorts by the selected order`() {
        val b = customer(1, "bob", createdAt = 10)
        val a = customer(2, "Alice", createdAt = 30)
        val c = customer(3, "Carl", createdAt = 20)
        val customers = listOf(b, a, c)
        val summaries = mapOf(1L to summary(1, 5), 2L to summary(2, 1), 3L to summary(3, 9))

        assertEquals(listOf(a, b, c), sortCustomers(customers, summaries, CustomerSort.NAME))
        assertEquals(listOf(a, c, b), sortCustomers(customers, summaries, CustomerSort.RECENTLY_ADDED))
        assertEquals(listOf(c, b, a), sortCustomers(customers, summaries, CustomerSort.MOST_RECHARGED))
        assertEquals(listOf(a, b, c), sortCustomers(customers, summaries, CustomerSort.LEAST_RECHARGED))
    }

    @Test
    fun `filters by plan and receiving status`() {
        val active = customer(1, "Active", createdAt = 0).copy(plan = PlanType.BULAAL, isEnabled = true)
        val paused = customer(2, "Paused", createdAt = 0).copy(plan = PlanType.BULAAL_LITE, isEnabled = false)
        val all = listOf(active, paused)

        assertEquals(all, filterCustomers(all, plan = null, status = null))
        assertEquals(listOf(active), filterCustomers(all, plan = null, status = CustomerStatusFilter.ACTIVE))
        assertEquals(listOf(paused), filterCustomers(all, plan = null, status = CustomerStatusFilter.PAUSED))
        assertEquals(listOf(paused), filterCustomers(all, plan = PlanType.BULAAL_LITE, status = null))
        assertEquals(
            emptyList<CustomerEntity>(),
            filterCustomers(all, plan = PlanType.BULAAL, status = CustomerStatusFilter.PAUSED)
        )
    }
}
