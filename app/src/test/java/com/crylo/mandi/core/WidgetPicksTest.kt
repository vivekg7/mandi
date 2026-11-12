package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WidgetPicksTest {
    private val day = LocalDate.of(2026, 11, 10)

    private fun key(state: String, market: String, commodity: String) =
        SeriesKey(state, "District", market, commodity, "Other", "FAQ")

    private fun row(key: SeriesKey, modal: Double = 2000.0) =
        PriceRow(key, day, modal - 100, modal + 100, modal, null, null)

    private fun state(name: String, generated: String, vararg rows: PriceRow) =
        StateData(name, generated, rows.toList())

    private val goaOnion = key("Goa", "Mapusa", "Onion")
    private val goaPotato = key("Goa", "Mapusa", "Potato")
    private val keralaRice = key("Kerala", "Kochi", "Rice")
    private val punjabWheat = key("Punjab", "Khanna", "Wheat")

    @Test
    fun noFavouritesShowsNothing() {
        val picks = WidgetPicker.pick(emptyList(), emptyMap())
        assertEquals(emptyList<WidgetLine>(), picks.lines)
        assertEquals(0, picks.more)
        assertNull(picks.generated)
    }

    @Test
    fun tellsAMissingReportFromAFileNeverDownloaded() {
        val states = mapOf("goa" to state("Goa", "2026-11-10T08:00:05+00:00", row(goaOnion)))
        val picks = WidgetPicker.pick(listOf(goaOnion, goaPotato, keralaRice), states)
        assertEquals(
            listOf(
                WidgetLine.Priced(goaOnion, row(goaOnion)),
                WidgetLine.NoReport(goaPotato),
                WidgetLine.NotLoaded(keralaRice),
            ),
            picks.lines,
        )
    }

    @Test
    fun pricesComeFirstAndEachGroupKeepsItsOrder() {
        val states = mapOf(
            "goa" to state("Goa", "g", row(goaPotato)),
            "punjab" to state("Punjab", "g", row(punjabWheat)),
        )
        // Home-screen order: Onion (no report), Potato, Rice (not downloaded), Wheat.
        val picks = WidgetPicker.pick(listOf(goaOnion, goaPotato, keralaRice, punjabWheat), states)
        assertEquals(
            listOf(goaPotato, punjabWheat, goaOnion, keralaRice),
            picks.lines.map { it.key },
        )
    }

    @Test
    fun cutsToTheLimitAndCountsTheRest() {
        val keys = (1..8).map { key("Goa", "Market $it", "Onion") }
        val states = mapOf("goa" to state("Goa", "g", *keys.drop(2).map(::row).toTypedArray()))
        val picks = WidgetPicker.pick(keys, states)
        assertEquals(WidgetPicker.LIMIT, picks.lines.size)
        assertEquals(3, picks.more)
        // The six with prices win over the two without; the first five of those are shown.
        assertEquals(keys.subList(2, 7), picks.lines.map { it.key })
    }

    @Test
    fun stampIsTheOldestFileBehindTheShownLines() {
        val states = mapOf(
            "goa" to state("Goa", "2026-11-10T11:00:05+00:00", row(goaOnion)),
            "kerala" to state("Kerala", "2026-11-10T08:00:05+00:00", row(keralaRice)),
            // Older still, but cut by the limit, so it says nothing about what is on screen.
            "punjab" to state("Punjab", "2026-11-09T08:00:05+00:00", row(punjabWheat)),
        )
        val picks = WidgetPicker.pick(listOf(goaOnion, keralaRice, punjabWheat), states, limit = 2)
        assertEquals("2026-11-10T08:00:05+00:00", picks.generated)
    }

    @Test
    fun anUnreadableStampLosesToAReadableOne() {
        val states = mapOf(
            "goa" to state("Goa", "garbled", row(goaOnion)),
            "kerala" to state("Kerala", "2026-11-10T08:00:05+00:00", row(keralaRice)),
        )
        assertEquals("2026-11-10T08:00:05+00:00", WidgetPicker.pick(listOf(goaOnion, keralaRice), states).generated)
    }
}
