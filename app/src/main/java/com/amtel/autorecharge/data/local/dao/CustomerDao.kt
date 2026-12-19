package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {

    @Query("SELECT * FROM customers WHERE deletedAt IS NULL ORDER BY name ASC")
    fun getAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getAllIncludingDeleted(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomerEntity?

    /**
     * Every active customer owning [number]. More than one result is a cross-device duplicate;
     * callers that recharge money must treat that as ambiguous instead of picking one.
     */
    @Query(
        """
        SELECT * FROM customers 
        WHERE deletedAt IS NULL
          AND (payingNumber = :number OR payingNumber2 = :number OR rechargeNumber = :number)
        ORDER BY id ASC
        """
    )
    suspend fun findByNumber(number: String): List<CustomerEntity>

    @Query(
        """
        SELECT * FROM customers
        WHERE deletedAt IS NULL AND id != :excludeId
          AND (payingNumber = :number OR payingNumber2 = :number OR rechargeNumber = :number)
        LIMIT 1
        """
    )
    suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity?

    @Query(
        """
        SELECT * FROM customers 
        WHERE deletedAt IS NULL
          AND (name LIKE '%' || :query || '%'
           OR payingNumber LIKE '%' || :query || '%' 
           OR payingNumber2 LIKE '%' || :query || '%' 
           OR rechargeNumber LIKE '%' || :query || '%')
        ORDER BY name ASC
        """
    )
    fun search(query: String): Flow<List<CustomerEntity>>

    @Query(
        """
        SELECT customerId AS customerId,
               COUNT(*) AS transactionCount,
               COALESCE(SUM(CASE WHEN status = 'CONFIRMED' THEN amount ELSE 0.0 END), 0.0) AS confirmedTotal,
               MAX(timestamp) AS lastTransactionAt
        FROM transactions
        WHERE customerId IS NOT NULL
        GROUP BY customerId
        """
    )
    fun observeRechargeSummaries(): Flow<List<CustomerRechargeSummary>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(customer: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Query("SELECT * FROM customers WHERE syncId = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getByIdIncludingDeleted(id: Long): CustomerEntity?

    @Query("DELETE FROM customers")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM customers WHERE deletedAt IS NULL")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM customers WHERE deletedAt IS NULL")
    fun observeCount(): Flow<Int>
}
