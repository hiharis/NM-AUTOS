package com.nmautos.billing.domain

import java.util.Locale

/**
 * Pure-Kotlin in-memory search and ranking for shop parts and aliases.
 */
object PartsSearch {

    fun filterAndRank(parts: List<PartItem>, query: String): List<PartItem> {
        val words = query.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .map { it.lowercase(Locale.ROOT) }

        if (words.isEmpty()) {
            return parts.sortedBy { it.name.lowercase(Locale.ROOT) }
        }

        val firstWord = words.first()

        return parts.mapNotNull { part ->
            val nameLower = part.name.lowercase(Locale.ROOT)
            val skuLower = part.sku.lowercase(Locale.ROOT)
            val aliasesLower = part.aliases.map { it.lowercase(Locale.ROOT) }

            val allWordsMatch = words.all { word ->
                nameLower.contains(word) ||
                    skuLower.contains(word) ||
                    aliasesLower.any { alias -> alias.contains(word) }
            }

            if (!allWordsMatch) {
                null
            } else {
                val tier = when {
                    nameLower.startsWith(firstWord) -> 0
                    nameLower.contains(firstWord) -> 1
                    else -> 2
                }
                RankedPart(part = part, tier = tier, nameLower = nameLower)
            }
        }
            .sortedWith(compareBy<RankedPart>({ it.tier }, { it.nameLower }))
            .map { it.part }
    }

    private data class RankedPart(
        val part: PartItem,
        val tier: Int,
        val nameLower: String,
    )
}
