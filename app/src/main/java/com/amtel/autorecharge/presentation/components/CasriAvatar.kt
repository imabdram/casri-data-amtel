package com.amtel.autorecharge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.presentation.theme.CasriSizes

private val AvatarColors = listOf(
    Color(0xFFB3263E),
    Color(0xFFC45162),
    Color(0xFF8E263B),
    Color(0xFFD2777F),
    Color(0xFF713449),
    Color(0xFFA84858)
)

/** Circular initials avatar. The color is stable for a given customer name. */
@Composable
fun CasriAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = CasriSizes.Avatar
) {
    val initials = initialsOf(name)
    val colorIndex = (name.hashCode() and Int.MAX_VALUE) % AvatarColors.size
    Box(
        modifier = modifier
            .size(size)
            .background(AvatarColors[colorIndex], CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White
        )
    }
}

private fun initialsOf(name: String): String {
    val words = name.trim().split(" ").filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words.first().take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}
