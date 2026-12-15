package com.nmautos.billing.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShopDao {
    @Query("SELECT * FROM shops ORDER BY id ASC")
    fun observeAllShops(): Flow<List<ShopEntity>>

    @Query("SELECT * FROM shops WHERE id = :shopId LIMIT 1")
    fun observeShopById(shopId: Long): Flow<ShopEntity?>

    @Query("SELECT * FROM shops WHERE id = :shopId LIMIT 1")
    suspend fun getShopById(shopId: Long): ShopEntity?

    @Query("SELECT * FROM shops WHERE prefix = :prefix LIMIT 1")
    suspend fun getByPrefix(prefix: String): ShopEntity?

    @Query("SELECT * FROM shops ORDER BY id ASC")
    suspend fun getAllOnce(): List<ShopEntity>

    @Query("SELECT COUNT(*) FROM shops")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(shop: ShopEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(shops: List<ShopEntity>)

    @Update
    suspend fun update(shop: ShopEntity)

    @Query("UPDATE shops SET nextBillNumber = :nextBillNumber, seqYear = :seqYear WHERE id = :shopId")
    suspend fun updateBillSequence(shopId: Long, nextBillNumber: Int, seqYear: Int)

    @Query(
        "UPDATE shops SET name = :name, ownerName = :ownerName, tagline = :tagline, address = :address, phone = :phone, ntnStrn = :ntnStrn WHERE id = :shopId"
    )
    suspend fun updateShopProfile(
        shopId: Long,
        name: String,
        ownerName: String?,
        tagline: String,
        address: String,
        phone: String,
        ntnStrn: String,
    )

    @Delete
    suspend fun delete(shop: ShopEntity)
}
