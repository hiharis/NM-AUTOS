package com.nmautos.billing.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Calendar

@Entity(
    tableName = "shops",
    indices = [Index(value = ["prefix"], unique = true)]
)
data class ShopEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val prefix: String,
    val nextBillNumber: Int = 1,
    val seqYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val ownerName: String? = null,
    val tagline: String = "",
    val phone: String = "",
    val address: String = "",
    val ntnStrn: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)
