package com.jajanane

import android.app.Application
import com.jajanane.data.database.AppDatabase
import com.jajanane.di.appModule
import com.jajanane.di.securityModule
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level
import timber.log.Timber

/**
 * Jajanane Application Class.
 * Inisialisasi Koin DI, Timber logging, dan komponen global.
 * 
 * Komponen yang diinisialisasi:
 * - Koin Dependency Injection (databaseModule, engineModule, securityModule)
 * - Timber logging (debug tree di debug build)
 * - Database passphrase management via SecurityModule
 * 
 * @see [system-architecture.md](../docs/architecture/system-architecture.md) section 7.2
 */
class JajananeApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Initialize Timber for logging
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        // Initialize Koin DI
        startKoin {
            androidLogger(Level.INFO)
            androidContext(this@JajananeApplication)
            
            // Load modules in order: security first (provides passphrase), then database, then engine
            modules(
                securityModule,
                appModule
            )
        }

        // Verify database can be accessed (will initialize passphrase if first run)
        verifyDatabaseAccess()
    }

    /**
     * Verifikasi akses database saat startup.
     * Akan menginisialisasi passphrase di Keystore jika first run.
     */
    private fun verifyDatabaseAccess() {
        try {
            val database = getKoin().get<AppDatabase>()
            val db = database.openHelper.writableDatabase
            db.close()
            Timber.i("Database initialized and accessible")
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize database")
            // In production: show error UI, offer recovery options
        }
    }

    /**
     * Getter untuk Koin instance (untuk manual retrieval jika diperlukan).
     */
    companion object {
        @Suppress("UNUSED_PARAMETER")
        fun getKoin(): org.koin.core.context.GlobalContext = org.koin.core.context.getKoin()
    }
}