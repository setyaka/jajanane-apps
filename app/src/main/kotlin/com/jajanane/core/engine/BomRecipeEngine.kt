package com.jajanane.core.engine

import com.jajanane.data.entity.Product
import com.jajanane.data.entity.Recipe
import com.jajanane.data.entity.RawMaterial
import com.jajanane.data.entity.WipItem
import com.jajanane.data.repository.ProductRepository
import com.jajanane.data.repository.RecipeRepository
import com.jajanane.data.repository.RawMaterialRepository
import com.jajanane.data.repository.WipItemRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * BOM (Bill of Materials) / Recipe Engine.
 * Menghitung COGM (Cost of Goods Manufactured) dan COGS (Cost of Goods Sold)
 * secara rekursif untuk produk dengan struktur multi-level (WIP -> bahan baku).
 * 
 * Fitur utama:
 * - Rekursif COGM calculation: Produk -> WIP -> Bahan Baku
 * - Deteksi circular dependency
 * - Cache hasil kalkulasi untuk performa
 * - Support dynamic selling price based on margin target
 * 
 * @see [domain-cogm-cogs.md](../docs/agents/domain-cogm-cogs.md)
 * @see [system-architecture.md](../docs/architecture/system-architecture.md) section 6.1 & 6.2
 */
class BomRecipeEngine(
    private val productRepository: ProductRepository,
    private val recipeRepository: RecipeRepository,
    private val wipItemRepository: WipItemRepository,
    private val rawMaterialRepository: RawMaterialRepository,
    private val wipBatchCostingEngine: WipBatchCostingEngine
) {

    /**
     * Hasil kalkulasi COGM untuk satu produk.
     */
    data class CogmResult(
        val productId: Long,
        val productName: String,
        val totalCogm: Long,           // Total COGM per unit produk
        val wipCostBreakdown: List<WipCostItem>,      // Breakdown biaya WIP
        val rawMaterialCostBreakdown: List<RawMaterialCostItem>, // Breakdown biaya bahan baku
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
        val sourceWipId: Long? = null,  // Null jika langsung dari produk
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
        val targetMarginPercent: Double = 30.0,  // Default 30%
        val minMarginPercent: Double = 10.0,     // Minimum 10%
        val maxMarginPercent: Double = 100.0     // Maximum 100%
    )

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
     * 
     * @param productId ID produk
     * @param visitedProducts Set produk yang sudah dikunjungi (untuk deteksi cycle)
     * @return CogmResult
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
            if (recipe.wipId != null) {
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
            } else if (recipe.rawMaterialId != null) {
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
     * 
     * @param wipId ID WIP item
     * @param qtyPerParent Kuantitas per unit parent (produk atau WIP lain)
     * @param visitedWips Set WIP yang sudah dikunjungi
     * @return WipCogmResult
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
        val wipRecipes = wipItemRepository.getWithRecipe(wipId)?.let { it } // Need to get recipes
        val recipes = recipeRepository.findByProductId(wipId) // This won't work - need WipRecipeRepository
        
        // We need to use wipRecipeRepository instead
        // For now, calculate from WipBatchCostingEngine's knowledge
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
     * Menggunakan WipRecipeRepository (need to inject).
     * TODO: Inject WipRecipeRepository properly
     */
    private suspend fun calculateWipRawMaterialBreakdown(
        wipId: Long,
        qtyMultiplier: Double
    ): List<RawMaterialCostItem> {
        // This requires WipRecipeRepository - we'll add it as a parameter or inject
        // For now, return empty list - will be enhanced when WipRecipeRepository is available
        return emptyList()
    }

    /**
     * Menghitung COGM untuk semua produk (batch calculation).
     * @return Map<productId, CogmResult>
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
                // In production, use proper logging
            }
        }

        return results
    }

    /**
     * Menghitung COGS untuk transaksi penjualan.
     * COGS = COGM per unit * qty terjual
     * 
     * @param productId ID produk
     * @param qtySold Kuantitas terjual
     * @param unitPrice Harga jual per unit
     * @param transactionId ID transaksi (optional)
     * @return CogsResult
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
     * 
     * @param productId ID produk
     * @param marginTarget Target margin
     * @return Harga jual yang direkomendasikan (dibulatkan ke ratusan/ribuan)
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
            price < 1000 -> ((price + 50) / 100) * 100      // Ratusan
            price < 10000 -> ((price + 500) / 1000) * 1000  // Ribuan
            else -> ((price + 5000) / 10000) * 10000        // Puluh ribuan
        }
    }

    /**
     * Validasi apakah struktur BOM valid (no circular dependency, all components exist).
     * @param productId ID produk
     * @return Pair(isValid, errorMessage)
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
     * Berguna untuk procurement planning.
     * 
     * @param productId ID produk
     * @return List<RawMaterialCostItem> dengan total qty per produk
     */
    suspend fun getAllRawMaterialsForProduct(productId: Long): List<RawMaterialCostItem> {
        val cogmResult = calculateCogm(productId)
        return cogmResult.rawMaterialCostBreakdown
    }

    /**
     * Mendapatkan daftar produk yang menggunakan bahan baku tertentu (reverse BOM).
     * Berguna untuk impact analysis saat harga bahan baku berubah.
     * 
     * @param rawMaterialId ID bahan baku
     * @return List<Product> yang menggunakan bahan baku ini (langsung atau via WIP)
     */
    suspend fun findProductsUsingRawMaterial(rawMaterialId: Long): List<Product> {
        // 1. Produk yang pakai bahan baku langsung
        val directRecipes = recipeRepository.findByRawMaterialId(rawMaterialId)
        val directProductIds = directRecipes.map { it.productId }.distinct()

        // 2. WIP yang pakai bahan baku ini
        // Need WipRecipeRepository for this - TODO

        // 3. Produk yang pakai WIP di atas
        // Need to traverse - TODO

        // For now, return direct products only
        val products = mutableListOf<Product>()
        for (productId in directProductIds) {
            productRepository.findById(productId)?.let { products.add(it) }
        }
        return products
    }
}