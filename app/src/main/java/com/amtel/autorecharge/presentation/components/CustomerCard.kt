package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.format.formatShortDay
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/** Customer card with identity, plan, status and recharge history summary. */
@Composable
fun CustomerCard(
    customer: CustomerEntity,
    summary: CustomerRechargeSummary?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    CasriCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CasriSpacing.Screen),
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
                    text = customer.payingNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                customer.payingNumber2?.takeIf { it.isNotBlank() }?.let { second ->
                    Text(
                        text = second,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Amtel recharge number",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = customer.rechargeNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = customer.plan.displayName(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(CasriSpacing.Tight))
            Column(horizontalAlignment = Alignment.End) {
                CasriStatusPill(
                    text = if (customer.isEnabled) "Active" else "Paused",
                    readiness = if (customer.isEnabled) CasriReadiness.ALLOWED else CasriReadiness.NEEDS_ATTENTION
                )
                Spacer(Modifier.height(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CasriSpacing.Screen, vertical = CasriSpacing.Compact),
            horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
        ) {
            CustomerStat(
                label = "Recharged",
                value = summary?.let { formatMoney(it.confirmedTotal) } ?: "—",
                modifier = Modifier.weight(1f)
            )
            CustomerStat(
                label = "Recharges",
                value = summary?.transactionCount?.toString() ?: "0",
                modifier = Modifier.weight(1f)
            )
            CustomerStat(
                label = "Last",
                value = summary?.lastTransactionAt?.let { formatShortDay(it) } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CustomerStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
