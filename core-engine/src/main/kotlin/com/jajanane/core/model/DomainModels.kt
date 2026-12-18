package com.jajanane.core.model

/**
 * Pure Kotlin Domain Models untuk Core Engine.
 * Tidak bergantung pada Android/Room - bisa digunakan di unit test JVM murni.
 * 
 * Models ini mirror entity di data layer tapi tanpa annotation Room.
 * 
 * @see [database-schema.md](../docs/database-schema.md)
 * @see [domain-cogm-cogs.md](../docs/agents/domain-cogm-cogs.md)
 */

// ============================================================
// RAW MATERIAL
// ============================================================

/**
 * Bahan baku (Raw Material).
 * @property id Unique identifier
 * @property name Nama bahan baku
 * @property unit Satuan (kg, liter, pcs, dll)
 * @property stockQty Stok saat ini
 * @property lastUnitCost Harga beli terakhir per unit (untuk moving average)
 */
data class RawMaterial(
    val id: Long = 0,
    val name: String,
    val unit: String,
    val stockQty: Double = 0.0,
    val lastUnitCost: Long = 0L
) {
    companion object {
        fun create(name: String, unit: String, initialStock: Double = 0.0, initialCost: Long = 0L): RawMaterial {
            return RawMaterial(name = name, unit = unit, stockQty = initialStock, lastUnitCost = initialCost)
        }
    }
}

// ============================================================
// WIP ITEM
// ============================================================

/**
 * Work-in-Progress Item (semi-finished goods).
 * @property id Unique identifier
 * @property name Nama WIP
 * @property unit Satuan
 * @property stockQty Stok WIP yang siap pakai
 */
data class WipItem(
    val id: Long = 0,
    val name: String,
    val unit: String,
    val stockQty: Double = 0.0
) {
    companion object {
        fun create(name: String, unit: String): WipItem {
            return WipItem(name = name, unit = unit)
        }
    }
}

// ============================================================
// WIP BATCH
// ============================================================

/**
 * Batch produksi WIP (untuk FIFO costing).
 * Setiap produksi WIP membuat batch baru dengan cost sendiri.
 * @property id Unique identifier
 * @property wipId ID WIP item
 * @property qtyProduced Kuantitas yang diproduksi batch ini
 * @property qtyRemaining Sisa stok batch ini (berkurang saat dikonsumsi)
 * @property totalCost Total biaya produksi batch ini
 * @property unitCost Biaya per unit (totalCost / qtyProduced)
 * @property createdAt Timestamp pembuatan batch
 */
data class WipBatch(
    val id: Long = 0,
    val wipId: Long,
    val qtyProduced: Double,
    val qtyRemaining: Double,
    val totalCost: Long,
    val unitCost: Long,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isFullyConsumed: Boolean
        get() = qtyRemaining <= 0.0

    val isPartiallyConsumed: Boolean
        get() = qtyRemaining < qtyProduced && qtyRemaining > 0.0
}

// ============================================================
// WIP RECIPE
// ============================================================

/**
 * Resep WIP: komposisi bahan baku per unit WIP.
 * @property id Unique identifier
 * @property wipId ID WIP item
 * @property rawMaterialId ID bahan baku
 * @property qtyPerWipUnit Kuantitas bahan baku per 1 unit WIP
 */
data class WipRecipe(
    val id: Long = 0,
    val wipId: Long,
    val rawMaterialId: Long,
    val qtyPerWipUnit: Double
)

// ============================================================
// PRODUCT
// ============================================================

/**
 * Produk jadi (Finished Goods).
 * @property id Unique identifier
 * @property name Nama produk
 * @property sellingPrice Harga jual per unit
 * @property stockReady Stok produk siap jual
 */
data class Product(
    val id: Long = 0,
    val name: String,
    val sellingPrice: Long,
    val stockReady: Int = 0
) {
    companion object {
        fun create(name: String, sellingPrice: Long): Product {
            return Product(name = name, sellingPrice = sellingPrice)
        }
    }
}

// ============================================================
// RECIPE (Product Recipe)
// ============================================================

