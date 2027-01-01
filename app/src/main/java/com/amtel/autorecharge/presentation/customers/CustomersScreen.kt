package com.amtel.autorecharge.presentation.customers

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.amtel.autorecharge.R
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.domain.debt.DebtLedger
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.sync.CustomerSyncRefreshPolicy
import com.amtel.autorecharge.presentation.components.CallValueButton
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriDangerButton
import com.amtel.autorecharge.presentation.components.CasriEmptyState
import com.amtel.autorecharge.presentation.components.CasriLoadingState
import com.amtel.autorecharge.presentation.components.CasriPrimaryButton
import com.amtel.autorecharge.presentation.components.CasriSecondaryButton
import com.amtel.autorecharge.presentation.components.CasriScreenHeader
import com.amtel.autorecharge.presentation.components.CasriSearchField
import com.amtel.autorecharge.presentation.components.CasriSegment
import com.amtel.autorecharge.presentation.components.CasriSegmentedControl
import com.amtel.autorecharge.presentation.components.CustomerCard
import com.amtel.autorecharge.presentation.components.NumberActions
import com.amtel.autorecharge.presentation.components.RechargeConfirmationDialog
import com.amtel.autorecharge.presentation.components.SyncPullToRefresh
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.presentation.format.formatDateTime
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.format.formatMoneyExact
import com.amtel.autorecharge.presentation.format.ussdCode
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import com.amtel.autorecharge.presentation.theme.CasriTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(viewModel: CustomersViewModel, reselectSignal: Long = 0L) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val saveError by viewModel.saveError.collectAsStateWithLifecycle()
    val pendingRecharge by viewModel.pendingRecharge.collectAsStateWithLifecycle()
    val customerHistory by viewModel.customerHistory.collectAsStateWithLifecycle()
    val debtEvents by viewModel.debtEvents.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val customersListState = rememberLazyListState()
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current

    // Tapping the Customers tab again returns the list to its head, like Transactions.
    var handledReselect by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(reselectSignal, state.customers.size) {
        if (reselectSignal > handledReselect && state.customers.isNotEmpty()) {
            handledReselect = reselectSignal
            customersListState.animateScrollToItem(0)
        }
    }

    // Bounded foreground refresh: only while this screen is visible, and only when stale.
    // It stops automatically when the screen leaves composition or the app is paused.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refreshIfStale()
                delay(CustomerSyncRefreshPolicy.ACTIVE_REFRESH_INTERVAL_MS)
            }
        }
    }

    var showForm by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var detailsCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var debtCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var rechargeTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<CustomerEntity?>(null) }
    var bulkDeleteCandidates by remember { mutableStateOf<List<CustomerEntity>>(emptyList()) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    // Selection is derived from the visible list and pruned when that list changes.
    val visibleCustomers = state.customers
    val selectedCustomers = visibleCustomers.filter { it.id in selectedIds }
    val allSelected = visibleCustomers.isNotEmpty() && selectedCustomers.size == visibleCustomers.size

    fun leaveSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    BackHandler(selectionMode) { leaveSelection() }

    // Drop IDs that are no longer visible after a search, filter, or delete.
    LaunchedEffect(visibleCustomers) {
        if (visibleCustomers.isEmpty()) {
            leaveSelection()
        } else {
            selectedIds = selectedIds intersect visibleCustomers.map { it.id }.toSet()
        }
    }

    SyncPullToRefresh(state = syncState, onRefresh = viewModel::syncNow) {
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
                title = "Customers",
                subtitle = if (state.selectedTab == 1) {
                    "Ignored payment numbers"
                } else {
                    "Payment numbers and Amtel lines"
                },
                trailing = {
                    if (state.selectedTab == 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!selectionMode) {
                                IconButton(
                                    onClick = {
                                        editingCustomer = null
                                        showForm = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add customer",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (selectionMode || (visibleCustomers.isNotEmpty() && !state.isLoading)) {
                                TextButton(
                                    onClick = {
                                        if (selectionMode) leaveSelection() else {
                                            selectionMode = true
                                            selectedIds = emptySet()
                                        }
                                    }
                                ) {
                                    Text(if (selectionMode) "Cancel" else "Select")
                                }
                            }
                        }
                    }
                }
            )

            Column(modifier = Modifier.padding(horizontal = CasriSpacing.Section)) {
                CasriSegmentedControl(
                    options = listOf(
                        CasriSegment(0, "Customers", state.customerCount),
                        CasriSegment(1, "Ignored", state.ignoredNumbers.size)
                    ),
                    selected = state.selectedTab,
                    onSelect = { index ->
                        if (index != 0) leaveSelection()
                        viewModel.setTab(index)
                    }
                )
                if (state.selectedTab == 0) {
                    Spacer(Modifier.height(CasriSpacing.Compact))
                    CasriSearchField(
                        value = state.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = "Search name or number",
                        trailingAction = {
                            Box {
                                IconButton(onClick = { sortMenuOpen = true }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = "Sort customers",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = sortMenuOpen,
                                    onDismissRequest = { sortMenuOpen = false }
                                ) {
                                    CustomerSort.entries.forEach { sort ->
                                        DropdownMenuItem(
                                            text = { Text(sort.label) },
                                            onClick = {
                                                viewModel.setSort(sort)
                                                sortMenuOpen = false
                                            },
                                            leadingIcon = {
                                                if (state.sort == sort) {
                                                    Icon(Icons.Default.Check, contentDescription = null)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(CasriSpacing.Tight))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            PlanFilterChip(
                                label = "All",
                                selected = state.planFilter == null && state.statusFilter == null,
                                onClick = {
                                    viewModel.setPlanFilter(null)
                                    viewModel.setStatusFilter(null)
                                }
                            )
                        }
                        items(CustomerStatusFilter.entries, key = { it.name }) { status ->
                            PlanFilterChip(
                                label = if (status == CustomerStatusFilter.ACTIVE) "Active" else "Paused",
                                selected = state.statusFilter == status,
                                onClick = {
                                    viewModel.setStatusFilter(
                                        if (state.statusFilter == status) null else status
                                    )
                                }
                            )
                        }
                        item { FilterGroupDivider() }
                        items(PlanType.entries, key = { it.name }) { plan ->
                            PlanFilterChip(
                                label = plan.displayName(),
                                selected = state.planFilter == plan,
                                onClick = {
                                    viewModel.setPlanFilter(
                                        if (state.planFilter == plan) null else plan
                                    )
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(CasriSpacing.Large))
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading -> CasriLoadingState(message = "Loading customers…")
                    state.selectedTab == 0 -> CustomersList(
                        state = state,
                        listState = customersListState,
                        selectionMode = selectionMode,
                        selectedIds = selectedIds,
                        onToggleSelection = { customer ->
                            selectedIds = if (customer.id in selectedIds) {
                                selectedIds - customer.id
                            } else {
                                selectedIds + customer.id
                            }
                        },
                        onOpen = { detailsCustomer = it },
                        onAddCustomer = {
                            editingCustomer = null
                            showForm = true
                        },
                        onClearFilters = {
                            viewModel.clearSearch()
                            viewModel.setPlanFilter(null)
                            viewModel.setStatusFilter(null)
                        }
                    )
                    else -> IgnoredList(
                        ignored = state.ignoredNumbers,
                        onUnignore = viewModel::unignore
                    )
                }
            }

            if (selectionMode && state.selectedTab == 0) {
                val allSelectedPaused = selectedCustomers.isNotEmpty() && selectedCustomers.all { !it.isEnabled }
                val changeCount = selectedCustomers.count { it.isEnabled != allSelectedPaused }
                CustomerBulkActionsBar(
                    visibleCount = visibleCustomers.size,
                    selectedCount = selectedCustomers.size,
                    allSelected = allSelected,
                    allSelectedPaused = allSelectedPaused,
                    changeCount = changeCount,
                    onToggleSelectAll = {
                        selectedIds = if (allSelected) emptySet() else visibleCustomers.map { it.id }.toSet()
                    },
                    onToggleEnabled = {
                        val targets = selectedCustomers
                        val previous = targets.map { it.id to it.isEnabled }
                        val enabled = allSelectedPaused
                        viewModel.setEnabled(targets, enabled = enabled)
                        leaveSelection()
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = if (changeCount == 1) {
                                    if (enabled) "Customer activated" else "Customer paused"
                                } else {
                                    if (enabled) "$changeCount customers activated" else "$changeCount customers paused"
                                },
                                actionLabel = "Undo"
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreEnabled(previous)
                            }
                        }
                    },
                    onDelete = { bulkDeleteCandidates = selectedCustomers }
                )
            }
        }
    }
    }

    if (showForm) {
        AddEditCustomerForm(
            customer = editingCustomer,
            bundles = state.bundles,
            saveError = saveError,
            onCheckPaymentNumberDuplicate = viewModel::isPaymentNumberDuplicate,
            onCheckAmtelNumberDuplicate = viewModel::isAmtelNumberDuplicate,
            onDismiss = {
                showForm = false
                viewModel.clearSaveError()
            },
            onSave = { customer ->
                viewModel.saveCustomer(customer) { showForm = false }
            },
            onSaveAndSend = { customer, amount ->
                viewModel.saveCustomerAndSend(customer, amount) { showForm = false }
            },
            onClearError = viewModel::clearSaveError
        )
    }

    detailsCustomer?.let { customer ->
        // Read the live row so the switch animates and reflects DB state.
        val currentCustomer = state.customers.firstOrNull { it.id == customer.id } ?: customer
        CustomerDetailsSheet(
            customer = currentCustomer,
            summary = state.summaries[currentCustomer.id],
            history = customerHistory,
            onLoadHistory = { viewModel.loadCustomerHistory(currentCustomer.id) },
            onDismiss = {
                detailsCustomer = null
                viewModel.clearCustomerHistory()
            },
            onToggleEnabled = { viewModel.toggleEnabled(currentCustomer) },
            onEdit = {
                detailsCustomer = null
                viewModel.clearCustomerHistory()
                editingCustomer = currentCustomer
                showForm = true
            },
            onRecharge = {
                detailsCustomer = null
                viewModel.clearCustomerHistory()
                rechargeTarget = currentCustomer
            },
            onOpenDebt = {
                detailsCustomer = null
                viewModel.clearCustomerHistory()
                viewModel.openDebt(currentCustomer.id)
                debtCustomer = currentCustomer
            },
            onDelete = {
                detailsCustomer = null
                viewModel.clearCustomerHistory()
                deleteCandidate = currentCustomer
            }
        )
    }

    debtCustomer?.let { customer ->
        val currentCustomer = state.customers.firstOrNull { it.id == customer.id } ?: customer
        CustomerDebtSheet(
            customer = currentCustomer,
            events = debtEvents,
            onDismiss = {
                debtCustomer = null
                viewModel.closeDebt()
            },
            onSaveDebt = { newAmount, note ->
                viewModel.setDebt(currentCustomer.id, newAmount, note)
            },
            onAddDebt = { amount, note ->
                viewModel.addDebt(currentCustomer.id, amount, note)
            },
            onRecordPayment = { amount, note ->
                viewModel.recordDebtPayment(currentCustomer.id, amount, note)
            },
            onReverseEvent = { eventId ->
                viewModel.reverseDebtEvent(eventId)
            }
        )
    }

    rechargeTarget?.let { customer ->
        BundlePickerSheet(
            customer = customer,
            bundles = state.bundles.filter { it.plan == customer.plan },
            onDismiss = { rechargeTarget = null },
            onSelect = { bundle ->
                rechargeTarget = null
                viewModel.requestManualRecharge(customer, bundle.amount)
            }
        )
    }

    pendingRecharge?.let { pending ->
        RechargeConfirmationDialog(
            customerName = pending.customer.name,
            rechargeNumber = pending.customer.rechargeNumber,
            plan = pending.plan,
            amount = pending.amount,
            onConfirm = viewModel::confirmManualRecharge,
            onDismiss = viewModel::cancelManualRecharge
        )
    }

    deleteCandidate?.let { customer ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete customer?") },
            text = {
                Text(
                    "\"${customer.name}\" will be removed and future payments from this number will no longer match a customer. " +
                        "Existing transaction history is kept."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomer(customer)
                        deleteCandidate = null
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = "Customer deleted",
                                actionLabel = "Undo"
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreCustomer(customer)
                            }
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }

    if (bulkDeleteCandidates.isNotEmpty()) {
        val count = bulkDeleteCandidates.size
        AlertDialog(
            onDismissRequest = { bulkDeleteCandidates = emptyList() },
            title = { Text(if (count == 1) "Delete customer?" else "Delete $count customers?") },
            text = {
                Text(
                    if (count == 1) {
                        "\"${bulkDeleteCandidates.first().name}\" will be removed and future payments from this number will no longer match a customer. Existing transaction history is kept."
                    } else {
                        "These $count customers will be removed and future payments from their numbers will no longer match a customer. Existing transaction history is kept."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val deleted = bulkDeleteCandidates
                        bulkDeleteCandidates = emptyList()
                        leaveSelection()
                        viewModel.deleteCustomers(deleted)
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = if (deleted.size == 1) "Customer deleted" else "${deleted.size} customers deleted",
                                actionLabel = "Undo"
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreCustomers(deleted)
                            }
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { bulkDeleteCandidates = emptyList() }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun CustomerBulkActionsBar(
    visibleCount: Int,
    selectedCount: Int,
    allSelected: Boolean,
    allSelectedPaused: Boolean = false,
    changeCount: Int = selectedCount,
    onToggleSelectAll: () -> Unit,
    onToggleEnabled: () -> Unit = {},
    onDelete: () -> Unit
) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CasriSpacing.Section, vertical = CasriSpacing.Compact),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            TextButton(
                onClick = onToggleSelectAll,
                enabled = visibleCount > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (allSelected) {
                        "Deselect all"
                    } else {
                        "Select all ($visibleCount)"
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val actionLabel = if (allSelectedPaused) "Activate" else "Pause"
                CasriSecondaryButton(
                    text = if (changeCount > 0) "$actionLabel ($changeCount)" else actionLabel,
                    onClick = onToggleEnabled,
                    enabled = changeCount > 0,
                    modifier = Modifier.weight(1f)
                )
                CasriDangerButton(
                    text = if (selectedCount > 0) "Delete ($selectedCount)" else "Delete",
                    onClick = onDelete,
                    enabled = selectedCount > 0,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PlanFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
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
private fun FilterGroupDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = CasriSpacing.Micro)
            .width(1.dp)
            .height(20.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
    )
}

@Composable
internal fun CustomersList(
    state: CustomersViewModel.CustomersState,
    listState: LazyListState,
    selectionMode: Boolean = false,
    selectedIds: Set<Long> = emptySet(),
    onToggleSelection: (CustomerEntity) -> Unit = {},
    onOpen: (CustomerEntity) -> Unit,
    onAddCustomer: () -> Unit,
    onClearFilters: () -> Unit
) {
    val hasFilters = state.searchQuery.isNotBlank() || state.planFilter != null || state.statusFilter != null
    when {
        state.customers.isEmpty() && hasFilters -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CasriEmptyState(
                icon = Icons.Default.Search,
                title = "No matches",
                description = "No customer matches the current search or filters.",
                actionLabel = "Clear filters",
                onAction = onClearFilters
            )
        }

        state.customers.isEmpty() -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CasriEmptyState(
                icon = Icons.Default.Person,
                title = "No customers yet",
                description = "Customer records will appear here when transactions are detected.",
                actionLabel = "Add customer",
                onAction = onAddCustomer
            )
        }

        else -> LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = CasriSpacing.Section,
                end = CasriSpacing.Section,
                top = CasriSpacing.Micro,
                bottom = CasriSpacing.Section
            ),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
        ) {
            items(state.customers, key = { it.id }) { customer ->
                CustomerCard(
                    customer = customer,
                    summary = state.summaries[customer.id],
                    selectionMode = selectionMode,
                    selected = customer.id in selectedIds,
                    onClick = { onOpen(customer) },
                    onToggleSelection = { onToggleSelection(customer) }
                )
            }
        }
    }
}

@Composable
private fun IgnoredList(
    ignored: List<IgnoredNumberEntity>,
    onUnignore: (IgnoredNumberEntity) -> Unit
) {
    if (ignored.isEmpty()) {
        CasriEmptyState(
            icon = Icons.Default.Block,
            title = "No ignored numbers",
            description = "Ignored payment numbers will appear here when you stop matching them to customers."
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = CasriSpacing.Section,
            end = CasriSpacing.Section,
            bottom = CasriSpacing.Hero
        ),
        verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
    ) {
        items(ignored, key = { it.normalizedNumber }) { item ->
            CasriCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.normalizedNumber,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = item.senderName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { onUnignore(item) }) { Text("Restore") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerDetailsSheet(
    customer: CustomerEntity,
    summary: com.amtel.autorecharge.data.local.model.CustomerRechargeSummary?,
    history: List<TransactionEntity>,
    onLoadHistory: () -> Unit,
    onDismiss: () -> Unit,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onRecharge: () -> Unit,
    onOpenDebt: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showHistory by remember(customer.id) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CasriSpacing.Section)
                .padding(bottom = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Screen)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        customer.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        customer.plan.displayName(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        val contactIntent = Intent(
                            ContactsContract.Intents.Insert.ACTION,
                            ContactsContract.Contacts.CONTENT_URI
                        ).apply {
                            putExtra(ContactsContract.Intents.Insert.NAME, contactNameFor(customer.name))
                            putExtra(ContactsContract.Intents.Insert.PHONE, contactNumber(customer.rechargeNumber))
                            putExtra(
                                ContactsContract.Intents.Insert.PHONE_TYPE,
                                ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                            )
                            putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, contactNumber(customer.payingNumber))
                            putExtra(
                                ContactsContract.Intents.Insert.SECONDARY_PHONE_TYPE,
                                ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                            )
                            customer.payingNumber2?.takeIf { it.isNotBlank() }?.let { number ->
                                putExtra(ContactsContract.Intents.Insert.TERTIARY_PHONE, contactNumber(number))
                                putExtra(
                                    ContactsContract.Intents.Insert.TERTIARY_PHONE_TYPE,
                                    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                                )
                            }
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(contactIntent, "Save contact"))
                        }.onFailure { error ->
                            if (error !is ActivityNotFoundException) throw error
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = "Save customer to contacts",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                DetailStat(
                    label = "Recharged",
                    value = summary?.let { formatMoneyExact(it.confirmedTotal) } ?: "—",
                    modifier = Modifier.weight(1f)
                )
                DetailStat(
                    label = "Recharges",
                    value = (summary?.transactionCount ?: 0).toString(),
                    modifier = Modifier.weight(1f)
                )
                DetailStat(
                    label = "Last",
                    value = summary?.lastTransactionAt?.let {
                        com.amtel.autorecharge.presentation.format.formatShortDay(it)
                    } ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }

            if (customer.debtAmount > 0.0) {
                CasriCard(contentPadding = PaddingValues(CasriSpacing.Compact)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.debt_card_outstanding),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = formatMoneyExact(customer.debtAmount),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))

            Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DetailLine(
                        label = "Amtel recharge number",
                        value = customer.rechargeNumber,
                        modifier = Modifier.weight(1f)
                    )
                    NumberActions(
                        value = customer.rechargeNumber,
                        copyDescription = "Copy Amtel recharge number"
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DetailLine(
                        label = "Payment number",
                        value = customer.payingNumber,
                        modifier = Modifier.weight(1f)
                    )
                    NumberActions(
                        value = customer.payingNumber,
                        copyDescription = "Copy payment number"
                    )
                }
                customer.payingNumber2?.takeIf { it.isNotBlank() }?.let { second ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DetailLine(
                            label = "Additional payment number",
                            value = second,
                            modifier = Modifier.weight(1f)
                        )
                        NumberActions(
                            value = second,
                            copyDescription = "Copy additional payment number"
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Receiving payments", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (customer.isEnabled) {
                            "Payments from this customer are matched and recharged."
                        } else {
                            "Payments are recorded but automatic recharge is paused."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = customer.isEnabled, onCheckedChange = { onToggleEnabled() })
            }

            Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                // Edit is the main action and gets a full-width button.
                CasriPrimaryButton(
                    text = "Edit",
                    onClick = onEdit,
                    icon = Icons.Default.Edit,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                    CasriSecondaryButton(
                        text = "Recharge now",
                        onClick = onRecharge,
                        modifier = Modifier.weight(1f)
                    )
                    CasriSecondaryButton(
                        text = if (customer.debtAmount > 0.0) {
                            stringResource(
                                R.string.debt_button_amount,
                                formatMoneyExact(customer.debtAmount)
                            )
                        } else {
                            stringResource(R.string.debt_button)
                        },
                        onClick = onOpenDebt,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                    CasriDangerButton(
                        text = "Delete",
                        onClick = onDelete,
                        modifier = Modifier.weight(1f)
                    )
                    CasriSecondaryButton(
                        text = if (showHistory) "Hide history" else "History",
                        onClick = {
                            if (!showHistory) onLoadHistory()
                            showHistory = !showHistory
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (showHistory) {
                if (history.isEmpty()) {
                    Text(
                        "No transactions recorded for this customer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)) {
                        history.forEach { transaction ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        formatDateTime(transaction.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        transaction.rechargeNumber,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        formatMoney(transaction.amount),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        transaction.status.name
                                            .replace('_', ' ')
                                            .lowercase()
                                            .replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun contactNameFor(customerName: String): String {
    val shortName = customerName.trim()
        .split(Regex("\\s+"))
        .filter(String::isNotBlank)
        .take(2)
        .joinToString(" ")
        .ifBlank { "Customer" }
    return "${YearMonth.now()} $shortName"
}

/** Stored numbers are normalized without the leading 0; contacts expect the local form. */
private fun contactNumber(number: String): String =
    if (number.isBlank() || number.startsWith("0")) number else "0$number"

@Composable
private fun DetailStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BundlePickerSheet(
    customer: CustomerEntity,
    bundles: List<BundleEntity>,
    onDismiss: () -> Unit,
    onSelect: (BundleEntity) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CasriSpacing.Section)
                .padding(bottom = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            Text(stringResource(R.string.customers_recharge_title, customer.name), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.customers_bundle_summary, customer.rechargeNumber, customer.plan.displayName()) +
                    " · ${customer.plan.ussdCode()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(CasriSpacing.Tight))
            if (bundles.isEmpty()) {
                Text(
                    stringResource(R.string.customers_no_bundles),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                bundles.sortedBy { it.amount }.forEach { bundle ->
                    CasriCard(
                        onClick = { onSelect(bundle) },
                        contentPadding = PaddingValues(CasriSpacing.Compact)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatMoneyExact(bundle.amount),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.width(CasriSpacing.Compact))
                            Text(
                                text = bundle.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class DebtMode { Add, Payment, Set }

private data class PendingDebtChange(
    val mode: DebtMode,
    val amount: Double,
    val newBalance: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerDebtSheet(
    customer: CustomerEntity,
    events: List<DebtEventEntity>,
    onDismiss: () -> Unit,
    onSaveDebt: (Double, String?) -> Unit,
    onAddDebt: (Double, String?) -> Unit,
    onRecordPayment: (Double, String?) -> Unit,
    onReverseEvent: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember(customer.id) { mutableStateOf(DebtMode.Add) }
    var amountText by remember(customer.id) { mutableStateOf("") }
    var noteText by remember(customer.id) { mutableStateOf("") }
    var amountError by remember(customer.id) { mutableStateOf<String?>(null) }
    var reverseCandidate by remember { mutableStateOf<DebtEventEntity?>(null) }
    var confirmChange by remember { mutableStateOf<PendingDebtChange?>(null) }
    val invalidAmountMessage = stringResource(R.string.debt_invalid_amount)
    val addInvalidMessage = stringResource(R.string.debt_add_invalid)
    val paymentExceedsMessage = stringResource(R.string.debt_payment_exceeds)

    val currentDebt = DebtLedger.normalizeBalance(customer.debtAmount)
    val parsedAmount = amountText.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
    val addPreview = parsedAmount?.let { DebtLedger.addDebt(currentDebt, it)?.balanceAfter }
    val paymentPreview = parsedAmount?.let { DebtLedger.recordPayment(currentDebt, it)?.balanceAfter }
    val setPreview = parsedAmount?.takeIf { it >= 0.0 }

    fun selectMode(next: DebtMode) {
        mode = next
        amountText = if (next == DebtMode.Set && currentDebt > 0.0) currentDebt.toString() else ""
        noteText = ""
        amountError = null
    }

    fun submit() {
        val parsed = amountText.trim().toDoubleOrNull()
        when (mode) {
            DebtMode.Add -> when {
                parsed == null || !parsed.isFinite() || parsed <= 0.0 ->
                    amountError = addInvalidMessage
                else -> confirmChange = PendingDebtChange(
                    mode = DebtMode.Add,
                    amount = parsed,
                    newBalance = currentDebt + parsed
                )
            }
            DebtMode.Payment -> when {
                parsed == null || !parsed.isFinite() || parsed <= 0.0 ->
                    amountError = addInvalidMessage
                parsed > currentDebt + 0.0001 ->
                    amountError = paymentExceedsMessage
                else -> confirmChange = PendingDebtChange(
                    mode = DebtMode.Payment,
                    amount = parsed,
                    newBalance = (currentDebt - parsed).coerceAtLeast(0.0)
                )
            }
            DebtMode.Set -> when {
                parsed == null || !parsed.isFinite() || parsed < 0.0 ->
                    amountError = invalidAmountMessage
                else -> confirmChange = PendingDebtChange(
                    mode = DebtMode.Set,
                    amount = parsed,
                    newBalance = parsed
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CasriSpacing.Section)
                .padding(bottom = CasriSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
        ) {
            Text(
                text = stringResource(R.string.debt_sheet_title),
                style = MaterialTheme.typography.titleLarge
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                CallValueButton(number = customer.payingNumber)
            }
            Text(
                text = "Pay ${customer.payingNumber} · Recharge ${customer.rechargeNumber}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            CasriCard(contentPadding = PaddingValues(CasriSpacing.Screen)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.debt_current_balance),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (currentDebt > 0.0) {
                                stringResource(R.string.debt_card_badge, formatMoneyExact(currentDebt))
                            } else {
                                stringResource(R.string.debt_overview_empty_title)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatMoneyExact(currentDebt),
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (currentDebt > 0.0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            CasriSegmentedControl(
                options = listOf(
                    CasriSegment(DebtMode.Add, stringResource(R.string.debt_mode_add)),
                    CasriSegment(DebtMode.Payment, stringResource(R.string.debt_mode_payment)),
                    CasriSegment(DebtMode.Set, stringResource(R.string.debt_mode_set))
                ),
                selected = mode,
                onSelect = { selectMode(it) }
            )
            Text(
                text = stringResource(R.string.debt_sheet_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    amountError = null
                },
                label = {
                    Text(
                        when (mode) {
                            DebtMode.Add -> stringResource(R.string.debt_add_label)
                            DebtMode.Payment -> stringResource(R.string.debt_payment_label)
                            DebtMode.Set -> stringResource(R.string.debt_set_label)
                        }
                    )
                },
                isError = amountError != null,
                supportingText = {
                    val helper = amountError ?: when (mode) {
                        DebtMode.Add -> addPreview?.let {
                            stringResource(R.string.debt_preview_after_add, formatMoneyExact(it))
                        }
                        DebtMode.Payment -> paymentPreview?.let {
                            stringResource(R.string.debt_preview_after_payment, formatMoneyExact(it))
                        }
                        DebtMode.Set -> setPreview?.let {
                            stringResource(R.string.debt_preview_after_add, formatMoneyExact(it))
                        }
                    }
                    if (helper != null) Text(helper)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text(stringResource(R.string.debt_note_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            CasriPrimaryButton(
                text = when (mode) {
                    DebtMode.Add -> stringResource(R.string.debt_add_action)
                    DebtMode.Payment -> stringResource(R.string.debt_payment_action)
                    DebtMode.Set -> stringResource(R.string.debt_save_action)
                },
                onClick = { submit() },
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            Text(
                text = stringResource(R.string.debt_history_title),
                style = MaterialTheme.typography.titleSmall
            )
            if (events.isEmpty()) {
                Text(
                    text = stringResource(R.string.debt_history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val reversedIds = events
                    .filter { it.type == "REVERSAL" }
                    .mapNotNull { it.reversedEventId }
                    .toSet()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
                ) {
                    items(events, key = { it.id }) { event ->
                        val typeLabel = when (event.type) {
                            "PAYMENT_APPLIED" -> stringResource(R.string.debt_type_payment_applied)
                            "DEBT_CLEARED" -> stringResource(R.string.debt_type_debt_cleared)
                            "OVERPAYMENT_TO_REVIEW" -> stringResource(R.string.debt_type_overpayment)
                            "DEBT_ADDED" -> stringResource(R.string.debt_type_debt_added)
                            "MANUAL_SET" -> stringResource(R.string.debt_type_manual_set)
                            "REVERSAL" -> stringResource(R.string.debt_type_reversal)
                            else -> event.type
                        }
                        val delta = event.balanceAfter - event.balanceBefore
                        val amountLabel = when {
                            delta > 0.0001 -> "+${formatMoneyExact(event.amount)}"
                            delta < -0.0001 -> "-${formatMoneyExact(event.amount)}"
                            else -> formatMoneyExact(event.amount)
                        }
                        val alreadyReversed = event.id in reversedIds
                        val reversible = event.type != "REVERSAL" && !alreadyReversed &&
                            kotlin.math.abs(event.balanceAfter - event.balanceBefore) > 0.0001

                        CasriCard(contentPadding = PaddingValues(CasriSpacing.Compact)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$typeLabel · $amountLabel",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (delta > 0.0001) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = "${formatMoneyExact(event.balanceBefore)} -> ${formatMoneyExact(event.balanceAfter)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    event.note?.takeIf { it.isNotBlank() }?.let { note ->
                                        Text(
                                            text = note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatDateTime(event.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                when {
                                    alreadyReversed -> Text(
                                        text = stringResource(R.string.debt_reversed_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    reversible -> TextButton(onClick = { reverseCandidate = event }) {
                                        Text(stringResource(R.string.debt_reverse_action))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmChange?.let { change ->
        val (title, message, actionLabel) = when (change.mode) {
            DebtMode.Add -> Triple(
                stringResource(R.string.debt_confirm_add_title),
                stringResource(
                    R.string.debt_confirm_add_message,
                    formatMoneyExact(change.amount),
                    formatMoneyExact(change.newBalance)
                ),
                stringResource(R.string.debt_add_action)
            )
            DebtMode.Payment -> Triple(
                stringResource(R.string.debt_confirm_payment_title),
                stringResource(
                    R.string.debt_confirm_payment_message,
                    formatMoneyExact(change.amount),
                    formatMoneyExact(change.newBalance)
                ),
                stringResource(R.string.debt_payment_action)
            )
            DebtMode.Set -> Triple(
                stringResource(R.string.debt_confirm_set_title),
                stringResource(
                    R.string.debt_confirm_set_message,
                    formatMoneyExact(change.newBalance)
                ),
                stringResource(R.string.debt_save_action)
            )
        }
        AlertDialog(
            onDismissRequest = { confirmChange = null },
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val note = noteText.trim().takeIf { it.isNotEmpty() }
                        when (change.mode) {
                            DebtMode.Add -> onAddDebt(change.amount, note)
                            DebtMode.Payment -> onRecordPayment(change.amount, note)
                            DebtMode.Set -> onSaveDebt(change.amount, note)
                        }
                        confirmChange = null
                        amountText = ""
                        noteText = ""
                        amountError = null
                    }
                ) {
                    Text(actionLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmChange = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    reverseCandidate?.let { event ->
        val restored = DebtLedger.reverseBalance(
            currentDebt = customer.debtAmount,
            balanceBefore = event.balanceBefore,
            balanceAfter = event.balanceAfter
        )
        AlertDialog(
            onDismissRequest = { reverseCandidate = null },
            title = { Text(stringResource(R.string.debt_reverse_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.debt_reverse_message,
                        formatMoneyExact(restored)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onReverseEvent(event.id)
                        reverseCandidate = null
                    }
                ) {
                    Text(stringResource(R.string.debt_reverse_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { reverseCandidate = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
