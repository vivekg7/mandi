package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AlertsTest {
    private val day = LocalDate.of(2026, 11, 10)
    private val key = SeriesKey("Maharashtra", "Nashik", "Lasalgaon", "Onion", "Red", "FAQ")

    private fun row(modal: Double, arrival: LocalDate = day) = PriceRow(
        key = key,
        arrival = arrival,
        min = modal - 100,
        max = modal + 100,
        modal = modal,
        previousDate = null,
        previousModal = null,
    )

    private val both = PriceAlert(above = 2500, below = 2000)

    /** Runs the rows through the alert in order, starting from the first, and lists what it notified. */
    private fun notified(alert: PriceAlert, vararg rows: PriceRow): List<Zone> {
        var state = Alerts.start(alert, rows.first())
        return rows.drop(1).mapNotNull { row ->
            val check = Alerts.check(alert, state, row)
            state = check.state
            check.crossed
        }
    }

    @Test
    fun crossingUpNotifiesOnceWhileThePriceStaysAbove() {
        val zones = notified(
            both,
            row(2400.0),
            row(2600.0, day.plusDays(1)),
            row(2700.0, day.plusDays(2)),
            row(2550.0, day.plusDays(3)),
        )
        assertEquals(listOf(Zone.ABOVE), zones)
    }

    @Test
    fun carriedForwardReportIsNotANewCrossing() {
        // The pipeline republishes a report for up to 7 days, and the worker sees it on every run.
        val zones = notified(both, row(2400.0), row(2600.0, day.plusDays(1)), row(2600.0, day.plusDays(1)))
        assertEquals(listOf(Zone.ABOVE), zones)
    }

    @Test
    fun fallingBackAndCrossingAgainNotifiesAgain() {
        val zones = notified(
            both,
            row(2400.0),
            row(2600.0, day.plusDays(1)),
            row(2300.0, day.plusDays(2)),
            row(2650.0, day.plusDays(3)),
        )
        assertEquals(listOf(Zone.ABOVE, Zone.ABOVE), zones)
    }

    @Test
    fun crossingDownNotifies() {
        assertEquals(listOf(Zone.BELOW), notified(both, row(2200.0), row(1950.0, day.plusDays(1))))
    }

    @Test
    fun jumpingFromAboveToBelowNotifiesTheNewSide() {
        val zones = notified(both, row(2400.0), row(2600.0, day.plusDays(1)), row(1900.0, day.plusDays(2)))
        assertEquals(listOf(Zone.ABOVE, Zone.BELOW), zones)
    }

    @Test
    fun theLevelItselfIsNotACrossing() {
        assertEquals(emptyList<Zone>(), notified(both, row(2400.0), row(2500.0, day.plusDays(1))))
        assertEquals(emptyList<Zone>(), notified(both, row(2400.0), row(2000.0, day.plusDays(1))))
    }

    @Test
    fun comparesTheRoundedPriceThatIsShown() {
        // ₹2,500.40 is shown as ₹2,500, so it hasn't gone above ₹2,500.
        assertEquals(emptyList<Zone>(), notified(both, row(2400.0), row(2500.4, day.plusDays(1))))
        assertEquals(listOf(Zone.ABOVE), notified(both, row(2400.0), row(2500.6, day.plusDays(1))))
    }

    @Test
    fun aSameDayCorrectionIsChecked() {
        assertEquals(listOf(Zone.ABOVE), notified(both, row(2400.0), row(2600.0)))
    }

    @Test
    fun olderReportIsIgnored() {
        val state = AlertState(Zone.ABOVE, day)
        val check = Alerts.check(both, state, row(1800.0, day.minusDays(1)))
        assertNull(check.crossed)
        assertEquals(state, check.state)
    }

    @Test
    fun noStateStartsSilentlyFromTheRow() {
        val check = Alerts.check(both, null, row(2600.0))
        assertNull(check.crossed)
        assertEquals(AlertState(Zone.ABOVE, day), check.state)
    }

    @Test
    fun oneSidedAlertIgnoresTheOtherSide() {
        val onlyAbove = PriceAlert(above = 2500, below = null)
        assertEquals(emptyList<Zone>(), notified(onlyAbove, row(2400.0), row(100.0, day.plusDays(1))))
        val onlyBelow = PriceAlert(above = null, below = 2000)
        assertEquals(emptyList<Zone>(), notified(onlyBelow, row(2400.0), row(9000.0, day.plusDays(1))))
        assertEquals(listOf(Zone.BELOW), notified(onlyBelow, row(2400.0), row(1999.0, day.plusDays(1))))
    }

    @Test
    fun levelsMustSitEitherSideOfThePrice() {
        assertEquals(PriceAlert(2500, 2000) to null, Alerts.levels(2500, 2000, 2400.0))
        assertEquals(PriceAlert(2500, null) to null, Alerts.levels(2500, null, 2400.0))
        assertEquals(null to LevelError.NONE_SET, Alerts.levels(null, null, 2400.0))
        assertEquals(null to LevelError.ABOVE_TOO_LOW, Alerts.levels(2400, 2000, 2400.0))
        assertEquals(null to LevelError.BELOW_TOO_HIGH, Alerts.levels(2500, 2400, 2400.0))
        assertEquals(null to LevelError.BELOW_TOO_HIGH, Alerts.levels(null, 0, 2400.0))
    }

    @Test
    fun suggestionsAreRoundAndOnTheirOwnSide() {
        assertEquals(2100L to 1900L, Alerts.suggest(2000.0))
        assertEquals(2150L to 1900L, Alerts.suggest(2010.0))
        assertEquals(850L to 760L, Alerts.suggest(805.0))
        assertEquals(12700L to 11400L, Alerts.suggest(12050.0))
        for (price in listOf(15.0, 999.0, 1000.0, 4321.0, 9999.0, 10000.0, 87654.0)) {
            val (above, below) = Alerts.suggest(price)
            val (alert, error) = Alerts.levels(above, below, price)
            assertNull("$price", error)
            assertEquals(PriceAlert(above, below), alert)
        }
    }

    @Test
    fun keepsOnlyTypedDigits() {
        assertEquals("2500", Alerts.typedDigits("2500"))
        assertEquals("2500", Alerts.typedDigits("₹2,500"))
        assertEquals("125000", Alerts.typedDigits(" 1,25,000 "))
        assertEquals("2500", Alerts.typedDigits("२५००"))
        assertEquals("", Alerts.typedDigits("abc"))
        assertEquals("1234567", Alerts.typedDigits("12345678"))
    }

    @Test
    fun encodesAndDecodes() {
        val stored = StoredAlert(PriceAlert(2500, null), AlertState(Zone.BETWEEN, day))
        assertEquals("2500||BETWEEN|2026-11-10", Alerts.encode(stored))
        assertEquals(stored, Alerts.decode(Alerts.encode(stored)))
        val fresh = StoredAlert(PriceAlert(null, 2000), null)
        assertEquals(fresh, Alerts.decode(Alerts.encode(fresh)))
    }

    @Test
    fun dropsDamagedEntries() {
        assertNull(Alerts.decode(""))
        assertNull(Alerts.decode("||BETWEEN|2026-11-10"))
        assertNull(Alerts.decode("2000|2500||"))
        assertNull(Alerts.decode("abc||BETWEEN|2026-11-10"))
        assertNull(Alerts.decode("2500||SIDEWAYS|2026-11-10"))
        assertNull(Alerts.decode("2500||BETWEEN|yesterday"))
        assertNull(Alerts.decode("2500||BETWEEN"))
    }
}
