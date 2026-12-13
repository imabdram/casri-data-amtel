package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.presentation.theme.CasriError
import com.amtel.autorecharge.presentation.theme.CasriErrorDark
import com.amtel.autorecharge.presentation.theme.CasriSuccess
import com.amtel.autorecharge.presentation.theme.CasriSuccessDark

private data class StatusStyle(
    val label: String,
    val icon: ImageVector,
    val container: Color,
    val content: Color
)

@Composable
fun StatusBadge(
    status: TransactionStatus,
    modifier: Modifier = Modifier
) {
    val darkTheme = isSystemInDarkTheme()
    val success = if (darkTheme) CasriSuccessDark else CasriSuccess
    val error = if (darkTheme) CasriErrorDark else CasriError
    val style = when (status) {
        TransactionStatus.QUEUED -> StatusStyle("Queued", Icons.Default.Schedule, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        TransactionStatus.SENDING -> StatusStyle("Sending", Icons.Default.Sync, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        TransactionStatus.SENT -> StatusStyle("Sent", Icons.AutoMirrored.Filled.Send, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        TransactionStatus.CONFIRMED -> StatusStyle("Confirmed", Icons.Default.CheckCircle, success.copy(alpha = 0.16f), success)
        TransactionStatus.FAILED -> StatusStyle("Failed", Icons.Default.Error, error.copy(alpha = 0.16f), error)
        TransactionStatus.INVALID_AMOUNT -> StatusStyle("Invalid amount", Icons.Default.Error, error.copy(alpha = 0.16f), error)
        TransactionStatus.MANUAL_REVIEW -> StatusStyle("Manual review", Icons.Default.Schedule, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        TransactionStatus.DISMISSED -> StatusStyle("Dismissed", Icons.Default.Block, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = style.container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = style.content
            )
            Text(
                text = style.label,
                style = MaterialTheme.typography.labelMedium,
                color = style.content
            )
        }
    }
}
