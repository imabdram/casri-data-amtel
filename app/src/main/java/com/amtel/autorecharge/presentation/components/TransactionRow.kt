package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.format.formatTime
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/**
 * Scannable transaction card: customer, number, amount, time, status.
 * Secondary data (plan, transaction id, failure reason) is shown in the details sheet.
 */
@Composable
fun TransactionRow(
    transaction: TransactionListItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val visual = transaction.status.visual()
    val (_, accent) = statusColors(visual.tone)

    CasriCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(
            horizontal = CasriSpacing.Compact,
            vertical = CasriSpacing.Compact
        )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .background(accent, RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.width(CasriSpacing.Compact))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.customerName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = transaction.rechargeNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${transaction.plan.displayName()} · ${formatTime(transaction.timestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(CasriSpacing.Tight))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoney(transaction.amount),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                StatusBadge(status = transaction.status)
            }
        }
    }
}
