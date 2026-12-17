package com.jajanane.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("product_id"), Index("timestamp"), Index("shift_id")]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "product_id")
    val productId: Long,

    @ColumnInfo(name = "qty")
    val qty: Double,

    @ColumnInfo(name = "unit_price")
    val unitPrice: Long,

    @ColumnInfo(name = "unit_cogs")
    val unitCogs: Long,

    @ColumnInfo(name = "total_price")
    val totalPrice: Long,

    @ColumnInfo(name = "source")
    val source: String = "manual", // "manual" | "chat_parser"

    @ColumnInfo(name = "shift_id")
    val shiftId: Long? = null,

    @ColumnInfo(name = "created_by")
    val createdBy: Long? = null
) {
    // Validation for source
    init {
        require(source == "manual" || source == "chat_parser") {
            "Source must be 'manual' or 'chat_parser'"
        }
    }
}