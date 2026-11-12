package com.crylo.mandi.core

import java.time.LocalDate

/** The user's own area: a state by slug, and optionally one district in it. */
data class Area(val stateSlug: String, val district: String?)

/** One commodity's prices across an area's markets, for "Today in <district>". */
data class AreaCommodity(
    /** The full Agmarknet name, so a tap can search for exactly this commodity. */
    val commodity: String,
    /** Markets that reported it, counted once however many varieties they report. */
    val markets: Int,
    /** Lowest and highest modal price among those reports, per quintal. */
    val lowModal: Double,
    val highModal: Double,
    /** The newest arrival date among those reports. */
    val latest: LocalDate,
)

/**
 * The commodities most widely reported in an area, for the home screen.
 *
 * Ranked by how many markets reported a commodity, since that is the closest thing the
 * data has to "what is being traded here": the dataset has no arrival quantities.
 */
object AreaSummary {
    /** Enough to cover a district's staple crops while staying a glance, not a list. */
    const val LIMIT = 10

    /**
     * How far behind the area's newest report a report may be and still count. State
     * files carry prices forward for 7 days, and a week-old price would widen today's
     * range and inflate the market count. Two days still keeps markets that skipped a
     * Sunday or report late, so the section is not empty every morning before the day's
     * reports come in.
     */
    const val RECENT_DAYS = 2L

    fun top(rows: List<PriceRow>, district: String?, limit: Int = LIMIT): List<AreaCommodity> {
        val area = if (district == null) rows else rows.filter { it.key.district == district }
        val newest = area.maxOfOrNull { it.arrival } ?: return emptyList()
        val since = newest.minusDays(RECENT_DAYS)
        return area.asSequence()
            .filter { !it.arrival.isBefore(since) }
            .groupBy { it.key.commodity }
            .map { (commodity, reports) ->
                // Market names repeat across districts, so a state-wide count needs both.
                val byMarket = reports.groupBy { it.key.district to it.key.market }
                // Each market's latest day only: when it reported one variety today and
                // another two days ago, the older price is no longer what it trades at.
                val latest = byMarket.values.flatMap { atMarket ->
                    val day = atMarket.maxOf { it.arrival }
                    atMarket.filter { it.arrival == day }
                }
                AreaCommodity(
                    commodity = commodity,
                    markets = byMarket.size,
                    lowModal = latest.minOf { it.modal },
                    highModal = latest.maxOf { it.modal },
                    latest = latest.maxOf { it.arrival },
                )
            }
            .sortedWith(compareByDescending<AreaCommodity> { it.markets }.thenBy { it.commodity })
            .take(limit)
    }
}
