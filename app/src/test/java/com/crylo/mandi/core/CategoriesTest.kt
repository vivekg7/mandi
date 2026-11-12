package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CategoriesTest {
    @Test
    fun commonNamesLandInTheirGroups() {
        assertEquals(Category.VEGETABLES, Categories.of("Onion"))
        assertEquals(Category.VEGETABLES, Categories.of("Bhindi(Ladies Finger)"))
        assertEquals(Category.FRUITS, Categories.of("Mango(Raw-Ripe)"))
        assertEquals(Category.CEREALS, Categories.of("Paddy(Fine/Superfine/Grade A)"))
        assertEquals(Category.PULSES, Categories.of("Arhar (Tur/Red Gram)(Whole)"))
        assertEquals(Category.PULSES, Categories.of("Bengal Gram(Gram)(Whole)"))
        assertEquals(Category.OILSEEDS, Categories.of("Sesamum(Sesame,Gingelly,Til)"))
        assertEquals(Category.SPICES, Categories.of("Dry Chillies"))
        assertEquals(Category.FLOWERS, Categories.of("Marigold(Calcutta)"))
    }

    @Test
    fun theBracketDecidesWhereItHasTo() {
        assertEquals(Category.VEGETABLES, Categories.of("Ginger(Green)"))
        assertEquals(Category.SPICES, Categories.of("Ginger(Dry)"))
        assertEquals(Category.VEGETABLES, Categories.of("Cowpea(Veg)"))
        assertEquals(Category.PULSES, Categories.of("Cowpea (Lobia/Karamani)"))
    }

    @Test
    fun unknownNamesGoToOther() {
        assertEquals(Category.OTHER, Categories.of("Wood"))
        assertEquals(Category.OTHER, Categories.of("Something New(Big)"))
        assertEquals(Category.OTHER, Categories.of(""))
    }

    @Test
    fun caseAndSpacingDoNotMatter() {
        assertEquals(Category.VEGETABLES, Categories.of("  bottle   GOURD "))
    }

    /** Every name with ten or more rows in a published run (12 Nov 2026) has a real group. */
    @Test
    fun widelyReportedNamesAreCovered() {
        val other = REPORTED.filter { Categories.of(it) == Category.OTHER }
        assertTrue("Not classified: $other", other.isEmpty())
    }

    @Test
    fun groupsComeInCategoryOrderAndKeepRowOrder() {
        val rows = listOf("Apple", "Onion", "Wheat", "Banana", "Wood", "Potato").map(::row)
        val groups = Categories.group(rows)
        assertEquals(listOf(Category.VEGETABLES, Category.FRUITS, Category.CEREALS, Category.OTHER), groups.map { it.first })
        assertEquals(listOf("Onion", "Potato"), groups.first().second.map { it.key.commodity })
        assertEquals(listOf("Apple", "Banana"), groups[1].second.map { it.key.commodity })
    }

    private fun row(commodity: String) = PriceRow(
        key = SeriesKey("Goa", "North Goa", "Mapusa", commodity, "Other", "FAQ"),
        arrival = LocalDate.of(2026, 11, 12),
        min = 1000.0,
        max = 2000.0,
        modal = 1500.0,
        previousDate = null,
        previousModal = null,
    )

    private companion object {
        // Cotton, wood and betel leaves also report this widely, and belong in Other.
        val REPORTED = listOf(
            "Tomato", "Brinjal", "Green Chilli", "Potato", "Onion", "Bhindi(Ladies Finger)", "Banana",
            "Bottle gourd", "Bitter gourd", "Cabbage", "Pumpkin", "Cauliflower", "Raddish", "Banana - Green",
            "Carrot", "Snakeguard", "Ridgeguard(Tori)", "Amaranthus", "Ginger(Green)", "Coconut",
            "Coriander(Leaves)", "Drumstick", "Paddy(Common)", "Cluster beans", "Ashgourd", "Lemon",
            "Onion Green", "Beetroot", "Cucumbar(Kheera)", "Green Avare(W)", "Papaya", "Mint(Pudina)", "Beans",
            "Guava", "Elephant Yam(Suran)/Amorphophallus", "Chow Chow", "Garlic", "Capsicum", "Mango(Raw-Ripe)",
            "Thondekai", "Sweet Potato", "Maize", "Tapioca", "Yam(Ratalu)", "Colacasia", "Knool Khol", "Apple",
            "Amla(Nelli Kai)", "Cowpea(Veg)", "Tender Coconut", "Groundnut", "Mousambi(Sweet Lime)",
            "Pomegranate", "Lime", "Chikoos(Sapota)", "Indian Beans(Seam)", "Sweet Corn", "Wheat", "Orange",
            "Paddy(Fine/Superfine/Grade A)", "Mushroom", "Spinach", "Rose(Local)", "Pineapple", "Water Melon",
            "Grapes", "French Beans(Frasbean)", "Marigold(Calcutta)", "Custard Apple(Sharifa)", "Soyabean",
            "Tamarind Fruit", "Green Peas", "Little gourd(Kundru)", "Pointed gourd(Parval)", "Turnip",
            "Methi(Leaves)", "Paddy(Basmati)", "Bajra(Pearl Millet/Cumbu)", "Bengal Gram(Gram)(Whole)",
            "Black Gram(Urd Beans)(Whole)", "Rice", "Peas Wet", "Baby Corn", "Tinda", "Jasmine",
            "Pea Pod/Pea Cod/हरी मटर", "Guar", "Karbuja(Musk Melon)", "Tube Rose(Loose)",
        )
    }
}
