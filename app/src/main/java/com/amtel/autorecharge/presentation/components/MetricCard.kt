package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.presentation.theme.CasriSizes
import com.amtel.autorecharge.presentation.theme.CasriSpacing
import com.amtel.autorecharge.presentation.theme.CasriTheme

enum class MetricTone { NEUTRAL, SUCCESS, WARNING, ERROR }

@Composable
fun MetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    tone: MetricTone = MetricTone.NEUTRAL
) {
    val colors = MaterialTheme.colorScheme
    val semantic = CasriTheme.colors
    val (iconContainer, iconTint) = when (tone) {
        MetricTone.NEUTRAL -> colors.secondaryContainer to colors.onSecondaryContainer
        MetricTone.SUCCESS -> semantic.successContainer to semantic.success
        MetricTone.WARNING -> semantic.warningContainer to semantic.warning
        MetricTone.ERROR -> colors.errorContainer to colors.onErrorContainer
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(CasriSpacing.Compact)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(iconContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(CasriSizes.IconSmall)
                    )
                }
                Spacer(Modifier.width(CasriSpacing.Tight))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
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
