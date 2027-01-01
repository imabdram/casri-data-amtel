package com.amtel.autorecharge.presentation.debt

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amtel.autorecharge.R
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.presentation.components.CallValueButton
import com.amtel.autorecharge.presentation.components.CasriCard
import com.amtel.autorecharge.presentation.components.CasriEmptyState
import com.amtel.autorecharge.presentation.components.CasriLoadingState
import com.amtel.autorecharge.presentation.components.CasriSearchField
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.presentation.format.formatMoneyExact
import com.amtel.autorecharge.presentation.theme.CasriSpacing

@Composable
fun DebtOverviewScreen(
    viewModel: DebtOverviewViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CasriSpacing.Tight, vertical = CasriSpacing.Compact),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.debt_overview_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.debt_overview_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when {
                state.isLoading -> CasriLoadingState(message = "Loading debt summary…")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = CasriSpacing.Section,
                        end = CasriSpacing.Section,
                        top = CasriSpacing.Compact,
                        bottom = CasriSpacing.Hero
                    ),
                    verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)
                ) {
                    item {
                        DebtStatsCard(state = state)
                    }
                    item {
                        CasriSearchField(
                            value = state.query,
                            onValueChange = viewModel::setQuery,
                            placeholder = stringResource(R.string.debt_overview_search)
                        )
                    }
                    item {
                        Spacer(Modifier.height(CasriSpacing.Tight))
                        Text(
                            text = stringResource(R.string.debt_overview_list_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    if (state.debtors.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = CasriSpacing.Large),
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.totalDebt > 0.0) {
                                    Text(
                                        text = stringResource(R.string.debt_overview_no_matches),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    CasriEmptyState(
                                        icon = Icons.Outlined.AccountBalanceWallet,
                                        title = stringResource(R.string.debt_overview_empty_title),
                                        description = stringResource(R.string.debt_overview_empty_desc)
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.debtors, key = { it.id }) { customer ->
                            DebtorRow(customer = customer)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtStatsCard(state: DebtOverviewViewModel.DebtOverviewState) {
    CasriCard(contentPadding = PaddingValues(CasriSpacing.Screen)) {
        Column(verticalArrangement = Arrangement.spacedBy(CasriSpacing.Compact)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.debt_stat_total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyExact(state.totalDebt),
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (state.totalDebt > 0.0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.debt_stat_customers),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = state.debtorCount.toString(),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.debt_stat_average),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyExact(state.averageDebt),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = stringResource(R.string.debt_stat_highest),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = state.topDebtor?.let {
                            "${it.name} (${formatMoneyExact(it.debtAmount)})"
                        } ?: "—",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DebtorRow(customer: CustomerEntity) {
    CasriCard(contentPadding = PaddingValues(CasriSpacing.Screen)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${customer.plan.displayName()} · Pay ${customer.payingNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Recharge ${customer.rechargeNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CallValueButton(number = customer.payingNumber)
            Text(
                text = formatMoneyExact(customer.debtAmount),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
