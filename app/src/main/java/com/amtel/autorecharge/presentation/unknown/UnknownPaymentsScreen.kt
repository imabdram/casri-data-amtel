package com.amtel.autorecharge.presentation.unknown

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriEmptyState
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriSearchField
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.components.CasriSegment
import com.amtel.autorecharge.presentation.components.CasriSegmentedControl
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.NumberActions
import com.amtel.autorecharge.presentation.customers.AddEditCustomerForm
import com.amtel.autorecharge.presentation.format.RelativeDayGroup
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.format.formatRelativeTime
import com.amtel.autorecharge.presentation.format.paymentProviderLabel
import com.amtel.autorecharge.presentation.format.relativeDayGroup
import com.amtel.autorecharge.presentation.format.startOfDay
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class UnknownPaymentFilter {
    TODAY,
    ALL
}

@Composable
fun UnknownPaymentsScreen(viewModel: UnknownPaymentsViewModel, reselectSignal: Long = 0L) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveError by viewModel.saveError.collectAsStateWithLifecycle()
    var selectedPayment by remember { mutableStateOf<UnknownPaymentEntity?>(null) }
    var ignoreCandidate by remember { mutableStateOf<UnknownPaymentEntity?>(null) }
    var bulkIgnoreCandidates by remember { mutableStateOf<List<UnknownPaymentEntity>>(emptyList()) }
    var matchCandidate by remember { mutableStateOf<UnknownPaymentEntity?>(null) }
    // Single source of truth for the Today/All filter, shared by the header and the list.
    var selectedFilter by remember { mutableStateOf(UnknownPaymentFilter.TODAY) }
    var searchQuery by remember { mutableStateOf("") }
    var providerFilter by remember { mutableStateOf<String?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var groupByPayer by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Keep "x min ago" honest while the screen stays open.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    // A payment whose number already belongs to one enabled customer is no longer unknown.
    val payments = remember(state.payments, state.customers) {
        state.payments.filter { unknownPaymentOwner(it, state.customers) == null }
    }
    val todayCount = payments.count { it.timestamp >= startOfDay(now) }
    val selectedPayments = payments.filter { it.id in selectedIds }
    val reasons = remember(payments, state.customers) {
        payments.associate { it.id to unknownPaymentReason(it, state.customers) }
    }
    val matchableIds = remember(payments, state.customers) {
        matchableCustomerIds(payments, state.customers)
    }

    fun dismissWithUndo(payments: List<UnknownPaymentEntity>, message: String) {
        if (payments.isEmpty()) return
        viewModel.dismissMany(payments)
        scope.launch {
            val result = snackbarHostState.showSnackbar(message, actionLabel = "Undo")
            if (result == SnackbarResult.ActionPerformed) {
                payments.forEach { viewModel.restore(it.id) }
            }
        }
    }

    fun ignoreWithUndo(payments: List<UnknownPaymentEntity>, message: String) {
        if (payments.isEmpty()) return
        val numbers = payments.map { it.payingNumber }.distinct()
        viewModel.ignoreMany(payments)
        scope.launch {
            val result = snackbarHostState.showSnackbar(message, actionLabel = "Undo")
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoIgnore(numbers, payments)
            }
        }
    }

    fun leaveSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            CasriScreenHeader(
                title = "Unknown payments",
                subtitle = unknownPaymentsSubtitle(
                    allCount = state.payments.size,
                    todayCount = todayCount,
                    filter = selectedFilter
                ),
                trailing = {
                    if (payments.isNotEmpty()) {
                        TextButton(onClick = { if (selectionMode) leaveSelection() else selectionMode = true }) {
                            Text(if (selectionMode) "Cancel" else "Select")
                        }
                    }
                }
            )

            Box(modifier = Modifier.weight(1f)) {
                UnknownPaymentsList(
                    payments = payments,
                    selectedFilter = selectedFilter,
                    onFilterChange = { selectedFilter = it },
                    onAddCustomer = { selectedPayment = it },
                    onDismiss = { dismissWithUndo(listOf(it), "Payment dismissed") },
                    onIgnore = { ignoreCandidate = it },
                    onMatchCustomer = { matchCandidate = it },
                    now = now,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    providerFilter = providerFilter,
                    onProviderFilterChange = { providerFilter = it },
                    selectionMode = selectionMode,
                    selectedIds = selectedIds,
                    groupByPayer = groupByPayer,
                    onGroupByPayerChange = { groupByPayer = it },
                    reasons = reasons,
                    matchableIds = matchableIds,
                    reselectSignal = reselectSignal,
                    onToggleSelection = { payment ->
                        selectedIds = if (payment.id in selectedIds) {
                            selectedIds - payment.id
                        } else {
                            selectedIds + payment.id
                        }
                    }
                )
            }

            if (selectionMode) {
                BulkActionsBar(
                    selectedCount = selectedPayments.size,
                    onIgnore = { bulkIgnoreCandidates = selectedPayments },
                    onDismiss = {
                        dismissWithUndo(selectedPayments, "${selectedPayments.size} payments dismissed")
                        leaveSelection()
                    }
                )
            }
        }
    }

    selectedPayment?.let { payment ->
        AddEditCustomerForm(
            customer = null,
            bundles = state.bundles,
            saveError = saveError,
            onCheckPaymentNumberDuplicate = viewModel::isPaymentNumberDuplicate,
            onCheckAmtelNumberDuplicate = viewModel::isAmtelNumberDuplicate,
            initialName = payment.senderName,
            initialPaymentNumber = payment.payingNumber,
            onDismiss = {
                selectedPayment = null
                viewModel.clearSaveError()
            },
            onSave = { customer ->
                viewModel.addCustomer(
                    payment = payment,
                    name = customer.name,
                    rechargeNumber = customer.rechargeNumber,
                    plan = customer.plan,
                    rechargeNow = false
                ) {
                    selectedPayment = null
                }
            },
            onSaveAndSend = { customer, amount ->
                viewModel.addCustomer(
                    payment = payment,
                    name = customer.name,
                    rechargeNumber = customer.rechargeNumber,
                    plan = customer.plan,
                    rechargeNow = true,
                    rechargeAmount = amount
                ) {
                    selectedPayment = null
                }
            },
            onClearError = viewModel::clearSaveError
        )
    }

    ignoreCandidate?.let { payment ->
        IgnoreNumberDialog(
            payment = payment,
            onConfirm = {
                ignoreWithUndo(listOf(payment), "Number ignored")
                ignoreCandidate = null
            },
            onDismiss = { ignoreCandidate = null }
        )
    }

    if (bulkIgnoreCandidates.isNotEmpty()) {
        val numberCount = bulkIgnoreCandidates.map { it.payingNumber }.distinct().size
        AlertDialog(
            onDismissRequest = { bulkIgnoreCandidates = emptyList() },
            title = { Text("Ignore future payments from $numberCount numbers?") },
            text = {
                Text(
                    "Payments from these numbers will no longer appear for review. " +
                        "You can undo this later in Customers → Ignored."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ignored = bulkIgnoreCandidates
                        bulkIgnoreCandidates = emptyList()
                        leaveSelection()
                        ignoreWithUndo(ignored, "Ignored $numberCount numbers")
                    }
                ) {
                    Text("Ignore numbers", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { bulkIgnoreCandidates = emptyList() }) { Text("Cancel") }
            }
        )
    }

    matchCandidate?.let { payment ->
        MatchCustomerDialog(
            customers = state.customers,
            onSelect = { customer ->
                // shortcut: matching only dismisses the payment, upgrade when unknown
                // payments can store a customer link.
                matchCandidate = null
                dismissWithUndo(listOf(payment), "Matched to ${customer.name}")
            },
            onDismiss = { matchCandidate = null }
        )
    }
}

