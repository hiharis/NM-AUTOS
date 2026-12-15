package com.nmautos.billing.data.repository

import com.nmautos.billing.data.db.AppDatabase
import com.nmautos.billing.data.db.ShopDao
import com.nmautos.billing.data.db.ShopEntity
import com.nmautos.billing.domain.Shop
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.Calendar

data class ShopProfile(
    val id: Long,
    val name: String,
    val prefix: String,
    val ownerName: String?,
    val tagline: String,
    val address: String,
    val phone: String,
    val ntnStrn: String,
)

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

    fun observeShopProfile(shopId: Long): Flow<ShopProfile?> =
        shopDao.observeShopById(shopId).map { entity -> entity?.toProfile() }

    suspend fun getShopProfile(shopId: Long): ShopProfile? =
        shopDao.getShopById(shopId)?.toProfile()

    suspend fun updateShopProfile(
        shopId: Long,
        name: String,
        ownerName: String?,
        tagline: String,
        address: String,
        phone: String,
        ntnStrn: String,
    ) {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Shop name is required." }
        shopDao.updateShopProfile(
            shopId = shopId,
            name = trimmedName,
            ownerName = ownerName?.trim()?.ifEmpty { null },
            tagline = tagline.trim(),
            address = address.trim(),
            phone = phone.trim(),
            ntnStrn = ntnStrn.trim(),
        )
    }

    suspend fun ensureDefaultShopsSeeded() {
        if (shopDao.count() == 0) {
            val currentYear = Calendar.getInstance().get(Calendar.YEAR)
            shopDao.insertAll(
                listOf(
                    ShopEntity(
                        name = "NM Autos",
                        prefix = AppDatabase.DEFAULT_SHOP_PREFIX,
                        seqYear = currentYear,
                    ),
                    ShopEntity(
                        name = "Second Shop",
                        prefix = AppDatabase.SECOND_SHOP_PREFIX,
                        seqYear = currentYear,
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
        seqYear = seqYear,
    )

    private fun ShopEntity.toProfile(): ShopProfile = ShopProfile(
        id = id,
        name = name,
        prefix = prefix,
        ownerName = ownerName,
        tagline = tagline,
        address = address,
        phone = phone,
        ntnStrn = ntnStrn,
    )
}
