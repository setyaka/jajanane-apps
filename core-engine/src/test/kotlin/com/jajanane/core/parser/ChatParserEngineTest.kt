package com.jajanane.core.parser

import com.jajanane.core.engine.*
import com.jajanane.core.model.*
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ChatParserEngineTest {

    private lateinit var rawMaterialRepo: InMemoryRepository<RawMaterial, Long>
    private lateinit var wipItemRepo: InMemoryRepository<WipItem, Long>
    private lateinit var wipBatchRepo: InMemoryRepository<WipBatch, Long>
    private lateinit var wipRecipeRepo: InMemoryRepository<WipRecipe, Long>
    private lateinit var productRepo: InMemoryRepository<Product, Long>
    private lateinit var recipeRepo: InMemoryRepository<Recipe, Long>
    private lateinit var transactionRepo: InMemoryRepository<Transaction, Long>

    private lateinit var wipBatchCostingEngine: PureWipBatchCostingEngine
    private lateinit var bomRecipeEngine: PureBomRecipeEngine
    private lateinit var stockMutationService: PureStockMutationService
    private lateinit var chatParserEngine: ChatParserEngine

    @BeforeEach
    fun setup() {
        rawMaterialRepo = InMemoryRepository()
        wipItemRepo = InMemoryRepository()
        wipBatchRepo = InMemoryRepository()
        wipRecipeRepo = InMemoryRepository()
        productRepo = InMemoryRepository()
        recipeRepo = InMemoryRepository()
        transactionRepo = InMemoryRepository()

        wipBatchCostingEngine = PureWipBatchCostingEngine(
            wipBatchRepository = wipBatchRepo,
            wipItemRepository = wipItemRepo,
            wipRecipeRepository = wipRecipeRepo,
            rawMaterialRepository = rawMaterialRepo
        )

        bomRecipeEngine = PureBomRecipeEngine(
            recipeRepository = recipeRepo,
            productRepository = productRepo,
            wipItemRepository = wipItemRepo,
            wipBatchCostingEngine = wipBatchCostingEngine,
            rawMaterialRepository = rawMaterialRepo
        )

        stockMutationService = PureStockMutationService(
            rawMaterialRepository = rawMaterialRepo,
            wipItemRepository = wipItemRepo,
            wipBatchRepository = wipBatchRepo,
            productRepository = productRepo,
            transactionRepository = transactionRepo,
            wipBatchCostingEngine = wipBatchCostingEngine,
            bomRecipeEngine = bomRecipeEngine
        )

        chatParserEngine = ChatParserEngine(stockMutationService)
    }

    @Test
    fun testParseSellCommand() = runBlocking {
        val parsed = chatParserEngine.parseAndDetect("jual bolu 2 25000")
        assertNotNull(parsed)
        assertEquals("SELL", parsed?.action)
        assertEquals("bolu", parsed?.targetName)
        assertEquals(2.0, parsed?.quantity)
        assertEquals(25000L, parsed?.unitPrice)
    }

    @Test
    fun testParseBuyCommand() = runBlocking {
        val parsed = chatParserEngine.parseAndDetect("beli tepung 10 12000")
        assertNotNull(parsed)
        assertEquals("BUY_RAW", parsed?.action)
        assertEquals("tepung", parsed?.targetName)
        assertEquals(10.0, parsed?.quantity)
        assertEquals(12000L, parsed?.unitPrice)
    }
}