/** Header subtitle for the currently selected filter. */
internal fun unknownPaymentsSubtitle(
    allCount: Int,
    todayCount: Int,
    filter: UnknownPaymentFilter
): String {
    if (allCount == 0) return "Nothing needs attention"
    val count = if (filter == UnknownPaymentFilter.TODAY) todayCount else allCount
    if (filter == UnknownPaymentFilter.TODAY && count == 0) {
        return "No payments need review today"
    }
    val suffix = if (filter == UnknownPaymentFilter.TODAY) " today" else ""
    return if (count == 1) {
        "1 payment needs review$suffix"
    } else {
        "$count payments need review$suffix"
    }
}

/** Applies the search text and provider chip to the visible payments. */
internal fun filterUnknownPayments(
    payments: List<UnknownPaymentEntity>,
    query: String,
    providerFilter: String?
): List<UnknownPaymentEntity> = payments.filter { payment ->
    val providerLabel = paymentProviderLabel(payment.provider, payment.rawSms)
    (providerFilter == null || providerLabel == providerFilter) &&
        (query.isEmpty() ||
            payment.senderName.contains(query, ignoreCase = true) ||
            payment.payingNumber.contains(query, ignoreCase = true) ||
            providerLabel.contains(query, ignoreCase = true) ||
            formatMoney(payment.amount).contains(query, ignoreCase = true))
}

