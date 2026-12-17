package com.jajanane.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(tableName = "raw_materials")
data class RawMaterial(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "unit")
    val unit: String,

    @ColumnInfo(name = "stock_qty")
    val stockQty: Double = 0.0,

    @ColumnInfo(name = "last_unit_cost")
    val lastUnitCost: Long = 0
)