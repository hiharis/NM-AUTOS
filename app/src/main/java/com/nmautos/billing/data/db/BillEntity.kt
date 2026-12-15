package com.nmautos.billing.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bills",
    foreignKeys = [
        ForeignKey(
            entity = ShopEntity::class,
            parentColumns = ["id"],
            childColumns = ["shopId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ClientEntity::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["shopId"]),
        Index(value = ["clientId"]),
        Index(value = ["billNumber"], unique = true)
    ]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val shopId: Long,
    val clientId: Long? = null,
    val billNumber: String,
    val billType: String,
    val customerName: String = "",
    val subtotalPkr: Long,
    val discountPkr: Long = 0L,
    val gstPercent: Double = 0.0,
    val gstAmountPkr: Long = 0L,
    val totalPkr: Long,
    val createdAt: Long = System.currentTimeMillis()
)
