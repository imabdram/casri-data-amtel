package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import com.amtel.autorecharge.presentation.theme.CasriTheme

/**
 * The one rich surface on the Dashboard: the Amtel EVC balance set on the brand gradient like a
 * stamped receipt total. Financial values are always fully visible, never animated away.
 */
@Composable
fun BalanceHero(
    amount: String,
    modifier: Modifier = Modifier,
    label: String = "Amtel EVC balance",
    secondaryText: String? = null,
    supportingText: String? = null,
    supportingTone: Color? = null,
    footer: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(CasriTheme.colors.brandGradient))
            .border(1.dp, colors.onPrimary.copy(alpha = 0.12f), shape)
    ) {
        Column(modifier = Modifier.padding(CasriSpacing.Section)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onPrimary.copy(alpha = 0.80f)
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.onPrimary,
                modifier = Modifier.padding(top = CasriSpacing.Tight)
            )
            HorizontalDivider(
                modifier = Modifier.padding(top = CasriSpacing.Compact),
                color = colors.onPrimary.copy(alpha = 0.25f)
            )
            if (secondaryText != null) {
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimary.copy(alpha = 0.90f),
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
                            .background(supportingTone ?: colors.onPrimary, CircleShape)
                    )
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onPrimary.copy(alpha = 0.90f)
                    )
                }
            }
            if (footer != null) {
                Box(modifier = Modifier.padding(top = CasriSpacing.Compact)) {
                    footer()
                }
            }
        }
    }
}
