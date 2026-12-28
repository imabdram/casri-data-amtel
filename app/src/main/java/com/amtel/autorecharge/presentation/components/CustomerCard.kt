package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.R
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.presentation.format.displayName
import com.amtel.autorecharge.presentation.format.formatMoneyExact
import com.amtel.autorecharge.presentation.format.formatShortDay
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/**
 * Customer ledger entry: who pays, which Amtel line receives the recharge, the plan stamp, and
 * a one-line history summary. The payment-to-Amtel route is the product's signature detail.
 */
@Composable
fun CustomerCard(
    customer: CustomerEntity,
    summary: CustomerRechargeSummary?,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onToggleSelection: () -> Unit = {},
    onLongPress: (() -> Unit)? = null
) {
    val longPressModifier = if (!selectionMode && onLongPress != null) {
        Modifier.pointerInput(customer.id, onLongPress) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val up = withTimeoutOrNull(5000L) {
                    waitForUpOrCancellation()
                }
                if (up == null) {
                    onLongPress()
                }
            }
        }
    } else {
        Modifier
    }

    CasriCard(
        modifier = modifier.then(longPressModifier),
        onClick = if (selectionMode) onToggleSelection else onClick,
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.padding(CasriSpacing.Screen)) {
            if (selectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
                    Text(
                        text = if (selected) "Selected" else "Select customer",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(Modifier.height(CasriSpacing.Compact))
            }
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = customer.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = CasriSpacing.Micro)
                    ) {
                        CasriStatusPill(
                            text = if (customer.isEnabled) "Active" else "Paused",
                            readiness = if (customer.isEnabled) {
                                CasriReadiness.ALLOWED
                            } else {
                                CasriReadiness.NEEDS_ATTENTION
                            }
                        )
                        if (customer.debtAmount > 0.0) {
                            Text(
                                text = stringResource(
                                    R.string.debt_card_badge,
                                    formatMoneyExact(customer.debtAmount)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                Spacer(Modifier.width(CasriSpacing.Tight))
                PlanStamp(plan = customer.plan.displayName())
            }
            Spacer(Modifier.height(CasriSpacing.Compact))
            PaymentToAmtelRoute(
                paymentNumber = customer.payingNumber,
                secondPaymentNumber = customer.payingNumber2,
                amtelNumber = customer.rechargeNumber
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))

        CustomerHistoryLine(summary = summary)
    }
}

@Composable
private fun PlanStamp(plan: String) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = plan,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = CasriSpacing.Tight, vertical = 2.dp)
        )
    }
}

@Composable
private fun PaymentToAmtelRoute(
    paymentNumber: String,
    secondPaymentNumber: String?,
    amtelNumber: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Payment",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = paymentNumber,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            secondPaymentNumber?.takeIf { it.isNotBlank() }?.let { second ->
                Text(
                    text = "+ $second",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier
                .width(48.dp)
                .padding(horizontal = CasriSpacing.Tight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                text = "Amtel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = amtelNumber,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomerHistoryLine(summary: CustomerRechargeSummary?) {
    if (summary == null) {
        Text(
            text = "No recharges yet",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                horizontal = CasriSpacing.Screen,
                vertical = CasriSpacing.Compact
            )
        )
        return
    }
    val rechargeLabel = if (summary.transactionCount == 1) "recharge" else "recharges"
    val lastLabel = summary.lastTransactionAt?.let { formatShortDay(it) } ?: "never"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CasriSpacing.Screen, vertical = CasriSpacing.Compact),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
    ) {
        Text(
            text = formatMoneyExact(summary.confirmedTotal),
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = "recharged",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "${summary.transactionCount} $rechargeLabel · last $lastLabel",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
