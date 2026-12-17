package com.jajanane.data.repository

import com.jajanane.data.dao.WipBatchDao
import com.jajanane.data.entity.WipBatch
import kotlinx.coroutines.flow.Flow

/**
 * Repository untuk WipBatch (Batch Produksi WIP).
 * Mengelola batch produksi untuk FIFO costing.
 * 
 * @see WipBatchDao
 * @see WipBatch
 */
class WipBatchRepository(private val dao: WipBatchDao) : Repository<WipBatch, Long> {

    override suspend fun save(entity: WipBatch): Long {
        return dao.insert(entity)
    }

    override suspend fun saveAll(entities: List<WipBatch>): List<Long> {
        return dao.insertAll(entities)
    }

    override suspend fun findById(id: Long): WipBatch? {
        return dao.findById(id)
    }

    override fun findByIdFlow(id: Long): Flow<WipBatch?> {
        return dao.findByIdFlow(id)
    }

    override suspend fun findAll(): List<WipBatch> {
        return dao.findAll()
    }

    override fun findAllFlow(): Flow<List<WipBatch>> {
        return dao.findAllFlow()
    }

    override suspend fun deleteById(id: Long): Boolean {
        return dao.deleteById(id) > 0
    }

    override suspend fun delete(entity: WipBatch) {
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
     * Mendapatkan batch WIP yang masih punya sisa stok (untuk FIFO consumption).
     * Diurutkan dari yang paling lama (FIFO).
     * @param wipId ID WIP item
     * @return List WipBatch dengan qty_remaining > 0
     */
    suspend fun findAvailableBatchesForFifo(wipId: Long): List<WipBatch> {
        return dao.findAvailableBatchesForFifo(wipId)
    }

    /**
     * Mendapatkan batch WIP tersedia untuk FIFO sebagai Flow.
     * @param wipId ID WIP item
     * @return Flow List WipBatch
     */
    fun findAvailableBatchesForFifoFlow(wipId: Long): Flow<List<WipBatch>> {
        return dao.findAvailableBatchesForFifoFlow(wipId)
    }

    /**
     * Mendapatkan semua batch untuk WIP item tertentu.
     * @param wipId ID WIP item
     * @return List WipBatch
     */
    suspend fun findByWipId(wipId: Long): List<WipBatch> {
        return dao.findByWipId(wipId)
    }

    /**
     * Mendapatkan batch untuk WIP item sebagai Flow.
     * @param wipId ID WIP item
     * @return Flow List WipBatch
     */
    fun findByWipIdFlow(wipId: Long): Flow<List<WipBatch>> {
        return dao.findByWipIdFlow(wipId)
    }

    /**
     * Mengurangi qty_remaining batch (saat konsumsi untuk produksi produk).
     * @param batchId ID batch
     * @param quantityQty Kuantitas yang dikonsumsi
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun consumeBatch(batchId: Long, quantityQty: Double): Int {
        return dao.consumeBatch(batchId, quantityQty)
    }

    /**
     * Menambah qty_remaining batch (saat produksi WIP baru).
     * @param batchId ID batch
     * @param quantityQty Kuantitas yang ditambah
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun addToBatch(batchId: Long, quantityQty: Double): Int {
        return dao.addToBatch(batchId, quantityQty)
    }

    /**
     * Menghitung total biaya dan rata-rata unit cost untuk WIP item (Weighted Average).
     * @param wipId ID WIP item
     * @return Pair(totalCost, weightedAvgUnitCost)
     */
    suspend fun calculateWeightedAverageCost(wipId: Long): Pair<Long, Long> {
        return dao.calculateWeightedAverageCost(wipId)
    }

    /**
     * Mendapatkan batch terbaru untuk WIP item.
     * @param wipId ID WIP item
     * @return WipBatch terbaru
     */
    suspend fun findLatestBatch(wipId: Long): WipBatch? {
        return dao.findLatestBatch(wipId)
    }

    /**
     * Mendapatkan total qty_remaining untuk WIP item.
     * @param wipId ID WIP item
     * @return Total qty remaining
     */
    suspend fun getTotalRemainingQty(wipId: Long): Double {
        return dao.getTotalRemainingQty(wipId)
    }

    /**
     * Mendapatkan total qty_remaining sebagai Flow.
     * @param wipId ID WIP item
     * @return Flow Double
     */
    fun getTotalRemainingQtyFlow(wipId: Long): Flow<Double> {
        return dao.getTotalRemainingQtyFlow(wipId)
    }
}