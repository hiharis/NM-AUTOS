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
    ): RetailTotal {
        require(discountPkr >= 0L) { "Discount cannot be negative: $discountPkr" }
        var subtotal = 0L
        for (item in items) {
            subtotal = Math.addExact(subtotal, calculateLineTotal(item.unitPricePkr, item.quantity))
        }
        val appliedDiscount = minOf(discountPkr, subtotal)
        val total = subtotal - appliedDiscount
        return RetailTotal(
            subtotalPkr = subtotal,
            discountPkr = appliedDiscount,
            totalPkr = total,
        )
    }

    fun calculateRetailTotal(
        subtotalPkr: Long,
        discountPkr: Long = 0L,
    ): Long {
        require(subtotalPkr >= 0L) { "Subtotal cannot be negative: $subtotalPkr" }
        require(discountPkr >= 0L) { "Discount cannot be negative: $discountPkr" }
        val appliedDiscount = minOf(discountPkr, subtotalPkr)
        return subtotalPkr - appliedDiscount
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
        private val ONE_HUNDRED = BigDecimal(100)
    }
}
