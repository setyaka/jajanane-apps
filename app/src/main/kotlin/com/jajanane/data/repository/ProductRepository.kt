package com.jajanane.data.repository

import com.jajanane.data.dao.ProductDao
import com.jajanane.data.entity.Product
import kotlinx.coroutines.flow.Flow

/**
 * Repository untuk Product (Produk Jadi).
 * Mengelola operasi CRUD dan query khusus produk.
 * 
 * @see ProductDao
 * @see Product
 */
class ProductRepository(private val dao: ProductDao) : Repository<Product, Long> {

    override suspend fun save(entity: Product): Long {
        return dao.insert(entity)
    }

    override suspend fun saveAll(entities: List<Product>): List<Long> {
        return dao.insertAll(entities)
    }

    override suspend fun findById(id: Long): Product? {
        return dao.findById(id)
    }

    override fun findByIdFlow(id: Long): Flow<Product?> {
        return dao.findByIdFlow(id)
    }

    override suspend fun findAll(): List<Product> {
        return dao.findAll()
    }

    override fun findAllFlow(): Flow<List<Product>> {
        return dao.findAllFlow()
    }

    override suspend fun deleteById(id: Long): Boolean {
        return dao.deleteById(id) > 0
    }

    override suspend fun delete(entity: Product) {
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
     * Mencari produk berdasarkan nama (case-insensitive).
     * @param name Nama produk
     * @return Product jika ditemukan
     */
    suspend fun findByName(name: String): Product? {
        return dao.findByName(name)
    }

    /**
     * Mencari produk berdasarkan nama sebagai Flow.
     * @param name Nama produk
     * @return Flow Product
     */
    fun findByNameFlow(name: String): Flow<Product?> {
        return dao.findByNameFlow(name)
    }

    /**
     * Mencari produk yang stoknya di bawah threshold.
     * @param threshold Batas minimum stok
     * @return List Product dengan stok rendah
     */
    suspend fun findLowStock(threshold: Int): List<Product> {
        return dao.findLowStock(threshold)
    }

    /**
     * Mencari produk dengan stok rendah sebagai Flow.
     * @param threshold Batas minimum stok
     * @return Flow List Product
     */
    fun findLowStockFlow(threshold: Int): Flow<List<Product>> {
        return dao.findLowStockFlow(threshold)
    }

    /**
     * Memperbarui stok produk (penambahan/pengurangan).
     * @param id ID produk
     * @param quantityChange Perubahan kuantitas
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun updateStock(id: Long, quantityChange: Int): Int {
        return dao.updateStock(id, quantityChange)
    }

    /**
     * Memperbarui selling_price produk.
     * @param id ID produk
     * @param newPrice Harga jual baru
     * @return Jumlah baris yang terpengaruh
     */
    suspend fun updateSellingPrice(id: Long, newPrice: Long): Int {
        return dao.updateSellingPrice(id, newPrice)
    }

    /**
     * Search produk berdasarkan query nama.
     * @param query Query pencarian
     * @return List Product yang cocok
     */
    suspend fun searchByName(query: String): List<Product> {
        return dao.searchByName(query)
    }

    /**
     * Search produk berdasarkan query nama sebagai Flow.
     * @param query Query pencarian
     * @return Flow List Product
     */
    fun searchByNameFlow(query: String): Flow<List<Product>> {
        return dao.searchByNameFlow(query)
    }

    /**
     * Mendapatkan produk beserta resepnya (untuk kalkulasi COGM/COGS).
     * @param productId ID produk
     * @return Product dengan detail resep
     */
    suspend fun getWithRecipe(productId: Long): Product? {
        return dao.getWithRecipe(productId)
    }

    /**
     * Mendapatkan produk dengan COGM terhitung (untuk laporan margin).
     * @return List Product dengan COGM
     */
    suspend fun findAllWithCogm(): List<Product> {
        return dao.findAllWithCogm()
    }

    /**
     * Mendapatkan produk dengan COGM sebagai Flow.
     * @return Flow List Product
     */
    fun findAllWithCogmFlow(): Flow<List<Product>> {
        return dao.findAllWithCogmFlow()
    }
}