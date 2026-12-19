package com.amtel.autorecharge.presentation.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.ussd.CustomerNumberRules
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import kotlinx.coroutines.delay
import java.util.Locale

/** Stable UI test tags for the customer form. */
object CustomerFormTags {
    const val NAME = "customer_form_name"
    const val PAYMENT_NUMBER = "customer_form_payment_number"
    const val ADD_SECOND_PAYMENT_NUMBER = "customer_form_add_second_number"
    const val SECOND_PAYMENT_NUMBER = "customer_form_second_number"
    const val RECHARGE_NUMBER = "customer_form_recharge_number"
    const val RECHARGE_AFTER_SAVE = "customer_form_recharge_after_save"
    const val SAVE = "customer_form_save"
    const val CONFIRM_SEND = "customer_form_confirm_send"

    fun plan(plan: PlanType): String = "customer_form_plan_${plan.name}"
    fun bundle(amount: Double): String = "customer_form_bundle_$amount"
}

private enum class CustomerFormStep { Form, Confirm }

/**
 * Focused, scrollable add/edit customer form.
 *
 * Saving is the primary action and never starts a recharge by itself. When "Recharge after saving"
 * is checked the form shows a confirmation step that restates the customer, Amtel number, plan, and
 * amount before the existing save-and-recharge callback runs.
 */
