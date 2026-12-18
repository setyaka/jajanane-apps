package com.jajanane.core.engine

import com.jajanane.core.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Pure Kotlin implementation of BOM/Recipe Engine.
 * Menghitung COGM (Cost of Goods Manufactured) dan COGS (Cost of Goods Sold)
 * secara rekursif untuk produk dengan struktur multi-level (WIP -> bahan baku).
 * 
 * No Android/Room dependencies - can run in JVM unit tests.
 * 
 * @see BomRecipeEngine (Android version)
 * @see [domain-cogm-cogs.md](../docs/agents/domain-cogm-cogs.md)
 */
class PureBomRecipeEngine(
    private val productRepository: DomainRepository<Product, Long>,
    private val recipeRepository: DomainRepository<Recipe, Long>,
    private val wipItemRepository: DomainRepository<WipItem, Long>,
    private val rawMaterialRepository: DomainRepository<RawMaterial, Long>,
    private val wipRecipeRepository: DomainRepository<WipRecipe, Long>,
    private val wipBatchCostingEngine: PureWipBatchCostingEngine
) {

    /**
     * Menghitung COGM untuk satu produk (rekursif).
     * 
     * Algoritma:
     * 1. Ambil resep produk
     * 2. Untuk tiap komponen:
     *    - Jika WIP: hitung COGM WIP rekursif (WIP -> bahan baku)
     *    - Jika bahan baku: ambil last_unit_cost
     * 3. Akumulasikan total biaya
     * 4. Deteksi circular dependency
     */
    suspend fun calculateCogm(
        productId: Long,
        visitedProducts: MutableSet<Long> = mutableSetOf(),
        visitedWips: MutableSet<Long> = mutableSetOf()
    ): CogmResult {
        // Deteksi circular dependency pada produk
        if (productId in visitedProducts) {
            throw IllegalStateException("Circular dependency detected in product BOM: $productId")
        }
        visitedProducts.add(productId)

        val product = productRepository.findById(productId)
            ?: throw IllegalStateException("Product $productId not found")

        val recipes = recipeRepository.findByProductId(productId)
        if (recipes.isEmpty()) {
            throw IllegalStateException("Product $productId has no recipe defined")
        }

        val wipCosts = mutableListOf<WipCostItem>()
        val rawMaterialCosts = mutableListOf<RawMaterialCostItem>()
        var totalCogm: Long = 0

        for (recipe in recipes) {
            if (recipe.isWipComponent) {
                // Komponen adalah WIP - hitung COGM WIP rekursif
                val wipCogm = calculateWipCogm(
                    recipe.wipId!!,
                    recipe.qtyPerProduct,
                    visitedWips
                )
                wipCosts.add(WipCostItem(
                    wipId = recipe.wipId!!,
                    wipName = wipCogm.wipName,
                    qtyPerProduct = recipe.qtyPerProduct,
                    unitCost = wipCogm.unitCost,
                    totalCost = wipCogm.totalCost
                ))
                totalCogm += wipCogm.totalCost

                // Tambahkan breakdown bahan baku dari WIP
                for (rmCost in wipCogm.rawMaterialBreakdown) {
                    val existingIndex = rawMaterialCosts.indexOfFirst { it.rawMaterialId == rmCost.rawMaterialId }
                    if (existingIndex >= 0) {
                        // Merge dengan existing
                        val existing = rawMaterialCosts[existingIndex]
                        rawMaterialCosts[existingIndex] = existing.copy(
                            totalQtyPerProduct = existing.totalQtyPerProduct + rmCost.totalQtyPerProduct,
                            totalCost = existing.totalCost + rmCost.totalCost
                        )
                    } else {
                        rawMaterialCosts.add(rmCost.copy(
                            sourceWipId = recipe.wipId,
                            sourceWipName = wipCogm.wipName
                        ))
                    }
                }
            } else if (recipe.isRawMaterialComponent) {
                // Komponen adalah bahan baku langsung
                val rawMaterial = rawMaterialRepository.findById(recipe.rawMaterialId!!)
                    ?: throw IllegalStateException("Raw material ${recipe.rawMaterialId} not found")

                val totalQty = recipe.qtyPerProduct
                val unitCost = rawMaterial.lastUnitCost
                val totalCost = (unitCost * totalQty).toLong()

                rawMaterialCosts.add(RawMaterialCostItem(
                    rawMaterialId = rawMaterial.id,
                    rawMaterialName = rawMaterial.name,
                    unit = rawMaterial.unit,
                    totalQtyPerProduct = totalQty,
                    unitCost = unitCost,
                    totalCost = totalCost
                ))
                totalCogm += totalCost
            }
        }

        visitedProducts.remove(productId)

        return CogmResult(
            productId = productId,
            productName = product.name,
            totalCogm = totalCogm,
            wipCostBreakdown = wipCosts,
            rawMaterialCostBreakdown = rawMaterialCosts
        )
    }

    /**
     * Menghitung COGM untuk WIP item (rekursif ke bahan baku).
     */
    private suspend fun calculateWipCogm(
        wipId: Long,
        qtyPerParent: Double,
        visitedWips: MutableSet<Long>
    ): WipCogmResult {
        // Deteksi circular dependency pada WIP
        if (wipId in visitedWips) {
            throw IllegalStateException("Circular dependency detected in WIP BOM: $wipId")
        }
        visitedWips.add(wipId)

        val wipItem = wipItemRepository.findById(wipId)
            ?: throw IllegalStateException("WIP item $wipId not found")

        // Ambil current unit cost WIP (weighted average dari batch)
        val unitCost = wipBatchCostingEngine.getCurrentUnitCost(wipId)
        val totalCost = (unitCost * qtyPerParent).toLong()

        // Breakdown ke bahan baku via resep WIP
        val rawMaterialBreakdown = calculateWipRawMaterialBreakdown(wipId, qtyPerParent)

        visitedWips.remove(wipId)

        return WipCogmResult(
            wipId = wipId,
            wipName = wipItem.name,
            unitCost = unitCost,
            totalCost = totalCost,
            rawMaterialBreakdown = rawMaterialBreakdown
        )
    }

    /**
     * Hasil kalkulasi COGM WIP internal.
     */
    private data class WipCogmResult(
        val wipId: Long,
        val wipName: String,
        val unitCost: Long,
        val totalCost: Long,
        val rawMaterialBreakdown: List<RawMaterialCostItem>
    )

    /**
     * Menghitung breakdown bahan baku untuk WIP.
     */
    private suspend fun calculateWipRawMaterialBreakdown(
        wipId: Long,
        qtyMultiplier: Double
    ): List<RawMaterialCostItem> {
        val wipRecipes = wipRecipeRepository.findByWipId(wipId)
        val breakdown = mutableListOf<RawMaterialCostItem>()

        for (recipe in wipRecipes) {
            val rawMaterial = rawMaterialRepository.findById(recipe.rawMaterialId)
                ?: throw IllegalStateException("Raw material ${recipe.rawMaterialId} not found")

            val totalQty = recipe.qtyPerWipUnit * qtyMultiplier
            val unitCost = rawMaterial.lastUnitCost
            val totalCost = (unitCost * totalQty).toLong()

            breakdown.add(RawMaterialCostItem(
                rawMaterialId = rawMaterial.id,
                rawMaterialName = rawMaterial.name,
                unit = rawMaterial.unit,
                totalQtyPerProduct = totalQty,
                unitCost = unitCost,
                totalCost = totalCost,
                sourceWipId = wipId,
                sourceWipName = wipItemRepository.findById(wipId)?.name
            ))
        }

        return breakdown
    }

    /**
     * Menghitung COGM untuk semua produk (batch calculation).
     */
    suspend fun calculateAllCogm(): Map<Long, CogmResult> {
        val products = productRepository.findAll()
        val results = mutableMapOf<Long, CogmResult>()

        for (product in products) {
            try {
                val cogm = calculateCogm(product.id)
                results[product.id] = cogm
            } catch (e: Exception) {
                // Log error but continue with other products
            }
        }

        return results
    }

    /**
     * Menghitung COGS untuk transaksi penjualan.
     * COGS = COGM per unit * qty terjual
     */
    suspend fun calculateCogs(
        productId: Long,
        qtySold: Double,
        unitPrice: Long,
        transactionId: Long? = null
    ): CogsResult {
        val cogmResult = calculateCogm(productId)
        val unitCogs = cogmResult.totalCogm
        val totalCogs = (unitCogs * qtySold).toLong()
        val totalRevenue = (unitPrice * qtySold).toLong()
        val grossProfit = totalRevenue - totalCogs
        val grossMarginPercent = if (totalRevenue > 0) {
            (grossProfit.toDouble() / totalRevenue * 100)
        } else 0.0

        return CogsResult(
            transactionId = transactionId,
            productId = productId,
            productName = cogmResult.productName,
            qtySold = qtySold,
            unitCogs = unitCogs,
            totalCogs = totalCogs,
            unitPrice = unitPrice,
            totalRevenue = totalRevenue,
            grossProfit = grossProfit,
            grossMarginPercent = grossMarginPercent,
            cogmBreakdown = cogmResult
        )
    }

    /**
     * Menghitung harga jual otomatis berdasarkan target margin.
     * 
     * Rumus: selling_price = COGM / (1 - target_margin_percent)
     */
    suspend fun calculateSuggestedSellingPrice(
        productId: Long,
        marginTarget: MarginTarget = MarginTarget()
    ): Long {
        val cogmResult = calculateCogm(productId)
        val cogm = cogmResult.totalCogm.toDouble()

        // Validasi target margin
        val targetMargin = marginTarget.targetMarginPercent.coerceIn(
            marginTarget.minMarginPercent,
            marginTarget.maxMarginPercent
        ) / 100.0

        // Rumus: price = COGM / (1 - margin)
        val suggestedPrice = cogm / (1.0 - targetMargin)

        // Bulatkan ke ratusan terdekat (atau ribuan untuk harga > 10000)
        return roundToNearest(suggestedPrice.toLong())
    }

    /**
     * Membulatkan harga ke ratusan/ribuan terdekat untuk display yang rapi.
     */
    private fun roundToNearest(price: Long): Long {
        return when {
            price < 1000 -> ((price + 50) / 100) * 100
            price < 10000 -> ((price + 500) / 1000) * 1000
            else -> ((price + 5000) / 10000) * 10000
        }
    }

    /**
     * Validasi apakah struktur BOM valid (no circular dependency, all components exist).
     */
    suspend fun validateBomStructure(productId: Long): Pair<Boolean, String?> {
        return try {
            calculateCogm(productId)
            Pair(true, null)
        } catch (e: IllegalStateException) {
            Pair(false, e.message)
        } catch (e: Exception) {
            Pair(false, "Validation error: ${e.message}")
        }
    }

    /**
     * Mendapatkan daftar semua bahan baku yang digunakan (transitif) oleh produk.
     */
    suspend fun getAllRawMaterialsForProduct(productId: Long): List<RawMaterialCostItem> {
        val cogmResult = calculateCogm(productId)
        return cogmResult.rawMaterialCostBreakdown
    }

    /**
     * Mendapatkan daftar produk yang menggunakan bahan baku tertentu (reverse BOM).
     */
    suspend fun findProductsUsingRawMaterial(rawMaterialId: Long): List<Product> {
        val directRecipes = recipeRepository.findByRawMaterialId(rawMaterialId)
        val directProductIds = directRecipes.map { it.productId }.distinct()

        val products = mutableListOf<Product>()
        for (productId in directProductIds) {
            productRepository.findById(productId)?.let { products.add(it) }
        }
        return products
    }

    /**
     * Mendapatkan resep untuk produk tertentu.
     */
    suspend fun findRecipesByProductId(productId: Long): List<Recipe> {
        return recipeRepository.findByProductId(productId)
    }
}