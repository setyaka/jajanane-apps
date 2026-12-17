package com.jajanane.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "wip_recipes",
    foreignKeys = [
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
    indices = [Index("wip_id"), Index("raw_material_id")]
)
data class WipRecipe(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "wip_id")
    val wipId: Long,

    @ColumnInfo(name = "raw_material_id")
    val rawMaterialId: Long,

    @ColumnInfo(name = "qty_per_wip_unit")
    val qtyPerWipUnit: Double
)