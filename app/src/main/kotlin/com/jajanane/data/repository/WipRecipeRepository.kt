package com.jajanane.data.repository

import com.jajanane.data.dao.WipRecipeDao
import com.jajanane.data.entity.WipRecipe
import kotlinx.coroutines.flow.Flow

/**
 * Repository untuk WipRecipe (Resep WIP).
 * Mengelola komposisi bahan baku per unit WIP.
 * 
 * @see WipRecipeDao
 * @see WipRecipe
 */
class WipRecipeRepository(private val dao: WipRecipeDao) : Repository<WipRecipe, Long> {

    override suspend fun save(entity: WipRecipe): Long {
        return dao.insert(entity)
    }

    override suspend fun saveAll(entities: List<WipRecipe>): List<Long> {
        return dao.insertAll(entities)
    }

    override suspend fun findById(id: Long): WipRecipe? {
        return dao.findById(id)
    }

    override fun findByIdFlow(id: Long): Flow<WipRecipe?> {
        return dao.findByIdFlow(id)
    }

    override suspend fun findAll(): List<WipRecipe> {
        return dao.findAll()
    }

    override fun findAllFlow(): Flow<List<WipRecipe>> {
        return dao.findAllFlow()
    }

    override suspend fun deleteById(id: Long): Boolean {
        return dao.deleteById(id) > 0
    }

    override suspend fun delete(entity: WipRecipe) {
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
     * Mendapatkan semua resep untuk WIP item tertentu.
     * @param wipId ID WIP item
     * @return List WipRecipe dengan detail raw_material
     */
    suspend fun findByWipId(wipId: Long): List<WipRecipe> {
        return dao.findByWipId(wipId)
    }

    /**
     * Mendapatkan resep untuk WIP item sebagai Flow.
     * @param wipId ID WIP item
     * @return Flow List WipRecipe
     */
    fun findByWipIdFlow(wipId: Long): Flow<List<WipRecipe>> {
        return dao.findByWipIdFlow(wipId)
    }

    /**
     * Menghapus semua resep untuk WIP item (sebelum update resep baru).
     * @param wipId ID WIP item
     * @return Jumlah baris yang terhapus
     */
    suspend fun deleteByWipId(wipId: Long): Int {
        return dao.deleteByWipId(wipId)
    }

    /**
     * Mendapatkan resep berdasarkan WIP item dan bahan baku.
     * @param wipId ID WIP item
     * @param rawMaterialId ID bahan baku
     * @return WipRecipe jika ditemukan
     */
    suspend fun findByWipAndMaterial(wipId: Long, rawMaterialId: Long): WipRecipe? {
        return dao.findByWipAndMaterial(wipId, rawMaterialId)
    }

    /**
     * Memperbarui qty_per_wip_unit untuk resep tertentu.
     * @param wipId ID WIP item
     * @param rawMaterialId ID bahan baku
     * @param newQty Kuantitas baru per unit WIP
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun updateQtyPerWipUnit(wipId: Long, rawMaterialId: Long, newQty: Double): Int {
        return dao.updateQtyPerWipUnit(wipId, rawMaterialId, newQty)
    }
}