/**
 * Resep Produk: komposisi WIP dan/atau bahan baku per unit produk.
 * Satu resep bisa berisi WIP ATAU bahan baku (bukan keduanya).
 * @property id Unique identifier
 * @property productId ID produk
 * @property wipId ID WIP (nullable - jika komponen adalah WIP)
 * @property rawMaterialId ID bahan baku (nullable - jika komponen langsung bahan baku)
 * @property qtyPerProduct Kuantitas per 1 unit produk
 */
data class Recipe(
    val id: Long = 0,
    val productId: Long,
    val wipId: Long? = null,
    val rawMaterialId: Long? = null,
    val qtyPerProduct: Double
) {
    val isWipComponent: Boolean
        get() = wipId != null

    val isRawMaterialComponent: Boolean
        get() = rawMaterialId != null

    companion object {
        fun wipComponent(productId: Long, wipId: Long, qtyPerProduct: Double): Recipe {
            return Recipe(productId = productId, wipId = wipId, qtyPerProduct = qtyPerProduct)
        }

        fun rawMaterialComponent(productId: Long, rawMaterialId: Long, qtyPerProduct: Double): Recipe {
            return Recipe(productId = productId, rawMaterialId = rawMaterialId, qtyPerProduct = qtyPerProduct)
        }
    }
}

// ============================================================
// TRANSACTION
// ============================================================

/**
 * Transaksi penjualan.
 * @property id Unique identifier
 * @property timestamp Waktu transaksi (epoch millis)
 * @property productId ID produk
 * @property qty Kuantitas terjual
 * @property unitPrice Harga jual per unit saat transaksi
 * @property unitCogs COGS per unit (dihitung otomatis via BOM)
 * @property totalPrice Total harga (qty * unitPrice)
 * @property source Sumber transaksi: "manual" | "chat_parser"
 * @property shiftId ID shift (versi Full)
 * @property createdBy ID user yang buat (versi Full)
 */
data class Transaction(
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val productId: Long,
    val qty: Double,
    val unitPrice: Long,
    val unitCogs: Long,
    val totalPrice: Long,
    val source: String = "manual",
    val shiftId: Long? = null,
    val createdBy: Long? = null
) {
    init {
        require(source == "manual" || source == "chat_parser") {
            "Source must be 'manual' or 'chat_parser'"
        }
        require(totalPrice == (unitPrice * qty).toLong()) {
            "Total price must equal unitPrice * qty"
        }
    }

    val grossProfit: Long
        get() = totalPrice - (unitCogs * qty).toLong()

    val grossMarginPercent: Double
        get() = if (totalPrice > 0) (grossProfit.toDouble() / totalPrice * 100) else 0.0
}

// ============================================================
// DOMAIN SERVICE INTERFACES (for testing)
// ============================================================

/**
 * Interface untuk repository domain model (pure Kotlin, no Room).
 * Implementasi di test akan menggunakan in-memory storage.
 */
interface DomainRepository<T, ID> {
    suspend fun save(entity: T): ID
    suspend fun saveAll(entities: List<T>): List<ID>
    suspend fun findById(id: ID): T?
    suspend fun findAll(): List<T>
    suspend fun deleteById(id: ID): Boolean
    suspend fun delete(entity: T)
    suspend fun deleteAll()
    suspend fun existsById(id: ID): Boolean
    suspend fun count(): Long
    suspend fun update(entity: T)

    /**
     * Query methods for common lookup patterns.
     * Default implementations return empty list; override in concrete implementations.
     */
    suspend fun findByWipId(wipId: Long): List<T> = emptyList()
    suspend fun findByProductId(productId: Long): List<T> = emptyList()
    suspend fun findByRawMaterialId(rawMaterialId: Long): List<T> = emptyList()
}

// ============================================================
// COGM/COGS RESULT MODELS
// ============================================================

/**
 * Hasil kalkulasi COGM untuk satu produk.
 */
data class CogmResult(
    val productId: Long,
    val productName: String,
    val totalCogm: Long,
    val wipCostBreakdown: List<WipCostItem>,
    val rawMaterialCostBreakdown: List<RawMaterialCostItem>,
    val calculatedAt: Long = System.currentTimeMillis()
)

