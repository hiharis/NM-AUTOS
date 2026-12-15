package com.nmautos.billing.domain

import java.math.BigDecimal

data class Shop(
    val id: Long,
    val name: String,
    val prefix: String,
    val nextBillNumber: Int,
)

data class LineItemInput(
    val unitPricePkr: Long,
    val quantity: Int,
)

data class RetailTotal(
    val subtotalPkr: Long,
    val discountPkr: Long,
    val totalPkr: Long,
)

data class ContractTotal(
    val subtotalPkr: Long,
    val discountPkr: Long,
    val taxableAmountPkr: Long,
    val gstPercent: BigDecimal,
    val gstAmountPkr: Long,
    val totalPkr: Long,
)