@Composable
fun AddEditCustomerForm(
    customer: CustomerEntity?,
    bundles: List<BundleEntity> = emptyList(),
    saveError: String? = null,
    onCheckPaymentNumberDuplicate: suspend (String, Long) -> Boolean = { _, _ -> false },
    onCheckAmtelNumberDuplicate: suspend (String, Long) -> Boolean = { _, _ -> false },
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit,
    onSaveAndSend: (CustomerEntity, Double) -> Unit = { _, _ -> },
    onClearError: () -> Unit = {},
    initialName: String = "",
    initialPaymentNumber: String = ""
) {
    val state = remember(customer?.id, initialName, initialPaymentNumber) {
        CustomerFormState(customer, initialName, initialPaymentNumber)
    }
    LaunchedEffect(state.paymentNumber, state.paymentTouched, customer?.id) {
        if (
            state.paymentTouched &&
            CustomerNumberRules.paymentNumberError(state.paymentNumber) == null
        ) {
            // Same 250 ms debounce as the customer search: one query per settled number.
            delay(250)
            state.paymentNumberAlreadyUsed =
                onCheckPaymentNumberDuplicate(state.paymentNumber, customer?.id ?: 0L)
        } else {
            state.paymentNumberAlreadyUsed = false
        }
    }
    LaunchedEffect(state.rechargeNumber, state.rechargeTouched, customer?.id) {
        if (
            state.rechargeTouched &&
            CustomerNumberRules.rechargeNumberError(state.rechargeNumber) == null
        ) {
            delay(250)
            state.amtelNumberAlreadyUsed =
                onCheckAmtelNumberDuplicate(state.rechargeNumber, customer?.id ?: 0L)
        } else {
            state.amtelNumberAlreadyUsed = false
        }
    }

    val paymentNumberDuplicate =
        state.paymentNumberAlreadyUsed || state.paymentNumberDuplicateInForm
    val amtelNumberDuplicate =
        state.amtelNumberAlreadyUsed || state.amtelNumberDuplicateInForm

    val planBundles = remember(bundles, state.plan) {
        bundles.filter { it.plan == state.plan && it.isEnabled }.sortedBy { it.amount }
    }
    val isEditing = customer != null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.tappableElement)
                )
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .fillMaxHeight(0.9f)
                    .offset(y = (-24).dp)
                    .widthIn(max = 560.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    when (state.step) {
                        CustomerFormStep.Form -> CustomerFormContent(
                            state = state,
                            isEditing = isEditing,
                            planBundles = planBundles,
                            paymentNumberDuplicate = paymentNumberDuplicate,
                            amtelNumberDuplicate = amtelNumberDuplicate,
                            saveError = saveError,
                            scrollAreaModifier = Modifier.weight(1f),
                            onDismiss = onDismiss,
                            onSave = onSave,
                            onClearError = onClearError
                        )

                        CustomerFormStep.Confirm -> CustomerConfirmationContent(
                            state = state,
                            scrollAreaModifier = Modifier.weight(1f),
                            onClose = onDismiss,
                            onBack = { state.step = CustomerFormStep.Form },
                            onSend = onSaveAndSend
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerFormContent(
    state: CustomerFormState,
    isEditing: Boolean,
    planBundles: List<BundleEntity>,
    paymentNumberDuplicate: Boolean,
    amtelNumberDuplicate: Boolean,
    saveError: String?,
    scrollAreaModifier: Modifier,
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit,
    onClearError: () -> Unit
) {
    FormHeader(
        title = if (isEditing) "Edit customer" else "Add new customer",
        subtitle = "",
        onClose = onDismiss
    )
    HorizontalDivider()

    Column(
        modifier = scrollAreaModifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CasriSpacing.Section, vertical = CasriSpacing.Screen),
        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Screen)
    ) {
        saveError?.let { FormErrorBanner(it) }

        OutlinedTextField(
            value = state.name,
            onValueChange = {
                state.name = it
                state.nameTouched = true
                onClearError()
            },
            modifier = Modifier.fillMaxWidth().testTag(CustomerFormTags.NAME),
            label = { Text("Customer name *") },
            supportingText = { Text(state.nameError ?: "Shown in your customer list.") },
            isError = state.nameError != null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
        )

        OutlinedTextField(
            value = state.paymentNumber,
            onValueChange = {
                state.paymentNumber = it
                state.paymentTouched = true
                onClearError()
            },
            modifier = Modifier.fillMaxWidth().testTag(CustomerFormTags.PAYMENT_NUMBER),
            label = { Text("Payment number *") },
            supportingText = {
                Text(
                    state.paymentError
                        ?: if (paymentNumberDuplicate) {
                            "This number is already in use. Enter a different number."
                        } else {
                            "The mobile-money number."
                        }
                )
            },
            isError = state.paymentError != null || paymentNumberDuplicate,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(
                    value = state.addSecondPaymentNumber,
                    role = Role.Checkbox,
                    onValueChange = {
                        state.addSecondPaymentNumber = it
                        if (!it) state.secondPaymentNumber = ""
                        onClearError()
                    }
                )
                .testTag(CustomerFormTags.ADD_SECOND_PAYMENT_NUMBER),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = state.addSecondPaymentNumber, onCheckedChange = null)
            Spacer(Modifier.width(CasriSpacing.Tight))
            Text("Add another payment number", style = MaterialTheme.typography.bodyLarge)
        }

        if (state.addSecondPaymentNumber) {
            OutlinedTextField(
                value = state.secondPaymentNumber,
                onValueChange = {
                    state.secondPaymentNumber = it
                    state.secondPaymentTouched = true
                    onClearError()
                },
                modifier = Modifier.fillMaxWidth().testTag(CustomerFormTags.SECOND_PAYMENT_NUMBER),
                label = { Text("Additional payment number") },
                supportingText = {
                    val helper = when {
                        state.duplicatePaymentNumbers -> "Payment numbers must be different."
                        state.secondPaymentError != null -> state.secondPaymentError.orEmpty()
                        else -> "Optional second number this customer pays from."
                    }
                    Text(helper)
                },
                isError = state.duplicatePaymentNumbers || state.secondPaymentError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next
                )
            )
        }

        OutlinedTextField(
            value = state.rechargeNumber,
            onValueChange = {
                state.rechargeNumber = it
                state.rechargeTouched = true
                onClearError()
            },
            modifier = Modifier.fillMaxWidth().testTag(CustomerFormTags.RECHARGE_NUMBER),
            label = { Text("Amtel recharge number *") },
            supportingText = {
                Text(
                    state.rechargeNumberError
                        ?: if (amtelNumberDuplicate) {
                            "This number is already in use. Enter a different number."
                        } else {
                            "The Amtel number that receives the data bundle."
                        }
                )
            },
            isError = state.rechargeNumberError != null || amtelNumberDuplicate,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            )
        )

        PlanSection(state)

        RechargeSection(state = state, planBundles = planBundles)
    }

    CustomerFormActionBar(
        state = state,
        onDismiss = onDismiss,
        onSave = onSave
    )
}

private data class PlanGroupDef(val label: String, val plans: List<PlanType>)

