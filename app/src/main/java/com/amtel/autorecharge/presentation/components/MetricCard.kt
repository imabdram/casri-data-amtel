package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.presentation.theme.CasriSpacing

enum class MetricTone { NEUTRAL, SUCCESS, WARNING, ERROR }

@Composable
fun MetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    tone: MetricTone = MetricTone.NEUTRAL
) {
    val colors = MaterialTheme.colorScheme
    val valueColor = if (tone == MetricTone.ERROR) colors.error else colors.onSurface

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(CasriSpacing.Screen)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = valueColor,
                modifier = Modifier.padding(top = CasriSpacing.Tight),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            supportingText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
