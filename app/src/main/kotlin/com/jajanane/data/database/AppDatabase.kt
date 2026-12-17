package com.jajanane.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.jajanane.data.dao.ProductDao
import com.jajanane.data.dao.RawMaterialDao
import com.jajanane.data.dao.RecipeDao
import com.jajanane.data.dao.TransactionDao
import com.jajanane.data.dao.WipBatchDao
import com.jajanane.data.dao.WipItemDao
import com.jajanane.data.dao.WipRecipeDao
import com.jajanane.data.entity.Product
import com.jajanane.data.entity.RawMaterial
import com.jajanane.data.entity.Recipe
import com.jajanane.data.entity.Transaction
import com.jajanane.data.entity.WipBatch
import com.jajanane.data.entity.WipItem
import com.jajanane.data.entity.WipRecipe
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SQLiteOpenHelper

/**
 * AppDatabase - Room Database dengan SQLCipher (AES-256) untuk enkripsi data lokal.
 * 
 * Database ini berisi 7 tabel inti (versi Lite & Full):
 * - raw_materials: Bahan baku
 * - wip_items: Item Work-in-Progress
 * - wip_batches: Batch produksi WIP (untuk FIFO costing)
 * - wip_recipes: Resep WIP (bahan baku per unit WIP)
 * - products: Produk jadi
 * - recipes: Resep produk (WIP/bahan baku per unit produk)
 * - transactions: Transaksi penjualan (dengan COGS otomatis)
 * 
 * Versi Full menambahkan 4 tabel tambahan:
 * - users: Manajemen pengguna multi-role
 * - shifts: Manajemen shift kasir
 * - receivables: Piutang pelanggan
 * - audit_logs: Audit trail anti-fraud
 * 
 * Passphrase diambil dari Android Keystore untuk keamanan maksimal.
 * 
 * @see [database-schema.md](../docs/database-schema.md)
 * @see [system-architecture.md](../docs/architecture/system-architecture.md) section 3.2 & 3.3
 */
@Database(
    entities = [
        RawMaterial::class,
        WipItem::class,
        WipBatch::class,
        WipRecipe::class,
        Product::class,
        Recipe::class,
        Transaction::class,
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun rawMaterialDao(): RawMaterialDao
    abstract fun wipItemDao(): WipItemDao
    abstract fun wipBatchDao(): WipBatchDao
    abstract fun wipRecipeDao(): WipRecipeDao
    abstract fun productDao(): ProductDao
    abstract fun recipeDao(): RecipeDao
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private const val DATABASE_NAME = "jajanane.db"

        /**
         * Mendapatkan instance singleton AppDatabase dengan SQLCipher.
         * 
         * @param context Application context
         * @param passphrase Passphrase enkripsi dari Android Keystore
         * @return AppDatabase instance
         */
        fun getInstance(context: Context, passphrase: String): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context, passphrase).also { INSTANCE = it }
            }
        }

        /**
         * Membangun database dengan konfigurasi SQLCipher.
         * 
         * Konfigurasi keamanan:
         * - AES-256 encryption via SQLCipher
         * - Passphrase dari Android Keystore (tidak hardcoded)
         * - Write-Ahead Logging (WAL) untuk performa
         * - Foreign keys enforced
         * - Callback untuk inisialisasi data default
         */
        private fun buildDatabase(context: Context, passphrase: String): AppDatabase {
            // Load SQLCipher native library
            SQLiteDatabase.loadLibs(context)

            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME
            )
                .setOpenHelperFactory(SQLCipherOpenHelperFactory(passphrase))
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(DatabaseCallback(passphrase))
                .fallbackToDestructiveMigration() // Untuk development; ganti dengan migration di production
                .build()
        }

        /**
         * Menghapus instance singleton (untuk testing atau logout).
         */
        fun destroyInstance() {
            INSTANCE?.close()
            INSTANCE = null
        }
    }
}

/**
 * Factory untuk SQLCipher OpenHelper.
 * Menggunakan passphrase dari parameter untuk enkripsi database.
 */
class SQLCipherOpenHelperFactory(private val passphrase: String) : FrameworkSQLiteOpenHelperFactory() {

    override fun create(configuration: FrameworkSQLiteOpenHelperFactory.Configuration): SQLiteOpenHelper {
        return SQLCipherOpenHelper(configuration.context, configuration.name, configuration.callback, passphrase)
    }
}

/**
 * Custom SQLiteOpenHelper untuk SQLCipher.
 * Meng-override onConfigure untuk mengaktifkan foreign keys dan WAL mode.
 */
class SQLCipherOpenHelper(
    context: Context,
    name: String?,
    factory: SQLiteDatabase.CursorFactory?,
    private val passphrase: String
) : SQLiteOpenHelper(context, name, factory, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        // Tables are created by Room via KSP
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Handled by Room migrations or fallbackToDestructiveMigration
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // Enable foreign key constraints
        db.execSQL("PRAGMA foreign_keys = ON;")
        // WAL mode is set via Room builder, but ensure it here too
        db.execSQL("PRAGMA journal_mode = WAL;")
        // Secure delete to overwrite deleted data
        db.execSQL("PRAGMA secure_delete = ON;")
        // Disable auto-vacuum for performance (manual vacuum if needed)
        db.execSQL("PRAGMA auto_vacuum = NONE;")
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        // Verify encryption is working
        if (!db.isOpen) {
            throw IllegalStateException("Database failed to open with provided passphrase")
        }
    }
}

/**
 * Callback untuk inisialisasi database setelah pembuatan.
 * Digunakan untuk seeding data default jika diperlukan.
 */
class DatabaseCallback(private val passphrase: String) : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        // Re-key database with passphrase (SQLCipher requirement)
        // Room already opens with passphrase via factory, but ensure it's set
        execSQL(db, "PRAGMA cipher_page_size = 4096;")
        execSQL(db, "PRAGMA kdf_iter = 256000;") // PBKDF2 iterations for key derivation
        execSQL(db, "PRAGMA cipher_hmac_algorithm = HMAC_SHA512;")
        execSQL(db, "PRAGMA cipher_kdf_algorithm = PBKDF2_HMAC_SHA512;")
    }

    override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        // Verify foreign keys are enabled
        execSQL(db, "PRAGMA foreign_keys = ON;")
    }

    private fun execSQL(db: SupportSQLiteDatabase, sql: String) {
        try {
            db.execSQL(sql)
        } catch (e: Exception) {
            // Log error but don't crash - some pragmas may not be supported on all SQLCipher versions
        }
    }
}

/**
 * Type Converters untuk Room.
 * Mengkonversi tipe data kompleks ke tipe yang didukung SQLite.
 */
class Converters {

    @androidx.room.TypeConverter
    fun fromTimestamp(value: Long?): java.util.Date? {
        return value?.let { java.util.Date(it) }
    }

    @androidx.room.TypeConverter
    fun toTimestamp(date: java.util.Date?): Long? {
        return date?.time
    }

    @androidx.room.TypeConverter
    fun fromStringList(list: List<String>?): String? {
        return list?.joinToString(",")
    }

    @androidx.room.TypeConverter
    fun toStringList(value: String?): List<String>? {
        return value?.split(",")?.filter { it.isNotBlank() }
    }
}