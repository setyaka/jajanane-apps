package com.jajanane.core.parser

import com.jajanane.core.engine.PureStockMutationService
import com.jajanane.core.model.MutationResult
import com.jajanane.core.model.MutationType

data class ParsedCommand(
    val action: String,
    val targetName: String,
    val quantity: Double,
    val unitPrice: Long = 0L,
    val notes: String? = null
)

/**
 * Chat Parser untuk Versi Lite (Fase 3 / Issue #4).
 * Menerjemahkan perintah teks bahasa sehari-hari menjadi aksi mutasi stok di Core Engine.
 */
class ChatParserEngine(
    private val stockMutationService: PureStockMutationService
) {
    /**
     * Memparsing string chat sederhana, misal:
     * "jual kue bolu 2 pcs seharga 25000"
     * "beli tepung 10 kg seharga 12000"
     * "produksi adonan 5 kg"
     */
    fun parseAndDetect(message: String): ParsedCommand? {
        val lower = message.lowercase().trim()
        when {
            lower.startsWith("jual") -> {
                // Contoh: jual [nama produk] [qty] [harga]
                // Format sederhana regex / split
                val parts = lower.split(" ")
                if (parts.size >= 4) {
                    val name = parts[1]
                    val qty = parts[2].toDoubleOrNull() ?: 1.0
                    val price = parts.last().toLongOrNull() ?: 0L
                    return ParsedCommand("SELL", name, qty, price, message)
                }
            }
            lower.startsWith("beli") -> {
                val parts = lower.split(" ")
                if (parts.size >= 4) {
                    val name = parts[1]
                    val qty = parts[2].toDoubleOrNull() ?: 1.0
                    val cost = parts.last().toLongOrNull() ?: 0L
                    return ParsedCommand("BUY_RAW", name, qty, cost, message)
                }
            }
            lower.startsWith("produksi") -> {
                val parts = lower.split(" ")
                if (parts.size >= 3) {
                    val name = parts[1]
                    val qty = parts[2].toDoubleOrNull() ?: 1.0
                    return ParsedCommand("PRODUCE_WIP", name, qty, 0L, message)
                }
            }
        }
        return null
    }
}
