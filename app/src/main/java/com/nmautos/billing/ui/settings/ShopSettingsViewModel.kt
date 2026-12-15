package com.nmautos.billing.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nmautos.billing.data.repository.ShopRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ShopSettingsUiState(
    val shopId: Long? = null,
    val prefix: String = "",
    val name: String = "",
    val ownerName: String = "",
    val tagline: String = "",
    val address: String = "",
    val phone: String = "",
    val ntnStrn: String = "",
    val nameError: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val savedNotice: Boolean = false,
    val errorMessage: String? = null,
)

class ShopSettingsViewModel(
    private val shopRepository: ShopRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShopSettingsUiState())
    val uiState: StateFlow<ShopSettingsUiState> = _uiState.asStateFlow()

    private var loadedShopId: Long? = null

    fun loadShop(shopId: Long?) {
        if (shopId == null) {
            loadedShopId = null
            _uiState.value = ShopSettingsUiState(isLoading = true)
            return
        }
        if (loadedShopId == shopId) return
        loadedShopId = shopId

        _uiState.value = ShopSettingsUiState(shopId = shopId, isLoading = true)
        viewModelScope.launch {
            val profile = withContext(Dispatchers.IO) {
                shopRepository.getShopProfile(shopId)
            }
            if (loadedShopId != shopId) return@launch
            if (profile != null) {
                _uiState.value = ShopSettingsUiState(
                    shopId = profile.id,
                    prefix = profile.prefix,
                    name = profile.name,
                    ownerName = profile.ownerName.orEmpty(),
                    tagline = profile.tagline,
                    address = profile.address,
                    phone = profile.phone,
                    ntnStrn = profile.ntnStrn,
                    isLoading = false,
                )
            } else {
                _uiState.value = ShopSettingsUiState(
                    shopId = shopId,
                    isLoading = false,
                    errorMessage = "Shop not found.",
                )
            }
        }
    }

    fun onNameChange(value: String) {
        _uiState.update {
            it.copy(name = value, nameError = false, savedNotice = false, errorMessage = null)
        }
    }

    fun onOwnerNameChange(value: String) {
        _uiState.update { it.copy(ownerName = value, savedNotice = false, errorMessage = null) }
    }

    fun onTaglineChange(value: String) {
        _uiState.update { it.copy(tagline = value, savedNotice = false, errorMessage = null) }
    }

    fun onAddressChange(value: String) {
        _uiState.update { it.copy(address = value, savedNotice = false, errorMessage = null) }
    }

    fun onPhoneChange(value: String) {
        _uiState.update { it.copy(phone = value, savedNotice = false, errorMessage = null) }
    }

    fun onNtnStrnChange(value: String) {
        _uiState.update { it.copy(ntnStrn = value, savedNotice = false, errorMessage = null) }
    }

    fun save() {
        val state = _uiState.value
        val shopId = state.shopId ?: return
        if (state.isSaving) return

        val trimmedName = state.name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(nameError = true, savedNotice = false) }
            return
        }

        _uiState.update { it.copy(isSaving = true, nameError = false, savedNotice = false, errorMessage = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    shopRepository.updateShopProfile(
                        shopId = shopId,
                        name = trimmedName,
                        ownerName = state.ownerName,
                        tagline = state.tagline,
                        address = state.address,
                        phone = state.phone,
                        ntnStrn = state.ntnStrn,
                    )
                }
                _uiState.update {
                    it.copy(
                        name = trimmedName,
                        ownerName = state.ownerName.trim(),
                        tagline = state.tagline.trim(),
                        address = state.address.trim(),
                        phone = state.phone.trim(),
                        ntnStrn = state.ntnStrn.trim(),
                        isSaving = false,
                        savedNotice = true,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message ?: "Could not save shop settings.",
                    )
                }
            }
        }
    }

    class Factory(
        private val shopRepository: ShopRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ShopSettingsViewModel::class.java)) {
                return ShopSettingsViewModel(shopRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
