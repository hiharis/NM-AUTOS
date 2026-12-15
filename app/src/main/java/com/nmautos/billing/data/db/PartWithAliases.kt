package com.nmautos.billing.data.db

import androidx.room.Embedded
import androidx.room.Relation

data class PartWithAliases(
    @Embedded val part: PartEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "partId",
    )
    val aliases: List<PartAliasEntity>,
)
