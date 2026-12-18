package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.presentation.theme.CasriSizes
import com.amtel.autorecharge.presentation.theme.CasriSpacing

/**
 * The standard rounded surface used for cards across the app.
 * Cards are 20dp rounded, softly elevated, and use solid surfaces (no gradients).
 */
@Composable
fun CasriCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(CasriSpacing.Screen),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(CasriSizes.CardCorner)
    val cardModifier = modifier.fillMaxWidth()
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            color = containerColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = cardModifier,
            shape = shape,
            color = containerColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/** A muted card used for grouped controls inside a larger section. */
@Composable
fun CasriMutedCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(CasriSpacing.Compact),
    content: @Composable ColumnScope.() -> Unit
) {
    CasriCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentPadding = contentPadding,
        content = content
    )
}
