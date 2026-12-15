package com.nmautos.billing.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "shops",
    indices = [Index(value = ["prefix"], unique = true)]
)
data class ShopEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val prefix: String,
    val nextBillNumber: Int = 1,
    val phone: String = "",
    val address: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
