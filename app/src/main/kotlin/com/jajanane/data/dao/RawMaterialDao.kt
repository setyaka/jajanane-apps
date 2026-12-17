package com.jajanane.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import com.jajanane.data.entity.RawMaterial
import kotlinx.coroutines.flow.Flow

@Dao
interface RawMaterialDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rawMaterial: RawMaterial): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rawMaterials: List<RawMaterial>): List<Long>

    @Update
    suspend fun update(rawMaterial: RawMaterial): Int

    @Delete
    suspend fun delete(rawMaterial: RawMaterial): Int

    @Query("SELECT * FROM raw_materials WHERE id = :id")
    fun getById(id: Long): Flow<RawMaterial?>

    @Query("SELECT * FROM raw_materials WHERE name = :name")
    fun getByName(name: String): Flow<RawMaterial?>

    @Query("SELECT * FROM raw_materials ORDER BY name ASC")
    fun getAll(): Flow<List<RawMaterial>>

    @Query("SELECT * FROM raw_materials WHERE stock_qty > 0 ORDER BY name ASC")
    fun getAvailable(): Flow<List<RawMaterial>>

    @Query("UPDATE raw_materials SET stock_qty = stock_qty + :delta WHERE id = :id")
    suspend fun adjustStock(id: Long, delta: Double): Int

    @Query("UPDATE raw_materials SET last_unit_cost = :cost WHERE id = :id")
    suspend fun updateLastUnitCost(id: Long, cost: Long): Int
}