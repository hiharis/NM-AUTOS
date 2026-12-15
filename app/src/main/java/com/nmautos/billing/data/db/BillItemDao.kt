package com.nmautos.billing.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BillItemDao {
    @Query("SELECT * FROM bill_items WHERE billId = :billId ORDER BY id ASC")
    fun observeItemsForBill(billId: Long): Flow<List<BillItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: BillItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BillItemEntity>)

    @Query("DELETE FROM bill_items WHERE billId = :billId")
    suspend fun deleteItemsForBill(billId: Long)

    @Update
    suspend fun update(item: BillItemEntity)

    @Delete
    suspend fun delete(item: BillItemEntity)
}
