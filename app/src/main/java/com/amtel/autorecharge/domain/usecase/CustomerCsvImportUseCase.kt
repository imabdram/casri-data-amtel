package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.customerimport.CustomerCsvImportResult
import com.amtel.autorecharge.domain.customerimport.CustomerCsvImporter
import com.amtel.autorecharge.domain.customerimport.CustomerCsvParseResult
import com.amtel.autorecharge.domain.customerimport.CustomerCsvPreview
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import javax.inject.Inject

/**
 * Reads, validates, and imports customers from a CSV file.
 *
 * [preview] never writes. [commit] inserts only the rows the user already saw as valid, using the
 * normal [CustomerRepository.save] path so sync/outbox events are queued as for any other customer.
 */
class CustomerCsvImportUseCase @Inject constructor(
    private val customerRepository: CustomerRepository
) {

    suspend fun preview(text: String): CustomerCsvParseResult =
        CustomerCsvImporter.parse(text, existingNumbers())

    suspend fun commit(preview: CustomerCsvPreview): CustomerCsvImportResult {
        var imported = 0
        var skipped = 0
        for (row in preview.validRows) {
            val numbers = listOfNotNull(row.payingNumber, row.payingNumber2, row.rechargeNumber)

            // Re-check at commit time: another customer may have been added after the preview.
            if (numbers.any { customerRepository.findByAnyNumberExcept(it, 0L) != null }) {
                skipped++
                continue
            }

            customerRepository.save(
                CustomerEntity(
                    name = row.name,
                    payingNumber = row.payingNumber,
                    payingNumber2 = row.payingNumber2,
                    rechargeNumber = row.rechargeNumber,
                    plan = row.plan,
                    isEnabled = row.enabled,
                    debtAmount = row.debtAmount
                )
            )
            imported++
        }
        return CustomerCsvImportResult(imported = imported, skipped = skipped)
    }

    private suspend fun existingNumbers(): Map<String, String> =
        customerRepository.getAllIncludingDeleted()
            .filter { it.deletedAt == null }
            .flatMap { customer ->
                listOf(customer.payingNumber, customer.payingNumber2, customer.rechargeNumber)
                    .filterNotNull()
                    .filter { it.isNotBlank() }
                    .map { PhoneNormalizer.normalize(it) to customer.name }
            }
            .toMap()
}
