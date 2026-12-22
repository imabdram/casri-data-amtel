package com.amtel.autorecharge.presentation.unknown

import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.domain.repository.BundleRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import com.amtel.autorecharge.domain.usecase.ExecuteRechargeUseCase
import com.amtel.autorecharge.domain.usecase.ResolveUnknownPaymentUseCase
import com.amtel.autorecharge.domain.ussd.CustomerNumberRules
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UnknownPaymentsViewModel @Inject constructor(
    private val unknownPaymentRepository: UnknownPaymentRepository,
    private val customerRepository: CustomerRepository,
    private val bundleRepository: BundleRepository,
    private val ignoredNumberRepository: IgnoredNumberRepository,
    private val executeRecharge: ExecuteRechargeUseCase,
    private val resolveUnknownPayment: ResolveUnknownPaymentUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(UnknownPaymentsState())
    val state: StateFlow<UnknownPaymentsState> = _state
    private val _saveError = MutableStateFlow<String?>(null)
    val saveError: StateFlow<String?> = _saveError

    init {
        unknownPaymentRepository.getActive()
            .onEach { payments ->
                _state.value = _state.value.copy(payments = payments)
            }
            .launchIn(viewModelScope)

        bundleRepository.getAll()
            .onEach { bundles ->
                _state.value = _state.value.copy(
                    bundles = bundles.filter { it.isEnabled }
                )
            }
            .launchIn(viewModelScope)

        customerRepository.getAll()
            .onEach { customers ->
                _state.value = _state.value.copy(customers = customers)
            }
            .launchIn(viewModelScope)
    }

    fun dismiss(payment: UnknownPaymentEntity) {
        viewModelScope.launch {
            unknownPaymentRepository.dismiss(payment.id)
        }
    }

    fun dismissMany(payments: List<UnknownPaymentEntity>) {
        viewModelScope.launch {
            payments.forEach { unknownPaymentRepository.dismiss(it.id) }
        }
    }

    /** Undo for dismiss/dismissMany. */
    fun restore(paymentId: Long) {
        viewModelScope.launch {
            unknownPaymentRepository.restore(paymentId)
        }
    }

    fun ignoreMany(payments: List<UnknownPaymentEntity>) {
        viewModelScope.launch {
            payments.groupBy { it.payingNumber }.forEach { (_, group) ->
                val first = group.first()
                resolveUnknownPayment.ignoreAndDismiss(
                    first.id,
                    IgnoredNumberEntity(
                        normalizedNumber = first.payingNumber,
                        senderName = first.senderName
                    )
                )
                group.drop(1).forEach { unknownPaymentRepository.dismiss(it.id) }
            }
        }
    }

    /** Undo for ignore: removes the ignored number and puts the payments back in review. */
    fun undoIgnore(numbers: List<String>, payments: List<UnknownPaymentEntity>) {
        viewModelScope.launch {
            numbers.distinct().forEach { number ->
                ignoredNumberRepository.getByNumber(number)?.let { ignoredNumberRepository.delete(it) }
            }
            payments.forEach { unknownPaymentRepository.restore(it.id) }
        }
    }

    fun addCustomer(
        payment: UnknownPaymentEntity,
        name: String,
        rechargeNumber: String,
        plan: PlanType,
        rechargeNow: Boolean,
        rechargeAmount: Double? = null,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val formatError = CustomerNumberRules.paymentNumberError(payment.payingNumber)
                ?: CustomerNumberRules.rechargeNumberError(rechargeNumber)
            if (formatError != null) {
                _saveError.value = formatError
                return@launch
            }
            val normalizedPayingNumber = PhoneNormalizer.normalize(payment.payingNumber)
            val normalizedRechargeNumber = PhoneNormalizer.normalize(rechargeNumber)
            if (normalizedPayingNumber == normalizedRechargeNumber &&
                !normalizedPayingNumber.startsWith("71")) {
                _saveError.value = "Payment Number and Amtel Number must be different."
                return@launch
            }
            if (customerRepository.findByAnyNumberExcept(normalizedPayingNumber, 0L) != null ||
                (normalizedRechargeNumber.isNotBlank() &&
                    customerRepository.findByAnyNumberExcept(normalizedRechargeNumber, 0L) != null)
            ) {
                _saveError.value = "This payment or Amtel number already belongs to another customer."
                return@launch
            }
            val customer = CustomerEntity(
                name = name,
                payingNumber = normalizedPayingNumber,
                rechargeNumber = normalizedRechargeNumber,
                plan = plan
            )
            val id = resolveUnknownPayment.addCustomerAndDismiss(payment.id, customer)
            _saveError.value = null
            if (rechargeNow && normalizedRechargeNumber.isNotBlank()) {
                executeRecharge(customer.copy(id = id), rechargeAmount ?: payment.amount)
            }
            onSaved()
        }
    }

    fun clearSaveError() { _saveError.value = null }

    suspend fun isPaymentNumberDuplicate(number: String, customerId: Long): Boolean {
        if (CustomerNumberRules.paymentNumberError(number) != null) return false
        return customerRepository.findByAnyNumberExcept(number, customerId) != null
    }

    suspend fun isAmtelNumberDuplicate(number: String, customerId: Long): Boolean {
        if (CustomerNumberRules.rechargeNumberError(number) != null) return false
        return customerRepository.findByAnyNumberExcept(number, customerId) != null
    }

    data class UnknownPaymentsState(
        val payments: List<UnknownPaymentEntity> = emptyList(),
        val bundles: List<BundleEntity> = emptyList(),
        val customers: List<CustomerEntity> = emptyList()
    )
}
