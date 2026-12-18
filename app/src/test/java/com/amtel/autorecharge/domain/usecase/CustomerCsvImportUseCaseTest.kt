package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.domain.customerimport.CsvFileError
import com.amtel.autorecharge.domain.customerimport.CsvIssueReason
import com.amtel.autorecharge.domain.customerimport.CustomerCsvParseResult
import com.amtel.autorecharge.domain.customerimport.CustomerCsvPreview
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.repository.CustomerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerCsvImportUseCaseTest {

    private class RecordingCustomerRepository(
        seed: List<CustomerEntity> = emptyList()
    ) : CustomerRepository {

        val customers = seed.toMutableList()
        private var nextId = 100L

        override fun getAll(): Flow<List<CustomerEntity>> = MutableStateFlow(customers.toList())
        override suspend fun getAllIncludingDeleted(): List<CustomerEntity> = customers.toList()
        override suspend fun getById(id: Long): CustomerEntity? = customers.firstOrNull { it.id == id }
        override suspend fun findBySyncId(syncId: String): CustomerEntity? =
            customers.firstOrNull { it.syncId == syncId }

        override suspend fun findByNumber(number: String): CustomerEntity? =
            customers.firstOrNull { it.numbers().contains(number) }

        override suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity? =
            customers.firstOrNull { it.id != excludeId && it.numbers().contains(number) }

        override fun search(query: String): Flow<List<CustomerEntity>> = MutableStateFlow(emptyList())
        override fun observeRechargeSummaries(): Flow<List<CustomerRechargeSummary>> =
            MutableStateFlow(emptyList())

        override fun observeCount(): Flow<Int> = MutableStateFlow(customers.size)

        override suspend fun save(customer: CustomerEntity, queueSync: Boolean): Long {
            val id = nextId++
            customers += customer.copy(id = id)
            return id
        }

        override suspend fun update(customer: CustomerEntity) =
            throw UnsupportedOperationException("update must not be called by the CSV import")

        override suspend fun delete(customer: CustomerEntity) =
            throw UnsupportedOperationException("delete must not be called by the CSV import")

        override suspend fun count(): Int = customers.size

        private fun CustomerEntity.numbers(): List<String> =
            listOfNotNull(payingNumber, payingNumber2, rechargeNumber)
    }

    private fun csv(vararg lines: String): String = lines.joinToString("\n")

    private fun success(result: CustomerCsvParseResult): CustomerCsvPreview {
        assertTrue("Expected a successful parse, got $result", result is CustomerCsvParseResult.Success)
        return (result as CustomerCsvParseResult.Success).preview
    }

    private fun failure(result: CustomerCsvParseResult): CustomerCsvParseResult.Failure {
        assertTrue("Expected a failed parse, got $result", result is CustomerCsvParseResult.Failure)
        return result as CustomerCsvParseResult.Failure
    }

    @Test
    fun validCsvIsPreviewedAndImported() = runTest {
        val repository = RecordingCustomerRepository()
        val useCase = CustomerCsvImportUseCase(repository)

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "Amina,612345678,717654321,BULAAL"
                )
            )
        )

        assertEquals(1, preview.validRows.size)
        assertEquals(0, preview.skippedRows.size)
        assertEquals(0, preview.invalidRows.size)

        val result = useCase.commit(preview)

        assertEquals(1, result.imported)
        assertEquals(0, result.skipped)
        val saved = repository.customers.single()
        assertEquals("Amina", saved.name)
        assertEquals("612345678", saved.payingNumber)
        assertEquals("717654321", saved.rechargeNumber)
        assertEquals(PlanType.BULAAL, saved.plan)
        assertTrue(saved.isEnabled)
    }

    @Test
    fun quotedNameWithCommaIsPreserved() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "\"Amina, Yusuf\",612345678,717654321,BULAAL"
                )
            )
        )

        assertEquals("Amina, Yusuf", preview.validRows.single().name)
    }

    @Test
    fun optionalColumnsAreApplied() = runTest {
        val repository = RecordingCustomerRepository()
        val useCase = CustomerCsvImportUseCase(repository)

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,paying_number2,recharge_number,plan,enabled",
                    "Amina,612345678,901234567,717654321,BULAAL_LITE,false"
                )
            )
        )

        val row = preview.validRows.single()
        assertEquals("901234567", row.payingNumber2)
        assertEquals(PlanType.BULAAL_LITE, row.plan)
        assertFalse(row.enabled)

        useCase.commit(preview)
        assertFalse(repository.customers.single().isEnabled)
    }

    @Test
    fun planDisplayNamesAreAccepted() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "Amina,612345678,717654321,Bulaal Lite",
                    "Yusuf,901234567,712345678,Tanaad Zone 2"
                )
            )
        )

        assertEquals(PlanType.BULAAL_LITE, preview.validRows[0].plan)
        assertEquals(PlanType.TANAAD_ZONE_2, preview.validRows[1].plan)
    }

    @Test
    fun missingRequiredHeaderFails() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        val error = failure(
            useCase.preview(csv("name,paying_number", "Amina,612345678"))
        )

        assertEquals(CsvFileError.MISSING_REQUIRED_COLUMNS, error.error)
        assertTrue(error.detail.orEmpty().contains("recharge_number"))
        assertTrue(error.detail.orEmpty().contains("plan"))
    }

    @Test
    fun malformedCsvFails() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        val error = failure(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "\"Amina,612345678,717654321,BULAAL"
                )
            )
        )

        assertEquals(CsvFileError.MALFORMED_CSV, error.error)
    }

    @Test
    fun emptyFileFails() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        assertEquals(CsvFileError.EMPTY_FILE, failure(useCase.preview("")).error)
    }

    @Test
    fun invalidPhoneNumberIsReportedAndNothingIsWritten() = runTest {
        val repository = RecordingCustomerRepository()
        val useCase = CustomerCsvImportUseCase(repository)

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "Amina,12345,717654321,BULAAL"
                )
            )
        )

        assertEquals(0, preview.validRows.size)
        assertEquals(CsvIssueReason.INVALID_PAYING_NUMBER, preview.invalidRows.single().reason)

        val result = useCase.commit(preview)
        assertEquals(0, result.imported)
        assertTrue(repository.customers.isEmpty())
    }

    @Test
    fun invalidPlanIsReported() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "Amina,612345678,717654321,VIP"
                )
            )
        )

        val issue = preview.invalidRows.single()
        assertEquals(CsvIssueReason.INVALID_PLAN, issue.reason)
        assertEquals("VIP", issue.detail)
    }

    @Test
    fun invalidEnabledValueIsReported() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan,enabled",
                    "Amina,612345678,717654321,BULAAL,maybe"
                )
            )
        )

        assertEquals(CsvIssueReason.INVALID_ENABLED, preview.invalidRows.single().reason)
    }

    @Test
    fun duplicateRowsAreSkipped() = runTest {
        val repository = RecordingCustomerRepository()
        val useCase = CustomerCsvImportUseCase(repository)

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "Amina,612345678,717654321,BULAAL",
                    "Amina again,612345678,717654321,BULAAL"
                )
            )
        )

        assertEquals(1, preview.validRows.size)
        val issue = preview.skippedRows.single()
        assertEquals(CsvIssueReason.DUPLICATE_IN_FILE, issue.reason)
        assertEquals(2, issue.relatedLine)

        val result = useCase.commit(preview)
        assertEquals(1, result.imported)
        assertEquals(1, repository.customers.size)
    }

    @Test
    fun mixedValidAndInvalidRowsInsertsOnlyValidRows() = runTest {
        val repository = RecordingCustomerRepository()
        val useCase = CustomerCsvImportUseCase(repository)

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "Amina,612345678,717654321,BULAAL",
                    "Broken,901234567,712345678,NOT_A_PLAN",
                    "Yusuf,901234567,712345678,TANAAD_ZONE_1"
                )
            )
        )

        assertEquals(2, preview.validRows.size)
        assertEquals(1, preview.invalidRows.size)

        val result = useCase.commit(preview)
        assertEquals(2, result.imported)
        assertEquals(setOf("Amina", "Yusuf"), repository.customers.map { it.name }.toSet())
    }

    @Test
    fun existingCustomerIsNotOverwritten() = runTest {
        val existing = CustomerEntity(
            id = 1,
            name = "Original",
            payingNumber = "612345678",
            rechargeNumber = "711111111",
            plan = PlanType.BULAAL
        )
        val repository = RecordingCustomerRepository(listOf(existing))
        val useCase = CustomerCsvImportUseCase(repository)

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "Imported,612345678,717654321,BULAAL"
                )
            )
        )

        val issue = preview.skippedRows.single()
        assertEquals(CsvIssueReason.NUMBER_ALREADY_EXISTS, issue.reason)
        assertEquals("Original", issue.existingOwner)

        val result = useCase.commit(preview)
        assertEquals(0, result.imported)
        assertEquals("Original", repository.customers.single().name)
        assertEquals("711111111", repository.customers.single().rechargeNumber)
    }

    @Test
    fun duplicateNumbersInsideOneRowAreInvalid() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,paying_number2,recharge_number,plan",
                    "Amina,0712345678,0712345678,0712345679,BULAAL"
                )
            )
        )

        assertEquals(CsvIssueReason.DUPLICATE_NUMBERS_IN_ROW, preview.invalidRows.single().reason)
    }

    @Test
    fun sameAmtelNumberAsPaymentAndRechargeIsAllowed() = runTest {
        val useCase = CustomerCsvImportUseCase(RecordingCustomerRepository())

        val preview = success(
            useCase.preview(
                csv(
                    "name,paying_number,recharge_number,plan",
                    "Amina,0712345678,0712345678,BULAAL"
                )
            )
        )

        assertEquals(1, preview.validRows.size)
        assertEquals(0, preview.invalidRows.size)
    }

    @Test
    fun failedParsingDoesNotWriteAnything() = runTest {
        val repository = RecordingCustomerRepository()
        val useCase = CustomerCsvImportUseCase(repository)

        failure(useCase.preview("not,a,customer,file"))

        assertTrue(repository.customers.isEmpty())
    }
}
