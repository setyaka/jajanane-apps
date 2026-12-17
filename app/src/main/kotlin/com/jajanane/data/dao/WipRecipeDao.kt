package com.jajanane.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import com.jajanane.data.entity.WipRecipe
import kotlinx.coroutines.flow.Flow

@Dao
interface WipRecipeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wipRecipe: WipRecipe): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wipRecipes: List<WipRecipe>): List<Long>

    @Update
    suspend fun update(wipRecipe: WipRecipe): Int

    @Delete
    suspend fun delete(wipRecipe: WipRecipe): Int

    @Query("SELECT * FROM wip_recipes WHERE id = :id")
    fun getById(id: Long): Flow<WipRecipe?>

    @Query("SELECT * FROM wip_recipes WHERE wip_id = :wipId")
    fun getByWipId(wipId: Long): Flow<List<WipRecipe>>

    @Query("SELECT * FROM wip_recipes WHERE wip_id = :wipId")
    suspend fun getByWipIdSync(wipId: Long): List<WipRecipe>

    @Query("DELETE FROM wip_recipes WHERE wip_id = :wipId")
    suspend fun deleteByWipId(wipId: Long): Int
}