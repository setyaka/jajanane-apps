package com.jajanane.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import com.jajanane.data.entity.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: Transaction): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<Transaction>): List<Long>

    @Update
    suspend fun update(transaction: Transaction): Int

    @Delete
    suspend fun delete(transaction: Transaction): Int

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun getById(id: Long): Flow<Transaction?>

    @Query("SELECT * FROM transactions WHERE product_id = :productId ORDER BY timestamp DESC")
    fun getByProductId(productId: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE shift_id = :shiftId ORDER BY timestamp DESC")
    fun getByShiftId(shiftId: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :startTime AND :endTime ORDER BY timestamp DESC")
    fun getByDateRange(startTime: Long, endTime: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit")
    fun getRecent(limit: Int): Flow<List<Transaction>>

    @Query("SELECT SUM(total_price) FROM transactions WHERE timestamp BETWEEN :startTime AND :endTime")
    suspend fun getTotalSales(startTime: Long, endTime: Long): Long

    @Query("SELECT SUM(qty * unit_cogs) FROM transactions WHERE timestamp BETWEEN :startTime AND :endTime")
    suspend fun getTotalCogs(startTime: Long, endTime: Long): Long

    @Query("SELECT COUNT(*) FROM transactions WHERE timestamp BETWEEN :startTime AND :endTime")
    suspend fun getTransactionCount(startTime: Long, endTime: Long): Int
}