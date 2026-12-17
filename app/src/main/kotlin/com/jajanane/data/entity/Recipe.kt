package com.jajanane.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "recipes",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WipItem::class,
            parentColumns = ["id"],
            childColumns = ["wip_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RawMaterial::class,
            parentColumns = ["id"],
            childColumns = ["raw_material_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("product_id"), Index("wip_id"), Index("raw_material_id")]
)
data class Recipe(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "product_id")
    val productId: Long,

    @ColumnInfo(name = "wip_id")
    val wipId: Long? = null,

    @ColumnInfo(name = "raw_material_id")
    val rawMaterialId: Long? = null,

    @ColumnInfo(name = "qty_per_product")
    val qtyPerProduct: Double
) {
    // Validation: either wip_id or raw_material_id must be set, not both
    init {
        require(wipId != null || rawMaterialId != null) {
            "Recipe must have either wip_id or raw_material_id"
        }
        require(wipId == null || rawMaterialId == null) {
            "Recipe cannot have both wip_id and raw_material_id"
        }
    }
}