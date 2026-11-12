package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AreaSummaryTest {
    private val today = LocalDate.of(2026, 11, 12)

    private fun row(
        district: String,
        market: String,
        commodity: String,
        modal: Double,
        daysOld: Long = 0,
        variety: String = "Other",
    ) = PriceRow(
        key = SeriesKey("Maharashtra", district, market, commodity, variety, "FAQ"),
        arrival = today.minusDays(daysOld),
        min = modal - 100,
        max = modal + 100,
        modal = modal,
        previousDate = null,
        previousModal = null,
    )

    @Test
    fun mostWidelyReportedFirstWithTheModalRangeAcrossMarkets() {
        val rows = listOf(
            row("Nashik", "Lasalgaon", "Onion", 1900.0),
            row("Nashik", "Pimpalgaon", "Onion", 2100.0),
            row("Nashik", "Nashik", "Onion", 2000.0),
            row("Nashik", "Lasalgaon", "Tomato", 1500.0),
            row("Nashik", "Nashik", "Tomato", 1400.0),
            row("Nashik", "Nashik", "Wheat", 2300.0),
            row("Pune", "Pune", "Potato", 1200.0),
        )
        val top = AreaSummary.top(rows, "Nashik")
        assertEquals(listOf("Onion", "Tomato", "Wheat"), top.map { it.commodity })
        assertEquals(AreaCommodity("Onion", 3, 1900.0, 2100.0, today), top.first())
    }

    @Test
    fun aMarketWithSeveralVarietiesCountsOnceAndAllItsPricesShow() {
        val rows = listOf(
            row("Nashik", "Lasalgaon", "Onion", 1800.0, variety = "Red"),
            row("Nashik", "Lasalgaon", "Onion", 2400.0, variety = "White"),
        )
        val onion = AreaSummary.top(rows, "Nashik").single()
        assertEquals(1, onion.markets)
        assertEquals(1800.0, onion.lowModal, 0.0)
        assertEquals(2400.0, onion.highModal, 0.0)
    }

    @Test
    fun withoutADistrictTheWholeStateCountsAndSameNamedMarketsStayApart() {
        val rows = listOf(
            row("Nashik", "Malegaon", "Onion", 2000.0),
            row("Washim", "Malegaon", "Onion", 2200.0),
            row("Pune", "Pune", "Potato", 1200.0),
        )
        val top = AreaSummary.top(rows, null)
        assertEquals(listOf("Onion", "Potato"), top.map { it.commodity })
        assertEquals(2, top.first().markets)
    }

    @Test
    fun reportsWellBehindTheNewestAreLeftOut() {
        val rows = listOf(
            row("Nashik", "Lasalgaon", "Onion", 2000.0),
            row("Nashik", "Nashik", "Onion", 2500.0, daysOld = AreaSummary.RECENT_DAYS),
            // A week-old carried-forward price neither widens the range nor adds a market.
            row("Nashik", "Pimpalgaon", "Onion", 900.0, daysOld = 6),
            row("Nashik", "Yeola", "Garlic", 9000.0, daysOld = 5),
        )
        val top = AreaSummary.top(rows, "Nashik")
        assertEquals(listOf("Onion"), top.map { it.commodity })
        assertEquals(AreaCommodity("Onion", 2, 2000.0, 2500.0, today), top.single())
    }

    @Test
    fun onlyEachMarketsLatestDayCounts() {
        val rows = listOf(
            row("Nashik", "Lasalgaon", "Onion", 2000.0, variety = "Red"),
            row("Nashik", "Lasalgaon", "Onion", 3000.0, daysOld = 1, variety = "White"),
        )
        val onion = AreaSummary.top(rows, "Nashik").single()
        assertEquals(2000.0, onion.highModal, 0.0)
    }

    @Test
    fun theListIsCappedAndTiesGoByName() {
        val rows = ('A'..'P').map { row("Nashik", "Lasalgaon", "Crop $it", 1000.0) }
        val top = AreaSummary.top(rows, "Nashik")
        assertEquals(AreaSummary.LIMIT, top.size)
        assertEquals("Crop A", top.first().commodity)
    }

    @Test
    fun anAreaWithNoReportsIsEmpty() {
        assertTrue(AreaSummary.top(listOf(row("Pune", "Pune", "Onion", 2000.0)), "Nashik").isEmpty())
        assertTrue(AreaSummary.top(emptyList(), null).isEmpty())
    }
}
