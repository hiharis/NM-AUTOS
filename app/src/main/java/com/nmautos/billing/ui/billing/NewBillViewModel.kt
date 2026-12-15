package com.nmautos.billing.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nmautos.billing.data.repository.BillItemDraft
import com.nmautos.billing.data.repository.BillRepository
import com.nmautos.billing.data.repository.SavePartToInventoryResult
import com.nmautos.billing.domain.LineItemInput
import com.nmautos.billing.domain.MoneyCalculator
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BillLineUiItem(
    val lineId: Long,
    val partId: Long?,
    val partName: String,
    val unitPricePkr: Long,
    val costPricePkr: Long?,
    val quantity: Int,
    val lineTotalPkr: Long,
)

data class PendingInventorySave(
    val lineId: Long,
    val name: String,
    val sellingPricePkr: Long,
    val purchasePricePkr: Long?,
)

data class NewBillUiState(
    val customerName: String = BillRepository.DEFAULT_CUSTOMER_NAME,
    val dateText: String = formatBillDate(),
    val items: List<BillLineUiItem> = emptyList(),
    val laborInput: String = "",
    val discountInput: String = "",
    val additionInput: String = "",
    val laborError: String? = null,
    val discountError: String? = null,
    val additionError: String? = null,
    val subtotalPkr: Long = 0L,
    val totalPkr: Long = 0L,
    val showItemPicker: Boolean = false,
    val itemSearchQuery: String = "",
    val totalShopPartsCount: Int = 0,
    val filteredParts: List<PartItem> = emptyList(),
    val pendingInventorySave: PendingInventorySave? = null,
    val isSavingToInventory: Boolean = false,
    val alreadyInInventoryNotice: Boolean = false,
    val draftBillId: Long? = null,
    val isSaving: Boolean = false,
    val draftSavedNotice: Boolean = false,
    val finalizedBillNumber: String? = null,
    val errorMessage: String? = null,
) {
    val canSubmit: Boolean
        get() = items.isNotEmpty() && !isSaving && laborError == null && discountError == null && additionError == null
}

private fun formatBillDate(): String =
    SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())

