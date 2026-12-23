package com.crylo.mandi.core

/** How the quantity of a load is typed. Prices are per quintal; small growers weigh in kilos. */
enum class LoadUnit { QUINTAL, KG }

/** What a load would fetch, in rupees, at a market's modal, lowest and highest price. */
data class LoadValue(val modal: Double, val low: Double, val high: Double)

/** "What is my load worth here": the quantity someone types, times the reported price. */
object Load {
    private const val MAX_WHOLE = 6
    private const val MAX_DECIMALS = 2

    /**
     * What the quantity box keeps of the typed text: digits of any script as 0–9 (a Hindi
     * keyboard may type १२) and one decimal point, for a load of 12.5 quintals. A comma is
     * dropped, not read as a decimal point: in India it groups thousands (1,200 kg).
     */
    fun typedQuantity(text: String): String {
        val whole = StringBuilder()
        var decimals: StringBuilder? = null
        for (c in text) {
            val digit = Character.digit(c, 10)
            when {
                digit >= 0 -> decimals?.let { if (it.length < MAX_DECIMALS) it.append(digit) }
                    ?: run { if (whole.length < MAX_WHOLE) whole.append(digit) }
                c == '.' && decimals == null -> decimals = StringBuilder()
            }
        }
        return decimals?.let { "$whole.$it" } ?: whole.toString()
    }

    /** `null` until a quantity above zero is typed. */
    fun value(quantity: String, unit: LoadUnit, row: PriceRow): LoadValue? {
        val typed = quantity.toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        val quintals = if (unit == LoadUnit.KG) typed / Money.KG_PER_QUINTAL else typed
        return LoadValue(row.modal * quintals, row.min * quintals, row.max * quintals)
    }
}
