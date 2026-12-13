package com.amtel.autorecharge.domain.repository

import android.net.Uri

interface BackupRepository {
    suspend fun export(uri: Uri): Result<Int>
    suspend fun import(uri: Uri): Result<Int>
}
