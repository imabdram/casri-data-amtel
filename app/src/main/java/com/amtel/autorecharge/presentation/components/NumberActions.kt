package com.amtel.autorecharge.presentation.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

/** Call and copy actions shown beside a phone number. */
@Composable
fun NumberActions(
    value: String,
    copyDescription: String,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        CallValueButton(number = value)
        CopyValueButton(value = value, description = copyDescription)
    }
}

/** Opens the dialer with [number] pre-filled. Does not place the call, so no call permission is needed. */
@Composable
fun CallValueButton(number: String) {
    val context = LocalContext.current
    IconButton(
        onClick = {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}"))
            context.startActivity(intent)
        }
    ) {
        Icon(
            imageVector = Icons.Outlined.Call,
            contentDescription = "Call $number",
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun CopyValueButton(value: String, description: String) {
    val clipboardManager = LocalClipboardManager.current
    IconButton(onClick = { clipboardManager.setText(AnnotatedString(value)) }) {
        Icon(
            imageVector = Icons.Default.ContentCopy,
            contentDescription = description,
            modifier = Modifier.size(16.dp)
        )
    }
}
