package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.amtel.autorecharge.data.local.entity.WalletBalanceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletBalanceDao {

    @Query("SELECT * FROM wallet_balances")
    fun observeAll(): Flow<List<WalletBalanceEntity>>

    @Query("SELECT * FROM wallet_balances WHERE wallet = :wallet LIMIT 1")
    suspend fun get(wallet: String): WalletBalanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(balance: WalletBalanceEntity)

    @Query("DELETE FROM wallet_balances")
    suspend fun deleteAll()
}
