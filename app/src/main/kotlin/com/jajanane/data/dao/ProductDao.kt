package com.jajanane.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import com.jajanane.data.entity.Product
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: Product): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<Product>): List<Long>

    @Update
    suspend fun update(product: Product): Int

    @Delete
    suspend fun delete(product: Product): Int

    @Query("SELECT * FROM products WHERE id = :id")
    fun getById(id: Long): Flow<Product?>

    @Query("SELECT * FROM products WHERE name = :name")
    fun getByName(name: String): Flow<Product?>

    @Query("SELECT * FROM products ORDER BY name ASC")
    fun getAll(): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE stock_ready > 0 ORDER BY name ASC")
    fun getAvailable(): Flow<List<Product>>

    @Query("UPDATE products SET stock_ready = stock_ready - :qty WHERE id = :id AND stock_ready >= :qty")
    suspend fun decreaseStock(id: Long, qty: Double): Int

    @Query("UPDATE products SET stock_ready = stock_ready + :qty WHERE id = :id")
    suspend fun increaseStock(id: Long, qty: Double): Int

    @Query("UPDATE products SET selling_price = :price WHERE id = :id")
    suspend fun updateSellingPrice(id: Long, price: Long): Int
}