package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendTest {
    @Test
    fun summaryNeedsTwoReportedDays() {
        assertNull(TrendSummary.of(emptyList()))
        assertNull(TrendSummary.of(listOf(null, 2400.0, null)))
    }

    @Test
    fun summarySkipsDaysWithNoReport() {
        val s = TrendSummary.of(listOf(null, 2400.0, null, 2300.0, 2683.0, 2500.0, null))!!
        assertEquals(1, s.firstIndex)
        assertEquals(5, s.lastIndex)
        assertEquals(2400.0, s.first, 0.0)
        assertEquals(2500.0, s.last, 0.0)
        assertEquals(2300.0, s.low, 0.0)
        assertEquals(2683.0, s.high, 0.0)
        assertEquals(4, s.reported)
        assertTrue(s.hasGaps)
    }

    @Test
    fun missingDaysOutsideTheReportsAreNotGaps() {
        assertFalse(TrendSummary.of(listOf(null, 1.0, 2.0, 3.0, null))!!.hasGaps)
    }

    @Test
    fun fractionRunsFromFirstToLastReport() {
        val s = TrendSummary.of(listOf(null, 1.0, null, null, 5.0))!!
        assertEquals(0.0, s.fraction(1), 1e-9)
        assertEquals(1.0 / 3, s.fraction(2), 1e-9)
        assertEquals(1.0, s.fraction(4), 1e-9)
    }

    @Test
    fun touchPicksTheNearestReportedDay() {
        //            0      1     2     3     4     5     6
        val values = listOf(2400.0, null, null, 2500.0, null, null, 2683.0)
        val s = TrendSummary.of(values)!!
        assertEquals(0, s.nearestReported(values, 0.0))
        assertEquals(6, s.nearestReported(values, 1.0))
        // Day 1 has no report; day 0 is nearer than day 3.
        assertEquals(0, s.nearestReported(values, 1.0 / 6))
        // Day 2 has no report; day 3 is nearer than day 0.
        assertEquals(3, s.nearestReported(values, 2.0 / 6))
        assertEquals(3, s.nearestReported(values, 3.4 / 6))
    }

    @Test
    fun touchTieGoesToTheLaterDay() {
        val values = listOf(1.0, null, 3.0)
        assertEquals(2, TrendSummary.of(values)!!.nearestReported(values, 0.5))
    }

    @Test
    fun touchOutsideThePlotClampsToTheEnds() {
        val values = listOf(null, 1.0, 2.0, 3.0, null)
        val s = TrendSummary.of(values)!!
        assertEquals(1, s.nearestReported(values, -0.5))
        assertEquals(3, s.nearestReported(values, 7.0))
    }

    @Test
    fun scaleUsesRoundSteps() {
        assertEquals(listOf(2400.0, 2600.0, 2800.0), PriceScale.of(2400.0, 2683.0).ticks)
        // 100 and 200 would need three intervals; 250 covers it in two.
        assertEquals(listOf(2250.0, 2500.0, 2750.0), PriceScale.of(2390.0, 2610.0).ticks)
        assertEquals(listOf(100000.0, 120000.0, 140000.0), PriceScale.of(105000.0, 123456.0).ticks)
    }

    @Test
    fun flatSeriesGetsARangeAroundIt() {
        val scale = PriceScale.of(2450.0, 2450.0)
        assertEquals(listOf(2200.0, 2400.0, 2600.0), scale.ticks)
        assertTrue(scale.fraction(2450.0) in 0.2..0.8)
    }

    @Test
    fun smallMoveIsNotStretchedToFullHeight() {
        val scale = PriceScale.of(2450.0, 2460.0)
        assertTrue(scale.max - scale.min >= 0.05 * 2455)
    }

    @Test
    fun scaleNeverGoesBelowZero() {
        assertEquals(listOf(0.0, 1.0, 2.0), PriceScale.of(0.0, 0.0).ticks)
        assertTrue(PriceScale.of(1.0, 3.0).min >= 0.0)
    }

    @Test
    fun fractionMapsTheAxisEnds() {
        val scale = PriceScale.of(2400.0, 2683.0)
        assertEquals(0.0, scale.fraction(2400.0), 1e-9)
        assertEquals(1.0, scale.fraction(2800.0), 1e-9)
        assertEquals(0.5, scale.fraction(2600.0), 1e-9)
    }

    @Test
    fun everyScaleCoversItsRangeWithTwoOrThreeWholeRupeeLines() {
        val lows = listOf(0.0, 7.0, 95.0, 640.0, 1999.0, 2390.0, 4801.0, 15500.0, 98765.0)
        val spans = listOf(0.0, 1.0, 13.0, 99.0, 283.0, 1000.0, 7321.0, 50000.0)
        for (low in lows) for (span in spans) {
            val high = low + span
            val scale = PriceScale.of(low, high)
            val label = "$low..$high -> ${scale.ticks}"
            assertTrue(label, scale.ticks.size in 2..3)
            assertTrue(label, scale.min <= low && scale.max >= high)
            assertTrue(label, scale.ticks.all { it >= 0.0 && it == Math.rint(it) })
            assertEquals(label, scale.min, scale.ticks.first(), 0.0)
            assertEquals(label, scale.max, scale.ticks.last(), 0.0)
        }
    }
}
