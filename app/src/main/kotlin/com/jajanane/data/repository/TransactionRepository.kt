package com.jajanane.data.repository

import com.jajanane.data.dao.TransactionDao
import com.jajanane.data.entity.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Repository untuk Transaction (Transaksi Penjualan).
 * Mengelola pencatatan penjualan dengan COGS otomatis.
 * 
 * @see TransactionDao
 * @see Transaction
 */
class TransactionRepository(private val dao: TransactionDao) : Repository<Transaction, Long> {

    override suspend fun save(entity: Transaction): Long {
        return dao.insert(entity)
    }

    override suspend fun saveAll(entities: List<Transaction>): List<Long> {
        return dao.insertAll(entities)
    }

    override suspend fun findById(id: Long): Transaction? {
        return dao.findById(id)
    }

    override fun findByIdFlow(id: Long): Flow<Transaction?> {
        return dao.findByIdFlow(id)
    }

    override suspend fun findAll(): List<Transaction> {
        return dao.findAll()
    }

    override fun findAllFlow(): Flow<List<Transaction>> {
        return dao.findAllFlow()
    }

    override suspend fun deleteById(id: Long): Boolean {
        return dao.deleteById(id) > 0
    }

    override suspend fun delete(entity: Transaction) {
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
     * Mendapatkan transaksi berdasarkan rentang waktu.
     * @param startTime Timestamp awal (millis)
     * @param endTime Timestamp akhir (millis)
     * @return List Transaction
     */
    suspend fun findByDateRange(startTime: Long, endTime: Long): List<Transaction> {
        return dao.findByDateRange(startTime, endTime)
    }

    /**
     * Mendapatkan transaksi berdasarkan rentang waktu sebagai Flow.
     * @param startTime Timestamp awal
     * @param endTime Timestamp akhir
     * @return Flow List Transaction
     */
    fun findByDateRangeFlow(startTime: Long, endTime: Long): Flow<List<Transaction>> {
        return dao.findByDateRangeFlow(startTime, endTime)
    }

    /**
     * Mendapatkan transaksi berdasarkan produk.
     * @param productId ID produk
     * @return List Transaction
     */
    suspend fun findByProductId(productId: Long): List<Transaction> {
        return dao.findByProductId(productId)
    }

    /**
     * Mendapatkan transaksi berdasarkan produk sebagai Flow.
     * @param productId ID produk
     * @return Flow List Transaction
     */
    fun findByProductIdFlow(productId: Long): Flow<List<Transaction>> {
        return dao.findByProductIdFlow(productId)
    }

    /**
     * Mendapatkan transaksi berdasarkan shift (versi Full).
     * @param shiftId ID shift
     * @return List Transaction
     */
    suspend fun findByShiftId(shiftId: Long): List<Transaction> {
        return dao.findByShiftId(shiftId)
    }

    /**
     * Mendapatkan transaksi berdasarkan shift sebagai Flow.
     * @param shiftId ID shift
     * @return Flow List Transaction
     */
    fun findByShiftIdFlow(shiftId: Long): Flow<List<Transaction>> {
        return dao.findByShiftIdFlow(shiftId)
    }

    /**
     * Mendapatkan transaksi berdasarkan user (versi Full).
     * @param userId ID user
     * @return List Transaction
     */
    suspend fun findByCreatedBy(userId: Long): List<Transaction> {
        return dao.findByCreatedBy(userId)
    }

    /**
     * Menghitung total penjualan (revenue) dalam rentang waktu.
     * @param startTime Timestamp awal
     * @param endTime Timestamp akhir
     * @return Total revenue
     */
    suspend fun getTotalRevenue(startTime: Long, endTime: Long): Long {
        return dao.getTotalRevenue(startTime, endTime) ?: 0L
    }

    /**
     * Menghitung total COGS dalam rentang waktu.
     * @param startTime Timestamp awal
     * @param endTime Timestamp akhir
     * @return Total COGS
     */
    suspend fun getTotalCogs(startTime: Long, endTime: Long): Long {
        return dao.getTotalCogs(startTime, endTime) ?: 0L
    }

    /**
     * Menghitung gross profit (revenue - COGS) dalam rentang waktu.
     * @param startTime Timestamp awal
     * @param endTime Timestamp akhir
     * @return Gross profit
     */
    suspend fun getGrossProfit(startTime: Long, endTime: Long): Long {
        val revenue = getTotalRevenue(startTime, endTime)
        val cogs = getTotalCogs(startTime, endTime)
        return revenue - cogs
    }

    /**
     * Mendapatkan ringkasan penjualan per produk dalam rentang waktu.
     * @param startTime Timestamp awal
     * @param endTime Timestamp akhir
     * @return List of (productId, productName, totalQty, totalRevenue, totalCogs, grossProfit)
     */
    suspend fun getSalesSummaryByProduct(startTime: Long, endTime: Long): List<TransactionDao.SalesSummary> {
        return dao.getSalesSummaryByProduct(startTime, endTime)
    }

    /**
     * Mendapatkan ringkasan penjualan per produk sebagai Flow.
     * @param startTime Timestamp awal
     * @param endTime Timestamp akhir
     * @return Flow List SalesSummary
     */
    fun getSalesSummaryByProductFlow(startTime: Long, endTime: Long): Flow<List<TransactionDao.SalesSummary>> {
        return dao.getSalesSummaryByProductFlow(startTime, endTime)
    }

    /**
     * Mendapatkan transaksi terakhir (untuk nomor urut/referensi).
     * @return Transaction terakhir
     */
    suspend fun findLatest(): Transaction? {
        return dao.findLatest()
    }

    /**
     * Menghitung jumlah transaksi hari ini.
     * @return Jumlah transaksi
     */
    suspend fun countToday(): Long {
        return dao.countToday()
    }
}