// Zone 2 is intentionally listed first per the product requirement.
private val planGroups = listOf(
    PlanGroupDef("Zone 2", listOf(PlanType.BULAAL_LITE, PlanType.TANAAD_ZONE_2)),
    PlanGroupDef("Zone 1", listOf(PlanType.BULAAL, PlanType.TANAAD_ZONE_1))
)

@Composable
private fun PlanSection(state: CustomerFormState) {
    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)) {
        Text("Plan *", style = MaterialTheme.typography.titleMedium)

        planGroups.forEach { group ->
            PlanGroup(group = group, selected = state.plan, onSelect = state::selectPlan)
        }

        SelectedPlanPreview(plan = state.plan)
    }
}

@Composable
private fun PlanGroup(
    group: PlanGroupDef,
    selected: PlanType?,
    onSelect: (PlanType) -> Unit
) {
    Column {
        Text(
            text = group.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
            modifier = Modifier.padding(start = CasriSpacing.Micro)
        )
        Spacer(Modifier.height(6.dp))
        group.plans.forEach { plan ->
            PlanOption(plan = plan, selected = selected == plan, onClick = { onSelect(plan) })
            Spacer(Modifier.height(CasriSpacing.Tight))
        }
    }
}

@Composable
private fun PlanOption(plan: PlanType, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(CustomerFormTags.plan(plan)),
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CasriSpacing.Compact, vertical = CasriSpacing.Tight)
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.width(CasriSpacing.Tight))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = planName(plan),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "USSD ${planCode(plan)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SelectedPlanPreview(plan: PlanType?) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(modifier = Modifier.padding(CasriSpacing.Compact)) {
            Text(
                text = "Selected plan",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (plan == null) {
                Text(
                    text = "No plan selected — choose a plan to save.",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    text = planName(plan),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${planZone(plan)} · USSD ${planCode(plan)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RechargeSection(state: CustomerFormState, planBundles: List<BundleEntity>) {
    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(
                    value = state.rechargeAfterSave,
                    role = Role.Checkbox,
                    onValueChange = state::setRechargeAfterSaving
                )
                .testTag(CustomerFormTags.RECHARGE_AFTER_SAVE),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = state.rechargeAfterSave, onCheckedChange = null)
            Spacer(Modifier.width(CasriSpacing.Tight))
            Column(modifier = Modifier.weight(1f)) {
                Text("Recharge after saving", style = MaterialTheme.typography.bodyLarge)
            }
        }

        if (state.rechargeAfterSave) {
            if (planBundles.isEmpty()) {
                Text(
                    "No bundles are available for this plan. Choose another plan or turn off Recharge after saving.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    "Bundle to recharge *",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                planBundles.forEach { bundle ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = state.selectedAmount == bundle.amount,
                                role = Role.RadioButton,
                                onClick = { state.selectedAmount = bundle.amount }
                            )
                            .testTag(CustomerFormTags.bundle(bundle.amount)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.selectedAmount == bundle.amount,
                            onClick = null
                        )
                        Spacer(Modifier.width(CasriSpacing.Tight))
                        Text(
                            "${formatMoney(bundle.amount)} · ${bundle.label}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                if (state.selectedAmount == null) {
                    Text(
                        "Select a bundle to continue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerFormActionBar(
    state: CustomerFormState,
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    Surface(tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.tappableElement)
                )
                .padding(horizontal = CasriSpacing.Section, vertical = CasriSpacing.Compact),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val pending = state.customerFromForm()
                        if (state.rechargeAfterSave) {
                            state.step = CustomerFormStep.Confirm
                        } else {
                            onSave(pending)
                        }
                    },
                    enabled = state.canSave,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(CustomerFormTags.SAVE)
                ) {
                    Text("Save customer")
                }
            }
        }
    }
}

