package com.crylo.mandi.core

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The reported days of one series' history, which is aligned with the state's day axis
 * and has `null` where the market did not report. The chart runs from [firstIndex] to
 * [lastIndex], so days before the first report and after the last take no width.
 */
data class TrendSummary(
    val firstIndex: Int,
    val lastIndex: Int,
    val first: Double,
    val last: Double,
    val low: Double,
    val high: Double,
    val reported: Int,
) {
    /** Some day between the first and last report has no price, so part of the line is a guess. */
    val hasGaps: Boolean get() = reported < lastIndex - firstIndex + 1

    /** How far across the chart [index] sits: 0 at the first report, 1 at the last. */
    fun fraction(index: Int): Double = (index - firstIndex).toDouble() / (lastIndex - firstIndex)

    /**
     * The reported day nearest to a point [fraction] of the way across the chart. A touch
     * on a day with no report picks a neighbour, so the label always shows a real price
     * rather than one made up between two reports. On a tie the later day wins: it is the
     * more recent price.
     */
    fun nearestReported(values: List<Double?>, fraction: Double): Int {
        val target = firstIndex + fraction.coerceIn(0.0, 1.0) * (lastIndex - firstIndex)
        var best = lastIndex
        for (i in firstIndex..lastIndex) {
            if (values.getOrNull(i) == null) continue
            if (abs(i - target) <= abs(best - target)) best = i
        }
        return best
    }

    companion object {
        /** `null` with fewer than two reported days, since one point is not a trend. */
        fun of(values: List<Double?>): TrendSummary? {
            val reported = values.withIndex().filter { it.value != null }
            if (reported.size < 2) return null
            val prices = reported.map { it.value!! }
            return TrendSummary(
                firstIndex = reported.first().index,
                lastIndex = reported.last().index,
                first = prices.first(),
                last = prices.last(),
                low = prices.min(),
                high = prices.max(),
                reported = reported.size,
            )
        }
    }
}

/**
 * A price axis with two or three grid lines at round rupee values (₹2,400, ₹2,600, ...),
 * from [min] to [max] in equal steps.
 */
data class PriceScale(val min: Double, val max: Double, val ticks: List<Double>) {
    /** Where [value] sits on the axis: 0 at [min], 1 at [max]. */
    fun fraction(value: Double): Double = (value - min) / (max - min)

    companion object {
        /**
         * The smallest round step (1, 2, 2.5 or 5 times a power of ten) whose multiples
         * cover [low]..[high] in at most two intervals. The smallest one that fits keeps
         * the line as tall as the round values allow.
         */
        fun of(low: Double, high: Double): PriceScale {
            require(low <= high) { "low > high" }
            // A ₹10 move on a ₹2,450 crop is noise, but stretched to the full height it
            // would look like a crash. So the axis always spans at least 5% of the price,
            // and a flat series sits in the middle instead of on an edge.
            val mid = (low + high) / 2
            val minSpan = max(mid * MIN_SPAN_FRACTION, 2.0)
            var lo = low
            var hi = high
            if (hi - lo < minSpan) {
                lo = mid - minSpan / 2
                hi = mid + minSpan / 2
            }
            // Prices are never negative, so neither is the axis.
            if (lo < 0) {
                hi -= lo
                lo = 0.0
            }
            for (step in steps()) {
                val bottom = floor(lo / step) * step
                val top = ceil(hi / step) * step
                val intervals = ((top - bottom) / step).roundToInt()
                if (intervals in 1..2) return PriceScale(bottom, top, (0..intervals).map { bottom + it * step })
            }
            error("no step fits $low..$high")
        }

        private const val MIN_SPAN_FRACTION = 0.05

        // Whole rupees only: prices are quoted in whole rupees, so ₹2.5 steps would only
        // add decimals to the labels.
        private fun steps(): Sequence<Double> = generateSequence(1.0) { it * 10 }
            .takeWhile { it < 1e15 }
            .flatMap { p -> if (p < 10) sequenceOf(p, 2 * p, 5 * p) else sequenceOf(p, 2 * p, 2.5 * p, 5 * p) }
    }
}
