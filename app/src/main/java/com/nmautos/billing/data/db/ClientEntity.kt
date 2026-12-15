package com.nmautos.billing.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clients",
    foreignKeys = [
        ForeignKey(
            entity = ShopEntity::class,
            parentColumns = ["id"],
            childColumns = ["shopId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["shopId"])]
)
data class ClientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val shopId: Long,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val ntnNumber: String = "",
    val isContractClient: Boolean = false,
    val defaultGstPercent: Double = 18.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
