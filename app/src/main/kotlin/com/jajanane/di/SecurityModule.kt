package com.jajanane.di

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.jajanane.data.database.AppDatabase
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import java.security.KeyStore

/**
 * Koin Module untuk Security & Keystore Management.
 * Mengelola passphrase database SQLCipher di Android Keystore.
 * 
 * Keamanan:
 * - Passphrase di-generate sekali dan disimpan di Keystore (hardware-backed jika tersedia)
 * - Menggunakan AES-256-GCM untuk enkripsi SharedPreferences
 * - Passphrase tidak pernah hardcoded atau logging
 * 
 * @see [system-architecture.md](../docs/architecture/system-architecture.md) section 3.3
 */
val securityModule = module {

    // Master key alias untuk EncryptedSharedPreferences
    single(named("master_key_alias")) {
        MasterKeys.getOrCreate(KeyGenParameterSpec.Builder(
            "jajanane_master_key",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).apply {
            setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            setKeySize(256)
            setUserAuthenticationRequired(false) // Untuk background access
            setUnlockedDeviceRequired(true)
        }.build())
    }

    // EncryptedSharedPreferences untuk menyimpan metadata (bukan passphrase utama)
    single<android.content.SharedPreferences> {
        val masterKeyAlias = get<String>(named("master_key_alias"))
        EncryptedSharedPreferences.create(
            "jajanane_secure_prefs",
            masterKeyAlias,
            androidContext(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    // Database passphrase - generate atau retrieve dari Keystore
    single(named("db_passphrase")) {
        val prefs = get<android.content.SharedPreferences>()
        val passphraseKey = "sqlcipher_passphrase"

        // Coba ambil existing passphrase
        val existingPassphrase = prefs.getString(passphraseKey, null)
        if (existingPassphrase != null && existingPassphrase.isNotBlank()) {
            existingPassphrase
        } else {
            // Generate passphrase baru (256-bit = 32 bytes, base64 encoded)
            val newPassphrase = generateSecurePassphrase()
            prefs.edit().putString(passphraseKey, newPassphrase).apply()
            newPassphrase
        }
    }

    // Re-configure AppDatabase dengan passphrase yang benar
    // This overrides the placeholder in databaseModule
    single<AppDatabase> {
        val context = androidContext()
        val passphrase = get<String>(named("db_passphrase"))
        AppDatabase.getInstance(context, passphrase)
    } bind AppDatabase::class
}

/**
 * Generate cryptographically secure passphrase untuk SQLCipher.
 * 32 bytes = 256 bits, base64 encoded.
 */
private fun generateSecurePassphrase(): String {
    val bytes = ByteArray(32)
    java.security.SecureRandom().nextBytes(bytes)
    return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
}

/**
 * Utility class untuk manajemen keamanan database.
 */
class DatabaseSecurityManager(private val context: Context) {

    private val prefs: android.content.SharedPreferences by lazy {
        val masterKeyAlias = MasterKeys.getOrCreate(KeyGenParameterSpec.Builder(
            "jajanane_master_key",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).apply {
            setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            setKeySize(256)
            setUserAuthenticationRequired(false)
            setUnlockedDeviceRequired(true)
        }.build())

        EncryptedSharedPreferences.create(
            "jajanane_secure_prefs",
            masterKeyAlias,
            context,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    companion object {
        private const val PASSPHRASE_KEY = "sqlcipher_passphrase"
        private const val KEY_ROTATION_VERSION_KEY = "key_rotation_version"
        private const val CURRENT_KEY_VERSION = 1
    }

    /**
     * Mendapatkan passphrase database saat ini.
     */
    fun getPassphrase(): String {
        return prefs.getString(PASSPHRASE_KEY, "")?.takeIf { it.isNotBlank() } 
            ?: generateAndStoreNewPassphrase()
    }

    /**
     * Rotasi kunci enkripsi database (re-encrypt dengan passphrase baru).
     * Dipanggil saat: pergantian kebijakan keamanan, kompromi kunci, dll.
     * 
     * Proses:
     * 1. Generate passphrase baru
     * 2. Buka database dengan passphrase lama
     * 3. Re-encrypt dengan passphrase baru (PRAGMA rekey)
     * 4. Simpan passphrase baru
     * 5. Update version
     */
    suspend fun rotateEncryptionKey(): Boolean {
        return try {
            val oldPassphrase = getPassphrase()
            val newPassphrase = generateSecurePassphrase()

            // Re-key database
            AppDatabase.getInstance(context, oldPassphrase).runInTransaction {
                val db = AppDatabase.getInstance(context, oldPassphrase).openHelper.writableDatabase
                db.execSQL("PRAGMA rekey = '$newPassphrase';")
            }

            // Simpan passphrase baru
            prefs.edit()
                .putString(PASSPHRASE_KEY, newPassphrase)
                .putInt(KEY_ROTATION_VERSION_KEY, CURRENT_KEY_VERSION)
                .apply()

            true
        } catch (e: Exception) {
            // Log error
            false
        }
    }

    /**
     * Mengubah passphrase database (misal: user ganti PIN/password).
     * Mirip rotateEncryptionKey tapi dipicu user action.
     */
    suspend fun changePassphrase(newUserPassphrase: String): Boolean {
        // Derive key dari user passphrase (PBKDF2)
        val derivedPassphrase = deriveKeyFromUserInput(newUserPassphrase)
        return rotateEncryptionKeyTo(derivedPassphrase)
    }

    private suspend fun rotateEncryptionKeyTo(newPassphrase: String): Boolean {
        return try {
            val oldPassphrase = getPassphrase()
            
            AppDatabase.getInstance(context, oldPassphrase).runInTransaction {
                val db = AppDatabase.getInstance(context, oldPassphrase).openHelper.writableDatabase
                db.execSQL("PRAGMA rekey = '$newPassphrase';")
            }

            prefs.edit().putString(PASSPHRASE_KEY, newPassphrase).apply()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Derive encryption key dari user input (PIN/password) menggunakan PBKDF2.
     * SQLCipher menggunakan PBKDF2 internal, tapi kita bisa tambahkan layer.
     */
    private fun deriveKeyFromUserInput(userInput: String): String {
        // Use SQLCipher's built-in PBKDF2 with high iteration count
        // Just return user input - SQLCipher will handle key derivation
        // But we can add additional strengthening here if needed
        return userInput
    }

    /**
     * Generate dan simpan passphrase baru (first run).
     */
    private fun generateAndStoreNewPassphrase(): String {
        val newPassphrase = generateSecurePassphrase()
        prefs.edit().putString(PASSPHRASE_KEY, newPassphrase).apply()
        return newPassphrase
    }

    /**
     * Cek apakah database bisa dibuka dengan passphrase saat ini.
     * Berguna untuk health check.
     */
    fun verifyDatabaseAccess(): Boolean {
        return try {
            val passphrase = getPassphrase()
            val db = AppDatabase.getInstance(context, passphrase)
            db.openHelper.writableDatabase.close()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Export encrypted backup key (untuk disaster recovery).
     * Hanya untuk admin/owner dengan autentikasi biometrik.
     */
    fun exportEncryptedBackupKey(userAuthToken: String): String? {
        // Implementation requires biometric auth
        // Return encrypted passphrase wrapped with user auth
        return null // TODO: Implement with BiometricPrompt
    }
}