package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import com.amtel.autorecharge.domain.model.PlanType
import java.util.UUID

@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["payingNumber"]),
        Index(value = ["payingNumber2"]),
        Index(value = ["rechargeNumber"]),
        Index(value = ["syncId"], unique = true)
    ]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val payingNumber: String,
    val payingNumber2: String? = null,
    val rechargeNumber: String,
    val plan: PlanType,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''")
    val syncId: String = UUID.randomUUID().toString(),
    @ColumnInfo(defaultValue = "1")
    val entityVersion: Int = 1,
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val serverSequence: Long = 0,
    /** Outstanding amount the customer owes (USD). When > 0, payments reduce debt instead of recharging. */
    @ColumnInfo(defaultValue = "0.0")
    val debtAmount: Double = 0.0
)