@Composable
private fun CustomerConfirmationContent(
    state: CustomerFormState,
    scrollAreaModifier: Modifier,
    onClose: () -> Unit,
    onBack: () -> Unit,
    onSend: (CustomerEntity, Double) -> Unit
) {
    val pending = state.customerFromForm()
    val amount = state.selectedAmount

    FormHeader(
        title = "Confirm recharge",
        subtitle = "Review these details. Nothing has been sent yet.",
        onClose = onClose
    )
    HorizontalDivider()

    Column(
        modifier = scrollAreaModifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CasriSpacing.Section, vertical = CasriSpacing.Screen),
        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Screen)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(
                modifier = Modifier.padding(CasriSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
            ) {
                DetailRow("Customer", pending.name)
                DetailRow("Amtel number", PhoneNormalizer.normalize(pending.rechargeNumber))
                DetailRow("Plan", planLabel(pending.plan))
                DetailRow("Amount", amount?.let(::formatMoney) ?: "Not selected")
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.tertiaryContainer
        ) {
            Row(modifier = Modifier.padding(CasriSpacing.Screen)) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(Modifier.width(CasriSpacing.Compact))
                Text(
                    text = "Saving this customer also sends a USSD recharge request for " +
                        "${amount?.let(::formatMoney) ?: "the selected bundle"}. " +
                        "You can cancel during the countdown overlay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }

    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.tappableElement)
                )
                .padding(horizontal = CasriSpacing.Section, vertical = CasriSpacing.Compact),
            horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Go back")
            }
            Button(
                onClick = { amount?.let { onSend(pending, it) } },
                enabled = amount != null,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag(CustomerFormTags.CONFIRM_SEND)
            ) {
                Text("Send recharge")
            }
        }
    }
}

@Composable
private fun FormHeader(title: String, subtitle: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = CasriSpacing.Section,
                end = CasriSpacing.Tight,
                top = CasriSpacing.Tight,
                bottom = CasriSpacing.Tight
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Close")
        }
    }
}

@Composable
private fun FormErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(CasriSpacing.Compact),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private class CustomerFormState(
    customer: CustomerEntity?,
    initialName: String,
    initialPaymentNumber: String
) {
    private val existing = customer

    var name by mutableStateOf(customer?.name ?: initialName)
    var paymentNumber by mutableStateOf(customer?.payingNumber ?: initialPaymentNumber)
    var addSecondPaymentNumber by mutableStateOf(!customer?.payingNumber2.isNullOrBlank())
    var secondPaymentNumber by mutableStateOf(customer?.payingNumber2.orEmpty())
    var rechargeNumber by mutableStateOf(customer?.rechargeNumber.orEmpty())
    var plan by mutableStateOf<PlanType?>(customer?.plan)
    var rechargeAfterSave by mutableStateOf(false)
    var selectedAmount by mutableStateOf<Double?>(null)
    var step by mutableStateOf(CustomerFormStep.Form)

    var nameTouched by mutableStateOf(false)
    var paymentTouched by mutableStateOf(false)
    var paymentNumberAlreadyUsed by mutableStateOf(false)
    var secondPaymentTouched by mutableStateOf(false)
    var rechargeTouched by mutableStateOf(false)
    var amtelNumberAlreadyUsed by mutableStateOf(false)

    fun selectPlan(next: PlanType) {
        if (next == plan) return
        plan = next
        selectedAmount = null
    }

    fun setRechargeAfterSaving(enabled: Boolean) {
        rechargeAfterSave = enabled
        if (!enabled) selectedAmount = null
    }

    val nameError: String?
        get() = if (nameTouched && name.isBlank()) "Enter the customer's name." else null

    val paymentError: String?
        get() = if (!paymentTouched) null else requiredNumberError(
            paymentNumber,
            "the payment number",
            CustomerNumberRules::paymentNumberError
        )

    val secondPaymentError: String?
        get() = if (!addSecondPaymentNumber || !secondPaymentTouched) {
            null
        } else {
            CustomerNumberRules.paymentNumberError(secondPaymentNumber)
        }

    val rechargeNumberError: String?
        get() = if (!rechargeTouched) {
            null
        } else {
            requiredNumberError(
                rechargeNumber,
                "the Amtel recharge number",
                CustomerNumberRules::rechargeNumberError
            )
        }

    val duplicatePaymentNumbers: Boolean
        get() {
            if (!addSecondPaymentNumber) return false
            val first = PhoneNormalizer.normalize(paymentNumber)
            val second = PhoneNormalizer.normalize(secondPaymentNumber)
            return first.isNotEmpty() && second.isNotEmpty() && first == second
        }

    val paymentNumberDuplicateInForm: Boolean
        get() {
            val payment = PhoneNormalizer.normalize(paymentNumber)
            if (payment.isEmpty()) return false
            val duplicateOfSecond = addSecondPaymentNumber &&
                PhoneNormalizer.normalize(secondPaymentNumber).let { it.isNotEmpty() && it == payment }
            val normalizedRecharge = PhoneNormalizer.normalize(rechargeNumber)
            val samePrimaryPaymentAndAmtel = normalizedRecharge == payment && payment.startsWith("71")
            return duplicateOfSecond ||
                (normalizedRecharge.isNotEmpty() && normalizedRecharge == payment && !samePrimaryPaymentAndAmtel)
        }

    val amtelNumberDuplicateInForm: Boolean
        get() {
            val amtelNumber = PhoneNormalizer.normalize(rechargeNumber)
            if (amtelNumber.isEmpty()) return false
            val normalizedPaymentNumber = PhoneNormalizer.normalize(paymentNumber)
            val duplicateOfPayment = normalizedPaymentNumber.isNotEmpty() &&
                normalizedPaymentNumber == amtelNumber
            val normalizedSecondPaymentNumber = if (addSecondPaymentNumber) {
                PhoneNormalizer.normalize(secondPaymentNumber)
            } else {
                ""
            }
            val samePrimaryPaymentAndAmtel = normalizedPaymentNumber == amtelNumber &&
                amtelNumber.startsWith("71")
            return (duplicateOfPayment && !samePrimaryPaymentAndAmtel) ||
                (normalizedSecondPaymentNumber.isNotEmpty() &&
                    normalizedSecondPaymentNumber == amtelNumber)
        }

    val isMissingRequiredValue: Boolean
        get() = name.isBlank() ||
            PhoneNormalizer.normalize(paymentNumber).isEmpty() ||
            PhoneNormalizer.normalize(rechargeNumber).isEmpty() ||
            plan == null

    val canSave: Boolean
        get() = name.isNotBlank() &&
            PhoneNormalizer.normalize(paymentNumber).isNotEmpty() &&
            CustomerNumberRules.paymentNumberError(paymentNumber) == null &&
            PhoneNormalizer.normalize(rechargeNumber).isNotEmpty() &&
            CustomerNumberRules.rechargeNumberError(rechargeNumber) == null &&
            plan != null &&
            !paymentNumberAlreadyUsed &&
            !amtelNumberAlreadyUsed &&
            !paymentNumberDuplicateInForm &&
            !amtelNumberDuplicateInForm &&
            !duplicatePaymentNumbers &&
            (!addSecondPaymentNumber || secondPaymentNumber.isBlank() ||
                CustomerNumberRules.paymentNumberError(secondPaymentNumber) == null) &&
            (!rechargeAfterSave || selectedAmount != null)

    fun customerFromForm() = CustomerEntity(
        id = existing?.id ?: 0,
        name = name.trim(),
        payingNumber = paymentNumber.trim(),
        payingNumber2 = secondPaymentNumber.trim()
            .takeIf { addSecondPaymentNumber && it.isNotEmpty() },
        rechargeNumber = rechargeNumber.trim(),
        plan = plan ?: PlanType.BULAAL,
        isEnabled = existing?.isEnabled ?: true,
        createdAt = existing?.createdAt ?: System.currentTimeMillis()
    )
}

