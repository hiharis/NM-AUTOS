package com.nmautos.billing.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class MoneyCalculatorTest {

    private val calculator = MoneyCalculator()

    @Test
    fun roundHalfUp_exactWholeNumber_remainsUnchanged() {
        assertEquals(0L, calculator.roundHalfUpToWholeRupees(BigDecimal.ZERO))
        assertEquals(1250L, calculator.roundHalfUpToWholeRupees(BigDecimal("1250.00")))
        assertEquals(750L, calculator.roundHalfUpToWholeRupees(750.0))
    }

    @Test
    fun roundHalfUp_belowHalf_roundsDown() {
        assertEquals(100L, calculator.roundHalfUpToWholeRupees(BigDecimal("100.49")))
        assertEquals(100L, calculator.roundHalfUpToWholeRupees(100.4))
    }

    @Test
    fun roundHalfUp_exactHalf_alwaysRoundsAwayFromZeroNotBankersRounding() {
        // Both odd and even integer parts at .5 must round up under HALF_UP
        assertEquals(1L, calculator.roundHalfUpToWholeRupees(0.5))
        assertEquals(2L, calculator.roundHalfUpToWholeRupees(1.5))
        assertEquals(3L, calculator.roundHalfUpToWholeRupees(2.5))
        assertEquals(101L, calculator.roundHalfUpToWholeRupees(BigDecimal("100.50")))
        assertEquals(-3L, calculator.roundHalfUpToWholeRupees(BigDecimal("-2.5")))
    }

    @Test
    fun roundHalfUp_aboveHalf_roundsUp() {
        assertEquals(101L, calculator.roundHalfUpToWholeRupees(BigDecimal("100.51")))
        assertEquals(500L, calculator.roundHalfUpToWholeRupees(499.75))
    }

    @Test(expected = IllegalArgumentException::class)
    fun roundHalfUp_nonFiniteDouble_throws() {
        calculator.roundHalfUpToWholeRupees(Double.NaN)
    }

    @Test
    fun calculateLineTotal_validInputs_returnsProduct() {
        assertEquals(0L, calculator.calculateLineTotal(450L, 0))
        assertEquals(900L, calculator.calculateLineTotal(450L, 2))
        assertEquals(503L, calculator.calculateLineTotal(BigDecimal("167.50"), 3))
    }

    @Test(expected = IllegalArgumentException::class)
    fun calculateLineTotal_negativeQuantity_throws() {
        calculator.calculateLineTotal(500L, -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun calculateLineTotal_negativePrice_throws() {
        calculator.calculateLineTotal(-10L, 2)
    }

    @Test
    fun calculateRetailTotal_multipleItemsNoDiscount_sumsCorrectly() {
        val items = listOf(
            LineItemInput(unitPricePkr = 850L, quantity = 2), // 1700
            LineItemInput(unitPricePkr = 320L, quantity = 1), // 320
            LineItemInput(unitPricePkr = 150L, quantity = 4), // 600
        )

        val result = calculator.calculateRetailTotal(items)

        assertEquals(2620L, result.subtotalPkr)
        assertEquals(0L, result.discountPkr)
        assertEquals(2620L, result.totalPkr)
    }

    @Test
    fun calculateRetailTotal_withDiscount_subtractsDiscount() {
        val items = listOf(
            LineItemInput(unitPricePkr = 1200L, quantity = 2), // 2400
            LineItemInput(unitPricePkr = 600L, quantity = 1),  // 600
        )

        val result = calculator.calculateRetailTotal(items, discountPkr = 250L)

        assertEquals(3000L, result.subtotalPkr)
        assertEquals(250L, result.discountPkr)
        assertEquals(2750L, result.totalPkr)
    }

    @Test
    fun calculateRetailTotal_discountExceedingSubtotal_clampsToZeroTotal() {
        val items = listOf(LineItemInput(unitPricePkr = 500L, quantity = 1))

        val result = calculator.calculateRetailTotal(items, discountPkr = 900L)

        assertEquals(500L, result.subtotalPkr)
        assertEquals(500L, result.discountPkr)
        assertEquals(0L, result.totalPkr)
    }

    @Test
    fun calculateRetailTotal_emptyItems_returnsZero() {
        val result = calculator.calculateRetailTotal(emptyList())
        assertEquals(0L, result.subtotalPkr)
        assertEquals(0L, result.discountPkr)
        assertEquals(0L, result.totalPkr)
    }

    @Test
    fun calculateRetailTotal_subtotalOverload_returnsNetTotal() {
        assertEquals(1850L, calculator.calculateRetailTotal(subtotalPkr = 2000L, discountPkr = 150L))
    }

    @Test
    fun calculateContractTotalWithGst_exactWholeRupeeGst_computesCorrectly() {
        val items = listOf(
            LineItemInput(unitPricePkr = 1000L, quantity = 1),
        )

        val result = calculator.calculateContractTotalWithGst(items, gstPercent = 18.0)

        assertEquals(1000L, result.subtotalPkr)
        assertEquals(0L, result.discountPkr)
        assertEquals(1000L, result.taxableAmountPkr)
        assertEquals(180L, result.gstAmountPkr)
        assertEquals(1180L, result.totalPkr)
    }

    @Test
    fun calculateContractTotalWithGst_fractionalGst_roundsHalfUpToWholeRupees() {
        // 1025 * 18% = 184.50 -> HALF_UP rounds to 185 PKR
        val resultHalfUp = calculator.calculateContractTotalWithGst(
            subtotalPkr = 1025L,
            gstPercent = 18.0,
        )
        assertEquals(1025L, resultHalfUp.taxableAmountPkr)
        assertEquals(185L, resultHalfUp.gstAmountPkr)
        assertEquals(1210L, resultHalfUp.totalPkr)

        // 1019 * 18% = 183.42 -> HALF_UP rounds to 183 PKR
        val resultRoundDown = calculator.calculateContractTotalWithGst(
            subtotalPkr = 1019L,
            gstPercent = 18.0,
        )
        assertEquals(1019L, resultRoundDown.taxableAmountPkr)
        assertEquals(183L, resultRoundDown.gstAmountPkr)
        assertEquals(1202L, resultRoundDown.totalPkr)
    }

    @Test
    fun calculateContractTotalWithGst_withDiscount_appliesGstAfterDiscount() {
        val items = listOf(
            LineItemInput(unitPricePkr = 600L, quantity = 2), // 1200
        )

        val result = calculator.calculateContractTotalWithGst(
            items = items,
            gstPercent = BigDecimal("18"),
            discountPkr = 200L,
        )

        assertEquals(1200L, result.subtotalPkr)
        assertEquals(200L, result.discountPkr)
        assertEquals(1000L, result.taxableAmountPkr)
        assertEquals(180L, result.gstAmountPkr)
        assertEquals(1180L, result.totalPkr)
    }

    @Test
    fun calculateContractTotalWithGst_zeroGst_returnsTaxableTotal() {
        val result = calculator.calculateContractTotalWithGst(
            subtotalPkr = 4500L,
            gstPercent = 0.0,
        )

        assertEquals(0L, result.gstAmountPkr)
        assertEquals(4500L, result.totalPkr)
    }

    @Test(expected = IllegalArgumentException::class)
    fun calculateContractTotalWithGst_negativeGst_throws() {
        calculator.calculateContractTotalWithGst(
            subtotalPkr = 1000L,
            gstPercent = -5.0,
        )
    }
}
