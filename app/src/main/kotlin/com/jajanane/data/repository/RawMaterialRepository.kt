package com.jajanane.data.repository

import com.jajanane.data.dao.RawMaterialDao
import com.jajanane.data.entity.RawMaterial
import kotlinx.coroutines.flow.Flow

/**
 * Repository untuk RawMaterial (Bahan Baku).
 * Mengelola operasi CRUD dan query khusus bahan baku.
 * 
 * @see RawMaterialDao
 * @see RawMaterial
 */
class RawMaterialRepository(private val dao: RawMaterialDao) : Repository<RawMaterial, Long> {

    override suspend fun save(entity: RawMaterial): Long {
        return dao.insert(entity)
    }

    override suspend fun saveAll(entities: List<RawMaterial>): List<Long> {
        return dao.insertAll(entities)
    }

    override suspend fun findById(id: Long): RawMaterial? {
        return dao.findById(id)
    }

    override fun findByIdFlow(id: Long): Flow<RawMaterial?> {
        return dao.findByIdFlow(id)
    }

    override suspend fun findAll(): List<RawMaterial> {
        return dao.findAll()
    }

    override fun findAllFlow(): Flow<List<RawMaterial>> {
        return dao.findAllFlow()
    }

    override suspend fun deleteById(id: Long): Boolean {
        return dao.deleteById(id) > 0
    }

    override suspend fun delete(entity: RawMaterial) {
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
     * Mencari bahan baku berdasarkan nama (case-insensitive).
     * @param name Nama bahan baku
     * @return RawMaterial jika ditemukan
     */
    suspend fun findByName(name: String): RawMaterial? {
        return dao.findByName(name)
    }

    /**
     * Mencari bahan baku berdasarkan nama sebagai Flow.
     * @param name Nama bahan baku
     * @return Flow RawMaterial
     */
    fun findByNameFlow(name: String): Flow<RawMaterial?> {
        return dao.findByNameFlow(name)
    }

    /**
     * Mencari bahan baku yang stoknya di bawah threshold.
     * @param threshold Batas minimum stok
     * @return List RawMaterial dengan stok rendah
     */
    suspend fun findLowStock(threshold: Double): List<RawMaterial> {
        return dao.findLowStock(threshold)
    }

    /**
     * Mencari bahan baku dengan stok rendah sebagai Flow.
     * @param threshold Batas minimum stok
     * @return Flow List RawMaterial
     */
    fun findLowStockFlow(threshold: Double): Flow<List<RawMaterial>> {
        return dao.findLowStockFlow(threshold)
    }

    /**
     * Memperbarui stok bahan baku (penambahan/pengurangan).
     * @param id ID bahan baku
     * @param quantityChange Perubahan kuantitas (positif = tambah, negatif = kurangi)
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun updateStock(id: Long, quantityChange: Double): Int {
        return dao.updateStock(id, quantityChange)
    }

    /**
     * Memperbarui last_unit_cost bahan baku.
     * @param id ID bahan baku
     * @param newCost Harga unit baru
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun updateLastUnitCost(id: Long, newCost: Long): Int {
        return dao.updateLastUnitCost(id, newCost)
    }

    /**
     * Search bahan baku berdasarkan query nama.
     * @param query Query pencarian
     * @return List RawMaterial yang cocok
     */
    suspend fun searchByName(query: String): List<RawMaterial> {
        return dao.searchByName(query)
    }

    /**
     * Search bahan baku berdasarkan query nama sebagai Flow.
     * @param query Query pencarian
     * @return Flow List RawMaterial
     */
    fun searchByNameFlow(query: String): Flow<List<RawMaterial>> {
        return dao.searchByNameFlow(query)
    }
}