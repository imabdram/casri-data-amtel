package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.presentation.theme.CasriSizes
import com.amtel.autorecharge.presentation.theme.CasriTheme

enum class StatusTone { SUCCESS, WARNING, ERROR, NEUTRAL }

data class StatusVisual(
    val label: String,
    val tone: StatusTone
)

fun TransactionStatus.visual(): StatusVisual = when (this) {
    TransactionStatus.QUEUED -> StatusVisual("Queued", StatusTone.WARNING)
    TransactionStatus.SENDING -> StatusVisual("Sending", StatusTone.WARNING)
    TransactionStatus.SENT -> StatusVisual("Sent", StatusTone.WARNING)
    TransactionStatus.CONFIRMED -> StatusVisual("Confirmed", StatusTone.SUCCESS)
    TransactionStatus.FAILED -> StatusVisual("Failed", StatusTone.ERROR)
    TransactionStatus.INVALID_AMOUNT -> StatusVisual("Invalid amount", StatusTone.ERROR)
    TransactionStatus.MANUAL_REVIEW -> StatusVisual("Needs review", StatusTone.WARNING)
    TransactionStatus.DISMISSED -> StatusVisual("Dismissed", StatusTone.NEUTRAL)
}

@Composable
fun statusColors(tone: StatusTone): Pair<Color, Color> {
    val semantic = CasriTheme.colors
    return when (tone) {
        StatusTone.SUCCESS -> semantic.successContainer to semantic.success
        StatusTone.WARNING -> semantic.warningContainer to semantic.warning
        StatusTone.ERROR -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** Compact status pill with a colored dot, never color-only. */
@Composable
fun StatusBadge(
    status: TransactionStatus,
    modifier: Modifier = Modifier
) {
    val visual = status.visual()
    val (container, content) = statusColors(visual.tone)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(CasriSizes.PillCorner),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(content, CircleShape)
            )
            Text(
                text = visual.label,
                style = MaterialTheme.typography.labelSmall,
                color = content
            )
        }
    }
}
