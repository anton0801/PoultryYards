package com.yardspoul.poultryyards.data

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Number formatting matching the web version's en-GB Intl formatters. */
object Fmt {
    private val whole = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.UK))
    private val decimal = DecimalFormat("#,##0.###", DecimalFormatSymbols(Locale.UK))

    fun int(n: Int): String = whole.format(n.toLong())
    fun int(n: Long): String = whole.format(n)

    /** Grams shown as kilograms with up to three decimals. */
    fun kg(grams: Long): String = decimal.format(BigDecimal.valueOf(grams, 3))

    /** Grams as an editable kilogram value, e.g. 1500 -> "1.5". */
    fun kgInput(grams: Long): String = BigDecimal.valueOf(grams, 3).stripTrailingZeros().toPlainString()
}
