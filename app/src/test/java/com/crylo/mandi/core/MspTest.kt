package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class MspTest {
    private val nov2026 = LocalDate.of(2026, 11, 10)

    @Test
    fun agmarknetNamesMapToTheirCrop() {
        assertEquals(MspPrice("2026-27", 2585), Msp.lookup("Wheat", "Dara", "FAQ", nov2026))
        assertEquals(MspPrice("2026-27", 8450), Msp.lookup("Arhar (Tur/Red Gram)(Whole)", "Other", "FAQ", nov2026))
        assertEquals(MspPrice("2026-27", 5875), Msp.lookup("Bengal Gram(Gram)(Whole)", "Desi", "FAQ", nov2026))
        assertEquals(MspPrice("2026-27", 8780), Msp.lookup("Green Gram (Moong)(Whole)", "Moong", "FAQ", nov2026))
        assertEquals(MspPrice("2026-27", 8200), Msp.lookup("Black Gram (Urd Beans)(Whole)", "Black Gram", "FAQ", nov2026))
        assertEquals(MspPrice("2026-27", 2900), Msp.lookup("Bajra(Pearl Millet/Cumbu)", "Hybrid", "FAQ", nov2026))
        assertEquals(MspPrice("2026-27", 10346), Msp.lookup("Sesamum(Sesame,Gingelly,Til)", "White", "FAQ", nov2026))
        assertEquals(MspPrice("2026-27", 6200), Msp.lookup("Mustard", "Sarson(Black)", "FAQ", nov2026))
    }

    @Test
    fun processedFormsAndCropsWithoutAnMspHaveNone() {
        assertNull(Msp.lookup("Arhar Dal(Tur Dal)", "Arhar Dal", "FAQ", nov2026))
        assertNull(Msp.lookup("Wheat Atta", "Atta", "FAQ", nov2026))
        assertNull(Msp.lookup("Onion", "Red", "FAQ", nov2026))
        assertNull(Msp.lookup("Paddy(Dhan)(Basmati)", "1121", "FAQ", nov2026))
        assertNull(Msp.lookup("Paddy(Dhan)(Common)", "Pusa Basmati", "FAQ", nov2026))
        assertNull(Msp.lookup("Soyabean", "Black", "FAQ", nov2026))
    }

    @Test
    fun paddyGradeComesFromTheVarietyNotTheCommodityName() {
        assertEquals(
            MspPrice("2026-27", 2441, MspKind.PADDY_COMMON),
            Msp.lookup("Paddy(Dhan)(Common)", "Common", "FAQ", nov2026),
        )
        assertEquals(
            MspPrice("2026-27", 2461, MspKind.PADDY_GRADE_A),
            Msp.lookup("Paddy(Dhan)(Common)", "Grade A", "FAQ", nov2026),
        )
        // "(Common)" in the name means not basmati, so an unnamed variety is the lower rate, assumed.
        assertEquals(
            MspPrice("2026-27", 2441, MspKind.PADDY_COMMON, assumed = true),
            Msp.lookup("Paddy(Dhan)(Common)", "Sona", "FAQ", nov2026),
        )
    }

    @Test
    fun cottonAndJowarShowTheLowerRateUnlessTheVarietySays() {
        assertEquals(
            MspPrice("2026-27", 8267, MspKind.COTTON_MEDIUM_STAPLE, assumed = true),
            Msp.lookup("Cotton", "H-4(A) 27mm FIne", "FAQ", nov2026),
        )
        assertEquals(
            MspPrice("2026-27", 8667, MspKind.COTTON_LONG_STAPLE),
            Msp.lookup("Cotton", "Long Staple", "FAQ", nov2026),
        )
        assertNull(Msp.lookup("Cotton", "Lint", "FAQ", nov2026))
        assertEquals(
            MspPrice("2026-27", 4073, MspKind.JOWAR_MALDANDI),
            Msp.lookup("Jowar(Sorghum)", "Maldandi", "FAQ", nov2026),
        )
        assertEquals(
            MspPrice("2026-27", 4023, MspKind.JOWAR_HYBRID, assumed = true),
            Msp.lookup("Jowar(Sorghum)", "Local", "FAQ", nov2026),
        )
    }

    @Test
    fun theSeasonFollowsTheArrivalDate() {
        // Kharif runs October to September.
        assertEquals(MspPrice("2025-26", 2369, MspKind.PADDY_COMMON), Msp.lookup("Paddy(Dhan)(Common)", "Common", "FAQ", LocalDate.of(2026, 9, 30)))
        assertEquals(MspPrice("2026-27", 2441, MspKind.PADDY_COMMON), Msp.lookup("Paddy(Dhan)(Common)", "Common", "FAQ", LocalDate.of(2026, 10, 1)))
        // Rabi runs April to March.
        assertEquals(MspPrice("2026-27", 2585), Msp.lookup("Wheat", "Dara", "FAQ", LocalDate.of(2027, 3, 31)))
        assertEquals(MspPrice("2027-28", 2610), Msp.lookup("Wheat", "Dara", "FAQ", LocalDate.of(2027, 4, 1)))
        // No figure is shown for a season that is not in the table yet.
        assertNull(Msp.lookup("Wheat", "Dara", "FAQ", LocalDate.of(2028, 4, 1)))
        assertNull(Msp.lookup("Wheat", "Dara", "FAQ", LocalDate.of(2026, 3, 31)))
        assertNull(Msp.lookup("Maize", "Yellow", "FAQ", LocalDate.of(2027, 10, 1)))
    }

    @Test
    fun shortfallIsInWholeRupeesAndOnlyWhenBelow() {
        val msp = MspPrice("2026-27", 2441)
        assertEquals(141L, msp.shortfall(2300.0))
        assertNull(msp.shortfall(2441.0))
        assertNull(msp.shortfall(2440.6))
        assertNull(msp.shortfall(2600.0))
    }
}
