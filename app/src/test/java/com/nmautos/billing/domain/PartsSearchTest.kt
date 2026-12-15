package com.nmautos.billing.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PartsSearchTest {

    private fun part(
        id: Long,
        name: String,
        sku: String = "",
        aliases: List<String> = emptyList(),
    ) = PartItem(
        id = id,
        shopId = 1L,
        name = name,
        sku = sku,
        unitPricePkr = 1000L,
        costPricePkr = null,
        stockQty = 0,
        isActive = true,
        updatedAt = 0L,
        aliases = aliases,
    )

    @Test
    fun filterAndRank_multiWordQuery_findsMotorcycleFrontTire() {
        val parts = listOf(
            part(1, "Motorcycle Front Tire", sku = "TR-01"),
            part(2, "Motorcycle Rear Tire", sku = "TR-02"),
            part(3, "Front Brake Shoe", sku = "BS-01"),
        )

        val results = PartsSearch.filterAndRank(parts, "front tire")

        assertEquals(listOf("Motorcycle Front Tire"), results.map { it.name })
    }

    @Test
    fun filterAndRank_ranksNamesStartingWithFirstWordHigher() {
        val parts = listOf(
            part(1, "Motorcycle Front Tire"),
            part(2, "Front Tire Tube 2.75-18"),
            part(3, "Heavy Duty Front Tire Rim"),
        )

        val results = PartsSearch.filterAndRank(parts, "front tire")

        assertEquals(
            listOf(
                "Front Tire Tube 2.75-18",
                "Heavy Duty Front Tire Rim",
                "Motorcycle Front Tire",
            ),
            results.map { it.name },
        )
    }

    @Test
    fun filterAndRank_matchesAcrossNameSkuAndAliasesCaseInsensitively() {
        val parts = listOf(
            part(1, "Clutch Plate Set", sku = "CD70-CL-01", aliases = listOf("cluch", "plate cd70")),
            part(2, "Spark Plug", sku = "NGK-C7HSA", aliases = listOf("plug", "spark")),
        )

        val byAliasAndSku = PartsSearch.filterAndRank(parts, "cd70 cluch")
        assertEquals(listOf("Clutch Plate Set"), byAliasAndSku.map { it.name })

        val bySku = PartsSearch.filterAndRank(parts, "c7hsa")
        assertEquals(listOf("Spark Plug"), bySku.map { it.name })
    }

    @Test
    fun filterAndRank_blankQuery_returnsAllSortedAlphabetically() {
        val parts = listOf(
            part(1, "Zebra Bearing"),
            part(2, "Air Filter"),
        )

        val results = PartsSearch.filterAndRank(parts, "   ")

        assertEquals(listOf("Air Filter", "Zebra Bearing"), results.map { it.name })
    }
}
