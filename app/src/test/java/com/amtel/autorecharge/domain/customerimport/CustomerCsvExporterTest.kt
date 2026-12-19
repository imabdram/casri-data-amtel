package com.amtel.autorecharge.domain.customerimport

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CustomerCsvExporterTest {

    @Test
    fun `exported csv imports back with escaped names and all fields`() {
        val csv = CustomerCsvExporter.toCsv(
            listOf(
                CustomerEntity(
                    name = "Amina, \"the\" boss",
                    payingNumber = "612345678",
                    rechargeNumber = "717654321",
                    plan = PlanType.BULAAL,
                    isEnabled = false
                ),
                CustomerEntity(
                    name = "Hodan",
                    payingNumber = "611111111",
                    payingNumber2 = "632222222",
                    rechargeNumber = "717000000",
                    plan = PlanType.TANAAD_ZONE_1
                )
            )
        )

        val parsed = CustomerCsvImporter.parse(csv) as CustomerCsvParseResult.Success
        assertEquals(2, parsed.preview.validRows.size)
        assertEquals("Amina, \"the\" boss", parsed.preview.validRows[0].name)
        assertFalse(parsed.preview.validRows[0].enabled)
        assertEquals("632222222", parsed.preview.validRows[1].payingNumber2)
        assertEquals(PlanType.TANAAD_ZONE_1, parsed.preview.validRows[1].plan)
    }
}
