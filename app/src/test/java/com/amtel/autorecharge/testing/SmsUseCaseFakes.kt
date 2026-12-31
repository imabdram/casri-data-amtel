package com.amtel.autorecharge.testing

import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.repository.AmtelSalesEventRepository
import com.amtel.autorecharge.domain.repository.BundleRepository
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.ExternalRechargeRepository
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import com.amtel.autorecharge.domain.repository.WalletBalanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

class FakeCustomerRepository(private val customer: CustomerEntity?) : CustomerRepository {
    override fun getAll(): Flow<List<CustomerEntity>> = MutableStateFlow(listOfNotNull(customer))
    override suspend fun getAllIncludingDeleted(): List<CustomerEntity> = listOfNotNull(customer)
    override suspend fun getById(id: Long): CustomerEntity? = customer?.takeIf { it.id == id }
    override suspend fun findBySyncId(syncId: String): CustomerEntity? =
        customer?.takeIf { it.syncId == syncId }

    override suspend fun findByNumber(number: String): CustomerEntity? =
        customer?.takeIf { it.payingNumber == number }

    override suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity? =
        customer?.takeIf { it.id != excludeId && (it.payingNumber == number || it.payingNumber2 == number) }

    override fun search(query: String): Flow<List<CustomerEntity>> = flowOf(emptyList())
    override fun observeRechargeSummaries(): Flow<List<CustomerRechargeSummary>> =
        MutableStateFlow(emptyList())

    override fun observeCount(): Flow<Int> = MutableStateFlow(0)
    override suspend fun save(customer: CustomerEntity, queueSync: Boolean): Long = error("Not used")
    override suspend fun update(customer: CustomerEntity) = Unit
    override suspend fun delete(customer: CustomerEntity) = Unit
    override suspend fun count(): Int = 0
}

class FakeExternalRechargeRepository : ExternalRechargeRepository {
    val recorded = mutableListOf<ExternalRechargeEntity>()
    var recent: ExternalRechargeEntity? = null
    var recentForNumber: ExternalRechargeEntity? = null
    var latest: ExternalRechargeEntity? = null

    override suspend fun record(recharge: ExternalRechargeEntity): Long {
        recorded += recharge
        return recorded.size.toLong()
    }

    override suspend fun findRecent(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): ExternalRechargeEntity? = recent

    override suspend fun findRecentForNumber(
        rechargeNumber: String,
        since: Long
    ): ExternalRechargeEntity? = recentForNumber

    override suspend fun findLatestByNumberAndAmount(
        rechargeNumber: String,
        amount: Double
    ): ExternalRechargeEntity? = latest
}

class FakeAmtelSalesEventRepository : AmtelSalesEventRepository {
    val recorded = mutableListOf<AmtelSalesEventEntity>()
    override suspend fun record(event: AmtelSalesEventEntity): Long {
        recorded += event
        return (recorded.maxOfOrNull { it.id } ?: 0L) + 1L
    }
    override fun observeTodaySales(startOfDay: Long): Flow<Double> = MutableStateFlow(
        recorded.filter { it.timestamp >= startOfDay }
            .sumOf { if (it.isReversal) -it.amount else it.amount }
    )
}

class FakeUnknownPaymentRepository : UnknownPaymentRepository {
    val inserted = mutableListOf<UnknownPaymentEntity>()

    override fun getActive(): Flow<List<UnknownPaymentEntity>> = MutableStateFlow(inserted.toList())
    override fun getActiveCount(): Flow<Int> = MutableStateFlow(inserted.size)
    override suspend fun countActiveSince(since: Long): Int = 0

    override suspend fun getByUniqueKey(key: String): UnknownPaymentEntity? =
        inserted.firstOrNull { it.uniqueKey == key }

    override suspend fun getByFingerprint(fingerprint: String): UnknownPaymentEntity? =
        inserted.firstOrNull { fingerprint.isNotBlank() && it.fingerprint == fingerprint }

