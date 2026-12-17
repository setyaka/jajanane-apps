package com.jajanane.data.repository

import com.jajanane.data.dao.WipItemDao
import com.jajanane.data.entity.WipItem
import kotlinx.coroutines.flow.Flow

/**
 * Repository untuk WipItem (Item Work-in-Progress).
 * Mengelola operasi CRUD dan query khusus WIP item.
 * 
 * @see WipItemDao
 * @see WipItem
 */
class WipItemRepository(private val dao: WipItemDao) : Repository<WipItem, Long> {

    override suspend fun save(entity: WipItem): Long {
        return dao.insert(entity)
    }

    override suspend fun saveAll(entities: List<WipItem>): List<Long> {
        return dao.insertAll(entities)
    }

    override suspend fun findById(id: Long): WipItem? {
        return dao.findById(id)
    }

    override fun findByIdFlow(id: Long): Flow<WipItem?> {
        return dao.findByIdFlow(id)
    }

    override suspend fun findAll(): List<WipItem> {
        return dao.findAll()
    }

    override fun findAllFlow(): Flow<List<WipItem>> {
        return dao.findAllFlow()
    }

    override suspend fun deleteById(id: Long): Boolean {
        return dao.deleteById(id) > 0
    }

    override suspend fun delete(entity: WipItem) {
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
     * Mencari WIP item berdasarkan nama (case-insensitive).
     * @param name Nama WIP item
     * @return WipItem jika ditemukan
     */
    suspend fun findByName(name: String): WipItem? {
        return dao.findByName(name)
    }

    /**
     * Mencari WIP item berdasarkan nama sebagai Flow.
     * @param name Nama WIP item
     * @return Flow WipItem
     */
    fun findByNameFlow(name: String): Flow<WipItem?> {
        return dao.findByNameFlow(name)
    }

    /**
     * Mencari WIP item yang stoknya di bawah threshold.
     * @param threshold Batas minimum stok
     * @return List WipItem dengan stok rendah
     */
    suspend fun findLowStock(threshold: Double): List<WipItem> {
        return dao.findLowStock(threshold)
    }

    /**
     * Mencari WIP item dengan stok rendah sebagai Flow.
     * @param threshold Batas minimum stok
     * @return Flow List WipItem
     */
    fun findLowStockFlow(threshold: Double): Flow<List<WipItem>> {
        return dao.findLowStockFlow(threshold)
    }

    /**
     * Memperbarui stok WIP item.
     * @param id ID WIP item
     * @param quantityChange Perubahan kuantitas
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun updateStock(id: Long, quantityChange: Double): Int {
        return dao.updateStock(id, quantityChange)
    }

    /**
     * Search WIP item berdasarkan query nama.
     * @param query Query pencarian
     * @return List WipItem yang cocok
     */
    suspend fun searchByName(query: String): List<WipItem> {
        return dao.searchByName(query)
    }

    /**
     * Search WIP item berdasarkan query nama sebagai Flow.
     * @param query Query pencarian
     * @return Flow List WipItem
     */
    fun searchByNameFlow(query: String): Flow<List<WipItem>> {
        return dao.searchByNameFlow(query)
    }

    /**
     * Mendapatkan WIP item beserta resepnya (untuk kalkulasi COGM).
     * @param wipId ID WIP item
     * @return WipItem dengan detail resep
     */
    suspend fun getWithRecipe(wipId: Long): WipItem? {
        return dao.getWithRecipe(wipId)
    }
}