/**
 * Why a payment is still unknown, using the same numbers the receiver matches. Null when no
 * customer has the number, because that is the default case for this tab.
 */
internal fun unknownPaymentReason(
    payment: UnknownPaymentEntity,
    customers: List<CustomerEntity>
): String? {
    val matches = matchingCustomers(payment, customers)
    return when {
        matches.isEmpty() -> null
        matches.size > 1 -> "This number is shared by ${matches.size} customers"
        !matches.single().isEnabled -> "${matches.single().name} has receiving payments off"
        else -> "This number now belongs to ${matches.single().name}"
    }
}

/**
 * The enabled customer that owns the payment number, if exactly one does. Such a payment is no
 * longer unknown and is hidden from the tab.
 */
internal fun unknownPaymentOwner(
    payment: UnknownPaymentEntity,
    customers: List<CustomerEntity>
): CustomerEntity? = matchingCustomers(payment, customers)
    .singleOrNull()
    ?.takeIf { it.isEnabled }

private fun matchingCustomers(
    payment: UnknownPaymentEntity,
    customers: List<CustomerEntity>
): List<CustomerEntity> {
    val number = PhoneNormalizer.normalize(payment.payingNumber)
    return customers.filter { customer ->
        listOfNotNull(customer.payingNumber, customer.payingNumber2, customer.rechargeNumber)
            .any { PhoneNormalizer.normalize(it) == number }
    }
}

/**
 * Payments whose sender name matches an existing customer, so "Match to existing customer" is
 * offered only when there is someone to match.
 */
internal fun matchableCustomerIds(
    payments: List<UnknownPaymentEntity>,
    customers: List<CustomerEntity>
): Set<Long> {
    val names = customers.map { normalizePersonName(it.name) }.toSet()
    return payments
        .filter { normalizePersonName(it.senderName) in names }
        .map { it.id }
        .toSet()
}

private fun normalizePersonName(name: String): String =
    name.trim().lowercase().replace(Regex("\\s+"), " ")

