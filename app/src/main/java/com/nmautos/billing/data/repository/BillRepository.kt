package com.nmautos.billing.data.repository

import androidx.room.withTransaction
import com.nmautos.billing.data.db.AppDatabase
import com.nmautos.billing.data.db.BillDao
import com.nmautos.billing.data.db.BillEntity
import com.nmautos.billing.data.db.BillItemDao
import com.nmautos.billing.data.db.BillItemEntity
import com.nmautos.billing.data.db.BillStatus
import com.nmautos.billing.data.db.PartDao
import com.nmautos.billing.data.db.PartEntity
import com.nmautos.billing.data.db.PartWithAliases
import com.nmautos.billing.data.db.ShopDao
import com.nmautos.billing.domain.LineItemInput
import com.nmautos.billing.domain.MoneyCalculator
import com.nmautos.billing.domain.PartItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.Locale

data class BillItemDraft(
    val partId: Long?,
    val partName: String,
    val unitPricePkr: Long,
    val costPricePkr: Long?,
    val quantity: Int,
)

sealed class SavePartToInventoryResult {
    data class Created(val partId: Long) : SavePartToInventoryResult()
    data class AlreadyExists(val existingPartId: Long) : SavePartToInventoryResult()
}

class BillRepository(
    private val db: AppDatabase,
    private val billDao: BillDao,
    private val billItemDao: BillItemDao,
    private val shopDao: ShopDao,
    private val partDao: PartDao,
    private val moneyCalculator: MoneyCalculator = MoneyCalculator(),
) {
    fun observeActiveParts(shopId: Long): Flow<List<PartItem>> =
        partDao.observeActivePartsWithAliases(shopId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun saveCustomPartToInventory(
        shopId: Long,
        name: String,
        sellingPricePkr: Long,
        purchasePricePkr: Long?,
    ): SavePartToInventoryResult {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Part name is required." }
        require(sellingPricePkr >= 0L) { "Selling price cannot be negative." }
        if (purchasePricePkr != null) {
            require(purchasePricePkr >= 0L) { "Purchase price cannot be negative." }
        }

        return db.withTransaction {
            val existing = partDao.findActiveByName(shopId = shopId, name = trimmedName)
            if (existing != null) {
                SavePartToInventoryResult.AlreadyExists(existing.id)
            } else {
                val newId = partDao.insert(
                    PartEntity(
                        shopId = shopId,
                        name = trimmedName,
                        sku = "",
                        unitPricePkr = sellingPricePkr,
                        costPricePkr = purchasePricePkr,
                        stockQty = 0,
                        isActive = true,
                        updatedAt = System.currentTimeMillis(),
                    )
                )
                SavePartToInventoryResult.Created(newId)
            }
        }
    }

    suspend fun saveRetailDraft(
        draftBillId: Long?,
        shopId: Long,
        customerName: String,
        discountPkr: Long,
        additionPkr: Long,
        laborPkr: Long?,
        items: List<BillItemDraft>,
    ): Long {
        require(items.isNotEmpty()) { "Cannot save a bill with zero items." }
        if (laborPkr != null) {
            require(laborPkr >= 0L) { "Labor cannot be negative." }
        }

        val lineInputs = items.map {
            LineItemInput(
                unitPricePkr = it.unitPricePkr,
                quantity = it.quantity,
                costPricePkr = it.costPricePkr,
                itemName = it.partName,
            )
        }
        val totals = moneyCalculator.calculateRetailTotal(
            items = lineInputs,
            discountPkr = discountPkr,
            additionPkr = additionPkr,
            laborPkr = laborPkr ?: 0L,
        )
        val marginResult = moneyCalculator.calculateMargin(lineInputs)
        val costSubtotal = if (!marginResult.hasMissingCost) {
            items.sumOf { Math.multiplyExact(it.quantity.toLong(), it.costPricePkr ?: 0L) }
        } else {
            null
        }
        val marginTotal = if (!marginResult.hasMissingCost) marginResult.marginPkr else null

        val now = System.currentTimeMillis()
        val normalizedCustomer = customerName.trim().ifEmpty { DEFAULT_CUSTOMER_NAME }

        return db.withTransaction {
            val existing = draftBillId?.let { billDao.getBillById(it) }
            if (existing != null && existing.status == BillStatus.FINAL) {
                throw IllegalStateException("Finalized bills cannot be edited.")
            }

            val billId = if (existing == null) {
                billDao.insert(
                    BillEntity(
                        shopId = shopId,
                        billNumber = null,
                        billType = BILL_TYPE_RETAIL,
                        status = BillStatus.DRAFT,
                        customerName = normalizedCustomer,
                        subtotalPkr = totals.subtotalPkr,
                        discountPkr = totals.discountPkr,
                        additionPkr = totals.additionPkr,
                        laborPkr = laborPkr,
                        gstPercent = 0.0,
                        gstAmountPkr = 0L,
                        totalPkr = totals.totalPkr,
                        costSubtotalPkr = costSubtotal,
                        marginTotalPkr = marginTotal,
                        createdAt = now,
                        finalizedAt = null,
                    )
                )
            } else {
                billDao.update(
                    existing.copy(
                        customerName = normalizedCustomer,
                        subtotalPkr = totals.subtotalPkr,
                        discountPkr = totals.discountPkr,
                        additionPkr = totals.additionPkr,
                        laborPkr = laborPkr,
                        totalPkr = totals.totalPkr,
                        costSubtotalPkr = costSubtotal,
                        marginTotalPkr = marginTotal,
                    )
                )
                billItemDao.deleteItemsForBill(existing.id)
                existing.id
            }

            billItemDao.insertAll(items.toEntities(billId))
            billId
        }
    }

    suspend fun finalizeRetailBill(
        draftBillId: Long?,
        shopId: Long,
        customerName: String,
        discountPkr: Long,
        additionPkr: Long,
        laborPkr: Long?,
        items: List<BillItemDraft>,
    ): String {
        require(items.isNotEmpty()) { "Cannot finalize a bill with zero items." }
        if (laborPkr != null) {
            require(laborPkr >= 0L) { "Labor cannot be negative." }
        }

        val lineInputs = items.map {
            LineItemInput(
                unitPricePkr = it.unitPricePkr,
                quantity = it.quantity,
                costPricePkr = it.costPricePkr,
                itemName = it.partName,
            )
        }
        val totals = moneyCalculator.calculateRetailTotal(
            items = lineInputs,
            discountPkr = discountPkr,
            additionPkr = additionPkr,
            laborPkr = laborPkr ?: 0L,
        )
        val marginResult = moneyCalculator.calculateMargin(lineInputs)
        val costSubtotal = if (!marginResult.hasMissingCost) {
            items.sumOf { Math.multiplyExact(it.quantity.toLong(), it.costPricePkr ?: 0L) }
        } else {
            null
        }
        val marginTotal = if (!marginResult.hasMissingCost) marginResult.marginPkr else null

        val now = System.currentTimeMillis()
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val normalizedCustomer = customerName.trim().ifEmpty { DEFAULT_CUSTOMER_NAME }

        return db.withTransaction {
            val existing = draftBillId?.let { billDao.getBillById(it) }
            if (existing != null && existing.status == BillStatus.FINAL) {
                throw IllegalStateException("Finalized bills cannot be edited.")
            }

            val shop = shopDao.getShopById(shopId)
                ?: throw IllegalStateException("Active shop not found.")

            val assignedSeq = if (shop.seqYear != currentYear) {
                1
            } else {
                shop.nextBillNumber.coerceAtLeast(1)
            }

            val generatedBillNumber = String.format(
                Locale.US,
                "%s-%04d-%04d",
                shop.prefix,
                currentYear,
                assignedSeq,
            )

            shopDao.updateBillSequence(
                shopId = shop.id,
                nextBillNumber = assignedSeq + 1,
                seqYear = currentYear,
            )

            val billId = if (existing == null) {
                billDao.insert(
                    BillEntity(
                        shopId = shopId,
                        billNumber = generatedBillNumber,
                        billType = BILL_TYPE_RETAIL,
                        status = BillStatus.FINAL,
                        customerName = normalizedCustomer,
                        subtotalPkr = totals.subtotalPkr,
                        discountPkr = totals.discountPkr,
                        additionPkr = totals.additionPkr,
                        laborPkr = laborPkr,
                        gstPercent = 0.0,
                        gstAmountPkr = 0L,
                        totalPkr = totals.totalPkr,
                        costSubtotalPkr = costSubtotal,
                        marginTotalPkr = marginTotal,
                        createdAt = now,
                        finalizedAt = now,
                    )
                )
            } else {
                billDao.update(
                    existing.copy(
                        billNumber = generatedBillNumber,
                        status = BillStatus.FINAL,
                        customerName = normalizedCustomer,
                        subtotalPkr = totals.subtotalPkr,
                        discountPkr = totals.discountPkr,
                        additionPkr = totals.additionPkr,
                        laborPkr = laborPkr,
                        totalPkr = totals.totalPkr,
                        costSubtotalPkr = costSubtotal,
                        marginTotalPkr = marginTotal,
                        finalizedAt = now,
                    )
                )
                billItemDao.deleteItemsForBill(existing.id)
                existing.id
            }

            billItemDao.insertAll(items.toEntities(billId))
            generatedBillNumber
        }
    }

    private fun List<BillItemDraft>.toEntities(billId: Long): List<BillItemEntity> =
        map { item ->
            BillItemEntity(
                billId = billId,
                partId = item.partId,
                partNameSnapshot = item.partName,
                unitPricePkr = item.unitPricePkr,
                costPriceSnapshotPkr = item.costPricePkr,
                quantity = item.quantity,
                lineTotalPkr = moneyCalculator.calculateLineTotal(item.unitPricePkr, item.quantity),
            )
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

    companion object {
        const val BILL_TYPE_RETAIL = "RETAIL"
        const val DEFAULT_CUSTOMER_NAME = "Walk-in Customer"
    }
}
