package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/**
 * Prominent balance surface, set like a receipt total: the figure is ink on a quiet surface,
 * a hairline closes it, and the accent is reserved for a real status. Financial values are
 * always fully visible, never animated away.
 */
@Composable
fun BalanceHero(
    amount: String,
    modifier: Modifier = Modifier,
    label: String = "Amtel EVC balance",
    secondaryText: String? = null,
    supportingText: String? = null,
    supportingTone: Color? = null
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, colors.onSurface.copy(alpha = 0.10f))
    ) {
        Column(modifier = Modifier.padding(CasriSpacing.Section)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.displayMedium,
                color = colors.onSurface,
                modifier = Modifier.padding(top = CasriSpacing.Tight)
            )
            HorizontalDivider(
                modifier = Modifier.padding(top = CasriSpacing.Compact),
                color = colors.onSurface.copy(alpha = 0.10f)
            )
            if (secondaryText != null) {
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = CasriSpacing.Tight)
                )
            }
            if (supportingText != null) {
                Row(
                    modifier = Modifier.padding(top = CasriSpacing.Tight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CasriSpacing.Tight)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                supportingTone ?: colors.onSurfaceVariant,
                                CircleShape
                            )
                    )
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
