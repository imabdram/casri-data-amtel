package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.amtel.autorecharge.data.local.entity.PaymentFingerprintClaimEntity

@Dao
interface PaymentFingerprintClaimDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(claim: PaymentFingerprintClaimEntity): Long

    @Query("DELETE FROM payment_fingerprint_claims WHERE fingerprint = :fingerprint")
    suspend fun delete(fingerprint: String)

    @Query("DELETE FROM payment_fingerprint_claims")
    suspend fun deleteAll()
}
