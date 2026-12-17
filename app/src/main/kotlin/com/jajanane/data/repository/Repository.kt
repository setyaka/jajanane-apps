package com.jajanane.data.repository

import androidx.lifecycle.LiveData
import kotlinx.coroutines.flow.Flow

/**
 * Base Repository Interface.
 * Mendefinisikan kontrak standar untuk semua repository.
 * 
 * @param T Tipe entity
 * @param ID Tipe primary key (biasanya Long)
 */
interface Repository<T, ID> {

    /**
     * Menyimpan atau memperbarui entity.
     * @param entity Entity yang akan disimpan
     * @return ID entity yang disimpan
     */
    suspend fun save(entity: T): ID

    /**
     * Menyimpan banyak entity dalam satu transaksi.
     * @param entities List entity yang akan disimpan
     * @return List ID entity yang disimpan
     */
    suspend fun saveAll(entities: List<T>): List<ID>

    /**
     * Mencari entity berdasarkan ID.
     * @param id Primary key
     * @return Entity jika ditemukan, null jika tidak
     */
    suspend fun findById(id: ID): T?

    /**
     * Mencari entity berdasarkan ID sebagai Flow (reactive).
     * @param id Primary key
     * @return Flow yang mengeluarkan entity saat berubah
     */
    fun findByIdFlow(id: ID): Flow<T?>

    /**
     * Mengambil semua entity.
     * @return List semua entity
     */
    suspend fun findAll(): List<T>

    /**
     * Mengambil semua entity sebagai Flow (reactive).
     * @return Flow yang mengeluarkan list entity saat berubah
     */
    fun findAllFlow(): Flow<List<T>>

    /**
     * Menghapus entity berdasarkan ID.
     * @param id Primary key
     * @return true jika berhasil dihapus
     */
    suspend fun deleteById(id: ID): Boolean

    /**
     * Menghapus entity.
     * @param entity Entity yang akan dihapus
     */
    suspend fun delete(entity: T)

    /**
     * Menghapus semua entity.
     */
    suspend fun deleteAll()

    /**
     * Mengecek apakah entity dengan ID tertentu ada.
     * @param id Primary key
     * @return true jika ada
     */
    suspend fun existsById(id: ID): Boolean

    /**
     * Menghitung total entity.
     * @return Jumlah total entity
     */
    suspend fun count(): Long
}