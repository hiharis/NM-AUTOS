package com.nmautos.billing.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PartAliasDao {
    @Query("SELECT * FROM part_aliases WHERE partId = :partId ORDER BY alias ASC")
    fun observeAliasesForPart(partId: Long): Flow<List<PartAliasEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alias: PartAliasEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(aliases: List<PartAliasEntity>)

    @Query("DELETE FROM part_aliases WHERE partId = :partId")
    suspend fun deleteAliasesForPart(partId: Long)

    @Update
    suspend fun update(alias: PartAliasEntity)

    @Delete
    suspend fun delete(alias: PartAliasEntity)
}