@Composable
internal fun UnknownPaymentsList(
    payments: List<UnknownPaymentEntity>,
    onAddCustomer: (UnknownPaymentEntity) -> Unit,
    onDismiss: (UnknownPaymentEntity) -> Unit,
    onIgnore: (UnknownPaymentEntity) -> Unit,
    selectedFilter: UnknownPaymentFilter = UnknownPaymentFilter.TODAY,
    onFilterChange: (UnknownPaymentFilter) -> Unit = {},
    now: Long = System.currentTimeMillis(),
    searchQuery: String = "",
    onSearchChange: (String) -> Unit = {},
    providerFilter: String? = null,
    onProviderFilterChange: (String?) -> Unit = {},
    onMatchCustomer: (UnknownPaymentEntity) -> Unit = {},
    selectionMode: Boolean = false,
    selectedIds: Set<Long> = emptySet(),
    onToggleSelection: (UnknownPaymentEntity) -> Unit = {},
    groupByPayer: Boolean = false,
    onGroupByPayerChange: (Boolean) -> Unit = {},
    reasons: Map<Long, String?> = emptyMap(),
    matchableIds: Set<Long> = emptySet(),
    reselectSignal: Long = 0L
) {
    val startOfToday = startOfDay(now)
    val todayPayments = payments.filter { it.timestamp >= startOfToday }
    val visiblePayments = when (selectedFilter) {
        UnknownPaymentFilter.TODAY -> todayPayments
        UnknownPaymentFilter.ALL -> payments
    }
    val providers = payments
        .map { paymentProviderLabel(it.provider, it.rawSms) }
        .distinct()
        .sorted()
    val query = searchQuery.trim()
    val filteredPayments = filterUnknownPayments(visiblePayments, query, providerFilter)
    val filtersActive = query.isNotEmpty() || providerFilter != null
    val listState = rememberLazyListState()

    // Tapping the Unknown tab again returns the list to its head.
    var handledReselect by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(reselectSignal, filteredPayments.size) {
        if (reselectSignal > handledReselect && filteredPayments.isNotEmpty()) {
            handledReselect = reselectSignal
            listState.animateScrollToItem(0)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CasriSearchField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = "Search name, number or amount",
            modifier = Modifier.padding(horizontal = CasriSpacing.Section)
        )

        if (providers.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = CasriSpacing.Section, vertical = CasriSpacing.Tight),
                horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
            ) {
                ProviderChip(
                    label = "All",
                    selected = providerFilter == null,
                    onClick = { onProviderFilterChange(null) }
                )
                providers.forEach { provider ->
                    ProviderChip(
                        label = provider,
                        selected = providerFilter == provider,
                        onClick = {
                            onProviderFilterChange(if (providerFilter == provider) null else provider)
                        }
                    )
                }
            }
        }

        CasriSegmentedControl(
            options = listOf(
                CasriSegment(UnknownPaymentFilter.TODAY, "Today (${todayPayments.size})"),
                CasriSegment(UnknownPaymentFilter.ALL, "All (${payments.size})")
            ),
            selected = selectedFilter,
            onSelect = onFilterChange,
            modifier = Modifier.padding(
                horizontal = CasriSpacing.Section,
                vertical = CasriSpacing.Tight
            )
        )

        val hasDuplicatePayers = filteredPayments.size != filteredPayments.map { it.payingNumber }.distinct().size
        if (hasDuplicatePayers) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CasriSpacing.Section),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { onGroupByPayerChange(!groupByPayer) }) {
                    Text(if (groupByPayer) "Newest first" else "Group by payer")
                }
            }
        }

        if (filteredPayments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    payments.isEmpty() -> CasriEmptyState(
                        icon = Icons.Default.Warning,
                        title = "No unknown payments",
                        description = "Payments that cannot be matched to a customer appear here."
                    )

                    visiblePayments.isEmpty() -> CasriEmptyState(
                        icon = Icons.Default.Warning,
                        title = "No payments today",
                        description = "Older unknown payments are waiting in All.",
                        actionLabel = "Show all",
                        onAction = { onFilterChange(UnknownPaymentFilter.ALL) }
                    )

                    else -> CasriEmptyState(
                        icon = Icons.Default.Warning,
                        title = "No matching payments",
                        description = "Nothing matches the current search or provider filter.",
                        actionLabel = "Clear filters",
                        onAction = {
                            onSearchChange("")
                            onProviderFilterChange(null)
                        }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(
                    start = CasriSpacing.Section,
                    end = CasriSpacing.Section,
                    top = CasriSpacing.Compact,
                    bottom = CasriSpacing.Large
                ),
                verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
            ) {
                val rows = unknownPaymentRows(
                    payments = filteredPayments,
                    groupByPayer = groupByPayer,
                    groupByDay = selectedFilter == UnknownPaymentFilter.ALL && !filtersActive,
                    now = now
                )
                items(rows, key = { it.key }) { row ->
                    when (row) {
                        is UnknownRow.Header -> Text(
                            text = row.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                top = CasriSpacing.Micro,
                                bottom = CasriSpacing.Micro
                            )
                        )

                        is UnknownRow.Payment -> UnknownPaymentCard(
                            payment = row.payment,
                            now = now,
                            reason = reasons[row.payment.id],
                            canMatchCustomer = row.payment.id in matchableIds,
                            selectionMode = selectionMode,
                            selected = row.payment.id in selectedIds,
                            onToggleSelection = { onToggleSelection(row.payment) },
                            onAddCustomer = { onAddCustomer(row.payment) },
                            onMatchCustomer = { onMatchCustomer(row.payment) },
                            onDismiss = { onDismiss(row.payment) },
                            onIgnore = { onIgnore(row.payment) }
                        )
                    }
                }
            }
        }
    }
}

/** Groups payments from the same payer together, newest payer group first. */
internal fun groupUnknownPaymentsByPayer(
    payments: List<UnknownPaymentEntity>
): List<Pair<String, List<UnknownPaymentEntity>>> =
    payments.groupBy { it.payingNumber }
        .entries
        .sortedByDescending { (_, group) -> group.maxOf { it.timestamp } }
        .map { it.key to it.value }

private sealed interface UnknownRow {
    val key: String

    data class Header(override val key: String, val label: String) : UnknownRow

    data class Payment(val payment: UnknownPaymentEntity) : UnknownRow {
        override val key: String get() = "payment_${payment.id}"
    }
}

