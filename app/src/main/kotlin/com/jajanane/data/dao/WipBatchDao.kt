package com.jajanane.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import com.jajanane.data.entity.WipBatch
import kotlinx.coroutines.flow.Flow

@Dao
interface WipBatchDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wipBatch: WipBatch): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wipBatches: List<WipBatch>): List<Long>

    @Update
    suspend fun update(wipBatch: WipBatch): Int

    @Delete
    suspend fun delete(wipBatch: WipBatch): Int

    @Query("SELECT * FROM wip_batches WHERE id = :id")
    fun getById(id: Long): Flow<WipBatch?>

    @Query("SELECT * FROM wip_batches WHERE wip_id = :wipId AND qty_remaining > 0 ORDER BY created_at ASC")
    fun getAvailableBatchesFifo(wipId: Long): Flow<List<WipBatch>>

    @Query("SELECT * FROM wip_batches WHERE wip_id = :wipId ORDER BY created_at DESC")
    fun getAllByWipId(wipId: Long): Flow<List<WipBatch>>

    @Query("SELECT * FROM wip_batches WHERE wip_id = :wipId AND qty_remaining > 0")
    suspend fun getAvailableBatchesForCosting(wipId: Long): List<WipBatch>

    @Query("UPDATE wip_batches SET qty_remaining = qty_remaining - :usedQty WHERE id = :id")
    suspend fun consumeBatch(id: Long, usedQty: Double): Int

    @Query("SELECT SUM(qty_remaining) FROM wip_batches WHERE wip_id = :wipId")
    suspend fun getTotalRemainingByWipId(wipId: Long): Double

    @Query("SELECT AVG(unit_cost) FROM wip_batches WHERE wip_id = :wipId AND qty_remaining > 0")
    suspend fun getWeightedAvgUnitCost(wipId: Long): Double
}