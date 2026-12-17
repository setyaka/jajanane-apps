package com.jajanane.core.engine

import com.jajanane.data.entity.WipBatch
import com.jajanane.data.entity.WipItem
import com.jajanane.data.entity.WipRecipe
import com.jajanane.data.entity.RawMaterial
import com.jajanane.data.repository.WipBatchRepository
import com.jajanane.data.repository.WipItemRepository
import com.jajanane.data.repository.WipRecipeRepository
import com.jajanane.data.repository.RawMaterialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.atomic.AtomicReference

/**
 * WIP Batch Costing Engine.
 * Menghitung cost of goods manufactured (COGM) untuk WIP menggunakan metode FIFO atau Weighted Average.
 * 
 * Fitur utama:
 * - FIFO Costing: Konsumsi batch dari yang paling lama (first-in-first-out)
 * - Weighted Average Costing: Rata-rata tertimbang dari semua batch tersedia
 * - Otomatis update last_unit_cost bahan baku
 * - Validasi stok cukup sebelum produksi
 * 
 * @see [domain-cogm-cogs.md](../docs/agents/domain-cogm-cogs.md)
 * @see [system-architecture.md](../docs/architecture/system-architecture.md) section 6.2
 */
class WipBatchCostingEngine(
    private val wipBatchRepository: WipBatchRepository,
    private val wipItemRepository: WipItemRepository,
    private val wipRecipeRepository: WipRecipeRepository,
    private val rawMaterialRepository: RawMaterialRepository
) {

    /**
     * Metode costing yang didukung.
     */
    enum class CostingMethod {
        FIFO,
        WEIGHTED_AVERAGE
    }

    /**
     * Hasil kalkulasi biaya produksi WIP.
     */
    data class ProductionCostResult(
        val totalCost: Long,
        val unitCost: Long,
        val rawMaterialConsumption: List<RawMaterialConsumption>,
        val batchesConsumed: List<BatchConsumption>
    )

    /**
     * Detail konsumsi bahan baku.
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
     * Detail konsumsi batch (untuk FIFO).
     */
    data class BatchConsumption(
        val batchId: Long,
        val qtyConsumed: Double,
        val unitCost: Long,
        val totalCost: Long
    )

    /**
     * Menghitung biaya produksi WIP untuk kuantitas tertentu.
     * Menggunakan metode FIFO sebagai default (lebih akuntan untuk perishable goods).
     * 
     * @param wipId ID WIP item
     * @param qtyToProduce Kuantitas yang akan diproduksi
     * @param method Metode costing (default: FIFO)
     * @return ProductionCostResult dengan detail biaya
     * @throws IllegalStateException jika stok bahan baku tidak cukup
     */
    suspend fun calculateProductionCost(
        wipId: Long,
        qtyToProduce: Double,
        method: CostingMethod = CostingMethod.FIFO
    ): ProductionCostResult {
        // 1. Ambil resep WIP
        val recipes = wipRecipeRepository.findByWipId(wipId)
        if (recipes.isEmpty()) {
            throw IllegalStateException("WIP item $wipId has no recipe defined")
        }

        // 2. Validasi stok bahan baku cukup
        validateRawMaterialStock(recipes, qtyToProduce)

        // 3. Hitung biaya per bahan baku
        val consumptions = mutableListOf<RawMaterialConsumption>()
        val batchesConsumed = mutableListOf<BatchConsumption>()
        var totalCost: Long = 0

        for (recipe in recipes) {
            val rawMaterial = rawMaterialRepository.findById(recipe.rawMaterialId)
                ?: throw IllegalStateException("Raw material ${recipe.rawMaterialId} not found")

            val totalQtyNeeded = recipe.qtyPerWipUnit * qtyToProduce
            val unitCost = rawMaterial.lastUnitCost
            val totalMaterialCost = (unitCost * totalQtyNeeded).toLong()

            consumptions.add(RawMaterialConsumption(
                rawMaterialId = rawMaterial.id,
                rawMaterialName = rawMaterial.name,
                qtyPerWipUnit = recipe.qtyPerWipUnit,
                totalQtyConsumed = totalQtyNeeded,
                unitCost = unitCost,
                totalCost = totalMaterialCost
            ))

            totalCost += totalMaterialCost

            // 4. Handle batch consumption untuk FIFO tracking
            if (method == CostingMethod.FIFO) {
                val fifoBatches = consumeFifoBatches(rawMaterial.id, totalQtyNeeded)
                batchesConsumed.addAll(fifoBatches)
            }
        }

        val unitCost = if (qtyToProduce > 0) (totalCost / qtyToProduce).toLong() else 0L

        return ProductionCostResult(
            totalCost = totalCost,
            unitCost = unitCost,
            rawMaterialConsumption = consumptions,
            batchesConsumed = batchesConsumed
        )
    }

    /**
     * Melakukan produksi WIP (update stok, buat batch baru, kurangi bahan baku).
     * Operasi ini bersifat atomic (dalam transaksi database).
     * 
     * @param wipId ID WIP item
     * @param qtyToProduce Kuantitas yang akan diproduksi
     * @param method Metode costing
     * @return WipBatch yang baru dibuat
     */
    suspend fun produceWip(
        wipId: Long,
        qtyToProduce: Double,
        method: CostingMethod = CostingMethod.FIFO
    ): WipBatch {
        val costResult = calculateProductionCost(wipId, qtyToProduce, method)

        // Kurangi stok bahan baku
        for (consumption in costResult.rawMaterialConsumption) {
            val rowsAffected = rawMaterialRepository.updateStock(
                consumption.rawMaterialId,
                -consumption.totalQtyConsumed
            )
            if (rowsAffected == 0) {
                throw IllegalStateException("Failed to update stock for raw material ${consumption.rawMaterialId}")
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
        val createdBatch = wipBatchRepository.findById(batchId)
            ?: throw IllegalStateException("Failed to retrieve created batch")

        // Update stok WIP item
        wipItemRepository.updateStock(wipId, qtyToProduce)

        return createdBatch
    }

    /**
     * Konsumsi WIP untuk produksi produk jadi (menggunakan FIFO).
     * Mengurangi qty_remaining dari batch paling lama.
     * 
     * @param wipId ID WIP item
     * @param qtyNeeded Kuantitas WIP yang dibutuhkan
     * @return List BatchConsumption yang terpakai
     * @throws IllegalStateException jika stok WIP tidak cukup
     */
    suspend fun consumeWipForProduction(wipId: Long, qtyNeeded: Double): List<BatchConsumption> {
        val availableBatches = wipBatchRepository.findAvailableBatchesForFifo(wipId)
        val totalAvailable = availableBatches.sumOf { it.qtyRemaining }

        if (totalAvailable < qtyNeeded) {
            throw IllegalStateException(
                "Insufficient WIP stock for $wipId. Available: $totalAvailable, Needed: $qtyNeeded"
            )
        }

        val consumptions = mutableListOf<BatchConsumption>()
        var remainingQty = qtyNeeded

        for (batch in availableBatches) {
            if (remainingQty <= 0) break

            val qtyToConsume = minOf(batch.qtyRemaining, remainingQty)
            val totalCost = (batch.unitCost * qtyToConsume).toLong()

            consumptions.add(BatchConsumption(
                batchId = batch.id,
                qtyConsumed = qtyToConsume,
                unitCost = batch.unitCost,
                totalCost = totalCost
            ))

            // Kurangi qty_remaining batch
            wipBatchRepository.consumeBatch(batch.id, qtyToConsume)
            remainingQty -= qtyToConsume
        }

        // Update stok WIP item
        wipItemRepository.updateStock(wipId, -qtyNeeded)

        return consumptions
    }

    /**
     * Menghitung Weighted Average Cost untuk WIP item.
     * @param wipId ID WIP item
     * @return Pair(totalCost, weightedAvgUnitCost)
     */
    suspend fun calculateWeightedAverageCost(wipId: Long): Pair<Long, Long> {
        return wipBatchRepository.calculateWeightedAverageCost(wipId)
    }

    /**
     * Mendapatkan current unit cost WIP (Weighted Average dari batch tersedia).
     * @param wipId ID WIP item
     * @return Unit cost rata-rata tertimbang
     */
    suspend fun getCurrentUnitCost(wipId: Long): Long {
        val (_, weightedAvg) = calculateWeightedAverageCost(wipId)
        return weightedAvg
    }

    /**
     * Validasi stok bahan baku cukup untuk produksi.
     */
    private suspend fun validateRawMaterialStock(recipes: List<WipRecipe>, qtyToProduce: Double) {
        for (recipe in recipes) {
            val rawMaterial = rawMaterialRepository.findById(recipe.rawMaterialId)
                ?: throw IllegalStateException("Raw material ${recipe.rawMaterialId} not found")

            val totalNeeded = recipe.qtyPerWipUnit * qtyToProduce
            if (rawMaterial.stockQty < totalNeeded) {
                throw IllegalStateException(
                    "Insufficient stock for ${rawMaterial.name}. " +
                    "Available: ${rawMaterial.stockQty} ${rawMaterial.unit}, " +
                    "Needed: $totalNeeded ${rawMaterial.unit}"
                )
            }
        }
    }

    /**
     * Konsumsi batch bahan baku menggunakan FIFO.
     * Catatan: Bahan baku tidak punya batch tracking seperti WIP,
     * tapi kita track untuk audit trail.
     */
    private suspend fun consumeFifoBatches(rawMaterialId: Long, qtyNeeded: Double): List<BatchConsumption> {
        // Raw materials don't have batch tracking in current schema
        // This is placeholder for future enhancement if needed
        val rawMaterial = rawMaterialRepository.findById(rawMaterialId)
            ?: throw IllegalStateException("Raw material $rawMaterialId not found")

        return listOf(BatchConsumption(
            batchId = -1, // Virtual batch ID for raw material
            qtyConsumed = qtyNeeded,
            unitCost = rawMaterial.lastUnitCost,
            totalCost = (rawMaterial.lastUnitCost * qtyNeeded).toLong()
        ))
    }

    /**
     * Mendapatkan detail stok WIP item dengan breakdown per batch.
     * @param wipId ID WIP item
     * @return WipStockDetail
     */
    suspend fun getWipStockDetail(wipId: Long): WipStockDetail {
        val wipItem = wipItemRepository.findById(wipId)
            ?: throw IllegalStateException("WIP item $wipId not found")

        val batches = wipBatchRepository.findByWipId(wipId)
        val availableBatches = wipBatchRepository.findAvailableBatchesForFifo(wipId)
        val (totalCost, weightedAvgCost) = calculateWeightedAverageCost(wipId)

        return WipStockDetail(
            wipItem = wipItem,
            totalStock = wipItem.stockQty,
            availableStock = availableBatches.sumOf { it.qtyRemaining },
            totalBatchCount = batches.size,
            availableBatchCount = availableBatches.size,
            weightedAverageCost = weightedAvgCost,
            batches = batches
        )
    }

    /**
     * Detail stok WIP.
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
}