package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.presentation.theme.CasriSpacing

@Composable
fun BalanceHero(
    amount: String,
    label: String = "Amtel EVC balance",
    supportingText: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.primaryContainer, colors.secondaryContainer)
                    )
                )
                .padding(CasriSpacing.Large)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onPrimaryContainer
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.displaySmall,
                color = colors.onPrimaryContainer,
                modifier = Modifier.padding(top = CasriSpacing.Tight)
            )
            supportingText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPrimaryContainer.copy(alpha = 0.78f),
                    modifier = Modifier.padding(top = CasriSpacing.Tight)
                )
            }
        }
    }
}
