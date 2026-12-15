package com.nmautos.billing.data.repository

import androidx.room.withTransaction
import com.nmautos.billing.data.db.AppDatabase
import com.nmautos.billing.data.db.PartAliasDao
import com.nmautos.billing.data.db.PartAliasEntity
import com.nmautos.billing.data.db.PartDao
import com.nmautos.billing.data.db.PartEntity
import com.nmautos.billing.data.db.PartWithAliases
import com.nmautos.billing.domain.CsvConflictStrategy
import com.nmautos.billing.domain.CsvImportPreview
import com.nmautos.billing.domain.CsvImportSummary
import com.nmautos.billing.domain.CsvPartsParser
import com.nmautos.billing.domain.CsvRowError
import com.nmautos.billing.domain.PartItem
import com.nmautos.billing.domain.ParsedCsvPartRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

class DuplicateSkuException(val sku: String) : IllegalArgumentException(
    "A part with SKU '$sku' already exists in this shop."
)

class DuplicatePartNameException(val partName: String) : IllegalArgumentException(
    "A part named '$partName' already exists in this shop."
)

class PartsRepository(
    private val db: AppDatabase,
    private val partDao: PartDao,
    private val partAliasDao: PartAliasDao,
    private val csvParser: CsvPartsParser = CsvPartsParser(),
) {
    fun observeActiveParts(shopId: Long): Flow<List<PartItem>> =
        partDao.observeActivePartsWithAliases(shopId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun savePart(
        id: Long,
        shopId: Long,
        name: String,
        retailPricePkr: Long,
        costPricePkr: Long?,
        stockQty: Int,
        sku: String,
        aliases: List<String>,
    ): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Part name is required." }
        require(retailPricePkr >= 0L) { "Retail price cannot be negative." }
        require(stockQty >= 0) { "Stock cannot be negative." }
        if (costPricePkr != null) {
            require(costPricePkr >= 0L) { "Cost price cannot be negative." }
        }

        val duplicateByName = partDao.findActiveByNameInShop(
            shopId = shopId,
            name = trimmedName,
            excludePartId = id,
        )
        if (duplicateByName != null) {
            throw DuplicatePartNameException(trimmedName)
        }

        val normalizedSku = sku.trim()
        if (normalizedSku.isNotEmpty()) {
            val duplicateBySku = partDao.findBySkuInShop(
                shopId = shopId,
                sku = normalizedSku,
                excludePartId = id,
            )
            if (duplicateBySku != null) {
                throw DuplicateSkuException(normalizedSku)
            }
        }

        val normalizedAliases = aliases
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()

        val now = System.currentTimeMillis()
        return db.withTransaction {
            val savedId = if (id == 0L) {
                partDao.insert(
                    PartEntity(
                        shopId = shopId,
                        sku = normalizedSku,
                        name = trimmedName,
                        unitPricePkr = retailPricePkr,
                        costPricePkr = costPricePkr,
                        stockQty = stockQty,
                        isActive = true,
                        updatedAt = now,
                    )
                )
            } else {
                val existing = partDao.getPartById(id)
                val updated = (existing ?: PartEntity(shopId = shopId, name = trimmedName, unitPricePkr = retailPricePkr))
                    .copy(
                        id = id,
                        shopId = shopId,
                        sku = normalizedSku,
                        name = trimmedName,
                        unitPricePkr = retailPricePkr,
                        costPricePkr = costPricePkr,
                        stockQty = stockQty,
                        isActive = true,
                        updatedAt = now,
                    )
                partDao.update(updated)
                partAliasDao.deleteAliasesForPart(id)
                id
            }

            if (normalizedAliases.isNotEmpty()) {
                partAliasDao.insertAll(
                    normalizedAliases.map { alias ->
                        PartAliasEntity(partId = savedId, alias = alias)
                    }
                )
            }
            savedId
        }
    }

    suspend fun deactivatePart(partId: Long) {
        partDao.deactivatePart(partId = partId, updatedAt = System.currentTimeMillis())
    }

    suspend fun prepareCsvImportPreview(shopId: Long, csvContent: String): CsvImportPreview {
        val parseResult = csvParser.parse(csvContent)
        val existingParts = partDao.getActivePartsByShopOnce(shopId)
        val existingByName = existingParts.associateBy { it.name.trim().lowercase(Locale.ROOT) }
        val existingBySku = existingParts
            .filter { it.sku.isNotBlank() }
            .associateBy { it.sku.trim() }

        val importableRows = mutableListOf<ParsedCsvPartRow>()
        val allErrors = parseResult.errors.toMutableList()
        var existingMatchCount = 0
        var newCount = 0

        for (row in parseResult.validRows) {
            val nameKey = row.name.trim().lowercase(Locale.ROOT)
            val existingNameMatch = existingByName[nameKey]
            if (existingNameMatch != null) {
                existingMatchCount += 1
                importableRows.add(row)
            } else {
                val skuConflict = if (row.sku.isNotEmpty()) existingBySku[row.sku] else null
                if (skuConflict != null) {
                    allErrors.add(
                        CsvRowError(
                            rowNumber = row.rowNumber,
                            rawPreview = "${row.name} (${row.sku})",
                            reason = "part_code '${row.sku}' already exists on '${skuConflict.name}'",
                        )
                    )
                } else {
                    newCount += 1
                    importableRows.add(row)
                }
            }
        }

        return CsvImportPreview(
            validRows = importableRows,
            errors = allErrors.sortedBy { it.rowNumber },
            existingMatchCount = existingMatchCount,
            newCount = newCount,
        )
    }

    suspend fun importCsvParts(
        shopId: Long,
        rows: List<ParsedCsvPartRow>,
        strategy: CsvConflictStrategy,
    ): CsvImportSummary {
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val existingParts = partDao.getActivePartsByShopOnce(shopId)
            val existingByName = existingParts.associateBy { it.name.trim().lowercase(Locale.ROOT) }
            val existingBySku = existingParts
                .filter { it.sku.isNotBlank() }
                .associateBy { it.sku.trim() }

            val toInsert = mutableListOf<ParsedCsvPartRow>()
            var updatedCount = 0
            var skippedCount = 0

            for (row in rows) {
                val nameKey = row.name.trim().lowercase(Locale.ROOT)
                val existing = existingByName[nameKey]
                if (existing != null) {
                    when (strategy) {
                        CsvConflictStrategy.SKIP_EXISTING -> {
                            skippedCount += 1
                        }
                        CsvConflictStrategy.UPDATE_PRICES_OF_EXISTING -> {
                            partDao.update(
                                existing.copy(
                                    unitPricePkr = row.retailPricePkr,
                                    updatedAt = now,
                                )
                            )
                            updatedCount += 1
                        }
                    }
                } else {
                    val skuConflict = row.sku.isNotEmpty() && existingBySku.containsKey(row.sku)
                    if (skuConflict) {
                        skippedCount += 1
                    } else {
                        toInsert.add(row)
                    }
                }
            }

            if (toInsert.isNotEmpty()) {
                val insertedIds = partDao.insertAll(
                    toInsert.map { row ->
                        PartEntity(
                            shopId = shopId,
                            sku = row.sku,
                            name = row.name,
                            unitPricePkr = row.retailPricePkr,
                            costPricePkr = null,
                            stockQty = 0,
                            isActive = true,
                            updatedAt = now,
                        )
                    }
                )

                val aliasEntities = buildList {
                    toInsert.forEachIndexed { index, row ->
                        val newPartId = insertedIds[index]
                        row.aliases.forEach { alias ->
                            add(PartAliasEntity(partId = newPartId, alias = alias))
                        }
                    }
                }
                if (aliasEntities.isNotEmpty()) {
                    partAliasDao.insertAll(aliasEntities)
                }
            }

            CsvImportSummary(
                addedCount = toInsert.size,
                updatedCount = updatedCount,
                skippedCount = skippedCount,
            )
        }
    }

    private fun PartWithAliases.toDomain(): PartItem = PartItem(
        id = part.id,
        shopId = part.shopId,
        name = part.name,
        sku = part.sku,
        unitPricePkr = part.unitPricePkr,
        costPricePkr = part.costPricePkr,
        stockQty = part.stockQty,
        isActive = part.isActive,
        updatedAt = part.updatedAt,
        aliases = aliases.map { it.alias }.sorted(),
    )
}
