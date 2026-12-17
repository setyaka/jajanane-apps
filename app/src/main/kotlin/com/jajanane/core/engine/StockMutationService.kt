package com.jajanane.core.engine

import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.jajanane.data.database.AppDatabase
import com.jajanane.data.entity.RawMaterial
import com.jajanane.data.entity.WipItem
import com.jajanane.data.entity.WipBatch
import com.jajanane.data.entity.Product
import com.jajanane.data.entity.Transaction
import com.jajanane.data.repository.RawMaterialRepository
import com.jajanane.data.repository.WipItemRepository
import com.jajanane.data.repository.WipBatchRepository
import com.jajanane.data.repository.ProductRepository
import com.jajanane.data.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow

/**
 * Stock Mutation Service.
 * Menyediakan operasi mutasi stok yang atomic (transaksional) untuk:
 * - Pembelian bahan baku (stock in)
 * - Produksi WIP (bahan baku out, WIP in)
 * - Produksi produk jadi (WIP out, produk in)
 * - Penjualan (produk out, transaksi in)
 * - Retur/penyesuaian stok
 * 
 * Semua operasi menggunakan database transaction untuk memastikan konsistensi.
 * 
 * @see [system-architecture.md](../docs/architecture/system-architecture.md) section 6.2
 */
class StockMutationService(
    private val database: AppDatabase,
    private val rawMaterialRepository: RawMaterialRepository,
    private val wipItemRepository: WipItemRepository,
    private val wipBatchRepository: WipBatchRepository,
    private val productRepository: ProductRepository,
    private val transactionRepository: TransactionRepository,
    private val wipBatchCostingEngine: WipBatchCostingEngine,
    private val bomRecipeEngine: BomRecipeEngine
) {

    /**
     * Jenis mutasi stok untuk audit trail.
     */
    enum class MutationType(
        val code: String,
        val description: String
    ) {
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
     * Request untuk mutasi stok bahan baku.
     */
    data class RawMaterialMutationRequest(
        val rawMaterialId: Long,
        val quantityChange: Double,  // Positif = in, Negatif = out
        val type: MutationType,
        val referenceId: Long? = null,      // ID transaksi/pembelian terkait
        val referenceType: String? = null,  // "purchase", "adjustment", "production", etc.
        val notes: String? = null,
        val unitCost: Long? = null          // Harga unit (untuk update last_unit_cost saat purchase)
    )

    /**
     * Request untuk mutasi stok WIP.
     */
    data class WipMutationRequest(
        val wipId: Long,
        val quantityChange: Double,  // Positif = in (produksi), Negatif = out (konsumsi)
        val type: MutationType,
        val referenceId: Long? = null,
        val referenceType: String? = null,
        val notes: String? = null,
        // Untuk produksi WIP baru:
        val productionQty: Double? = null,
        val productionCost: Long? = null
    )

    /**
     * Request untuk mutasi stok produk.
     */
    data class ProductMutationRequest(
        val productId: Long,
        val quantityChange: Int,  // Positif = in, Negatif = out
        val type: MutationType,
        val referenceId: Long? = null,
        val referenceType: String? = null,
        val notes: String? = null,
        // Untuk penjualan:
        val unitPrice: Long? = null,
        val unitCogs: Long? = null,
        val source: String? = null,        // "manual" | "chat_parser"
        val shiftId: Long? = null,
        val createdBy: Long? = null
    )

    /**
     * Hasil operasi mutasi stok.
     */
    sealed class MutationResult {
        data class Success(
            val mutationType: MutationType,
            val entityId: Long,
            val previousQty: Double,
            val newQty: Double,
            val quantityChange: Double
        ) : MutationResult()

        data class Failure(
            val mutationType: MutationType,
            val entityId: Long,
            val errorMessage: String
        ) : MutationResult()
    }

    // ============================================================
    // RAW MATERIAL MUTATIONS
    // ============================================================

    /**
     * Mencatat pembelian bahan baku (stock in + update last_unit_cost).
     * Atomic: update stock + update last_unit_cost dalam satu transaksi.
     */
    @Transaction
    suspend fun recordRawMaterialPurchase(
        rawMaterialId: Long,
        qtyPurchased: Double,
        unitCost: Long,
        purchaseId: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            val rawMaterial = rawMaterialRepository.findById(rawMaterialId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.RAW_MATERIAL_PURCHASE,
                    rawMaterialId,
                    "Raw material not found"
                )

            val previousQty = rawMaterial.stockQty
            val newQty = previousQty + qtyPurchased

            // Update stock
            val stockUpdated = rawMaterialRepository.updateStock(rawMaterialId, qtyPurchased)
            if (stockUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.RAW_MATERIAL_PURCHASE,
                    rawMaterialId,
                    "Failed to update stock"
                )
            }

            // Update last_unit_cost (moving average atau last purchase cost)
            val costUpdated = rawMaterialRepository.updateLastUnitCost(rawMaterialId, unitCost)
            if (costUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.RAW_MATERIAL_PURCHASE,
                    rawMaterialId,
                    "Failed to update unit cost"
                )
            }

            MutationResult.Success(
                mutationType = MutationType.RAW_MATERIAL_PURCHASE,
                entityId = rawMaterialId,
                previousQty = previousQty,
                newQty = newQty,
                quantityChange = qtyPurchased
            )
        }
    }

    /**
     * Penyesuaian stok bahan baku (stock opname, koreksi, rusak, dll).
     */
    @Transaction
    suspend fun adjustRawMaterialStock(
        rawMaterialId: Long,
        quantityChange: Double,
        adjustmentId: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            val rawMaterial = rawMaterialRepository.findById(rawMaterialId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.RAW_MATERIAL_ADJUSTMENT,
                    rawMaterialId,
                    "Raw material not found"
                )

            val previousQty = rawMaterial.stockQty
            val newQty = previousQty + quantityChange

            if (newQty < 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.RAW_MATERIAL_ADJUSTMENT,
                    rawMaterialId,
                    "Insufficient stock: current ${rawMaterial.stockQty}, change $quantityChange"
                )
            }

            val stockUpdated = rawMaterialRepository.updateStock(rawMaterialId, quantityChange)
            if (stockUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.RAW_MATERIAL_ADJUSTMENT,
                    rawMaterialId,
                    "Failed to update stock"
                )
            }

            MutationResult.Success(
                mutationType = MutationType.RAW_MATERIAL_ADJUSTMENT,
                entityId = rawMaterialId,
                previousQty = previousQty,
                newQty = newQty,
                quantityChange = quantityChange
            )
        }
    }

    // ============================================================
    // WIP MUTATIONS
    // ============================================================

    /**
     * Produksi WIP baru (bahan baku out, WIP in, create batch).
     * Atomic: kurangi bahan baku + tambah WIP + buat batch + update cost.
     */
    @Transaction
    suspend fun produceWip(
        wipId: Long,
        qtyToProduce: Double,
        productionRefId: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            // Validasi WIP item exists
            val wipItem = wipItemRepository.findById(wipId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.WIP_PRODUCTION,
                    wipId,
                    "WIP item not found"
                )

            // Hitung biaya produksi (ini akan validasi stok bahan baku)
            val costResult = wipBatchCostingEngine.calculateProductionCost(wipId, qtyToProduce)

            // Kurangi stok bahan baku
            for (consumption in costResult.rawMaterialConsumption) {
                val stockUpdated = rawMaterialRepository.updateStock(
                    consumption.rawMaterialId,
                    -consumption.totalQtyConsumed
                )
                if (stockUpdated == 0) {
                    return@runInTransaction MutationResult.Failure(
                        MutationType.WIP_PRODUCTION,
                        wipId,
                        "Failed to consume raw material ${consumption.rawMaterialId}"
                    )
                }
            }

            // Buat batch baru
            val newBatch = WipBatch(
                wipId = wipId,
                qtyProduced = qtyToProduce,
                qtyRemaining = qtyToProduce,
                totalCost = costResult.totalCost,
                unitCost = costResult.unitCost,
                createdAt = System.currentTimeMillis()
            )

            val batchId = wipBatchRepository.save(newBatch)
            if (batchId <= 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.WIP_PRODUCTION,
                    wipId,
                    "Failed to create WIP batch"
                )
            }

            // Tambah stok WIP item
            val wipStockUpdated = wipItemRepository.updateStock(wipId, qtyToProduce)
            if (wipStockUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.WIP_PRODUCTION,
                    wipId,
                    "Failed to update WIP stock"
                )
            }

            val wipItemAfter = wipItemRepository.findById(wipId)!!
            MutationResult.Success(
                mutationType = MutationType.WIP_PRODUCTION,
                entityId = wipId,
                previousQty = wipItem.stockQty,
                newQty = wipItemAfter.stockQty,
                quantityChange = qtyToProduce
            )
        }
    }

    /**
     * Konsumsi WIP untuk produksi produk jadi (FIFO).
     * Atomic: kurangi batch WIP + kurangi stok WIP item.
     */
    @Transaction
    suspend fun consumeWipForProduction(
        wipId: Long,
        qtyNeeded: Double,
        productionRefId: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            val wipItem = wipItemRepository.findById(wipId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.WIP_CONSUMPTION,
                    wipId,
                    "WIP item not found"
                )

            val previousQty = wipItem.stockQty
            val newQty = previousQty - qtyNeeded

            if (newQty < 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.WIP_CONSUMPTION,
                    wipId,
                    "Insufficient WIP stock: available $previousQty, needed $qtyNeeded"
                )
            }

            // Konsumsi batch FIFO
            val consumptions = wipBatchCostingEngine.consumeWipForProduction(wipId, qtyNeeded)

            MutationResult.Success(
                mutationType = MutationType.WIP_CONSUMPTION,
                entityId = wipId,
                previousQty = previousQty,
                newQty = newQty,
                quantityChange = -qtyNeeded
            )
        }
    }

    /**
     * Penyesuaian stok WIP (stock opname, rusak, dll).
     */
    @Transaction
    suspend fun adjustWipStock(
        wipId: Long,
        quantityChange: Double,
        adjustmentId: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            val wipItem = wipItemRepository.findById(wipId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.WIP_ADJUSTMENT,
                    wipId,
                    "WIP item not found"
                )

            val previousQty = wipItem.stockQty
            val newQty = previousQty + quantityChange

            if (newQty < 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.WIP_ADJUSTMENT,
                    wipId,
                    "Insufficient stock: current ${wipItem.stockQty}, change $quantityChange"
                )
            }

            val stockUpdated = wipItemRepository.updateStock(wipId, quantityChange)
            if (stockUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.WIP_ADJUSTMENT,
                    wipId,
                    "Failed to update stock"
                )
            }

            MutationResult.Success(
                mutationType = MutationType.WIP_ADJUSTMENT,
                entityId = wipId,
                previousQty = previousQty,
                newQty = newQty,
                quantityChange = quantityChange
            )
        }
    }

    // ============================================================
    // PRODUCT MUTATIONS
    // ============================================================

    /**
     * Produksi produk jadi (WIP out, produk in).
     * Atomic: konsumsi WIP (FIFO) + tambah stok produk.
     */
    @Transaction
    suspend fun produceProduct(
        productId: Long,
        qtyToProduce: Int,
        productionRefId: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            val product = productRepository.findById(productId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_PRODUCTION,
                    productId,
                    "Product not found"
                )

            // Ambil resep produk
            val recipes = bomRecipeEngine.recipeRepository.findByProductId(productId)
            if (recipes.isEmpty()) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_PRODUCTION,
                    productId,
                    "Product has no recipe defined"
                )
            }

            // Untuk setiap komponen resep, konsumsi WIP/bahan baku
            for (recipe in recipes) {
                if (recipe.wipId != null) {
                    // Konsumsi WIP
                    val wipQtyNeeded = recipe.qtyPerProduct * qtyToProduce
                    val consumeResult = consumeWipForProduction(
                        recipe.wipId!!,
                        wipQtyNeeded,
                        productionRefId,
                        "Produksi produk ${product.name}"
                    )
                    if (consumeResult is MutationResult.Failure) {
                        return@runInTransaction consumeResult
                    }
                } else if (recipe.rawMaterialId != null) {
                    // Konsumsi bahan baku langsung
                    val rmQtyNeeded = recipe.qtyPerProduct * qtyToProduce
                    val rawMaterial = rawMaterialRepository.findById(recipe.rawMaterialId!!)
                        ?: return@runInTransaction MutationResult.Failure(
                            MutationType.PRODUCT_PRODUCTION,
                            productId,
                            "Raw material ${recipe.rawMaterialId} not found"
                        )

                    if (rawMaterial.stockQty < rmQtyNeeded) {
                        return@runInTransaction MutationResult.Failure(
                            MutationType.PRODUCT_PRODUCTION,
                            productId,
                            "Insufficient raw material ${rawMaterial.name}: " +
                            "available ${rawMaterial.stockQty}, needed $rmQtyNeeded"
                        )
                    }

                    val stockUpdated = rawMaterialRepository.updateStock(
                        recipe.rawMaterialId!!,
                        -rmQtyNeeded
                    )
                    if (stockUpdated == 0) {
                        return@runInTransaction MutationResult.Failure(
                            MutationType.PRODUCT_PRODUCTION,
                            productId,
                            "Failed to consume raw material ${recipe.rawMaterialId}"
                        )
                    }
                }
            }

            // Tambah stok produk
            val previousQty = product.stockReady
            val newQty = previousQty + qtyToProduce

            val stockUpdated = productRepository.updateStock(productId, qtyToProduce)
            if (stockUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_PRODUCTION,
                    productId,
                    "Failed to update product stock"
                )
            }

            MutationResult.Success(
                mutationType = MutationType.PRODUCT_PRODUCTION,
                entityId = productId,
                previousQty = previousQty.toDouble(),
                newQty = newQty.toDouble(),
                quantityChange = qtyToProduce.toDouble()
            )
        }
    }

    /**
     * Penjualan produk (produk out, transaksi in dengan COGS otomatis).
     * Atomic: kurangi stok produk + hitung COGS + simpan transaksi.
     */
    @Transaction
    suspend fun recordSale(
        productId: Long,
        qtySold: Int,
        unitPrice: Long,
        source: String = "manual",
        shiftId: Long? = null,
        createdBy: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            val product = productRepository.findById(productId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_SALE,
                    productId,
                    "Product not found"
                )

            val previousQty = product.stockReady
            val newQty = previousQty - qtySold

            if (newQty < 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_SALE,
                    productId,
                    "Insufficient product stock: available $previousQty, sold $qtySold"
                )
            }

            // Hitung COGS otomatis via BOM Engine
            val cogsResult = bomRecipeEngine.calculateCogs(
                productId = productId,
                qtySold = qtySold.toDouble(),
                unitPrice = unitPrice
            )

            // Kurangi stok produk
            val stockUpdated = productRepository.updateStock(productId, -qtySold)
            if (stockUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_SALE,
                    productId,
                    "Failed to update product stock"
                )
            }

            // Simpan transaksi
            val transaction = Transaction(
                timestamp = System.currentTimeMillis(),
                productId = productId,
                qty = qtySold.toDouble(),
                unitPrice = unitPrice,
                unitCogs = cogsResult.unitCogs,
                totalPrice = cogsResult.totalRevenue,
                source = source,
                shiftId = shiftId,
                createdBy = createdBy
            )

            val transactionId = transactionRepository.save(transaction)
            if (transactionId <= 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_SALE,
                    productId,
                    "Failed to save transaction"
                )
            }

            MutationResult.Success(
                mutationType = MutationType.PRODUCT_SALE,
                entityId = productId,
                previousQty = previousQty.toDouble(),
                newQty = newQty.toDouble(),
                quantityChange = (-qtySold).toDouble()
            )
        }
    }

    /**
     * Retur produk (produk in, transaksi reversal).
     */
    @Transaction
    suspend fun recordProductReturn(
        productId: Long,
        qtyReturned: Int,
        originalTransactionId: Long,
        returnRefId: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            val product = productRepository.findById(productId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_RETURN,
                    productId,
                    "Product not found"
                )

            val originalTransaction = transactionRepository.findById(originalTransactionId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_RETURN,
                    productId,
                    "Original transaction not found"
                )

            // Tambah stok produk
            val previousQty = product.stockReady
            val newQty = previousQty + qtyReturned

            val stockUpdated = productRepository.updateStock(productId, qtyReturned)
            if (stockUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_RETURN,
                    productId,
                    "Failed to update product stock"
                )
            }

            // Catat transaksi retur (negative qty atau type return)
            // Untuk simplicity, kita catat sebagai transaksi terpisah dengan source "return"
            val returnTransaction = Transaction(
                timestamp = System.currentTimeMillis(),
                productId = productId,
                qty = (-qtyReturned).toDouble(),
                unitPrice = originalTransaction.unitPrice,
                unitCogs = originalTransaction.unitCogs,
                totalPrice = -(originalTransaction.unitPrice * qtyReturned.toLong()),
                source = "return",
                shiftId = originalTransaction.shiftId,
                createdBy = originalTransaction.createdBy
            )

            val transactionId = transactionRepository.save(returnTransaction)
            if (transactionId <= 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_RETURN,
                    productId,
                    "Failed to save return transaction"
                )
            }

            MutationResult.Success(
                mutationType = MutationType.PRODUCT_RETURN,
                entityId = productId,
                previousQty = previousQty.toDouble(),
                newQty = newQty.toDouble(),
                quantityChange = qtyReturned.toDouble()
            )
        }
    }

    /**
     * Penyesuaian stok produk (stock opname, rusak, dll).
     */
    @Transaction
    suspend fun adjustProductStock(
        productId: Long,
        quantityChange: Int,
        adjustmentId: Long? = null,
        notes: String? = null
    ): MutationResult {
        return database.runInTransaction {
            val product = productRepository.findById(productId)
                ?: return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_ADJUSTMENT,
                    productId,
                    "Product not found"
                )

            val previousQty = product.stockReady
            val newQty = previousQty + quantityChange

            if (newQty < 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_ADJUSTMENT,
                    productId,
                    "Insufficient stock: current $previousQty, change $quantityChange"
                )
            }

            val stockUpdated = productRepository.updateStock(productId, quantityChange)
            if (stockUpdated == 0) {
                return@runInTransaction MutationResult.Failure(
                    MutationType.PRODUCT_ADJUSTMENT,
                    productId,
                    "Failed to update stock"
                )
            }

            MutationResult.Success(
                mutationType = MutationType.PRODUCT_ADJUSTMENT,
                entityId = productId,
                previousQty = previousQty.toDouble(),
                newQty = newQty.toDouble(),
                quantityChange = quantityChange.toDouble()
            )
        }
    }

    // ============================================================
    // COMPOUND OPERATIONS (Multi-entity)
    // ============================================================

    /**
     * Produksi lengkap: beli bahan baku -> produksi WIP -> produksi produk.
     * Berguna untuk "make to order" flow.
     */
    @Transaction
    suspend fun fullProductionFlow(
        productId: Long,
        qtyToProduce: Int
    ): List<MutationResult> {
        val results = mutableListOf<MutationResult>()

        // 1. Produksi produk (akan otomatis konsumsi WIP/bahan baku)
        val produceResult = produceProduct(productId, qtyToProduce)
        results.add(produceResult)

        if (produceResult is MutationResult.Failure) {
            return results
        }

        return results
    }

    /**
     * Stock opname massal untuk semua entity.
     * Mengembalikan daftar perbedaan stok sistem vs fisik.
     */
    data class StockOpnameItem(
        val entityType: String,  // "raw_material", "wip", "product"
        val entityId: Long,
        val entityName: String,
        val systemQty: Double,
        val physicalQty: Double,
        val difference: Double
    )

    suspend fun performStockOpname(
        rawMaterialCounts: Map<Long, Double> = emptyMap(),
        wipCounts: Map<Long, Double> = emptyMap(),
        productCounts: Map<Long, Int> = emptyMap()
    ): List<StockOpnameItem> {
        val opnameItems = mutableListOf<StockOpnameItem>()

        // Raw materials
        for ((id, physicalQty) in rawMaterialCounts) {
            val rm = rawMaterialRepository.findById(id)
            if (rm != null) {
                val diff = physicalQty - rm.stockQty
                if (diff != 0.0) {
                    opnameItems.add(StockOpnameItem(
                        entityType = "raw_material",
                        entityId = id,
                        entityName = rm.name,
                        systemQty = rm.stockQty,
                        physicalQty = physicalQty,
                        difference = diff
                    ))
                }
            }
        }

        // WIP items
        for ((id, physicalQty) in wipCounts) {
            val wip = wipItemRepository.findById(id)
            if (wip != null) {
                val diff = physicalQty - wip.stockQty
                if (diff != 0.0) {
                    opnameItems.add(StockOpnameItem(
                        entityType = "wip",
                        entityId = id,
                        entityName = wip.name,
                        systemQty = wip.stockQty,
                        physicalQty = physicalQty,
                        difference = diff
                    ))
                }
            }
        }

        // Products
        for ((id, physicalQty) in productCounts) {
            val product = productRepository.findById(id)
            if (product != null) {
                val diff = physicalQty.toDouble() - product.stockReady
                if (diff != 0.0) {
                    opnameItems.add(StockOpnameItem(
                        entityType = "product",
                        entityId = id,
                        entityName = product.name,
                        systemQty = product.stockReady.toDouble(),
                        physicalQty = physicalQty.toDouble(),
                        difference = diff
                    ))
                }
            }
        }

        return opnameItems
    }

    /**
     * Apply stock opname corrections (auto-generate adjustments).
     */
    @Transaction
    suspend fun applyStockOpnameCorrections(
        corrections: List<StockOpnameItem>
    ): List<MutationResult> {
        val results = mutableListOf<MutationResult>()

        for (item in corrections) {
            val result = when (item.entityType) {
                "raw_material" -> adjustRawMaterialStock(
                    item.entityId,
                    item.difference,
                    notes = "Stock opname correction"
                )
                "wip" -> adjustWipStock(
                    item.entityId,
                    item.difference,
                    notes = "Stock opname correction"
                )
                "product" -> adjustProductStock(
                    item.entityId,
                    item.difference.toInt(),
                    notes = "Stock opname correction"
                )
                else -> MutationResult.Failure(
                    MutationType.STOCK_OPNAME,
                    item.entityId,
                    "Unknown entity type: ${item.entityType}"
                )
            }
            results.add(result)
        }

        return results
    }

    // ============================================================
    // QUERY HELPERS
    // ============================================================

    /**
     * Mendapatkan ringkasan stok semua kategori.
     */
    suspend fun getStockSummary(): StockSummary {
        val rawMaterials = rawMaterialRepository.findAll()
        val wipItems = wipItemRepository.findAll()
        val products = productRepository.findAll()

        val lowStockRawMaterials = rawMaterials.filter { it.stockQty < 10 } // threshold default
        val lowStockWip = wipItems.filter { it.stockQty < 5 }
        val lowStockProducts = products.filter { it.stockReady < 5 }

        return StockSummary(
            totalRawMaterials = rawMaterials.size,
            totalWipItems = wipItems.size,
            totalProducts = products.size,
            lowStockRawMaterials = lowStockRawMaterials.size,
            lowStockWip = lowStockWip.size,
            lowStockProducts = lowStockProducts.size,
            totalRawMaterialValue = rawMaterials.sumOf { it.stockQty * it.lastUnitCost },
            totalWipValue = wipItems.sumOf { it.stockQty * wipBatchCostingEngine.getCurrentUnitCost(it.id) },
            totalProductValue = products.sumOf { it.stockReady * it.sellingPrice }
        )
    }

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
}