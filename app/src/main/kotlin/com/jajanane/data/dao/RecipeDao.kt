package com.jajanane.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import com.jajanane.data.entity.Recipe
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recipe: Recipe): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(recipes: List<Recipe>): List<Long>

    @Update
    suspend fun update(recipe: Recipe): Int

    @Delete
    suspend fun delete(recipe: Recipe): Int

    @Query("SELECT * FROM recipes WHERE id = :id")
    fun getById(id: Long): Flow<Recipe?>

    @Query("SELECT * FROM recipes WHERE product_id = :productId")
    fun getByProductId(productId: Long): Flow<List<Recipe>>

    @Query("SELECT * FROM recipes WHERE product_id = :productId")
    suspend fun getByProductIdSync(productId: Long): List<Recipe>

    @Query("DELETE FROM recipes WHERE product_id = :productId")
    suspend fun deleteByProductId(productId: Long): Int

    @Query("SELECT * FROM recipes WHERE wip_id = :wipId")
    fun getByWipId(wipId: Long): Flow<List<Recipe>>

    @Query("SELECT * FROM recipes WHERE raw_material_id = :rawMaterialId")
    fun getByRawMaterialId(rawMaterialId: Long): Flow<List<Recipe>>
}