    override suspend fun insert(payment: UnknownPaymentEntity): Long {
        val id = (inserted.maxOfOrNull { it.id } ?: 0) + 1
        inserted += payment.copy(id = id)
        return id
    }

    override suspend fun update(payment: UnknownPaymentEntity) = Unit
    override suspend fun dismiss(id: Long) = Unit
    override suspend fun restore(id: Long) = Unit
    override suspend fun delete(id: Long) = Unit
}

class FakeIgnoredNumberRepository : IgnoredNumberRepository {
    override fun getAll(): Flow<List<IgnoredNumberEntity>> = MutableStateFlow(emptyList())
    override suspend fun getByNumber(number: String): IgnoredNumberEntity? = null
    override suspend fun insert(entity: IgnoredNumberEntity) = Unit
    override suspend fun delete(entity: IgnoredNumberEntity) = Unit
}

class FakeDebtRepository : com.amtel.autorecharge.domain.repository.DebtRepository {
    val applications = mutableListOf<Triple<Long, Double, Long>>() // customerId, amount, txId
    val setDebtCalls = mutableListOf<Triple<Long, Double, String?>>()
    val added = mutableListOf<Triple<Long, Double, String?>>()
    val payments = mutableListOf<Triple<Long, Double, String?>>()
    var result: com.amtel.autorecharge.domain.repository.DebtApplicationResult? = null
    override fun observeEvents(customerId: Long) = MutableStateFlow(emptyList<com.amtel.autorecharge.data.local.entity.DebtEventEntity>())
    override suspend fun getEvents(customerId: Long) = emptyList<com.amtel.autorecharge.data.local.entity.DebtEventEntity>()
    override suspend fun applyPayment(customerId: Long, amount: Double, transactionId: Long, note: String?): com.amtel.autorecharge.domain.repository.DebtApplicationResult? {
        if (applications.any { it.third == transactionId }) return null
        applications += Triple(customerId, amount, transactionId)
        return result ?: com.amtel.autorecharge.domain.repository.DebtApplicationResult(amount, amount, 0.0, true, 0.0)
    }
    override suspend fun setDebt(customerId: Long, newDebtAmount: Double, note: String?) {
        setDebtCalls += Triple(customerId, newDebtAmount, note)
    }
    override suspend fun addDebt(customerId: Long, amount: Double, note: String?): com.amtel.autorecharge.domain.repository.DebtApplicationResult? {
        added += Triple(customerId, amount, note)
        return com.amtel.autorecharge.domain.repository.DebtApplicationResult(amount, 0.0, amount, false, 0.0)
    }
    override suspend fun recordPayment(customerId: Long, amount: Double, note: String?): com.amtel.autorecharge.domain.repository.DebtApplicationResult? {
        payments += Triple(customerId, amount, note)
        return com.amtel.autorecharge.domain.repository.DebtApplicationResult(amount, amount, 0.0, true, 0.0)
    }
    override suspend fun reverseEvent(eventId: Long) = false
}

class FakeWalletBalanceRepository : WalletBalanceRepository {
    val recorded = mutableListOf<ParsedSms.Payment>()

    override fun observeAll(): Flow<List<WalletBalance>> = MutableStateFlow(emptyList())

    override suspend fun recordFromPayment(payment: ParsedSms.Payment): Boolean {
        recorded += payment
        return true
    }

    override suspend fun recordMyCashTopUp(topUp: ParsedSms.MyCashTopUp): Boolean = true
}

class FakeBundleRepository(private val validAmount: Boolean = true) : BundleRepository {
    override fun getAll(): Flow<List<BundleEntity>> = flowOf(emptyList())
    override fun getForPlan(plan: PlanType): Flow<List<BundleEntity>> = flowOf(emptyList())
    override suspend fun isValidAmount(plan: PlanType, amount: Double): Boolean = validAmount
    override suspend fun update(bundle: BundleEntity) = Unit
    override suspend fun delete(bundle: BundleEntity) = Unit
    override suspend fun seedDefaultsIfEmpty() = Unit
}
