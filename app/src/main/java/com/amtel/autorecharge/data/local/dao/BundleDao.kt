package com.amtel.autorecharge.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.domain.model.PlanType
import kotlinx.coroutines.flow.Flow

@Dao
interface BundleDao {

    @Query("SELECT * FROM bundle_options ORDER BY plan, amount")
    fun getAll(): Flow<List<BundleEntity>>

    @Query("SELECT * FROM bundle_options WHERE plan = :plan AND isEnabled = 1 ORDER BY amount")
    fun getForPlan(plan: PlanType): Flow<List<BundleEntity>>

    @Query("SELECT COUNT(*) FROM bundle_options")
    suspend fun count(): Int

    @Query(
        "SELECT COUNT(*) FROM bundle_options WHERE plan = :plan AND amount = :amount AND isEnabled = 1"
    )
    suspend fun isValidAmount(plan: PlanType, amount: Double): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bundles: List<BundleEntity>)

    @Update
    suspend fun update(bundle: BundleEntity)

    @Delete
    suspend fun delete(bundle: BundleEntity)
}
