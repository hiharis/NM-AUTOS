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
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ClientEntity::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["shopId"]),
        Index(value = ["clientId"]),
        Index(value = ["billNumber"], unique = true),
    ],
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val shopId: Long,
    val clientId: Long? = null,
    val billNumber: String? = null,
    val billType: String,
    val status: BillStatus = BillStatus.DRAFT,
    val poReference: String? = null,
    val customerName: String = "",
    val customerAddress: String? = null,
    val subtotalPkr: Long,
    val discountPkr: Long = 0L,
    val additionPkr: Long = 0L,
    val laborPkr: Long? = null,
    val gstPercent: Double = 0.0,
    val gstAmountPkr: Long = 0L,
    val totalPkr: Long,
    val costSubtotalPkr: Long? = null,
    val marginTotalPkr: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val finalizedAt: Long? = null,
)
