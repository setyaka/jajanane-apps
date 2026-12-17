package com.jajanane.data.repository

import com.jajanane.data.dao.RecipeDao
import com.jajanane.data.entity.Recipe
import kotlinx.coroutines.flow.Flow

/**
 * Repository untuk Recipe (Resep Produk).
 * Mengelola komposisi WIP/bahan baku per unit produk.
 * 
 * @see RecipeDao
 * @see Recipe
 */
class RecipeRepository(private val dao: RecipeDao) : Repository<Recipe, Long> {

    override suspend fun save(entity: Recipe): Long {
        return dao.insert(entity)
    }

    override suspend fun saveAll(entities: List<Recipe>): List<Long> {
        return dao.insertAll(entities)
    }

    override suspend fun findById(id: Long): Recipe? {
        return dao.findById(id)
    }

    override fun findByIdFlow(id: Long): Flow<Recipe?> {
        return dao.findByIdFlow(id)
    }

    override suspend fun findAll(): List<Recipe> {
        return dao.findAll()
    }

    override fun findAllFlow(): Flow<List<Recipe>> {
        return dao.findAllFlow()
    }

    override suspend fun deleteById(id: Long): Boolean {
        return dao.deleteById(id) > 0
    }

    override suspend fun delete(entity: Recipe) {
        dao.delete(entity)
    }

    override suspend fun deleteAll() {
        dao.deleteAll()
    }

    override suspend fun existsById(id: Long): Boolean {
        return dao.existsById(id)
    }

    override suspend fun count(): Long {
        return dao.count()
    }

    /**
     * Mendapatkan semua resep untuk produk tertentu.
     * @param productId ID produk
     * @return List Recipe dengan detail WIP/raw_material
     */
    suspend fun findByProductId(productId: Long): List<Recipe> {
        return dao.findByProductId(productId)
    }

    /**
     * Mendapatkan resep untuk produk sebagai Flow.
     * @param productId ID produk
     * @return Flow List Recipe
     */
    fun findByProductIdFlow(productId: Long): Flow<List<Recipe>> {
        return dao.findByProductIdFlow(productId)
    }

    /**
     * Menghapus semua resep untuk produk (sebelum update resep baru).
     * @param productId ID produk
     * @return Jumlah baris yang terhapus
     */
    suspend fun deleteByProductId(productId: Long): Int {
        return dao.deleteByProductId(productId)
    }

    /**
     * Mendapatkan resep berdasarkan produk dan komponen (WIP atau bahan baku).
     * @param productId ID produk
     * @param wipId ID WIP (nullable)
     * @param rawMaterialId ID bahan baku (nullable)
     * @return Recipe jika ditemukan
     */
    suspend fun findByProductAndComponent(
        productId: Long,
        wipId: Long?,
        rawMaterialId: Long?
    ): Recipe? {
        return dao.findByProductAndComponent(productId, wipId, rawMaterialId)
    }

    /**
     * Memperbarui qty_per_product untuk resep tertentu.
     * @param productId ID produk
     * @param wipId ID WIP (nullable)
     * @param rawMaterialId ID bahan baku (nullable)
     * @param newQty Kuantitas baru per unit produk
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun updateQtyPerProduct(
        productId: Long,
        wipId: Long?,
        rawMaterialId: Long?,
        newQty: Double
    ): Int {
        return dao.updateQtyPerProduct(productId, wipId, rawMaterialId, newQty)
    }

    /**
     * Mendapatkan resep produk yang menggunakan WIP tertentu.
     * @param wipId ID WIP
     * @return List Recipe
     */
    suspend fun findByWipId(wipId: Long): List<Recipe> {
        return dao.findByWipId(wipId)
    }

    /**
     * Mendapatkan resep produk yang menggunakan bahan baku tertentu.
     * @param rawMaterialId ID bahan baku
     * @return List Recipe
     */
    suspend fun findByRawMaterialId(rawMaterialId: Long): List<Recipe> {
        return dao.findByRawMaterialId(rawMaterialId)
    }
}