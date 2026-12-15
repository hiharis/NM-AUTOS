package com.nmautos.billing.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object PkrFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US)

    fun format(amountPkr: Long): String {
        val formatter = DecimalFormat("#,##0", symbols)
        return "Rs ${formatter.format(amountPkr)}"
    }
}
