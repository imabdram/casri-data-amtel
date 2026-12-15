package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customer_sync_state")
data class CustomerSyncStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val accountId: String,
    val deviceId: String,
    val cursor: Long = 0,
    val lastSuccessfulSyncAt: Long? = null
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
