package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.amtel.autorecharge.domain.model.PlanType

@Entity(
    tableName = "bundle_options",
    indices = [Index(value = ["plan", "amount"], unique = true)]
)
data class BundleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val plan: PlanType,
    val amount: Double,
    val label: String,
    val isEnabled: Boolean = true
)
