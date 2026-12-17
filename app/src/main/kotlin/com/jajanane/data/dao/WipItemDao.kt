package com.jajanane.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import com.jajanane.data.entity.WipItem
import kotlinx.coroutines.flow.Flow

@Dao
interface WipItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wipItem: WipItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wipItems: List<WipItem>): List<Long>

    @Update
    suspend fun update(wipItem: WipItem): Int

    @Delete
    suspend fun delete(wipItem: WipItem): Int

    @Query("SELECT * FROM wip_items WHERE id = :id")
    fun getById(id: Long): Flow<WipItem?>

    @Query("SELECT * FROM wip_items WHERE name = :name")
    fun getByName(name: String): Flow<WipItem?>

    @Query("SELECT * FROM wip_items ORDER BY name ASC")
    fun getAll(): Flow<List<WipItem>>

    @Query("SELECT * FROM wip_items WHERE stock_qty > 0 ORDER BY name ASC")
    fun getAvailable(): Flow<List<WipItem>>

    @Query("UPDATE wip_items SET stock_qty = stock_qty + :delta WHERE id = :id")
    suspend fun adjustStock(id: Long, delta: Double): Int

    @Query("SELECT SUM(stock_qty) FROM wip_items")
    suspend fun getTotalStock(): Double
}