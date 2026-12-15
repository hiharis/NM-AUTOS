package com.nmautos.billing.ui.parts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nmautos.billing.data.repository.DuplicatePartNameException
import com.nmautos.billing.data.repository.DuplicateSkuException
import com.nmautos.billing.data.repository.PartsRepository
import com.nmautos.billing.domain.CsvConflictStrategy
import com.nmautos.billing.domain.CsvImportPreview
import com.nmautos.billing.domain.CsvImportSummary
import com.nmautos.billing.domain.PartItem
import com.nmautos.billing.domain.PartsSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class PartEditorState(
    val editingPartId: Long? = null,
    val name: String = "",
    val retailPriceInput: String = "",
    val costPriceInput: String = "",
    val stockInput: String = "0",
    val sku: String = "",
    val aliasInput: String = "",
    val aliases: List<String> = emptyList(),
    val nameError: String? = null,
    val retailPriceError: String? = null,
    val costPriceError: String? = null,
    val stockError: String? = null,
    val skuError: String? = null,
    val isSaving: Boolean = false,
)

data class CsvImportUiState(
    val preview: CsvImportPreview,
    val strategy: CsvConflictStrategy = CsvConflictStrategy.SKIP_EXISTING,
    val isImporting: Boolean = false,
)

data class PartsUiState(
    val searchQuery: String = "",
    val totalActiveCount: Int = 0,
    val filteredParts: List<PartItem> = emptyList(),
    val isLoading: Boolean = true,
    val editor: PartEditorState? = null,
    val showRemoveConfirm: Boolean = false,
    val csvImport: CsvImportUiState? = null,
    val csvImportSummary: CsvImportSummary? = null,
    val isPreparingCsv: Boolean = false,
    val bannerError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class PartsViewModel(
    private val partsRepository: PartsRepository,
) : ViewModel() {

    private val activeShopId = MutableStateFlow<Long?>(null)
    private val searchQuery = MutableStateFlow("")
    private val editorState = MutableStateFlow<PartEditorState?>(null)
    private val showRemoveConfirm = MutableStateFlow(false)
    private val csvImportState = MutableStateFlow<CsvImportUiState?>(null)
    private val csvImportSummary = MutableStateFlow<CsvImportSummary?>(null)
    private val isPreparingCsv = MutableStateFlow(false)
    private val bannerError = MutableStateFlow<String?>(null)

    private val shopPartsFlow = activeShopId.flatMapLatest { shopId ->
        if (shopId == null) flowOf(emptyList()) else partsRepository.observeActiveParts(shopId)
    }

    private data class ModalState(
        val editor: PartEditorState?,
        val showRemoveConfirm: Boolean,
        val csvImport: CsvImportUiState?,
        val csvImportSummary: CsvImportSummary?,
        val isPreparingCsv: Boolean,
        val bannerError: String?,
    )

    private val modalFlow = combine(
        editorState,
        showRemoveConfirm,
        csvImportState,
        csvImportSummary,
        combine(isPreparingCsv, bannerError) { preparing, err -> preparing to err },
    ) { editor, confirmRemove, csv, summary, (preparing, err) ->
        ModalState(
            editor = editor,
            showRemoveConfirm = confirmRemove,
            csvImport = csv,
            csvImportSummary = summary,
            isPreparingCsv = preparing,
            bannerError = err,
        )
    }

    val uiState: StateFlow<PartsUiState> = combine(
        shopPartsFlow,
        searchQuery,
        activeShopId,
        modalFlow,
    ) { parts, query, shopId, modal ->
        val ranked = PartsSearch.filterAndRank(parts, query)
        PartsUiState(
            searchQuery = query,
            totalActiveCount = parts.size,
            filteredParts = ranked,
            isLoading = shopId == null,
            editor = modal.editor,
            showRemoveConfirm = modal.showRemoveConfirm,
            csvImport = modal.csvImport,
            csvImportSummary = modal.csvImportSummary,
            isPreparingCsv = modal.isPreparingCsv,
            bannerError = modal.bannerError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PartsUiState(isLoading = true),
    )

    fun setActiveShopId(shopId: Long?) {
        if (activeShopId.value != shopId) {
            activeShopId.value = shopId
            editorState.value = null
            showRemoveConfirm.value = false
            csvImportState.value = null
            csvImportSummary.value = null
            bannerError.value = null
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun dismissBannerError() {
        bannerError.value = null
    }

    fun openAddPart() {
        bannerError.value = null
        editorState.value = PartEditorState(stockInput = "0")
    }

    fun openEditPart(part: PartItem) {
        bannerError.value = null
        editorState.value = PartEditorState(
            editingPartId = part.id,
            name = part.name,
            retailPriceInput = part.unitPricePkr.toString(),
            costPriceInput = part.costPricePkr?.toString().orEmpty(),
            stockInput = part.stockQty.toString(),
            sku = part.sku,
            aliases = part.aliases,
        )
    }

    fun closeEditor() {
        editorState.value = null
        showRemoveConfirm.value = false
    }

    fun onEditorNameChange(value: String) {
        editorState.update { it?.copy(name = value, nameError = null) }
    }

    fun onEditorRetailPriceChange(value: String) {
        editorState.update {
            it?.copy(
                retailPriceInput = value,
                retailPriceError = validateRequiredWholeNumber(value, "Retail price"),
            )
        }
    }

    fun onEditorCostPriceChange(value: String) {
        editorState.update {
            it?.copy(
                costPriceInput = value,
                costPriceError = validateOptionalWholeNumber(value, "Cost price"),
            )
        }
    }

    fun onEditorStockChange(value: String) {
        editorState.update {
            it?.copy(
                stockInput = value,
                stockError = validateOptionalWholeNumber(value, "Stock"),
            )
        }
    }

    fun onEditorSkuChange(value: String) {
        editorState.update { it?.copy(sku = value, skuError = null) }
    }

    fun onEditorAliasInputChange(value: String) {
        editorState.update { it?.copy(aliasInput = value) }
    }

    fun addAliasFromInput() {
        editorState.update { state ->
            if (state == null) return@update null
            val normalized = state.aliasInput.trim().lowercase(Locale.ROOT)
            if (normalized.isEmpty()) {
                state.copy(aliasInput = "")
            } else if (state.aliases.contains(normalized)) {
                state.copy(aliasInput = "")
            } else {
                state.copy(aliases = state.aliases + normalized, aliasInput = "")
            }
        }
    }

    fun removeAlias(alias: String) {
        editorState.update { state ->
            state?.copy(aliases = state.aliases - alias)
        }
    }

    fun saveEditorPart() {
        val shopId = activeShopId.value ?: return
        val state = editorState.value ?: return

        val trimmedName = state.name.trim()
        val nameErr = if (trimmedName.isEmpty()) "Part name is required." else null
        val retailErr = validateRequiredWholeNumber(state.retailPriceInput, "Retail price")
        val costErr = validateOptionalWholeNumber(state.costPriceInput, "Cost price")
        val stockErr = validateOptionalWholeNumber(state.stockInput, "Stock")

        if (nameErr != null || retailErr != null || costErr != null || stockErr != null) {
            editorState.value = state.copy(
                nameError = nameErr,
                retailPriceError = retailErr,
                costPriceError = costErr,
                stockError = stockErr,
            )
            return
        }

        val retailPrice = state.retailPriceInput.trim().toLong()
        val costPrice = state.costPriceInput.trim().takeIf { it.isNotEmpty() }?.toLong()
        val stockQty = state.stockInput.trim().takeIf { it.isNotEmpty() }?.toInt() ?: 0

        editorState.value = state.copy(isSaving = true, nameError = null, skuError = null)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    partsRepository.savePart(
                        id = state.editingPartId ?: 0L,
                        shopId = shopId,
                        name = trimmedName,
                        retailPricePkr = retailPrice,
                        costPricePkr = costPrice,
                        stockQty = stockQty,
                        sku = state.sku,
                        aliases = state.aliases,
                    )
                }
                editorState.value = null
            } catch (e: DuplicatePartNameException) {
                editorState.update {
                    it?.copy(isSaving = false, nameError = e.message)
                }
            } catch (e: DuplicateSkuException) {
                editorState.update {
                    it?.copy(isSaving = false, skuError = e.message)
                }
            } catch (e: IllegalArgumentException) {
                editorState.update {
                    it?.copy(isSaving = false, nameError = e.message ?: "Could not save part.")
                }
            }
        }
    }

    fun requestRemovePart() {
        if (editorState.value?.editingPartId != null) {
            showRemoveConfirm.value = true
        }
    }

    fun cancelRemovePart() {
        showRemoveConfirm.value = false
    }

    fun confirmRemovePart() {
        val partId = editorState.value?.editingPartId ?: return
        showRemoveConfirm.value = false
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                partsRepository.deactivatePart(partId)
            }
            editorState.value = null
        }
    }

    fun loadCsvForPreview(csvText: String) {
        val shopId = activeShopId.value ?: return
        bannerError.value = null
        isPreparingCsv.value = true
        viewModelScope.launch {
            try {
                val preview = withContext(Dispatchers.IO) {
                    partsRepository.prepareCsvImportPreview(shopId, csvText)
                }
                csvImportState.value = CsvImportUiState(preview = preview)
            } catch (e: Exception) {
                bannerError.value = e.message ?: "Failed to read CSV file."
            } finally {
                isPreparingCsv.value = false
            }
        }
    }

    fun showCsvReadError(message: String) {
        bannerError.value = message
    }

    fun selectCsvConflictStrategy(strategy: CsvConflictStrategy) {
        csvImportState.update { it?.copy(strategy = strategy) }
    }

    fun cancelCsvPreview() {
        csvImportState.value = null
    }

    fun confirmCsvImport() {
        val shopId = activeShopId.value ?: return
        val importState = csvImportState.value ?: return
        if (importState.preview.validRows.isEmpty()) return

        csvImportState.value = importState.copy(isImporting = true)
        viewModelScope.launch {
            try {
                val summary = withContext(Dispatchers.IO) {
                    partsRepository.importCsvParts(
                        shopId = shopId,
                        rows = importState.preview.validRows,
                        strategy = importState.strategy,
                    )
                }
                csvImportState.value = null
                csvImportSummary.value = summary
            } catch (e: Exception) {
                csvImportState.update { it?.copy(isImporting = false) }
                bannerError.value = e.message ?: "Failed to import CSV."
            }
        }
    }

    fun dismissCsvSummary() {
        csvImportSummary.value = null
    }

    private fun validateRequiredWholeNumber(raw: String, label: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "$label is required."
        return validateDigitsOnlyNonNegative(trimmed, label)
    }

    private fun validateOptionalWholeNumber(raw: String, label: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return validateDigitsOnlyNonNegative(trimmed, label)
    }

    private fun validateDigitsOnlyNonNegative(trimmed: String, label: String): String? {
        if (trimmed.startsWith("-")) {
            return "$label cannot be negative."
        }
        if (!trimmed.all { it.isDigit() }) {
            return "$label must be a whole number (digits only, no letters or decimals)."
        }
        val parsed = trimmed.toLongOrNull()
        if (parsed == null || parsed > Int.MAX_VALUE && label == "Stock") {
            return "$label is too large."
        }
        return null
    }

    class Factory(
        private val partsRepository: PartsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PartsViewModel::class.java)) {
                return PartsViewModel(partsRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
