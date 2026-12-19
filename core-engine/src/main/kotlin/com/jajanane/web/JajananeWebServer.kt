package com.jajanane.web

import com.jajanane.core.engine.PureBomRecipeEngine
import com.jajanane.core.engine.PureStockMutationService
import com.jajanane.core.engine.PureWipBatchCostingEngine
import com.jajanane.core.engine.InMemoryRepository
import com.jajanane.core.model.*

/**
 * Jajanane Web-Based / Server Mock & Entry Point.
 * Menyediakan akses berbasis web/JVM ke core-engine tanpa ketergantungan Android SDK.
 */
class JajananeWebServer {
    val rawMaterialRepo = InMemoryRepository<RawMaterial, Long>()
    val wipItemRepo = InMemoryRepository<WipItem, Long>()
    val wipBatchRepo = InMemoryRepository<WipBatch, Long>()
    val wipRecipeRepo = InMemoryRepository<WipRecipe, Long>()
    val productRepo = InMemoryRepository<Product, Long>()
    val recipeRepo = InMemoryRepository<Recipe, Long>()
    val transactionRepo = InMemoryRepository<Transaction, Long>()

    val wipBatchCostingEngine = PureWipBatchCostingEngine(
        wipBatchRepository = wipBatchRepo,
        wipItemRepository = wipItemRepo,
        wipRecipeRepository = wipRecipeRepo,
        rawMaterialRepository = rawMaterialRepo
    )

    val bomRecipeEngine = PureBomRecipeEngine(
        recipeRepository = recipeRepo,
        productRepository = productRepo,
        wipItemRepository = wipItemRepo,
        wipBatchCostingEngine = wipBatchCostingEngine,
        rawMaterialRepository = rawMaterialRepo
    )

    val stockMutationService = PureStockMutationService(
        rawMaterialRepository = rawMaterialRepo,
        wipItemRepository = wipItemRepo,
        wipBatchRepository = wipBatchRepo,
        productRepository = productRepo,
        transactionRepository = transactionRepo,
        wipBatchCostingEngine = wipBatchCostingEngine,
        bomRecipeEngine = bomRecipeEngine
    )

    fun status(): String {
        return "Jajanane Web Server Engine Ready (Pure Kotlin JVM)."
    }
}
