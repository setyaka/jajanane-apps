package com.jajanane.di

import android.content.Context
import com.jajanane.data.database.AppDatabase
import com.jajanane.data.repository.RawMaterialRepository
import com.jajanane.data.repository.RecipeRepository
import com.jajanane.data.repository.TransactionRepository
import com.jajanane.data.repository.WipBatchRepository
import com.jajanane.data.repository.WipItemRepository
import com.jajanane.data.repository.WipRecipeRepository
import com.jajanane.data.repository.ProductRepository
import com.jajanane.core.engine.BomRecipeEngine
import com.jajanane.core.engine.StockMutationService
import com.jajanane.core.engine.WipBatchCostingEngine
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.qualifier.named

/**
 * Koin Module untuk Database Layer.
 * Menyediakan AppDatabase instance dengan SQLCipher.
 * 
 * Passphrase diambil dari Android Keystore via SecurityModule.
 */
val databaseModule = module {
    // AppDatabase singleton - butuh passphrase dari Keystore
    single<AppDatabase> {
        // Passphrase akan di-inject via named parameter
        // AppDatabase.getInstance(androidContext(), get<Named>("db_passphrase"))
        // Temporarily use placeholder - will be overridden in SecurityModule
        AppDatabase.getInstance(androidContext(), "placeholder_passphrase_will_be_replaced")
    } bind AppDatabase::class

    // DAOs - exposed via AppDatabase
    // Repository implementations
    single<RawMaterialRepository> { RawMaterialRepository(get<AppDatabase>().rawMaterialDao()) }
    single<WipItemRepository> { WipItemRepository(get<AppDatabase>().wipItemDao()) }
    single<WipBatchRepository> { WipBatchRepository(get<AppDatabase>().wipBatchDao()) }
    single<WipRecipeRepository> { WipRecipeRepository(get<AppDatabase>().wipRecipeDao()) }
    single<ProductRepository> { ProductRepository(get<AppDatabase>().productDao()) }
    single<RecipeRepository> { RecipeRepository(get<AppDatabase>().recipeDao()) }
    single<TransactionRepository> { TransactionRepository(get<AppDatabase>().transactionDao()) }
}

/**
 * Koin Module untuk Core Engine (Business Logic).
 * Menyediakan service layer untuk kalkulasi COGM/COGS, BOM, Stock Mutation.
 */
val engineModule = module {
    // WIP Batch Costing Engine
    single<WipBatchCostingEngine> {
        WipBatchCostingEngine(
            wipBatchRepository = get(),
            wipItemRepository = get(),
            wipRecipeRepository = get(),
            rawMaterialRepository = get()
        )
    }

    // BOM Recipe Engine
    single<BomRecipeEngine> {
        BomRecipeEngine(
            productRepository = get(),
            recipeRepository = get(),
            wipItemRepository = get(),
            rawMaterialRepository = get(),
            wipBatchCostingEngine = get()
        )
    }

    // Stock Mutation Service
    single<StockMutationService> {
        StockMutationService(
            database = get<AppDatabase>(),
            rawMaterialRepository = get(),
            wipItemRepository = get(),
            wipBatchRepository = get(),
            productRepository = get(),
            transactionRepository = get(),
            wipBatchCostingEngine = get(),
            bomRecipeEngine = get()
        )
    }
}

/**
 * Combined module untuk aplikasi.
 * Import di Application class untuk startKoin.
 */
val appModule = module {
    // Include sub-modules
    include(databaseModule)
    include(engineModule)
}