package com.nmautos.billing.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvPartsParserTest {

    private val parser = CsvPartsParser()

    @Test
    fun parse_bomWindowsNewlinesQuotedCommasAndCurrencyPrices_parsesCleanly() {
        val csv = "\uFEFFcanonical_name,aliases,default_price,part_code,confidence,notes\r\n" +
            "\"Chain Sprocket Kit, 428\",chain kit | Garari Set | chain kit,\"1,600\",CS-428,high,\"ok, fine\"\r\n" +
            "Motorcycle Front Tire,\"agla tyre|front tire\",Rs 2350.5,TR-275,medium,in stock\r\n" +
            "Brake Shoe,shoe,\"Rs. 1,249.40\",,low,\r\n"

        val result = parser.parse(csv)

        assertTrue("Expected no errors, got ${result.errors}", result.errors.isEmpty())
        assertEquals(3, result.validRows.size)

        val first = result.validRows[0]
        assertEquals(2, first.rowNumber)
        assertEquals("Chain Sprocket Kit, 428", first.name)
        assertEquals(listOf("chain kit", "garari set"), first.aliases)
        assertEquals(1600L, first.retailPricePkr)
        assertEquals("CS-428", first.sku)

        val second = result.validRows[1]
        assertEquals(3, second.rowNumber)
        assertEquals("Motorcycle Front Tire", second.name)
        assertEquals(listOf("agla tyre", "front tire"), second.aliases)
        assertEquals(2351L, second.retailPricePkr)
        assertEquals("TR-275", second.sku)

        val third = result.validRows[2]
        assertEquals(4, third.rowNumber)
        assertEquals("Brake Shoe", third.name)
        assertEquals(listOf("shoe"), third.aliases)
        assertEquals(1249L, third.retailPricePkr)
        assertEquals("", third.sku)
    }

    @Test
    fun parse_badRows_reportsRowNumbersAndReasons() {
        val csv = "canonical_name,default_price,aliases,part_code\n" +
            ",1500,no name,SKU1\n" +
            "Oil Filter,abc,filter,OF-1\n" +
            "Spark Plug,-200,plug,SP-1\n" +
            "Air Filter,450,air|filter,AF-1\n" +
            "air filter,500,dup name,AF-2\n"

        val result = parser.parse(csv)

        assertEquals(1, result.validRows.size)
        assertEquals("Air Filter", result.validRows[0].name)

        assertEquals(4, result.errors.size)
        assertEquals(2, result.errors[0].rowNumber)
        assertTrue(result.errors[0].reason.contains("Missing part name", ignoreCase = true))
        assertEquals(3, result.errors[1].rowNumber)
        assertTrue(result.errors[1].reason.contains("Invalid price", ignoreCase = true))
        assertEquals(4, result.errors[2].rowNumber)
        assertTrue(result.errors[2].reason.contains("Invalid price", ignoreCase = true))
        assertEquals(6, result.errors[3].rowNumber)
        assertTrue(result.errors[3].reason.contains("Duplicate part name", ignoreCase = true))
    }

    @Test
    fun parse_missingRequiredHeaderColumns_returnsError() {
        val csv = "name,price\nSpark Plug,350\n"

        val result = parser.parse(csv)

        assertTrue(result.validRows.isEmpty())
        assertEquals(2, result.errors.size)
    }

    @Test
    fun parse_escapedQuotesInsideQuotedField_unescapesProperly() {
        val csv = "canonical_name,default_price,aliases\n" +
            "\"Piston \"\"Standard\"\" 70cc\",1850,\"piston \"\"std\"\"|70cc piston\"\n"

        val result = parser.parse(csv)

        assertTrue(result.errors.isEmpty())
        assertEquals(1, result.validRows.size)
        assertEquals("Piston \"Standard\" 70cc", result.validRows[0].name)
        assertEquals(listOf("piston \"std\"", "70cc piston"), result.validRows[0].aliases)
    }
}
