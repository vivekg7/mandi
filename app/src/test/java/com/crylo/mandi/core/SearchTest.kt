package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SearchTest {
    private val day = LocalDate.of(2026, 11, 12)

    private fun row(state: String, market: String, commodity: String = "Onion") = PriceRow(
        key = SeriesKey(state, "District", market, commodity, "Other", "FAQ"),
        arrival = day,
        min = 1000.0,
        max = 2000.0,
        modal = 1500.0,
        previousDate = null,
        previousModal = null,
    )

    private fun search(
        query: String,
        state: String?,
        limit: Int,
        sort: SearchSort = SearchSort.HIGHEST,
        among: List<PriceRow> = rows,
    ) = Search.run(among.asSequence(), query, state, limit, sort, day)

    private fun markets(result: SearchResult) = result.rows.map { it.key.market }

    private fun priced(
        market: String,
        modal: Double,
        daysOld: Long = 0,
        commodity: String = "Onion",
        state: String = "Maharashtra",
    ) = row(state, market, commodity).copy(arrival = day.minusDays(daysOld), modal = modal)

    private val rows = (1..5).map { row("Andhra Pradesh", "Market $it") } +
        (1..2).map { row("West Bengal", "Market $it") } +
        row("Haryana", "Hansi", "Tomato")

    @Test
    fun queriesShorterThanTwoLettersFindNothing() {
        assertEquals(SearchResult.EMPTY, search(" o ", null, 300))
    }

    @Test
    fun theLimitCutsRowsButTheTotalSaysHowManyMatched() {
        val result = search("onion", null, 3)
        assertEquals(3, result.rows.size)
        assertEquals(7, result.total)
        assertEquals(7, result.allIndia)
        // Equal prices on the same day fall back to state name, so West Bengal is what the limit cut.
        assertTrue(result.rows.all { it.key.state == "Andhra Pradesh" })
    }

    @Test
    fun theStateFilterRunsBeforeTheLimit() {
        val result = search("onion", "west-bengal", 3)
        assertEquals(listOf("West Bengal", "West Bengal"), result.rows.map { it.key.state })
        assertEquals(2, result.total)
        assertEquals(7, result.allIndia)
    }

    @Test
    fun perStateCountsCoverAllIndiaMostFirst() {
        val result = search("onion", "west-bengal", 3)
        assertEquals(
            listOf(StateMatches("andhra-pradesh", "Andhra Pradesh", 5), StateMatches("west-bengal", "West Bengal", 2)),
            result.perState,
        )
    }

    @Test
    fun aStateWithoutMatchesIsEmptyNotAllIndia() {
        val result = search("onion", "haryana", 300)
        assertTrue(result.rows.isEmpty())
        assertEquals(0, result.total)
        assertEquals(7, result.allIndia)
    }

    @Test
    fun hindiNamesMatchToo() {
        assertEquals(7, search("प्याज", null, 300).total)
    }

    @Test
    fun romanisedSpellingsMatch() {
        assertEquals(7, search("pyaz", null, 300).total)
        assertEquals(1, search("tamatar", null, 300).total)
        assertEquals(1, search("tam", null, 300).total)
    }

    @Test
    fun highestPriceComesFirstByDefault() {
        val among = listOf(priced("A", 1200.0), priced("B", 1800.0), priced("C", 1500.0))
        assertEquals(listOf("B", "C", "A"), markets(search("onion", null, 300, among = among)))
    }

    @Test
    fun lowestPriceComesFirstWhenAsked() {
        val among = listOf(priced("A", 1200.0), priced("B", 1800.0), priced("C", 1500.0))
        assertEquals(listOf("A", "C", "B"), markets(search("onion", null, 300, SearchSort.LOWEST, among)))
    }

    @Test
    fun latestReportComesFirstWhenAsked() {
        val among = listOf(priced("A", 1800.0, daysOld = 3), priced("B", 1200.0), priced("C", 1500.0, daysOld = 1))
        assertEquals(listOf("B", "C", "A"), markets(search("onion", null, 300, SearchSort.LATEST, among)))
    }

    @Test
    fun resultsStayGroupedByCommodityWhateverTheOrder() {
        val among = listOf(
            priced("A", 900.0, commodity = "Bottle gourd"),
            priced("B", 3000.0, commodity = "Bitter gourd"),
            priced("C", 4000.0, commodity = "Bottle gourd"),
            priced("D", 100.0, commodity = "Bitter gourd"),
        )
        for (sort in SearchSort.entries) {
            val commodities = search("gourd", null, 300, sort, among).rows.map { it.key.commodity }
            assertEquals(sort.name, listOf("Bitter gourd", "Bitter gourd", "Bottle gourd", "Bottle gourd"), commodities)
        }
        assertEquals(listOf("B", "D", "C", "A"), markets(search("gourd", null, 300, among = among)))
    }

    @Test
    fun yesterdayCountsAsFreshButOlderPricesSortAfterFreshOnes() {
        val among = listOf(
            priced("Old high", 2500.0, daysOld = 2),
            priced("Today", 1500.0, daysOld = 0),
            priced("Yesterday", 1600.0, daysOld = 1),
            priced("Old low", 900.0, daysOld = 5),
            priced("Fresh low", 1000.0, daysOld = 0),
        )
        assertEquals(
            listOf("Yesterday", "Today", "Fresh low", "Old high", "Old low"),
            markets(search("onion", null, 300, among = among)),
        )
        assertEquals(
            listOf("Fresh low", "Today", "Yesterday", "Old low", "Old high"),
            markets(search("onion", null, 300, SearchSort.LOWEST, among)),
        )
    }

    @Test
    fun equalPricesGoMostRecentFirstThenByPlace() {
        val among = listOf(
            priced("Pune", 1500.0, daysOld = 1),
            priced("Nashik", 1500.0, daysOld = 0),
            priced("Lasalgaon", 1500.0, daysOld = 1),
        )
        assertEquals(listOf("Nashik", "Lasalgaon", "Pune"), markets(search("onion", null, 300, among = among)))
    }

    @Test
    fun theLimitCutsTheSortedList() {
        val among = (1..10).map { priced("M$it", it * 100.0) }
        assertEquals(listOf(1000.0, 900.0, 800.0), search("onion", null, 3, among = among).rows.map { it.modal })
        val lowest = search("onion", null, 3, SearchSort.LOWEST, among)
        assertEquals(listOf(100.0, 200.0, 300.0), lowest.rows.map { it.modal })
    }
}
