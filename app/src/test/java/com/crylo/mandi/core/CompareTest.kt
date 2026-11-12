package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CompareTest {
    private val day = LocalDate.of(2026, 11, 10)

    private fun row(
        district: String,
        market: String,
        modal: Double,
        variety: String = "Red",
        commodity: String = "Onion",
        arrival: LocalDate = day,
    ) = PriceRow(
        key = SeriesKey("Maharashtra", district, market, commodity, variety, "FAQ"),
        arrival = arrival,
        min = modal - 100,
        max = modal + 100,
        modal = modal,
        previousDate = null,
        previousModal = null,
    )

    private val here = row("Nashik", "Lasalgaon", 2000.0)

    @Test
    fun sameVarietySplitsByDistrictHighestFirst() {
        val rows = listOf(
            here,
            row("Nashik", "Pimpalgaon", 1900.0),
            row("Nashik", "Nashik", 2120.0),
            row("Pune", "Pune", 2300.0),
            row("Ahmednagar", "Rahuri", 1800.0),
            row("Pune", "Manchar", 2050.0),
        )
        val result = Compare.of(here, rows)
        assertFalse(result.anyVariety)
        assertEquals(listOf("Nashik", "Pimpalgaon"), result.district.map { it.row.key.market })
        assertEquals(listOf(120.0, -100.0), result.district.map { it.difference })
        assertEquals(listOf("Pune", "Manchar", "Rahuri"), result.state.map { it.row.key.market })
        assertEquals("+₹120", Money.signedQuintal(result.district.first().difference))
    }

    @Test
    fun otherCommoditiesVarietiesAndThisMarketAreLeftOut() {
        val rows = listOf(
            here,
            row("Nashik", "Lasalgaon", 2500.0, variety = "White"),
            row("Nashik", "Nashik", 2100.0),
            row("Nashik", "Nashik", 2600.0, variety = "White"),
            row("Pune", "Pune", 2300.0),
            row("Pune", "Manchar", 2200.0),
            row("Pune", "Pune", 4000.0, commodity = "Garlic"),
        )
        val result = Compare.of(here, rows)
        assertFalse(result.anyVariety)
        assertTrue((result.district + result.state).all { it.row.key.variety == "Red" && it.row.key.commodity == "Onion" })
        assertTrue(result.district.none { it.row.key.market == "Lasalgaon" })
        assertEquals(3, result.district.size + result.state.size)
    }

    @Test
    fun tooFewOfTheSameVarietyFallsBackToEveryVariety() {
        val rows = listOf(
            here,
            row("Nashik", "Lasalgaon", 2500.0, variety = "White"),
            row("Nashik", "Nashik", 2100.0),
            row("Nashik", "Nashik", 2600.0, variety = "Other"),
            row("Pune", "Pune", 2300.0, variety = "Local"),
        )
        val result = Compare.of(here, rows)
        assertTrue(result.anyVariety)
        // Each variety at a market is its own row; this market's other varieties still are not.
        assertEquals(listOf("Other", "Red"), result.district.map { it.row.key.variety })
        assertEquals(listOf("Local"), result.state.map { it.row.key.variety })
    }

    @Test
    fun noFallbackLabelWhenOtherVarietiesAddNothing() {
        val rows = listOf(here, row("Nashik", "Nashik", 2100.0))
        val result = Compare.of(here, rows)
        assertFalse(result.anyVariety)
        assertEquals(1, result.district.size)
        assertTrue(result.state.isEmpty())
    }

    @Test
    fun equalPricesPutTheNewerReportFirst() {
        val rows = listOf(
            here,
            row("Pune", "Alandi", 2200.0, arrival = day.minusDays(3)),
            row("Pune", "Pune", 2200.0),
            row("Pune", "Manchar", 2200.0, arrival = day.minusDays(1)),
        )
        assertEquals(listOf("Pune", "Manchar", "Alandi"), Compare.of(here, rows).state.map { it.row.key.market })
    }
}
