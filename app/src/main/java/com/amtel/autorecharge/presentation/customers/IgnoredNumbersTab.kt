package com.amtel.autorecharge.presentation.customers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity

@Composable
fun IgnoredNumbersTab(
    ignoredNumbers: List<IgnoredNumberEntity>,
    onUnignore: (IgnoredNumberEntity) -> Unit
) {
    LazyColumn {
        items(ignoredNumbers, key = { it.normalizedNumber }) { entity ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(entity.normalizedNumber, style = MaterialTheme.typography.titleMedium)
                    Text(entity.senderName, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { onUnignore(entity) }) {
                        Text("Un-ignore")
                    }
                }
            }
        }
    }
}
