package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.R
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.presentation.format.formatMoney
import com.amtel.autorecharge.presentation.format.formatTime
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/** What a history row can tell the user about an attention status, without heavy fields. */
data class TransactionRowAttention(
    val reason: String?,
    val canRetry: Boolean
)

/** Short, user-facing reason for statuses that need attention. Never exposes raw SMS or stack traces. */
fun TransactionListItem.attention(): TransactionRowAttention {
    val needsAttention = status == TransactionStatus.FAILED ||
        status == TransactionStatus.UNCERTAIN ||
        status == TransactionStatus.MANUAL_REVIEW ||
        status == TransactionStatus.INVALID_AMOUNT
    if (!needsAttention) return TransactionRowAttention(reason = null, canRetry = false)
    val fallback = when (status) {
        TransactionStatus.FAILED ->
            "Recharge not completed. Open details to check it before retrying."
        TransactionStatus.UNCERTAIN ->
            "Recharge outcome is unclear. Check the Amtel balance before retrying."
        TransactionStatus.MANUAL_REVIEW ->
            "Payment needs review before another recharge is sent."
        TransactionStatus.INVALID_AMOUNT ->
            "This amount is not a valid bundle for the plan. Choose a bundle in details."
        else -> null
    }
    return TransactionRowAttention(
        reason = errorMessage?.takeIf { it.isNotBlank() } ?: fallback,
        canRetry = status == TransactionStatus.FAILED
    )
}

/**
 * Scannable transaction card: customer, number, amount, time, status, and a short reason with
 * Review/Retry actions when a row needs attention. Retry only reports intent; the caller must
 * still run its confirmation dialog before queueing anything.
 */
@Composable
fun TransactionRow(
    transaction: TransactionListItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onRetry: (() -> Unit)? = null
) {
    val visual = transaction.status.visual()
    val (_, accent) = statusColors(visual.tone)
    val attention = transaction.attention()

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

        if (attention.reason != null) {
            val icon: ImageVector = if (transaction.status == TransactionStatus.MANUAL_REVIEW) {
                Icons.Outlined.WarningAmber
            } else {
                Icons.Outlined.ErrorOutline
            }
            Row(
                modifier = Modifier
                    .padding(top = CasriSpacing.Tight)
                    .padding(start = 4.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = attention.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CasriTextAction(text = stringResource(R.string.common_review), onClick = onClick)
                if (attention.canRetry && onRetry != null) {
                    CasriTextAction(text = stringResource(R.string.common_retry), onClick = onRetry)
                }
            }
        }
    }
}
