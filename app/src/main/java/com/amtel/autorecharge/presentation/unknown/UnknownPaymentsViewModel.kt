package com.amtel.autorecharge.presentation.unknown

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
    private val ignoredNumberRepository: IgnoredNumberRepository,
    private val executeRecharge: ExecuteRechargeUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(UnknownPaymentsState())
    val state: StateFlow<UnknownPaymentsState> = _state

    init {
        unknownPaymentRepository.getActive()
            .onEach { payments ->
                _state.value = _state.value.copy(payments = payments)
            }
            .launchIn(viewModelScope)
    }

    fun dismiss(payment: UnknownPaymentEntity) {
        viewModelScope.launch {
            unknownPaymentRepository.dismiss(payment.id)
        }
    }

    fun ignore(payment: UnknownPaymentEntity) {
        viewModelScope.launch {
            ignoredNumberRepository.insert(
                IgnoredNumberEntity(
                    normalizedNumber = payment.payingNumber,
                    senderName = payment.senderName
                )
            )
            unknownPaymentRepository.dismiss(payment.id)
        }
    }

    fun addCustomer(
        payment: UnknownPaymentEntity,
        name: String,
        plan: PlanType,
        rechargeNow: Boolean
    ) {
        viewModelScope.launch {
            val rechargeNumber = if (payment.payingNumber.startsWith("71")) payment.payingNumber else ""
            val customer = CustomerEntity(
                name = name,
                payingNumber = payment.payingNumber,
                rechargeNumber = rechargeNumber,
                plan = plan
            )
            val id = customerRepository.save(customer)
            unknownPaymentRepository.dismiss(payment.id)
            if (rechargeNow && rechargeNumber.isNotBlank()) {
                executeRecharge(customer.copy(id = id), payment.amount)
            }
        }
    }

    data class UnknownPaymentsState(
        val payments: List<UnknownPaymentEntity> = emptyList()
    )
}
