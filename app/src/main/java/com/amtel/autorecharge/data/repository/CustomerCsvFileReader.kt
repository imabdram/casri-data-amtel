package com.amtel.autorecharge.data.repository

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Reads a user-selected document as UTF-8 text. Local file access only. */
@Singleton
class CustomerCsvFileReader @Inject constructor(
    @ApplicationContext private val context: Context
) {

    suspend fun read(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().decodeToString()
            } ?: error("Could not open the selected file")
        }
    }
}
