package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity

@Dao
interface ExternalRechargeDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(recharge: ExternalRechargeEntity): Long

    @androidx.room.Update
    suspend fun update(recharge: ExternalRechargeEntity)

    @Query("SELECT * FROM external_recharges WHERE syncId = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): ExternalRechargeEntity?

    @Query("SELECT * FROM external_recharges WHERE confirmationRef = :ref LIMIT 1")
    suspend fun getByConfirmationRef(ref: String): ExternalRechargeEntity?

    @Query(
        """
        SELECT * FROM external_recharges
        WHERE rechargeNumber = :rechargeNumber
          AND amount = :amount
          AND timestamp >= :since
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findRecent(rechargeNumber: String, amount: Double, since: Long): ExternalRechargeEntity?

    @Query(
        """
        SELECT * FROM external_recharges
        WHERE rechargeNumber = :rechargeNumber
          AND timestamp >= :since
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findRecentForNumber(rechargeNumber: String, since: Long): ExternalRechargeEntity?

    @Query(
        """
        SELECT * FROM external_recharges
        WHERE rechargeNumber = :rechargeNumber
          AND amount = :amount
        ORDER BY timestamp DESC
        LIMIT 1
        """
    )
    suspend fun findLatestByNumberAndAmount(rechargeNumber: String, amount: Double): ExternalRechargeEntity?

    @Query("DELETE FROM external_recharges")
    suspend fun deleteAll()
}
