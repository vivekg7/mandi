package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LoadTest {
    private val row = PriceRow(
        SeriesKey("Maharashtra", "Nashik", "Lasalgaon", "Onion", "Red", "FAQ"),
        LocalDate.of(2026, 12, 23), min = 1500.0, max = 2200.0, modal = 2000.0, previousDate = null, previousModal = null,
    )

    @Test
    fun quintalsAndKilosGiveTheSameValue() {
        val expected = LoadValue(modal = 25_000.0, low = 18_750.0, high = 27_500.0)
        assertEquals(expected, Load.value("12.5", LoadUnit.QUINTAL, row))
        assertEquals(expected, Load.value("1250", LoadUnit.KG, row))
    }

    @Test
    fun nothingTypedHasNoValue() {
        for (text in listOf("", ".", "0", "0.00")) assertNull(text, Load.value(text, LoadUnit.QUINTAL, row))
    }

    @Test
    fun halfTypedDecimalsCount() {
        assertEquals(24_000.0, Load.value("12.", LoadUnit.QUINTAL, row)!!.modal, 0.0)
        assertEquals(1_000.0, Load.value(".5", LoadUnit.QUINTAL, row)!!.modal, 0.0)
    }

    @Test
    fun keepsDigitsAndOnePoint() {
        assertEquals("12.5", Load.typedQuantity("१२.५"))
        assertEquals("1200", Load.typedQuantity("1,200 kg"))
        assertEquals("1.25", Load.typedQuantity("1.2.5"))
        assertEquals("123456", Load.typedQuantity("12345678"))
        assertEquals("1.23", Load.typedQuantity("1.2345"))
        assertEquals("", Load.typedQuantity("-"))
    }
}
