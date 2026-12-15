package com.nmautos.billing.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "parts",
    foreignKeys = [
        ForeignKey(
            entity = ShopEntity::class,
            parentColumns = ["id"],
            childColumns = ["shopId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [
        Index(value = ["shopId"]),
        Index(value = ["sku"]),
    ],
)
data class PartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val shopId: Long,
    val sku: String = "",
    val name: String,
    val category: String = "",
    val bikeModel: String = "",
    val unitPricePkr: Long,
    val costPricePkr: Long? = null,
    val stockQty: Int = 0,
    val minStockAlert: Int = 0,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
)
