package com.amtel.autorecharge.domain.usecase

import android.net.Uri
import com.amtel.autorecharge.domain.repository.BackupRepository
import javax.inject.Inject

class ExportImportBackupUseCase @Inject constructor(
    private val backupRepository: BackupRepository
) {

    suspend fun export(uri: Uri): Result<Int> = backupRepository.export(uri)

    suspend fun import(uri: Uri): Result<Int> = backupRepository.import(uri)
}
