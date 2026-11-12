package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyTest {
    private val key = SeriesKey("Tamil Nadu", "Salem", "Salem(Uzhavar Sandhai )", "Tomato", "Hybrid", "")

    /** Consecutive Mondays from [first], with [values] in order. */
    private fun history(first: LocalDate, values: List<Double?>) =
        WeeklyHistory("g", values.indices.map { first.plusWeeks(it.toLong()) }, mapOf(key to values))

    @Test
    fun pathMatchesThePipeline() {
        // pipeline: weekly/<slugify(state)>/<slugify(district) or "_">.json
        assertEquals("weekly/tamil-nadu/salem.json", Weekly.path(key))
        assertEquals("weekly/goa/north-goa.json", Weekly.path(key.copy(state = "Goa", district = "North Goa")))
        assertEquals("weekly/goa/_.json", Weekly.path(key.copy(state = "Goa", district = "")))
    }

    @Test
    fun yearViewNeedsEightReportedWeeks() {
        assertFalse(Weekly.showsYear(emptyList()))
        assertFalse(Weekly.showsYear(List(7) { 2000.0 } + List(10) { null }))
        assertTrue(Weekly.showsYear(List(8) { 2000.0 }))
        assertTrue(Weekly.showsYear(listOf(2000.0, null) + List(7) { 2100.0 }))
    }

    @Test
    fun weekStartsOnMonday() {
        assertEquals(LocalDate.of(2026, 11, 9), Weekly.weekStart(LocalDate.of(2026, 11, 9)))
        assertEquals(LocalDate.of(2026, 11, 9), Weekly.weekStart(LocalDate.of(2026, 11, 15)))
        assertEquals(LocalDate.of(2026, 11, 16), Weekly.weekStart(LocalDate.of(2026, 11, 16)))
    }

    @Test
    fun lastYearIsFiftyTwoWeeksBack() {
        // 60 weeks ending with the week of 9 Nov 2026; 52 back is 10 Nov 2025 (index 7).
        val first = LocalDate.of(2025, 9, 22)
        val values = List(60) { 2000.0 + it }
        val found = Weekly.lastYear(history(first, values), key, LocalDate.of(2026, 11, 12))!!
        assertEquals(LocalDate.of(2025, 11, 10), found.week)
        assertEquals(2007.0, found.price, 0.0)
    }

    @Test
    fun lastYearFallsBackOneWeekEitherWay() {
        val first = LocalDate.of(2025, 9, 22)
        val day = LocalDate.of(2026, 11, 12)
        // 52 back missing: 51 back (17 Nov 2025) first, as the more recent.
        val no52 = MutableList<Double?>(60) { 2000.0 + it }.apply { this[7] = null }
        assertEquals(LocalDate.of(2025, 11, 17), Weekly.lastYear(history(first, no52), key, day)!!.week)
        // Then 53 back (3 Nov 2025).
        val only53 = MutableList<Double?>(60) { null }.apply { this[6] = 1900.0 }
        assertEquals(WeekPrice(LocalDate.of(2025, 11, 3), 1900.0), Weekly.lastYear(history(first, only53), key, day))
        // Two weeks off is not the same time of year.
        val only54 = MutableList<Double?>(60) { null }.apply { this[5] = 1900.0 }
        assertNull(Weekly.lastYear(history(first, only54), key, day))
    }

    @Test
    fun lastYearNeedsAYearOfHistory() {
        val recent = history(LocalDate.of(2026, 8, 3), List(15) { 2000.0 })
        assertNull(Weekly.lastYear(recent, key, LocalDate.of(2026, 11, 12)))
        assertNull(Weekly.lastYear(recent, key.copy(market = "Attur"), LocalDate.of(2026, 11, 12)))
    }
}
