package com.nmautos.billing.domain

import java.math.BigDecimal

data class Shop(
    val id: Long,
    val name: String,
    val prefix: String,
    val nextBillNumber: Int,
    val seqYear: Int,
)

data class LineItemInput(
    val unitPricePkr: Long,
    val quantity: Int,
    val costPricePkr: Long? = null,
    val itemName: String = "",
)

data class RetailTotal(
    val subtotalPkr: Long,
    val discountPkr: Long,
    val additionPkr: Long = 0L,
    val totalPkr: Long,
)

data class ContractTotal(
    val subtotalPkr: Long,
    val discountPkr: Long,
    val taxableAmountPkr: Long,
    val gstPercent: BigDecimal,
    val gstAmountPkr: Long,
    val totalPkr: Long,
)

data class MarginItemStatus(
    val itemName: String,
    val quantity: Int,
    val marginPkr: Long?,
    val note: String? = null,
)

data class MarginResult(
    val marginPkr: Long,
    val includedItemCount: Int,
    val costMissingCount: Int,
    val statusMessage: String?,
    val itemStatuses: List<MarginItemStatus>,
) {
    val hasMissingCost: Boolean get() = costMissingCount > 0
}

data class PartItem(
    val id: Long,
    val shopId: Long,
    val name: String,
    val sku: String,
    val unitPricePkr: Long,
    val costPricePkr: Long?,
    val stockQty: Int,
    val isActive: Boolean,
    val updatedAt: Long,
    val aliases: List<String>,
)

data class ParsedCsvPartRow(
    val rowNumber: Int,
    val name: String,
    val aliases: List<String>,
    val retailPricePkr: Long,
    val sku: String,
)

data class CsvRowError(
    val rowNumber: Int,
    val rawPreview: String,
    val reason: String,
)

data class CsvParseResult(
    val validRows: List<ParsedCsvPartRow>,
    val errors: List<CsvRowError>,
)

enum class CsvConflictStrategy {
    SKIP_EXISTING,
    UPDATE_PRICES_OF_EXISTING,
}

data class CsvImportPreview(
    val validRows: List<ParsedCsvPartRow>,
    val errors: List<CsvRowError>,
    val existingMatchCount: Int,
    val newCount: Int,
)

data class CsvImportSummary(
    val addedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
)