@OptIn(ExperimentalCoroutinesApi::class)
class NewBillViewModel(
    private val billRepository: BillRepository,
    private val moneyCalculator: MoneyCalculator = MoneyCalculator(),
) : ViewModel() {

    private val activeShopId = MutableStateFlow<Long?>(null)
    private val itemSearchQuery = MutableStateFlow("")
    private val formState = MutableStateFlow(NewBillUiState())
    private var nextLineId = 1L

    private val shopPartsFlow = activeShopId.flatMapLatest { shopId ->
        if (shopId == null) flowOf(emptyList()) else billRepository.observeActiveParts(shopId)
    }

    val uiState: StateFlow<NewBillUiState> = combine(
        formState,
        shopPartsFlow,
        itemSearchQuery,
    ) { form, parts, query ->
        val filtered = PartsSearch.filterAndRank(parts, query)
        form.copy(
            itemSearchQuery = query,
            totalShopPartsCount = parts.size,
            filteredParts = filtered,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NewBillUiState(),
    )

    fun setActiveShopId(shopId: Long?) {
        if (activeShopId.value != shopId) {
            activeShopId.value = shopId
            itemSearchQuery.value = ""
            formState.value = NewBillUiState(dateText = formatBillDate())
        }
    }

    fun onCustomerNameChange(value: String) {
        formState.update { it.copy(customerName = value, draftSavedNotice = false, errorMessage = null) }
    }

    fun onLaborChange(value: String) {
        val error = validateOptionalWholeNumber(value, "Labor cost")
        formState.update { state ->
            recalculateTotals(state.copy(laborInput = value, laborError = error, draftSavedNotice = false))
        }
    }

    fun onDiscountChange(value: String) {
        val error = validateOptionalWholeNumber(value, "Discount")
        formState.update { state ->
            recalculateTotals(state.copy(discountInput = value, discountError = error, draftSavedNotice = false))
        }
    }

    fun onAdditionChange(value: String) {
        val error = validateOptionalWholeNumber(value, "Addition")
        formState.update { state ->
            recalculateTotals(state.copy(additionInput = value, additionError = error, draftSavedNotice = false))
        }
    }

    fun openItemPicker() {
        itemSearchQuery.value = ""
        formState.update {
            it.copy(
                showItemPicker = true,
                alreadyInInventoryNotice = false,
                errorMessage = null,
            )
        }
    }

    fun closeItemPicker() {
        formState.update { it.copy(showItemPicker = false) }
    }

    fun onItemSearchQueryChange(query: String) {
        itemSearchQuery.value = query
    }

    fun addPartToBill(part: PartItem) {
        formState.update { state ->
            val existingIndex = state.items.indexOfFirst { it.partId == part.id }
            val updatedItems = if (existingIndex >= 0) {
                state.items.mapIndexed { index, item ->
                    if (index == existingIndex) {
                        val newQty = item.quantity + 1
                        item.copy(
                            quantity = newQty,
                            lineTotalPkr = moneyCalculator.calculateLineTotal(item.unitPricePkr, newQty),
                        )
                    } else {
                        item
                    }
                }
            } else {
                state.items + BillLineUiItem(
                    lineId = nextLineId++,
                    partId = part.id,
                    partName = part.name,
                    unitPricePkr = part.unitPricePkr,
                    costPricePkr = part.costPricePkr,
                    quantity = 1,
                    lineTotalPkr = moneyCalculator.calculateLineTotal(part.unitPricePkr, 1),
                )
            }
            recalculateTotals(
                state.copy(
                    items = updatedItems,
                    draftSavedNotice = false,
                    alreadyInInventoryNotice = false,
                    errorMessage = null,
                )
            )
        }
    }

    fun decrementPartInBill(partId: Long) {
        formState.update { state ->
            val existingIndex = state.items.indexOfFirst { it.partId == partId }
            if (existingIndex < 0) return@update state
            val existing = state.items[existingIndex]
            val updatedItems = if (existing.quantity > 1) {
                val newQty = existing.quantity - 1
                state.items.mapIndexed { index, item ->
                    if (index == existingIndex) {
                        item.copy(
                            quantity = newQty,
                            lineTotalPkr = moneyCalculator.calculateLineTotal(item.unitPricePkr, newQty),
                        )
                    } else {
                        item
                    }
                }
            } else {
                state.items.filterIndexed { index, _ -> index != existingIndex }
            }
            recalculateTotals(
                state.copy(
                    items = updatedItems,
                    draftSavedNotice = false,
                    alreadyInInventoryNotice = false,
                    errorMessage = null,
                )
            )
        }
    }

    fun addCustomItem(
        name: String,
        quantity: Int,
        sellingPricePkr: Long,
        purchasePricePkr: Long?,
    ) {
        val trimmedName = name.trim()
        val assignedLineId = nextLineId++
        formState.update { state ->
            val newLine = BillLineUiItem(
                lineId = assignedLineId,
                partId = null,
                partName = trimmedName,
                unitPricePkr = sellingPricePkr,
                costPricePkr = purchasePricePkr,
                quantity = quantity,
                lineTotalPkr = moneyCalculator.calculateLineTotal(sellingPricePkr, quantity),
            )
            recalculateTotals(
                state.copy(
                    items = state.items + newLine,
                    pendingInventorySave = PendingInventorySave(
                        lineId = assignedLineId,
                        name = trimmedName,
                        sellingPricePkr = sellingPricePkr,
                        purchasePricePkr = purchasePricePkr,
                    ),
                    draftSavedNotice = false,
                    alreadyInInventoryNotice = false,
                    errorMessage = null,
                )
            )
        }
    }

    fun dismissSaveToInventory() {
        formState.update { it.copy(pendingInventorySave = null) }
    }

    fun confirmSaveToInventory() {
        val shopId = activeShopId.value ?: return
        val pending = formState.value.pendingInventorySave ?: return
        if (formState.value.isSavingToInventory) return

        formState.update { it.copy(isSavingToInventory = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    billRepository.saveCustomPartToInventory(
                        shopId = shopId,
                        name = pending.name,
                        sellingPricePkr = pending.sellingPricePkr,
                        purchasePricePkr = pending.purchasePricePkr,
                    )
                }
                val linkedPartId = when (result) {
                    is SavePartToInventoryResult.Created -> result.partId
                    is SavePartToInventoryResult.AlreadyExists -> result.existingPartId
                }
                val alreadyExists = result is SavePartToInventoryResult.AlreadyExists
                formState.update { state ->
                    val updatedItems = state.items.map { item ->
                        if (item.lineId == pending.lineId) {
                            item.copy(partId = linkedPartId)
                        } else {
                            item
                        }
                    }
                    state.copy(
                        items = updatedItems,
                        pendingInventorySave = null,
                        isSavingToInventory = false,
                        alreadyInInventoryNotice = alreadyExists,
                    )
                }
            } catch (e: Exception) {
                formState.update {
                    it.copy(
                        pendingInventorySave = null,
                        isSavingToInventory = false,
                        errorMessage = e.message ?: "Could not save part to inventory.",
                    )
                }
            }
        }
    }

    fun incrementQty(lineId: Long) {
        formState.update { state ->
            val updatedItems = state.items.map { item ->
                if (item.lineId == lineId) {
                    val newQty = item.quantity + 1
                    item.copy(
                        quantity = newQty,
                        lineTotalPkr = moneyCalculator.calculateLineTotal(item.unitPricePkr, newQty),
                    )
                } else {
                    item
                }
            }
            recalculateTotals(
                state.copy(
                    items = updatedItems,
                    draftSavedNotice = false,
                    alreadyInInventoryNotice = false,
                )
            )
        }
    }

    fun decrementQty(lineId: Long) {
        formState.update { state ->
            val updatedItems = state.items.map { item ->
                if (item.lineId == lineId && item.quantity > 1) {
                    val newQty = item.quantity - 1
                    item.copy(
                        quantity = newQty,
                        lineTotalPkr = moneyCalculator.calculateLineTotal(item.unitPricePkr, newQty),
                    )
                } else {
                    item
                }
            }
            recalculateTotals(
                state.copy(
                    items = updatedItems,
                    draftSavedNotice = false,
                    alreadyInInventoryNotice = false,
                )
            )
        }
    }

    fun removeItem(lineId: Long) {
        formState.update { state ->
            val updatedItems = state.items.filterNot { it.lineId == lineId }
            recalculateTotals(
                state.copy(
                    items = updatedItems,
                    draftSavedNotice = false,
                    alreadyInInventoryNotice = false,
                )
            )
        }
    }

    fun saveDraft() {
        val shopId = activeShopId.value ?: return
        val state = formState.value
        if (!state.canSubmit) return

        val discount = state.discountInput.trim().takeIf { it.isNotEmpty() }?.toLong() ?: 0L
        val addition = state.additionInput.trim().takeIf { it.isNotEmpty() }?.toLong() ?: 0L
        val labor = state.laborInput.trim().takeIf { it.isNotEmpty() }?.toLong()
        val draftItems = state.items.toDrafts()

        formState.update { it.copy(isSaving = true, draftSavedNotice = false, errorMessage = null) }
        viewModelScope.launch {
            try {
                val savedId = withContext(Dispatchers.IO) {
                    billRepository.saveRetailDraft(
                        draftBillId = state.draftBillId,
                        shopId = shopId,
                        customerName = state.customerName,
                        discountPkr = discount,
                        additionPkr = addition,
                        laborPkr = labor,
                        items = draftItems,
                    )
                }
                formState.update {
                    it.copy(
                        draftBillId = savedId,
                        isSaving = false,
                        draftSavedNotice = true,
                    )
                }
            } catch (e: Exception) {
                formState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message ?: "Could not save draft.",
                    )
                }
            }
        }
    }

    fun finalizeBill() {
        val shopId = activeShopId.value ?: return
        val state = formState.value
        if (!state.canSubmit) return

        val discount = state.discountInput.trim().takeIf { it.isNotEmpty() }?.toLong() ?: 0L
        val addition = state.additionInput.trim().takeIf { it.isNotEmpty() }?.toLong() ?: 0L
        val labor = state.laborInput.trim().takeIf { it.isNotEmpty() }?.toLong()
        val draftItems = state.items.toDrafts()

        formState.update { it.copy(isSaving = true, draftSavedNotice = false, errorMessage = null) }
        viewModelScope.launch {
            try {
                val billNumber = withContext(Dispatchers.IO) {
                    billRepository.finalizeRetailBill(
                        draftBillId = state.draftBillId,
                        shopId = shopId,
                        customerName = state.customerName,
                        discountPkr = discount,
                        additionPkr = addition,
                        laborPkr = labor,
                        items = draftItems,
                    )
                }
                formState.update {
                    it.copy(
                        isSaving = false,
                        finalizedBillNumber = billNumber,
                    )
                }
            } catch (e: Exception) {
                formState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message ?: "Could not finalize bill.",
                    )
                }
            }
        }
    }

    private fun recalculateTotals(state: NewBillUiState): NewBillUiState {
        val discount = if (state.discountError == null) {
            state.discountInput.trim().takeIf { it.isNotEmpty() }?.toLong() ?: 0L
        } else {
            0L
        }
        val addition = if (state.additionError == null) {
            state.additionInput.trim().takeIf { it.isNotEmpty() }?.toLong() ?: 0L
        } else {
            0L
        }
        val labor = if (state.laborError == null) {
            state.laborInput.trim().takeIf { it.isNotEmpty() }?.toLong() ?: 0L
        } else {
            0L
        }
        val lineInputs = state.items.map {
            LineItemInput(
                unitPricePkr = it.unitPricePkr,
                quantity = it.quantity,
            )
        }
        val calculated = moneyCalculator.calculateRetailTotal(
            items = lineInputs,
            discountPkr = discount,
            additionPkr = addition,
            laborPkr = labor,
        )
        return state.copy(
            subtotalPkr = calculated.subtotalPkr,
            totalPkr = calculated.totalPkr,
        )
    }

    private fun validateOptionalWholeNumber(raw: String, label: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("-")) return "$label cannot be negative."
        if (!trimmed.all { it.isDigit() }) return "$label must be a whole number."
        if (trimmed.toLongOrNull() == null) return "$label is too large."
        return null
    }

    private fun List<BillLineUiItem>.toDrafts(): List<BillItemDraft> =
        map { item ->
            BillItemDraft(
                partId = item.partId,
                partName = item.partName,
                unitPricePkr = item.unitPricePkr,
                costPricePkr = item.costPricePkr,
                quantity = item.quantity,
            )
        }

    class Factory(
        private val billRepository: BillRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(NewBillViewModel::class.java)) {
                return NewBillViewModel(billRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
