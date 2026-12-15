package com.nmautos.billing.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PartDao {
    @Query("SELECT * FROM parts WHERE shopId = :shopId ORDER BY name ASC")
    fun observePartsByShop(shopId: Long): Flow<List<PartEntity>>

    @Transaction
    @Query("SELECT * FROM parts WHERE shopId = :shopId AND isActive = 1 ORDER BY name ASC")
    fun observeActivePartsWithAliases(shopId: Long): Flow<List<PartWithAliases>>

    @Query("SELECT * FROM parts WHERE shopId = :shopId AND isActive = 1 ORDER BY name ASC")
    suspend fun getActivePartsByShopOnce(shopId: Long): List<PartEntity>

    @Query("SELECT * FROM parts WHERE id = :partId LIMIT 1")
    suspend fun getPartById(partId: Long): PartEntity?

    @Query("SELECT * FROM parts WHERE shopId = :shopId AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND isActive = 1 LIMIT 1")
    suspend fun findActiveByName(shopId: Long, name: String): PartEntity?

    @Query("SELECT * FROM parts WHERE shopId = :shopId AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND isActive = 1 AND id != :excludePartId LIMIT 1")
    suspend fun findActiveByNameInShop(shopId: Long, name: String, excludePartId: Long = 0L): PartEntity?

    @Query("SELECT * FROM parts WHERE shopId = :shopId AND sku = :sku AND isActive = 1 AND id != :excludePartId LIMIT 1")
    suspend fun findBySkuInShop(shopId: Long, sku: String, excludePartId: Long = 0L): PartEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(part: PartEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(parts: List<PartEntity>): List<Long>

    @Update
    suspend fun update(part: PartEntity)

    @Query("UPDATE parts SET isActive = 0, updatedAt = :updatedAt WHERE id = :partId")
    suspend fun deactivatePart(partId: Long, updatedAt: Long)

    @Delete
    suspend fun delete(part: PartEntity)
}
