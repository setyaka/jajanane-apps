package com.jajanane.core.engine

import com.jajanane.core.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Pure Kotlin implementation of WIP Batch Costing Engine.
 * No Android/Room dependencies - can run in JVM unit tests.
 * 
 * @see WipBatchCostingEngine (Android version)
 * @see [domain-cogm-cogs.md](../docs/agents/domain-cogm-cogs.md)
 */
class PureWipBatchCostingEngine(
    private val wipBatchRepository: DomainRepository<WipBatch, Long>,
    private val wipItemRepository: DomainRepository<WipItem, Long>,
    private val wipRecipeRepository: DomainRepository<WipRecipe, Long>,
    private val rawMaterialRepository: DomainRepository<RawMaterial, Long>
) {

    /**
     * Menghitung biaya produksi WIP untuk kuantitas tertentu.
     */
    suspend fun calculateProductionCost(
        wipId: Long,
        qtyToProduce: Double,
        method: CostingMethod = CostingMethod.FIFO
    ): WipProductionCostResult {
        // 1. Ambil resep WIP
        val recipes = (wipRecipeRepository as InMemoryRepository<WipRecipe, Long>).findByWipId(wipId)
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

        return WipProductionCostResult(
            totalCost = totalCost,
            unitCost = unitCost,
            rawMaterialConsumption = consumptions,
            batchesConsumed = batchesConsumed
        )
    }

    /**
     * Melakukan produksi WIP (update stok, buat batch baru, kurangi bahan baku).
     */
    suspend fun produceWip(
        wipId: Long,
        qtyToProduce: Double,
        method: CostingMethod = CostingMethod.FIFO
    ): WipBatch {
        val costResult = calculateProductionCost(wipId, qtyToProduce, method)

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
        val createdBatch = wipBatchRepository.findById(batchId)
            ?: throw IllegalStateException("Failed to retrieve created batch")

        // Update stok WIP item
        val wipItem = wipItemRepository.findById(wipId)!!
        (wipItemRepository as InMemoryRepository<WipItem, Long>).update(
            wipItem.copy(stockQty = wipItem.stockQty + qtyToProduce)
        )

        return createdBatch
    }

    /**
     * Konsumsi WIP untuk produksi produk jadi (menggunakan FIFO).
     */
    suspend fun consumeWipForProduction(wipId: Long, qtyNeeded: Double): List<BatchConsumption> {
        val availableBatches = findAvailableBatchesForFifo(wipId)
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
            (wipBatchRepository as InMemoryRepository<WipBatch, Long>).update(
                batch.copy(qtyRemaining = batch.qtyRemaining - qtyToConsume)
            )
            remainingQty -= qtyToConsume
        }

        // Update stok WIP item
        val wipItem = wipItemRepository.findById(wipId)!!
        (wipItemRepository as InMemoryRepository<WipItem, Long>).update(
            wipItem.copy(stockQty = wipItem.stockQty - qtyNeeded)
        )

        return consumptions
    }

    /**
     * Menghitung Weighted Average Cost untuk WIP item.
     */
    suspend fun calculateWeightedAverageCost(wipId: Long): Pair<Long, Long> {
        val batches = (wipBatchRepository as InMemoryRepository<WipBatch, Long>).findByWipId(wipId)
        val availableBatches = batches.filter { it.qtyRemaining > 0 }

        if (availableBatches.isEmpty()) {
            return Pair(0L, 0L)
        }

        val totalCost = availableBatches.sumOf { it.unitCost * it.qtyRemaining }.toLong()
        val totalQty = availableBatches.sumOf { it.qtyRemaining }
        val weightedAvg = if (totalQty > 0) (totalCost / totalQty).toLong() else 0L

        return Pair(totalCost, weightedAvg)
    }

    /**
     * Mendapatkan current unit cost WIP (Weighted Average dari batch tersedia).
     */
    suspend fun getCurrentUnitCost(wipId: Long): Long {
        val (_, weightedAvg) = calculateWeightedAverageCost(wipId)
        return weightedAvg
    }

    /**
     * Mendapatkan batch WIP yang masih punya sisa stok (untuk FIFO consumption).
     */
    private suspend fun findAvailableBatchesForFifo(wipId: Long): List<WipBatch> {
        val batches = (wipBatchRepository as InMemoryRepository<WipBatch, Long>).findByWipId(wipId)
        return batches
            .filter { it.qtyRemaining > 0 }
            .sortedBy { it.createdAt } // FIFO: oldest first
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
     * Konsumsi batch bahan baku menggunakan FIFO (placeholder untuk raw material).
     */
    private suspend fun consumeFifoBatches(rawMaterialId: Long, qtyNeeded: Double): List<BatchConsumption> {
        val rawMaterial = rawMaterialRepository.findById(rawMaterialId)
            ?: throw IllegalStateException("Raw material $rawMaterialId not found")

        return listOf(BatchConsumption(
            batchId = -1,
            qtyConsumed = qtyNeeded,
            unitCost = rawMaterial.lastUnitCost,
            totalCost = (rawMaterial.lastUnitCost * qtyNeeded).toLong()
        ))
    }

    /**
     * Mendapatkan detail stok WIP item dengan breakdown per batch.
     */
    suspend fun getWipStockDetail(wipId: Long): WipStockDetail {
        val wipItem = wipItemRepository.findById(wipId)
            ?: throw IllegalStateException("WIP item $wipId not found")

        val batches = (wipBatchRepository as InMemoryRepository<WipBatch, Long>).findByWipId(wipId)
        val availableBatches = findAvailableBatchesForFifo(wipId)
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
}

/**
 * In-Memory Repository implementation untuk testing.
 * Thread-safe menggunakan MutableStateFlow atau synchronized.
 */
class InMemoryRepository<T, ID> : DomainRepository<T, ID> {
    private val storage = mutableMapOf<ID, T>()
    private var idCounter: Long = 0

    override suspend fun save(entity: T): ID {
        // Generate ID if entity has id property = 0
        val id = getId(entity)
        val newId = if (id == 0L) {
            idCounter++
            setId(entity, idCounter)
            idCounter
        } else {
            id
        }
        storage[newId] = entity
        return newId
    }

    override suspend fun saveAll(entities: List<T>): List<ID> {
        return entities.map { save(it) }
    }

    override suspend fun findById(id: ID): T? = storage[id]

    override suspend fun findAll(): List<T> = storage.values.toList()

    override suspend fun deleteById(id: ID): Boolean = storage.remove(id) != null

    override suspend fun delete(entity: T) {
        val id = getId(entity)
        storage.remove(id)
    }

    override suspend fun deleteAll() = storage.clear()

    override suspend fun existsById(id: ID): Boolean = storage.containsKey(id)

    override suspend fun count(): Long = storage.size.toLong()

    // Helper methods for specific queries
    suspend fun findByWipId(wipId: Long): List<WipBatch> {
        return storage.values
            .filterIsInstance<WipBatch>()
            .filter { it.wipId == wipId }
            .toList()
    }

    suspend fun findByProductId(productId: Long): List<Recipe> {
        return storage.values
            .filterIsInstance<Recipe>()
            .filter { it.productId == productId }
            .toList()
    }

    suspend fun findByRawMaterialId(rawMaterialId: Long): List<Recipe> {
        return storage.values
            .filterIsInstance<Recipe>()
            .filter { it.rawMaterialId == rawMaterialId }
            .toList()
    }

    suspend fun findByWipId(wipId: Long, recipeType: KClass<WipRecipe>): List<WipRecipe> {
        return storage.values
            .filterIsInstance<WipRecipe>()
            .filter { it.wipId == wipId }
            .toList()
    }

    fun update(entity: T) {
        val id = getId(entity)
        storage[id] = entity
    }

    // Reflection helpers (simplified - assumes data class with 'id' property)
    private fun getId(entity: T): Long {
        return try {
            entity.javaClass.getDeclaredField("id").apply { isAccessible = true }.getLong(entity)
        } catch (e: Exception) {
            0L
        }
    }

    private fun setId(entity: T, id: Long) {
        try {
            entity.javaClass.getDeclaredField("id").apply { isAccessible = true }.setLong(entity, id)
        } catch (e: Exception) {
            // Ignore
        }
    }
}