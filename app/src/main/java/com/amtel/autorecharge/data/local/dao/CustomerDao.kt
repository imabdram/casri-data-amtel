package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {

    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun getAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomerEntity?

    @Query(
        """
        SELECT * FROM customers 
        WHERE payingNumber = :number OR payingNumber2 = :number OR rechargeNumber = :number 
        LIMIT 1
        """
    )
    suspend fun findByNumber(number: String): CustomerEntity?

    @Query(
        """
        SELECT * FROM customers
        WHERE id != :excludeId
          AND (payingNumber = :number OR payingNumber2 = :number OR rechargeNumber = :number)
        LIMIT 1
        """
    )
    suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity?

    @Query(
        """
        SELECT * FROM customers 
        WHERE name LIKE '%' || :query || '%' 
           OR payingNumber LIKE '%' || :query || '%' 
           OR payingNumber2 LIKE '%' || :query || '%' 
           OR rechargeNumber LIKE '%' || :query || '%'
        ORDER BY name ASC
        """
    )
    fun search(query: String): Flow<List<CustomerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Delete
    suspend fun delete(customer: CustomerEntity)

    @Query("SELECT COUNT(*) FROM customers")
    suspend fun count(): Int
}
