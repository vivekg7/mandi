package com.crylo.mandi.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Weekly average modal prices for about a year, from `weekly/<state>/<district>.json`
 * (docs/data-format.md). Each value is the mean of one week's reported modal prices, Monday
 * to Sunday, and [weeks] holds every Monday from the first to the last, so a list position is
 * a week and `null` is a week with no report, as in [StateHistory].
 */
data class WeeklyHistory(
    val generated: String,
    val weeks: List<LocalDate>,
    val series: Map<SeriesKey, List<Double?>>,
) {
    fun valuesFor(key: SeriesKey): List<Double?> = series[key] ?: emptyList()
}

/** One week's average: [week] is its Monday. */
data class WeekPrice(val week: LocalDate, val price: Double)

object Weekly {
    /**
     * Fewer reported weeks than this and the year view is left out. The daily chart already
     * covers 30 days, about four weeks, so a year view of five or six weeks would say nothing
     * new; eight is two months, twice what the daily chart shows.
     */
    const val MIN_WEEKS = 8

    /**
     * The file holding a series' weekly prices. One file per district, not per state: a year of
     * Tamil Nadu's 7,000 series is about 1 MB gzipped, and the screen draws one line. Must match
     * `weekly_path` in pipeline/fetch_mandi.py.
     */
    fun path(key: SeriesKey): String = "weekly/${key.stateSlug}/${Slug.of(key.district).ifEmpty { "_" }}.json"

    /** True when the series has enough weeks for a year view to show more than 30 days do. */
    fun showsYear(values: List<Double?>): Boolean = values.count { it != null } >= MIN_WEEKS

    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /**
     * The price in the same week a year before [day], for "Same time last year": the week 52
     * weeks back, else 51 or 53. A year is 52 weeks and a day or two, so the same dates drift by
     * a week every few years, and a market that skipped that one week (a holiday, a strike)
     * would otherwise show nothing. 51 comes before 53 only because it is the more recent.
     * Looked up by date, not position, so it doesn't rely on the weeks being consecutive.
     */
    fun lastYear(history: WeeklyHistory, key: SeriesKey, day: LocalDate): WeekPrice? {
        val values = history.valuesFor(key)
        val byWeek = history.weeks.withIndex().associate { (i, week) -> week to values.getOrNull(i) }
        val thisWeek = weekStart(day)
        for (back in longArrayOf(52, 51, 53)) {
            val week = thisWeek.minusWeeks(back)
            byWeek[week]?.let { return WeekPrice(week, it) }
        }
        return null
    }
}