private fun requiredNumberError(
    raw: String,
    fieldName: String,
    validate: (String) -> String?
): String? = if (raw.isBlank()) "Enter $fieldName." else validate(raw)

private fun planName(plan: PlanType): String = when (plan) {
    PlanType.BULAAL -> "Bulaal"
    PlanType.BULAAL_LITE -> "Bulaal Lite"
    PlanType.TANAAD_ZONE_1 -> "Tanaad Zone 1"
    PlanType.TANAAD_ZONE_2 -> "Tanaad Zone 2"
}

private fun planCode(plan: PlanType): String = when (plan) {
    PlanType.BULAAL -> "*918#"
    PlanType.BULAAL_LITE -> "*919#"
    PlanType.TANAAD_ZONE_1 -> "*914#"
    PlanType.TANAAD_ZONE_2 -> "*970#"
}

private fun planLabel(plan: PlanType): String = "${planName(plan)} (${planCode(plan)})"

private fun planZone(plan: PlanType): String = when (plan) {
    PlanType.BULAAL, PlanType.TANAAD_ZONE_1 -> "Zone 1"
    PlanType.BULAAL_LITE, PlanType.TANAAD_ZONE_2 -> "Zone 2"
}

private fun formatMoney(amount: Double): String {
    val body = if (amount % 1.0 == 0.0) {
        amount.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", amount)
    }
    return "$" + body
}