/**
 * Item biaya WIP dalam COGM.
 */
data class WipCostItem(
    val wipId: Long,
    val wipName: String,
    val qtyPerProduct: Double,
    val unitCost: Long,
    val totalCost: Long
)

/**
 * Item biaya bahan baku dalam COGM.
 */
data class RawMaterialCostItem(
    val rawMaterialId: Long,
    val rawMaterialName: String,
    val unit: String,
    val totalQtyPerProduct: Double,
    val unitCost: Long,
    val totalCost: Long,
    val sourceWipId: Long? = null,
    val sourceWipName: String? = null
)

/**
 * Hasil kalkulasi COGS untuk transaksi.
 */
data class CogsResult(
    val transactionId: Long?,
    val productId: Long,
    val productName: String,
    val qtySold: Double,
    val unitCogs: Long,
    val totalCogs: Long,
    val unitPrice: Long,
    val totalRevenue: Long,
    val grossProfit: Long,
    val grossMarginPercent: Double,
    val cogmBreakdown: CogmResult
)

/**
 * Target margin untuk kalkulasi harga jual otomatis.
 */
data class MarginTarget(
    val targetMarginPercent: Double = 30.0,
    val minMarginPercent: Double = 10.0,
    val maxMarginPercent: Double = 100.0
)

/**
 * Hasil kalkulasi biaya produksi WIP.
 */
data class WipProductionCostResult(
    val totalCost: Long,
    val unitCost: Long,
    val rawMaterialConsumption: List<RawMaterialConsumption>,
    val batchesConsumed: List<BatchConsumption>
)

/**
 * Detail konsumsi bahan baku untuk produksi WIP.
 */
data class RawMaterialConsumption(
    val rawMaterialId: Long,
    val rawMaterialName: String,
    val qtyPerWipUnit: Double,
    val totalQtyConsumed: Double,
    val unitCost: Long,
    val totalCost: Long
)

/**
 * Detail konsumsi batch (FIFO).
 */
data class BatchConsumption(
    val batchId: Long,
    val qtyConsumed: Double,
    val unitCost: Long,
    val totalCost: Long
)

/**
 * Detail stok WIP dengan breakdown batch.
 */
data class WipStockDetail(
    val wipItem: WipItem,
    val totalStock: Double,
    val availableStock: Double,
    val totalBatchCount: Int,
    val availableBatchCount: Int,
    val weightedAverageCost: Long,
    val batches: List<WipBatch>
)

/**
 * Metode costing WIP.
 */
enum class CostingMethod {
    FIFO,
    WEIGHTED_AVERAGE
}

/**
 * Jenis mutasi stok.
 */
enum class MutationType(val code: String, val description: String) {
    RAW_MATERIAL_PURCHASE("RM_IN", "Pembelian Bahan Baku"),
    RAW_MATERIAL_ADJUSTMENT("RM_ADJ", "Penyesuaian Bahan Baku"),
    WIP_PRODUCTION("WIP_PROD", "Produksi WIP"),
    WIP_CONSUMPTION("WIP_CONS", "Konsumsi WIP untuk Produksi"),
    WIP_ADJUSTMENT("WIP_ADJ", "Penyesuaian WIP"),
    PRODUCT_PRODUCTION("PRD_PROD", "Produksi Produk Jadi"),
    PRODUCT_SALE("PRD_SALE", "Penjualan Produk"),
    PRODUCT_RETURN("PRD_RET", "Retur Produk"),
    PRODUCT_ADJUSTMENT("PRD_ADJ", "Penyesuaian Produk"),
    STOCK_OPNAME("OPNAME", "Stock Opname/Koreksi")
}

/**
 * Ringkasan stok untuk dashboard.
 */
data class StockSummary(
    val totalRawMaterials: Int,
    val totalWipItems: Int,
    val totalProducts: Int,
    val lowStockRawMaterials: Int,
    val lowStockWip: Int,
    val lowStockProducts: Int,
    val totalRawMaterialValue: Long,
    val totalWipValue: Long,
    val totalProductValue: Long
)