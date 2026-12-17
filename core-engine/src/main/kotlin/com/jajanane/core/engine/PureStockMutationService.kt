package com.jajanane.core.engine

import com.jajanane.core.model.*

/**
 * Pure Kotlin implementation of Stock Mutation Service.
 * Menyediakan operasi mutasi stok yang atomic untuk testing.
 * 
 * @see StockMutationService (Android version)
 */
class PureStockMutationService(
    private val rawMaterialRepository: DomainRepository<RawMaterial, Long>,
    private val wipItemRepository: DomainRepository<WipItem, Long>,
    private val wipBatchRepository: DomainRepository<WipBatch, Long>,
    private val productRepository: DomainRepository<Product, Long>,
    private val transactionRepository: DomainRepository<Transaction, Long>,
    private val wipBatchCostingEngine: PureWipBatchCostingEngine,
    private val bomRecipeEngine: PureBomRecipeEngine
) {

    // ============================================================
    // RAW MATERIAL MUTATIONS
    // ============================================================

    /**
     * Mencatat pembelian bahan baku (stock in + update last_unit_cost).
     */
    suspend fun recordRawMaterialPurchase(
        rawMaterialId: Long,
        qtyPurchased: Double,
        unitCost: Long,
        purchaseId: Long? = null,
        notes: String? = null
    ): MutationResult {
        val rawMaterial = rawMaterialRepository.findById(rawMaterialId)
            ?: return MutationResult.Failure(
                MutationType.RAW_MATERIAL_PURCHASE,
                rawMaterialId,
                "Raw material not found"
            )

        val previousQty = rawMaterial.stockQty
        val newQty = previousQty + qtyPurchased

        // Update stock + last_unit_cost
        val updated = rawMaterial.copy(
            stockQty = newQty,
            lastUnitCost = unitCost  // Simple: use last purchase cost
        )
        (rawMaterialRepository as InMemoryRepository<RawMaterial, Long>).update(updated)

        return MutationResult.Success(
            mutationType = MutationType.RAW_MATERIAL_PURCHASE,
            entityId = rawMaterialId,
            previousQty = previousQty,
            newQty = newQty,
            quantityChange = qtyPurchased
        )
    }

    /**
     * Penyesuaian stok bahan baku.
     */
    suspend fun adjustRawMaterialStock(
        rawMaterialId: Long,
        quantityChange: Double,
        adjustmentId: Long? = null,
        notes: String? = null
    ): MutationResult {
        val rawMaterial = rawMaterialRepository.findById(rawMaterialId)
            ?: return MutationResult.Failure(
                MutationType.RAW_MATERIAL_ADJUSTMENT,
                rawMaterialId,
                "Raw material not found"
            )

        val previousQty = rawMaterial.stockQty
        val newQty = previousQty + quantityChange

        if (newQty < 0) {
            return MutationResult.Failure(
                MutationType.RAW_MATERIAL_ADJUSTMENT,
                rawMaterialId,
                "Insufficient stock: current $previousQty, change $quantityChange"
            )
        }

        (rawMaterialRepository as InMemoryRepository<RawMaterial, Long>).update(
            rawMaterial.copy(stockQty = newQty)
        )

        return MutationResult.Success(
            mutationType = MutationType.RAW_MATERIAL_ADJUSTMENT,
            entityId = rawMaterialId,
            previousQty = previousQty,
            newQty = newQty,
            quantityChange = quantityChange
        )
    }

    // ============================================================
    // WIP MUTATIONS
    // ============================================================

    /**
     * Produksi WIP baru (bahan baku out, WIP in, create batch).
     */
    suspend fun produceWip(
        wipId: Long,
        qtyToProduce: Double,
        productionRefId: Long? = null,
        notes: String? = null
    ): MutationResult {
        // Validasi WIP item exists
        val wipItem = wipItemRepository.findById(wipId)
            ?: return MutationResult.Failure(
                MutationType.WIP_PRODUCTION,
                wipId,
                "WIP item not found"
            )

        // Hitung biaya produksi (ini akan validasi stok bahan baku)
        val costResult = wipBatchCostingEngine.calculateProductionCost(wipId, qtyToProduce)

        // Kurangi stok bahan baku
        for (consumption in costResult.rawMaterialConsumption) {
            val rawMaterial = rawMaterialRepository.findById(consumption.rawMaterialId)!!
            val newStock = rawMaterial.stockQty - consumption.totalQtyConsumed
            (rawMaterialRepository as InMemoryRepository<RawMaterial, Long>).update(
                rawMaterial.copy(stockQty = newStock)
            )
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
            return MutationResult.Failure(
                MutationType.WIP_PRODUCTION,
                wipId,
                "Failed to create WIP batch"
            )
        }

        // Tambah stok WIP item
        val updatedWip = wipItem.copy(stockQty = wipItem.stockQty + qtyToProduce)
        (wipItemRepository as InMemoryRepository<WipItem, Long>).update(updatedWip)

        return MutationResult.Success(
            mutationType = MutationType.WIP_PRODUCTION,
            entityId = wipId,
            previousQty = wipItem.stockQty,
            newQty = updatedWip.stockQty,
            quantityChange = qtyToProduce
        )
    }

    /**
     * Konsumsi WIP untuk produksi produk jadi (FIFO).
     */
    suspend fun consumeWipForProduction(
        wipId: Long,
        qtyNeeded: Double,
        productionRefId: Long? = null,
        notes: String? = null
    ): MutationResult {
        val wipItem = wipItemRepository.findById(wipId)
            ?: return MutationResult.Failure(
                MutationType.WIP_CONSUMPTION,
                wipId,
                "WIP item not found"
            )

        val previousQty = wipItem.stockQty
        val newQty = previousQty - qtyNeeded

        if (newQty < 0) {
            return MutationResult.Failure(
                MutationType.WIP_CONSUMPTION,
                wipId,
                "Insufficient WIP stock: available $previousQty, needed $qtyNeeded"
            )
        }

        // Konsumsi batch FIFO
        val consumptions = wipBatchCostingEngine.consumeWipForProduction(wipId, qtyNeeded)

        return MutationResult.Success(
            mutationType = MutationType.WIP_CONSUMPTION,
            entityId = wipId,
            previousQty = previousQty,
            newQty = newQty,
            quantityChange = -qtyNeeded
        )
    }

    /**
     * Penyesuaian stok WIP.
     */
    suspend fun adjustWipStock(
        wipId: Long,
        quantityChange: Double,
        adjustmentId: Long? = null,
        notes: String? = null
    ): MutationResult {
        val wipItem = wipItemRepository.findById(wipId)
            ?: return MutationResult.Failure(
                MutationType.WIP_ADJUSTMENT,
                wipId,
                "WIP item not found"
            )

        val previousQty = wipItem.stockQty
        val newQty = previousQty + quantityChange

        if (newQty < 0) {
            return MutationResult.Failure(
                MutationType.WIP_ADJUSTMENT,
                wipId,
                "Insufficient stock: current $previousQty, change $quantityChange"
            )
        }

        (wipItemRepository as InMemoryRepository<WipItem, Long>).update(
            wipItem.copy(stockQty = newQty)
        )

        return MutationResult.Success(
            mutationType = MutationType.WIP_ADJUSTMENT,
            entityId = wipId,
            previousQty = previousQty,
            newQty = newQty,
            quantityChange = quantityChange
        )
    }

    // ============================================================
    // PRODUCT MUTATIONS
    // ============================================================

    /**
     * Produksi produk jadi (WIP out, produk in).
     */
    suspend fun produceProduct(
        productId: Long,
        qtyToProduce: Int,
        productionRefId: Long? = null,
        notes: String? = null
    ): MutationResult {
        val product = productRepository.findById(productId)
            ?: return MutationResult.Failure(
                MutationType.PRODUCT_PRODUCTION,
                productId,
                "Product not found"
            )

        // Ambil resep produk
        val recipes = (bomRecipeEngine.recipeRepository as InMemoryRepository<Recipe, Long>).findByProductId(productId)
        if (recipes.isEmpty()) {
            return MutationResult.Failure(
                MutationType.PRODUCT_PRODUCTION,
                productId,
                "Product has no recipe defined"
            )
        }

        // Untuk setiap komponen resep, konsumsi WIP/bahan baku
        for (recipe in recipes) {
            if (recipe.isWipComponent) {
                val wipQtyNeeded = recipe.qtyPerProduct * qtyToProduce
                val consumeResult = consumeWipForProduction(
                    recipe.wipId!!,
                    wipQtyNeeded,
                    productionRefId,
                    "Produksi produk ${product.name}"
                )
                if (consumeResult is MutationResult.Failure) {
                    return consumeResult
                }
            } else if (recipe.isRawMaterialComponent) {
                val rmQtyNeeded = recipe.qtyPerProduct * qtyToProduce
                val rawMaterial = rawMaterialRepository.findById(recipe.rawMaterialId!!)
                    ?: return MutationResult.Failure(
                        MutationType.PRODUCT_PRODUCTION,
                        productId,
                        "Raw material ${recipe.rawMaterialId} not found"
                    )

                if (rawMaterial.stockQty < rmQtyNeeded) {
                    return MutationResult.Failure(
                        MutationType.PRODUCT_PRODUCTION,
                        productId,
                        "Insufficient raw material ${rawMaterial.name}: " +
                        "available ${rawMaterial.stockQty}, needed $rmQtyNeeded"
                    )
                }

                (rawMaterialRepository as InMemoryRepository<RawMaterial, Long>).update(
                    rawMaterial.copy(stockQty = rawMaterial.stockQty - rmQtyNeeded)
                )
            }
        }

        // Tambah stok produk
        val previousQty = product.stockReady
        val newQty = previousQty + qtyToProduce

        (productRepository as InMemoryRepository<Product, Long>).update(
            product.copy(stockReady = newQty)
        )

        return MutationResult.Success(
            mutationType = MutationType.PRODUCT_PRODUCTION,
            entityId = productId,
            previousQty = previousQty.toDouble(),
            newQty = newQty.toDouble(),
            quantityChange = qtyToProduce.toDouble()
        )
    }

    /**
     * Penjualan produk (produk out, transaksi in dengan COGS otomatis).
     */
    suspend fun recordSale(
        productId: Long,
        qtySold: Int,
        unitPrice: Long,
        source: String = "manual",
        shiftId: Long? = null,
        createdBy: Long? = null,
        notes: String? = null
    ): MutationResult {
        val product = productRepository.findById(productId)
            ?: return MutationResult.Failure(
                MutationType.PRODUCT_SALE,
                productId,
                "Product not found"
            )

        val previousQty = product.stockReady
        val newQty = previousQty - qtySold

        if (newQty < 0) {
            return MutationResult.Failure(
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
        (productRepository as InMemoryRepository<Product, Long>).update(
            product.copy(stockReady = newQty)
        )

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
            return MutationResult.Failure(
                MutationType.PRODUCT_SALE,
                productId,
                "Failed to save transaction"
            )
        )

        return MutationResult.Success(
            mutationType = MutationType.PRODUCT_SALE,
            entityId = productId,
            previousQty = previousQty.toDouble(),
            newQty = newQty.toDouble(),
            quantityChange = (-qtySold).toDouble()
        )
    }

    /**
     * Retur produk.
     */
    suspend fun recordProductReturn(
        productId: Long,
        qtyReturned: Int,
        originalTransactionId: Long,
        returnRefId: Long? = null,
        notes: String? = null
    ): MutationResult {
        val product = productRepository.findById(productId)
            ?: return MutationResult.Failure(
                MutationType.PRODUCT_RETURN,
                productId,
                "Product not found"
            )

        val originalTransaction = transactionRepository.findById(originalTransactionId)
            ?: return MutationResult.Failure(
                MutationType.PRODUCT_RETURN,
                productId,
                "Original transaction not found"
            )

        // Tambah stok produk
        val previousQty = product.stockReady
        val newQty = previousQty + qtyReturned

        (productRepository as InMemoryRepository<Product, Long>).update(
            product.copy(stockReady = newQty)
        )

        // Catat transaksi retur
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
            return MutationResult.Failure(
                MutationType.PRODUCT_RETURN,
                productId,
                "Failed to save return transaction"
            )
        }

        return MutationResult.Success(
            mutationType = MutationType.PRODUCT_RETURN,
            entityId = productId,
            previousQty = previousQty.toDouble(),
            newQty = newQty.toDouble(),
            quantityChange = qtyReturned.toDouble()
        )
    }

    /**
     * Penyesuaian stok produk.
     */
    suspend fun adjustProductStock(
        productId: Long,
        quantityChange: Int,
        adjustmentId: Long? = null,
        notes: String? = null
    ): MutationResult {
        val product = productRepository.findById(productId)
            ?: return MutationResult.Failure(
                MutationType.PRODUCT_ADJUSTMENT,
                productId,
                "Product not found"
            )

        val previousQty = product.stockReady
        val newQty = previousQty + quantityChange

        if (newQty < 0) {
            return MutationResult.Failure(
                MutationType.PRODUCT_ADJUSTMENT,
                productId,
                "Insufficient stock: current $previousQty, change $quantityChange"
            )
        }

        (productRepository as InMemoryRepository<Product, Long>).update(
            product.copy(stockReady = newQty)
        )

        return MutationResult.Success(
            mutationType = MutationType.PRODUCT_ADJUSTMENT,
            entityId = productId,
            previousQty = previousQty.toDouble(),
            newQty = newQty.toDouble(),
            quantityChange = quantityChange.toDouble()
        )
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

        val lowStockRawMaterials = rawMaterials.filter { it.stockQty < 10 }
        val lowStockWip = wipItems.filter { it.stockQty < 5 }
        val lowStockProducts = products.filter { it.stockReady < 5 }

        return StockSummary(
            totalRawMaterials = rawMaterials.size,
            totalWipItems = wipItems.size,
            totalProducts = products.size,
            lowStockRawMaterials = lowStockRawMaterials.size,
            lowStockWip = lowStockWip.size,
            lowStockProducts = lowStockProducts.size,
            totalRawMaterialValue = rawMaterials.sumOf { (it.stockQty * it.lastUnitCost).toLong() },
            totalWipValue = wipItems.sumOf { (it.stockQty * wipBatchCostingEngine.getCurrentUnitCost(it.id)).toLong() },
            totalProductValue = products.sumOf { it.stockReady.toLong() * it.sellingPrice }
        )
    }
}