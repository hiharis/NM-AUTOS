package com.nmautos.billing.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "part_aliases",
    foreignKeys = [
        ForeignKey(
            entity = PartEntity::class,
            parentColumns = ["id"],
            childColumns = ["partId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["partId"]),
        Index(value = ["alias"])
    ]
)
data class PartAliasEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val partId: Long,
    val alias: String
)
