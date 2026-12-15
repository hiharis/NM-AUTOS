package com.nmautos.billing.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.shopPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nm_billing_shop_prefs"
)

class ShopPreferencesRepository(private val context: Context) {

    val selectedShopId: Flow<Long?> = context.shopPreferencesDataStore.data
        .map { preferences -> preferences[SELECTED_SHOP_ID_KEY] }

    suspend fun saveSelectedShopId(shopId: Long) {
        context.shopPreferencesDataStore.edit { preferences ->
            preferences[SELECTED_SHOP_ID_KEY] = shopId
        }
    }

    companion object {
        private val SELECTED_SHOP_ID_KEY = longPreferencesKey("selected_shop_id")
    }
}
