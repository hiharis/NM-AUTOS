package com.nmautos.billing.data.repository

import com.nmautos.billing.data.db.AppDatabase
import com.nmautos.billing.data.db.ShopDao
import com.nmautos.billing.data.db.ShopEntity
import com.nmautos.billing.domain.Shop
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class ShopRepository(
    private val shopDao: ShopDao,
    private val shopPreferencesRepository: ShopPreferencesRepository,
) {
    val shops: Flow<List<Shop>> = shopDao.observeAllShops()
        .map { entities -> entities.map { it.toDomain() } }

    val selectedShop: Flow<Shop?> = combine(
        shops,
        shopPreferencesRepository.selectedShopId,
    ) { shopList, savedId ->
        if (shopList.isEmpty()) {
            null
        } else {
            shopList.firstOrNull { it.id == savedId }
                ?: shopList.firstOrNull { it.prefix == AppDatabase.DEFAULT_SHOP_PREFIX }
                ?: shopList.first()
        }
    }

    suspend fun ensureDefaultShopsSeeded() {
        if (shopDao.count() == 0) {
            shopDao.insertAll(
                listOf(
                    ShopEntity(
                        name = "NM Autos",
                        prefix = AppDatabase.DEFAULT_SHOP_PREFIX,
                    ),
                    ShopEntity(
                        name = "Second Shop",
                        prefix = AppDatabase.SECOND_SHOP_PREFIX,
                    ),
                )
            )
        }
    }

    suspend fun selectShop(shopId: Long) {
        shopPreferencesRepository.saveSelectedShopId(shopId)
    }

    private fun ShopEntity.toDomain(): Shop = Shop(
        id = id,
        name = name,
        prefix = prefix,
        nextBillNumber = nextBillNumber,
    )
}
