package com.nmautos.billing.data.db

import androidx.room.TypeConverter

enum class BillStatus {
    DRAFT,
    FINAL,
}

class Converters {
    @TypeConverter
    fun fromBillStatus(status: BillStatus): String = status.name

    @TypeConverter
    fun toBillStatus(value: String): BillStatus = BillStatus.valueOf(value)
}
