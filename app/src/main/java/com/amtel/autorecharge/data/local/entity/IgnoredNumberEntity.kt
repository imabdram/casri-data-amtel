package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "ignored_numbers", indices = [Index(value = ["syncId"], unique = true)])
data class IgnoredNumberEntity(
    @PrimaryKey
    val normalizedNumber: String,
    val senderName: String,
    val ignoredAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "''")
    val syncId: String = java.util.UUID.randomUUID().toString(),
    @androidx.room.ColumnInfo(defaultValue = "1")
    val syncVersion: Int = 1,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)
