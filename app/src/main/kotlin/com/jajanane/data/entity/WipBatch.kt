package com.jajanane.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "wip_batches",
    foreignKeys = [
        ForeignKey(
            entity = WipItem::class,
            parentColumns = ["id"],
            childColumns = ["wip_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("wip_id")]
)
data class WipBatch(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "wip_id")
    val wipId: Long,

    @ColumnInfo(name = "qty_produced")
    val qtyProduced: Double,

    @ColumnInfo(name = "qty_remaining")
    val qtyRemaining: Double,

    @ColumnInfo(name = "total_cost")
    val totalCost: Long,

    @ColumnInfo(name = "unit_cost")
    val unitCost: Long,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)