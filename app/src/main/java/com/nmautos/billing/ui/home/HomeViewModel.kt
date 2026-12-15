package com.nmautos.billing.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nmautos.billing.data.repository.ShopRepository
import com.nmautos.billing.domain.Shop
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val shops: List<Shop> = emptyList(),
    val selectedShop: Shop? = null,
    val isLoading: Boolean = true,
)

class HomeViewModel(
    private val shopRepository: ShopRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        shopRepository.shops,
        shopRepository.selectedShop,
    ) { shops, selected ->
        HomeUiState(
            shops = shops,
            selectedShop = selected,
            isLoading = shops.isEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(isLoading = true),
    )

    init {
        viewModelScope.launch {
            shopRepository.ensureDefaultShopsSeeded()
        }
    }

    fun onSelectShop(shopId: Long) {
        viewModelScope.launch {
            shopRepository.selectShop(shopId)
        }
    }

    class Factory(
        private val shopRepository: ShopRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                return HomeViewModel(shopRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
