package com.crylo.mandi.core

import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * "Tell me when the price goes above [above] or below [below]", in whole rupees per quintal.
 * Either side may be left out, not both. Built through [Alerts.levels], which checks that.
 */
data class PriceAlert(val above: Long?, val below: Long?) {
    fun zone(price: Long): Zone = when {
        above != null && price > above -> Zone.ABOVE
        below != null && price < below -> Zone.BELOW
        else -> Zone.BETWEEN
    }
}

/** Where a price sits against an alert's levels. */
enum class Zone { BELOW, BETWEEN, ABOVE }

/**
 * What the last check saw: the zone of the modal price and that report's arrival date. The
 * zone, not the price, is what's remembered, so a price that stays above the level on report
 * after report (or the same report carried forward for a week) is one crossing, told once.
 */
data class AlertState(val zone: Zone, val seen: LocalDate)

/** The outcome of one check: the state to keep, and the level crossed if the user should hear of it. */
data class AlertCheck(val state: AlertState, val crossed: Zone?)

/** An alert with what its last check saw, as kept on the device. */
data class StoredAlert(val alert: PriceAlert, val state: AlertState?)

/** Why the levels typed into the alert dialog can't be saved. */
enum class LevelError { NONE_SET, ABOVE_TOO_LOW, BELOW_TOO_HIGH }

object Alerts {
    /**
     * The state an alert starts from: the price the user was looking at when they set it.
     * Starting from there, rather than from nothing, means saving an alert never notifies
     * straight away about a price that is already on screen.
     */
    fun start(alert: PriceAlert, row: PriceRow): AlertState = AlertState(alert.zone(rupees(row.modal)), row.arrival)

    /**
     * Compares a newly downloaded [row] with what the last check saw, and notifies only on
     * moving into the above or below zone from somewhere else.
     *
     * A report older than the last one seen is ignored: it can only come from a stale copy
     * (an old cache, or the pipeline briefly publishing an earlier run), and acting on it
     * would re-notify a crossing the user was already told about. A report of the same day is
     * checked again, since a market can correct its price later that day.
     */
    fun check(alert: PriceAlert, state: AlertState?, row: PriceRow): AlertCheck {
        if (state == null) return AlertCheck(start(alert, row), crossed = null)
        if (row.arrival < state.seen) return AlertCheck(state, crossed = null)
        val zone = alert.zone(rupees(row.modal))
        val crossed = zone.takeIf { it != Zone.BETWEEN && it != state.zone }
        return AlertCheck(AlertState(zone, row.arrival), crossed)
    }

    /**
     * Checks levels typed against the latest [modal] price. Each must be on its own side of
     * the price: "above" a level the price is already over would stay silent until the price
     * fell and came back, which is not what anyone typing it means. That also keeps "below"
     * under "above".
     */
    fun levels(above: Long?, below: Long?, modal: Double): Pair<PriceAlert?, LevelError?> {
        val price = rupees(modal)
        return when {
            above == null && below == null -> null to LevelError.NONE_SET
            above != null && above <= price -> null to LevelError.ABOVE_TOO_LOW
            below != null && (below >= price || below <= 0) -> null to LevelError.BELOW_TOO_HIGH
            else -> PriceAlert(above, below) to null
        }
    }

    /**
     * Levels to prefill the dialog with: about 5% either side of [modal], rounded to a step
     * that reads as a price someone would pick (₹10 under ₹1,000, ₹50 under ₹10,000, else
     * ₹100). Above is always over the price and below always under it, as [levels] requires.
     */
    fun suggest(modal: Double): Pair<Long, Long> {
        val price = rupees(modal)
        val step = when {
            price < 1_000 -> 10L
            price < 10_000 -> 50L
            else -> 100L
        }
        // Whole-number arithmetic: 1.05 has no exact binary form, and a price landing a hair
        // over a step would be rounded up to the next one.
        val unit = 100 * step
        val above = (price * 105 + unit - 1) / unit * step
        val below = price * 95 / unit * step
        return above to below
    }

    /**
     * What a price box keeps of the typed text: its digits, as 0–9, at most seven (₹99,99,999
     * a quintal is far beyond any crop). Any script's digits count, since a Hindi keyboard may
     * type २५००, and they come back as 0–9, which is how prices are shown everywhere else.
     * Anything else, such as a ₹ sign or commas, is dropped.
     */
    fun typedDigits(text: String): String = text
        .mapNotNull { c -> Character.digit(c, 10).takeIf { it >= 0 }?.let { '0' + it } }
        .take(7)
        .joinToString("")

    /** "2500|2200|BETWEEN|2026-11-10", with an empty field for a side or a state not set. */
    fun encode(stored: StoredAlert): String = listOf(
        stored.alert.above?.toString().orEmpty(),
        stored.alert.below?.toString().orEmpty(),
        stored.state?.zone?.name.orEmpty(),
        stored.state?.seen?.toString().orEmpty(),
    ).joinToString("|")

    /** Null for anything [encode] would not have written, so a damaged entry is dropped, not misread. */
    fun decode(text: String): StoredAlert? {
        val parts = text.split("|")
        if (parts.size != 4) return null
        val above = parts[0].ifEmpty { null }?.let { it.toLongOrNull() ?: return null }
        val below = parts[1].ifEmpty { null }?.let { it.toLongOrNull() ?: return null }
        if (above == null && below == null) return null
        if (above != null && below != null && below >= above) return null
        val zone = parts[2].ifEmpty { null }?.let { name -> Zone.entries.firstOrNull { it.name == name } ?: return null }
        val seen = parts[3].ifEmpty { null }?.let { runCatching { LocalDate.parse(it) }.getOrNull() ?: return null }
        val state = if (zone != null && seen != null) AlertState(zone, seen) else null
        return StoredAlert(PriceAlert(above, below), state)
    }

    /** Whole rupees, as the price is shown: ₹2,500.40 on screen is ₹2,500, and so is the comparison. */
    private fun rupees(modal: Double): Long = modal.roundToLong()
}
