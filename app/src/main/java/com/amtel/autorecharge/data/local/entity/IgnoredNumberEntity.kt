package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ignored_numbers")
data class IgnoredNumberEntity(
    @PrimaryKey
    val normalizedNumber: String,
    val senderName: String,
    val ignoredAt: Long = System.currentTimeMillis()
)