private fun unknownPaymentRows(
    payments: List<UnknownPaymentEntity>,
    groupByPayer: Boolean,
    groupByDay: Boolean,
    now: Long
): List<UnknownRow> = when {
    groupByPayer -> groupUnknownPaymentsByPayer(payments).flatMap { (number, group) ->
        listOf(
            UnknownRow.Header(
                key = "payer_$number",
                label = "${group.first().senderName} · $number (${group.size})"
            )
        ) + group.map { UnknownRow.Payment(it) }
    }

    groupByDay -> RelativeDayGroup.entries.flatMap { group ->
        val grouped = payments.filter { relativeDayGroup(it.timestamp, now) == group }
        if (grouped.isEmpty()) {
            emptyList()
        } else {
            listOf(UnknownRow.Header(key = "day_${group.name}", label = group.label)) +
                grouped.map { UnknownRow.Payment(it) }
        }
    }

    else -> payments.map { UnknownRow.Payment(it) }
}

@Composable
private fun ProviderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = Modifier.height(32.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun BulkActionsBar(
    selectedCount: Int,
    onIgnore: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CasriSpacing.Section, vertical = CasriSpacing.Compact),
        horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CasriSecondaryButton(
            text = if (selectedCount > 0) "Ignore ($selectedCount)" else "Ignore",
            onClick = onIgnore,
            enabled = selectedCount > 0,
            modifier = Modifier.weight(1f)
        )
        CasriPrimaryButton(
            text = if (selectedCount > 0) "Dismiss ($selectedCount)" else "Dismiss",
            onClick = onDismiss,
            enabled = selectedCount > 0,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MatchCustomerDialog(
    customers: List<CustomerEntity>,
    onSelect: (CustomerEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(query, customers) {
        val text = query.trim()
        if (text.isEmpty()) {
            customers
        } else {
            customers.filter {
                it.name.contains(text, ignoreCase = true) ||
                    it.payingNumber.contains(text, ignoreCase = true) ||
                    it.rechargeNumber.contains(text, ignoreCase = true) ||
                    it.payingNumber2?.contains(text, ignoreCase = true) == true
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Match to customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                CasriSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search customers"
                )
                if (matches.isEmpty()) {
                    Text(
                        "No customer matches.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(matches, key = { it.id }) { customer ->
                            TextButton(
                                onClick = { onSelect(customer) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(customer.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        customer.payingNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    "Matching only clears this payment from review; it does not send a recharge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun IgnoreNumberDialog(
    payment: UnknownPaymentEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ignore future payments from this number?") },
        text = {
            Text(
                "Payments from ${payment.payingNumber} will no longer appear for review. " +
                    "You can undo this later in Customers → Ignored."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Ignore number", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun UnknownPaymentCard(
    payment: UnknownPaymentEntity,
    now: Long,
    reason: String?,
    canMatchCustomer: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelection: () -> Unit,
    onAddCustomer: () -> Unit,
    onMatchCustomer: () -> Unit,
    onDismiss: () -> Unit,
    onIgnore: () -> Unit
) {
    CasriCard(contentPadding = PaddingValues(CasriSpacing.Compact)) {
        if (selectionMode) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
                Text(
                    if (selected) "Selected" else "Select payment",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatRelativeTime(payment.timestamp, now),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = payment.senderName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = CasriSpacing.Micro)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = payment.payingNumber,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = CasriSpacing.Micro)
                    )
                    NumberActions(
                        value = payment.payingNumber,
                        copyDescription = "Copy payment number"
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoney(payment.amount),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(start = CasriSpacing.Compact)
                )
                Text(
                    text = paymentProviderLabel(payment.provider, payment.rawSms),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(start = CasriSpacing.Compact)
                )
            }
        }
        reason?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = CasriSpacing.Micro)
            )
        }
        if (!selectionMode) {
            CasriPrimaryButton(
                text = "Add customer",
                onClick = onAddCustomer,
                compact = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = CasriSpacing.Tight)
            )
            if (canMatchCustomer) {
                TextButton(
                    onClick = onMatchCustomer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Match to existing customer")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = CasriSpacing.Tight),
                horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
            ) {
                OutlinedButton(
                    onClick = onIgnore,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(0.3f)
                ) { Text("Ignore") }
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(0.7f)
                ) { Text("Dismiss") }
            }
        }
    }
}
