package com.amtel.autorecharge.domain.customerimport

import com.amtel.autorecharge.data.local.entity.CustomerEntity

/** Writes customers in the same CSV shape [CustomerCsvImporter] reads. */
object CustomerCsvExporter {

    const val HEADER = "name,paying_number,recharge_number,plan,paying_number2,enabled,debt_amount"

    fun toCsv(customers: List<CustomerEntity>): String = buildString {
        append(HEADER).append('\n')
        customers.forEach { customer ->
            append(
                listOf(
                    customer.name,
                    customer.payingNumber,
                    customer.rechargeNumber,
                    customer.plan.name,
                    customer.payingNumber2.orEmpty(),
                    customer.isEnabled.toString(),
                    if (customer.debtAmount == 0.0) "" else customer.debtAmount.toString()
                ).joinToString(",") { field(it) }
            )
            append('\n')
        }
    }

    private fun field(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
