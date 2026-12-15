package com.nmautos.billing.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PartDao {
    @Query("SELECT * FROM parts WHERE shopId = :shopId ORDER BY name ASC")
    fun observePartsByShop(shopId: Long): Flow<List<PartEntity>>

    @Query("SELECT * FROM parts WHERE id = :partId LIMIT 1")
    suspend fun getPartById(partId: Long): PartEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(part: PartEntity): Long

    @Update
    suspend fun update(part: PartEntity)

    @Delete
    suspend fun delete(part: PartEntity)
}
