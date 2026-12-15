package com.nmautos.billing.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun calculateRetailTotal_itemsWithDiscount_exactCase() {
        // 1 x 1600 + 2 x 2100, discount 300 -> subtotal 5800, total 5500
        val items = listOf(
            LineItemInput(unitPricePkr = 1600L, quantity = 1),
            LineItemInput(unitPricePkr = 2100L, quantity = 2),
        )

        val result = calculator.calculateRetailTotal(items, discountPkr = 300L)

        assertEquals(5800L, result.subtotalPkr)
        assertEquals(300L, result.discountPkr)
        assertEquals(0L, result.additionPkr)
        assertEquals(5500L, result.totalPkr)
    }

    @Test
    fun calculateRetailTotal_itemsWithAddition_exactCase() {
        // 1 x 2300 + 1 x 1600, addition 100 -> subtotal 3900, total 4000
        val items = listOf(
            LineItemInput(unitPricePkr = 2300L, quantity = 1),
            LineItemInput(unitPricePkr = 1600L, quantity = 1),
        )

        val result = calculator.calculateRetailTotal(items, additionPkr = 100L)

        assertEquals(3900L, result.subtotalPkr)
        assertEquals(0L, result.discountPkr)
        assertEquals(100L, result.additionPkr)
        assertEquals(4000L, result.totalPkr)
    }

    @Test
    fun calculateRetailTotal_discountExceedingSubtotalPlusAddition_clampsToZero() {
        val items = listOf(LineItemInput(unitPricePkr = 500L, quantity = 1))

        val result = calculator.calculateRetailTotal(items, discountPkr = 900L, additionPkr = 100L)

        assertEquals(500L, result.subtotalPkr)
        assertEquals(0L, result.totalPkr)
    }

    @Test
    fun calculateRetailTotal_emptyItems_returnsZero() {
        val result = calculator.calculateRetailTotal(emptyList())
        assertEquals(0L, result.subtotalPkr)
        assertEquals(0L, result.discountPkr)
        assertEquals(0L, result.additionPkr)
        assertEquals(0L, result.totalPkr)
    }

    @Test
    fun calculateRetailTotal_subtotalOverload_supportsDiscountAndAddition() {
        assertEquals(
            1950L,
            calculator.calculateRetailTotal(subtotalPkr = 2000L, discountPkr = 150L, additionPkr = 100L),
        )
    }

    @Test
    fun calculateRetailTotal_withAdditionAndLabor_exactCase() {
        // subtotal 3900, addition 100, labor 500 -> total 4500 (labor not part of subtotal)
        val items = listOf(
            LineItemInput(unitPricePkr = 2300L, quantity = 1),
            LineItemInput(unitPricePkr = 1600L, quantity = 1),
        )
        val result = calculator.calculateRetailTotal(
            items = items,
            additionPkr = 100L,
            laborPkr = 500L,
        )
        assertEquals(3900L, result.subtotalPkr)
        assertEquals(4500L, result.totalPkr)
        assertEquals(
            4500L,
            calculator.calculateRetailTotal(subtotalPkr = 3900L, additionPkr = 100L, laborPkr = 500L),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun calculateRetailTotal_negativeAddition_throws() {
        calculator.calculateRetailTotal(subtotalPkr = 1000L, additionPkr = -50L)
    }

    @Test
    fun calculateContractTotalWithGst_tenBy1400At18Percent_exactCase() {
        // 10 x 1400, GST 18% -> subtotal 14000, GST 2520, total 16520
        val items = listOf(
            LineItemInput(unitPricePkr = 1400L, quantity = 10),
        )

        val result = calculator.calculateContractTotalWithGst(items, gstPercent = 18.0)

        assertEquals(14000L, result.subtotalPkr)
        assertEquals(0L, result.discountPkr)
        assertEquals(14000L, result.taxableAmountPkr)
        assertEquals(2520L, result.gstAmountPkr)
        assertEquals(16520L, result.totalPkr)
    }

    @Test
    fun calculateContractTotalWithGst_fractionalGst_roundsHalfUpToWholeRupees() {
        val resultHalfUp = calculator.calculateContractTotalWithGst(
            subtotalPkr = 1025L,
            gstPercent = 18.0,
        )
        assertEquals(1025L, resultHalfUp.taxableAmountPkr)
        assertEquals(185L, resultHalfUp.gstAmountPkr)
        assertEquals(1210L, resultHalfUp.totalPkr)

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
            LineItemInput(unitPricePkr = 600L, quantity = 2),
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

    @Test
    fun calculateMargin_tenBy1400Cost1200_exactCase() {
        // 10 x 1400 billed, cost 1200 -> margin 2000
        val items = listOf(
            LineItemInput(
                unitPricePkr = 1400L,
                quantity = 10,
                costPricePkr = 1200L,
                itemName = "Chain Sprocket Kit",
            ),
        )

        val result = calculator.calculateMargin(items)

        assertEquals(2000L, result.marginPkr)
        assertEquals(1, result.includedItemCount)
        assertEquals(0, result.costMissingCount)
        assertNull(result.statusMessage)
    }

    @Test
    fun calculateMargin_missingCostPrice_excludesItemAndReportsCostMissing() {
        val items = listOf(
            LineItemInput(
                unitPricePkr = 1400L,
                quantity = 10,
                costPricePkr = 1200L,
                itemName = "Chain Sprocket Kit",
            ),
            LineItemInput(
                unitPricePkr = 950L,
                quantity = 2,
                costPricePkr = null,
                itemName = "Brake Shoe",
            ),
        )

        val result = calculator.calculateMargin(items)

        // Missing-cost item must be excluded (2000, NOT 2000 + 1900 = 3900)
        assertEquals(2000L, result.marginPkr)
        assertEquals(1, result.includedItemCount)
        assertEquals(1, result.costMissingCount)
        assertTrue(result.hasMissingCost)
        assertEquals("cost missing", result.statusMessage)
        assertNull(result.itemStatuses[1].marginPkr)
        assertEquals("cost missing", result.itemStatuses[1].note)
    }
}
