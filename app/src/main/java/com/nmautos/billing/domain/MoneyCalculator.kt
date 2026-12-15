package com.nmautos.billing.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure-Kotlin monetary calculator for PKR (Pakistani Rupee) billing.
 * Uses BigDecimal with HALF_UP rounding to whole rupees and has zero Android dependencies.
 */
class MoneyCalculator {

    fun roundHalfUpToWholeRupees(amount: BigDecimal): Long {
        return amount.setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    fun roundHalfUpToWholeRupees(amount: Double): Long {
        require(amount.isFinite()) { "Amount must be finite" }
        return roundHalfUpToWholeRupees(BigDecimal.valueOf(amount))
    }

    fun calculateLineTotal(unitPricePkr: Long, quantity: Int): Long {
        require(unitPricePkr >= 0L) { "Unit price cannot be negative: $unitPricePkr" }
        require(quantity >= 0) { "Quantity cannot be negative: $quantity" }
        return Math.multiplyExact(unitPricePkr, quantity.toLong())
    }

    fun calculateLineTotal(unitPricePkr: BigDecimal, quantity: Int): Long {
        require(unitPricePkr >= BigDecimal.ZERO) { "Unit price cannot be negative: $unitPricePkr" }
        require(quantity >= 0) { "Quantity cannot be negative: $quantity" }
        val exact = unitPricePkr.multiply(BigDecimal.valueOf(quantity.toLong()))
        return roundHalfUpToWholeRupees(exact)
    }

    fun calculateRetailTotal(
        items: List<LineItemInput>,
        discountPkr: Long = 0L,
        additionPkr: Long = 0L,
        laborPkr: Long = 0L,
    ): RetailTotal {
        require(discountPkr >= 0L) { "Discount cannot be negative: $discountPkr" }
        require(additionPkr >= 0L) { "Addition cannot be negative: $additionPkr" }
        require(laborPkr >= 0L) { "Labor cannot be negative: $laborPkr" }
        var subtotal = 0L
        for (item in items) {
            subtotal = Math.addExact(subtotal, calculateLineTotal(item.unitPricePkr, item.quantity))
        }
        val total = calculateRetailTotal(
            subtotalPkr = subtotal,
            discountPkr = discountPkr,
            additionPkr = additionPkr,
            laborPkr = laborPkr,
        )
        return RetailTotal(
            subtotalPkr = subtotal,
            discountPkr = discountPkr,
            additionPkr = additionPkr,
            totalPkr = total,
        )
    }

    fun calculateRetailTotal(
        subtotalPkr: Long,
        discountPkr: Long = 0L,
        additionPkr: Long = 0L,
        laborPkr: Long = 0L,
    ): Long {
        require(subtotalPkr >= 0L) { "Subtotal cannot be negative: $subtotalPkr" }
        require(discountPkr >= 0L) { "Discount cannot be negative: $discountPkr" }
        require(additionPkr >= 0L) { "Addition cannot be negative: $additionPkr" }
        require(laborPkr >= 0L) { "Labor cannot be negative: $laborPkr" }
        val adjusted = Math.addExact(Math.addExact(subtotalPkr, additionPkr), laborPkr) - discountPkr
        return adjusted.coerceAtLeast(0L)
    }

    fun calculateContractTotalWithGst(
        items: List<LineItemInput>,
        gstPercent: BigDecimal,
        discountPkr: Long = 0L,
    ): ContractTotal {
        require(gstPercent >= BigDecimal.ZERO) { "GST percent cannot be negative: $gstPercent" }
        require(discountPkr >= 0L) { "Discount cannot be negative: $discountPkr" }

        var subtotal = 0L
        for (item in items) {
            subtotal = Math.addExact(subtotal, calculateLineTotal(item.unitPricePkr, item.quantity))
        }
        return calculateContractTotalFromSubtotal(
            subtotalPkr = subtotal,
            gstPercent = gstPercent,
            discountPkr = discountPkr,
        )
    }

    fun calculateContractTotalWithGst(
        items: List<LineItemInput>,
        gstPercent: Double = DEFAULT_GST_PERCENT,
        discountPkr: Long = 0L,
    ): ContractTotal {
        require(gstPercent.isFinite()) { "GST percent must be finite" }
        return calculateContractTotalWithGst(
            items = items,
            gstPercent = BigDecimal.valueOf(gstPercent),
            discountPkr = discountPkr,
        )
    }

    fun calculateContractTotalWithGst(
        subtotalPkr: Long,
        gstPercent: Double = DEFAULT_GST_PERCENT,
        discountPkr: Long = 0L,
    ): ContractTotal {
        require(subtotalPkr >= 0L) { "Subtotal cannot be negative: $subtotalPkr" }
        require(gstPercent.isFinite()) { "GST percent must be finite" }
        require(discountPkr >= 0L) { "Discount cannot be negative: $discountPkr" }
        return calculateContractTotalFromSubtotal(
            subtotalPkr = subtotalPkr,
            gstPercent = BigDecimal.valueOf(gstPercent),
            discountPkr = discountPkr,
        )
    }

    fun calculateMargin(items: List<LineItemInput>): MarginResult {
        var totalMargin = 0L
        var includedCount = 0
        var missingCount = 0
        val statuses = ArrayList<MarginItemStatus>(items.size)

        for (item in items) {
            require(item.unitPricePkr >= 0L) { "Unit price cannot be negative: ${item.unitPricePkr}" }
            require(item.quantity >= 0) { "Quantity cannot be negative: ${item.quantity}" }

            val cost = item.costPricePkr
            if (cost == null) {
                missingCount += 1
                statuses.add(
                    MarginItemStatus(
                        itemName = item.itemName,
                        quantity = item.quantity,
                        marginPkr = null,
                        note = COST_MISSING_MESSAGE,
                    )
                )
            } else {
                require(cost >= 0L) { "Cost price cannot be negative: $cost" }
                val itemMargin = Math.multiplyExact(item.quantity.toLong(), item.unitPricePkr - cost)
                totalMargin = Math.addExact(totalMargin, itemMargin)
                includedCount += 1
                statuses.add(
                    MarginItemStatus(
                        itemName = item.itemName,
                        quantity = item.quantity,
                        marginPkr = itemMargin,
                        note = null,
                    )
                )
            }
        }

        return MarginResult(
            marginPkr = totalMargin,
            includedItemCount = includedCount,
            costMissingCount = missingCount,
            statusMessage = if (missingCount > 0) COST_MISSING_MESSAGE else null,
            itemStatuses = statuses,
        )
    }

    private fun calculateContractTotalFromSubtotal(
        subtotalPkr: Long,
        gstPercent: BigDecimal,
        discountPkr: Long,
    ): ContractTotal {
        require(gstPercent >= BigDecimal.ZERO) { "GST percent cannot be negative: $gstPercent" }
        val appliedDiscount = minOf(discountPkr, subtotalPkr)
        val taxableAmount = subtotalPkr - appliedDiscount
        val rawGst = BigDecimal.valueOf(taxableAmount)
            .multiply(gstPercent)
            .divide(ONE_HUNDRED)
        val gstAmount = roundHalfUpToWholeRupees(rawGst)
        val total = Math.addExact(taxableAmount, gstAmount)
        return ContractTotal(
            subtotalPkr = subtotalPkr,
            discountPkr = appliedDiscount,
            taxableAmountPkr = taxableAmount,
            gstPercent = gstPercent,
            gstAmountPkr = gstAmount,
            totalPkr = total,
        )
    }

    companion object {
        const val DEFAULT_GST_PERCENT = 18.0
        const val COST_MISSING_MESSAGE = "cost missing"
        private val ONE_HUNDRED = BigDecimal(100)
    }
}
