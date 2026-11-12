package com.crylo.mandi.core

import java.time.Instant
import java.time.OffsetDateTime

/** One starred price as the home-screen widget shows it. */
sealed interface WidgetLine {
    val key: SeriesKey

    data class Priced(override val key: SeriesKey, val row: PriceRow) : WidgetLine

    /** The state's file is on the phone, but this market hasn't reported in the last 7 days. */
    data class NoReport(override val key: SeriesKey) : WidgetLine

    /**
     * The state's file was never downloaded. The widget only reads what the app has saved, so
     * this says "open the app" rather than "no report", which would be a claim about the market.
     */
    data class NotLoaded(override val key: SeriesKey) : WidgetLine
}

data class WidgetPicks(
    val lines: List<WidgetLine>,
    /** Favourites left out for lack of room, so the widget can say the list is cut. */
    val more: Int,
    /** The oldest `generated` stamp among the state files behind [lines]; null when none was read. */
    val generated: String?,
)

/** Picks which starred prices the home-screen widget has room for, from the state files on the phone. */
object WidgetPicker {
    /** About what a 4×4 widget shows; anyone with more favourites has the app for them. */
    const val LIMIT = 5

    /**
     * [favourites] in the order the home screen lists them; [states] by slug, holding only the
     * files that are on the phone.
     *
     * Prices come first, keeping that order: with room for a handful of lines, a price is worth
     * more than a line saying there isn't one. The stamp is the oldest file's, so the header
     * never claims the prices are newer than the stalest one shown.
     */
    fun pick(favourites: List<SeriesKey>, states: Map<String, StateData>, limit: Int = LIMIT): WidgetPicks {
        val lines = favourites.map { key ->
            val state = states[key.stateSlug]
            val row = state?.find(key)
            when {
                row != null -> WidgetLine.Priced(key, row)
                state != null -> WidgetLine.NoReport(key)
                else -> WidgetLine.NotLoaded(key)
            }
        }
        // sortedBy is stable, so each group keeps the home screen's order.
        val shown = lines.sortedBy { if (it is WidgetLine.Priced) 0 else 1 }.take(limit)
        val generated = shown
            .mapNotNull { states[it.key.stateSlug]?.generated }
            .distinct()
            .minByOrNull(::instantOrLast)
        return WidgetPicks(shown, lines.size - shown.size, generated)
    }

    // The pipeline writes "2026-11-10T08:00:05+00:00". OffsetDateTime rather than Instant.parse,
    // which only learned to read an offset (rather than "Z") in Java 12. A stamp that doesn't
    // parse sorts last, so it is used only when there's nothing better.
    private fun instantOrLast(stamp: String): Instant =
        runCatching { OffsetDateTime.parse(stamp).toInstant() }.getOrDefault(Instant.MAX)
}
