package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/** Prominent balance surface; financial values are always fully visible, never animated away. */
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
        shape = RoundedCornerShape(24.dp),
        color = colors.primary,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(CasriSpacing.Section)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = amount,
                style = MaterialTheme.typography.displayMedium,
                color = colors.onPrimary,
                modifier = Modifier.padding(top = CasriSpacing.Tight)
            )
            if (secondaryText != null) {
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onPrimary.copy(alpha = 0.78f),
                    modifier = Modifier.padding(top = 2.dp)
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
                                supportingTone ?: colors.onPrimary.copy(alpha = 0.8f),
                                CircleShape
                            )
                    )
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onPrimary.copy(alpha = 0.9f)
                    )
                    Spacer(Modifier.width(0.dp))
                }
            }
        }
    }
}
