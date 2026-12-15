package com.nmautos.billing.domain

import java.math.BigDecimal
import java.util.Locale

/**
 * Pure-Kotlin RFC-4180-compatible CSV parser for spare parts catalog imports.
 * Supports UTF-8 BOM, quoted fields, commas inside quotes, escaped quotes (""),
 * and CRLF/LF line endings with zero Android dependencies.
 */
class CsvPartsParser(
    private val moneyCalculator: MoneyCalculator = MoneyCalculator(),
) {

    fun parse(rawCsv: String): CsvParseResult {
        val content = rawCsv.removePrefix(UTF8_BOM)
        if (content.isBlank()) {
            return CsvParseResult(
                validRows = emptyList(),
                errors = listOf(CsvRowError(rowNumber = 1, rawPreview = "", reason = "CSV file is empty")),
            )
        }

        val delimiter = detectDelimiter(content)
        val rows = tokenizeCsv(content, delimiter)
        val headerRowIndex = rows.indexOfFirst { row -> row.fields.any { it.isNotBlank() } }
        if (headerRowIndex < 0) {
            return CsvParseResult(
                validRows = emptyList(),
                errors = listOf(CsvRowError(rowNumber = 1, rawPreview = "", reason = "CSV file has no header row")),
            )
        }

        val headerRow = rows[headerRowIndex]
        val headerMap = mutableMapOf<String, Int>()
        headerRow.fields.forEachIndexed { index, rawHeader ->
            val key = rawHeader.removePrefix(UTF8_BOM).trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && key !in headerMap) {
                headerMap[key] = index
            }
        }

        val nameIdx = headerMap[COL_CANONICAL_NAME]
        val priceIdx = headerMap[COL_DEFAULT_PRICE]
        val aliasesIdx = headerMap[COL_ALIASES]
        val skuIdx = headerMap[COL_PART_CODE]

        val headerErrors = mutableListOf<CsvRowError>()
        if (nameIdx == null) {
            headerErrors.add(
                CsvRowError(
                    rowNumber = headerRow.rowNumber,
                    rawPreview = headerRow.fields.joinToString(delimiter.toString()),
                    reason = "Missing column: canonical_name",
                )
            )
        }
        if (priceIdx == null) {
            headerErrors.add(
                CsvRowError(
                    rowNumber = headerRow.rowNumber,
                    rawPreview = headerRow.fields.joinToString(delimiter.toString()),
                    reason = "Missing column: default_price",
                )
            )
        }
        if (headerErrors.isNotEmpty()) {
            return CsvParseResult(validRows = emptyList(), errors = headerErrors)
        }

        val validRows = mutableListOf<ParsedCsvPartRow>()
        val errors = mutableListOf<CsvRowError>()
        val seenNames = mutableSetOf<String>()
        val seenSkus = mutableSetOf<String>()

        for (csvRow in rows.drop(headerRowIndex + 1)) {
            if (csvRow.fields.all { it.isBlank() }) continue

            val preview = csvRow.fields.joinToString(" | ").take(80)
            val name = csvRow.fields.getOrNull(nameIdx!!)?.trim().orEmpty()
            if (name.isEmpty()) {
                errors.add(CsvRowError(csvRow.rowNumber, preview, "Missing part name (canonical_name)"))
                continue
            }

            val nameKey = name.lowercase(Locale.ROOT)
            if (!seenNames.add(nameKey)) {
                errors.add(CsvRowError(csvRow.rowNumber, preview, "Duplicate part name '$name' in CSV"))
                continue
            }

            val rawPrice = csvRow.fields.getOrNull(priceIdx!!)?.trim().orEmpty()
            val parsedPrice = parsePriceToWholeRupees(rawPrice)
            if (parsedPrice == null) {
                val reason = if (rawPrice.isEmpty()) {
                    "Missing price (default_price)"
                } else {
                    "Invalid price '$rawPrice'"
                }
                errors.add(CsvRowError(csvRow.rowNumber, preview, reason))
                continue
            }

            val sku = skuIdx?.let { csvRow.fields.getOrNull(it)?.trim() }.orEmpty()
            if (sku.isNotEmpty() && !seenSkus.add(sku)) {
                errors.add(CsvRowError(csvRow.rowNumber, preview, "Duplicate part_code '$sku' in CSV"))
                continue
            }

            val rawAliases = aliasesIdx?.let { csvRow.fields.getOrNull(it) }.orEmpty()
            val aliases = parseAliases(rawAliases)

            validRows.add(
                ParsedCsvPartRow(
                    rowNumber = csvRow.rowNumber,
                    name = name,
                    aliases = aliases,
                    retailPricePkr = parsedPrice,
                    sku = sku,
                )
            )
        }

        return CsvParseResult(validRows = validRows, errors = errors)
    }

    internal fun parsePriceToWholeRupees(raw: String): Long? {
        if (raw.isBlank()) return null
        val cleaned = raw.trim()
            .replace(Regex("^(?i)(rs\\.?|pkr)\\s*"), "")
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty()) return null

        val number = cleaned.toBigDecimalOrNull() ?: return null
        if (number < BigDecimal.ZERO) return null
        return try {
            moneyCalculator.roundHalfUpToWholeRupees(number)
        } catch (_: ArithmeticException) {
            null
        }
    }

    internal fun parseAliases(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split('|')
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun detectDelimiter(text: String): Char {
        var inQuotes = false
        var commas = 0
        var semicolons = 0
        var seenNonWhitespace = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                }
            } else {
                when (ch) {
                    '"' -> {
                        seenNonWhitespace = true
                        inQuotes = true
                    }
                    ',' -> {
                        seenNonWhitespace = true
                        commas++
                    }
                    ';' -> {
                        seenNonWhitespace = true
                        semicolons++
                    }
                    '\r', '\n' -> {
                        if (seenNonWhitespace) break
                    }
                    else -> {
                        if (!ch.isWhitespace()) seenNonWhitespace = true
                    }
                }
            }
            i++
        }
        return if (semicolons > commas) ';' else ','
    }

    private fun tokenizeCsv(text: String, delimiter: Char): List<RawCsvRow> {
        val rows = mutableListOf<RawCsvRow>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()

        var inQuotes = false
        var currentRowNumber = 1
        var rowStartNumber = 1
        var i = 0

        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        currentField.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    if (ch == '\r') {
                        currentField.append('\n')
                        if (i + 1 < text.length && text[i + 1] == '\n') {
                            i++
                        }
                        currentRowNumber++
                    } else {
                        if (ch == '\n') currentRowNumber++
                        currentField.append(ch)
                    }
                }
            } else {
                when (ch) {
                    '"' -> {
                        if (currentField.isEmpty()) {
                            inQuotes = true
                        } else {
                            currentField.append(ch)
                        }
                    }
                    delimiter -> {
                        currentRow.add(currentField.toString())
                        currentField.setLength(0)
                    }
                    '\r', '\n' -> {
                        if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(currentField.toString())
                        currentField.setLength(0)
                        rows.add(RawCsvRow(rowNumber = rowStartNumber, fields = currentRow.toList()))
                        currentRow.clear()
                        currentRowNumber++
                        rowStartNumber = currentRowNumber
                    }
                    else -> currentField.append(ch)
                }
            }
            i++
        }

        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            rows.add(RawCsvRow(rowNumber = rowStartNumber, fields = currentRow.toList()))
        }

        return rows
    }

    private data class RawCsvRow(
        val rowNumber: Int,
        val fields: List<String>,
    )

    companion object {
        private const val UTF8_BOM = "\uFEFF"
        const val COL_CANONICAL_NAME = "canonical_name"
        const val COL_ALIASES = "aliases"
        const val COL_DEFAULT_PRICE = "default_price"
        const val COL_PART_CODE = "part_code"
    }
}
