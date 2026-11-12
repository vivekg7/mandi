package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which language a state names crops in, and which local name a row shows. */
class StateLanguagesTest {
    @Test
    fun statesWithTheirOwnLanguage() {
        mapOf(
            "maharashtra" to "mr",
            "gujarat" to "gu",
            "punjab" to "pa",
            "west-bengal" to "bn",
            "tripura" to "bn",
            "tamil-nadu" to "ta",
            "pondicherry" to "ta",
            "andhra-pradesh" to "te",
            "telangana" to "te",
            "karnataka" to "kn",
            "keralam" to "ml",
        ).forEach { (state, language) -> assertEquals(state, language, StateLanguages.of(state)) }
    }

    @Test
    fun hindiBeltAndLanguagesWithoutNamesGetHindi() {
        listOf(
            "uttar-pradesh", "madhya-pradesh", "rajasthan", "bihar", "haryana", "chattisgarh", "uttarakhand",
            "himachal-pradesh", "chandigarh",
            // Languages the app has no names in.
            "odisha", "assam", "jammu-and-kashmir", "manipur", "nagaland", "andaman-and-nicobar",
            // A slug the pipeline might add later.
            "somewhere-new",
        ).forEach { assertEquals(it, "hi", StateLanguages.of(it)) }
    }

    @Test
    fun everyStateLanguageHasNames() {
        for ((state, language) in StateLanguages.BY_STATE) {
            assertTrue("$state → $language", language == "hi" || language in RegionalNames.byLanguage)
        }
    }

    @Test
    fun anEnglishInterfaceShowsTheStatesLanguage() {
        assertEquals("कांदा", CommodityNames.localFor("Onion", "maharashtra", "en"))
        assertEquals("வெங்காயம்", CommodityNames.localFor("Onion", "tamil-nadu", "en"))
        assertEquals("ಈರುಳ್ಳಿ", CommodityNames.localFor("Onion", "karnataka", "en-IN"))
        assertEquals("পেঁয়াজ", CommodityNames.localFor("Onion", "tripura", "en"))
        assertEquals("प्याज", CommodityNames.localFor("Onion", "odisha", "en"))
        assertEquals("प्याज", CommodityNames.localFor("Onion", "uttar-pradesh", "en"))
    }

    @Test
    fun anUnknownOrForeignInterfaceIsTreatedLikeEnglish() {
        assertEquals("ડુંગળી", CommodityNames.localFor("Onion", "gujarat", null))
        assertEquals("ડુંગળી", CommodityNames.localFor("Onion", "gujarat", "fr"))
    }

    @Test
    fun anEnglishInterfaceFallsBackToHindiWhereTheStateHasNoName() {
        // Tamil says ஆப்பிள்.
        assertEquals("सेब", CommodityNames.localFor("Apple", "tamil-nadu", "en"))
        assertEquals("टमाटर", CommodityNames.localFor("Tomato", "maharashtra", "en"))
    }

    @Test
    fun anIndianInterfaceShowsItsOwnLanguageWhereverTheRowIsFrom() {
        assertEquals("प्याज", CommodityNames.localFor("Onion", "tamil-nadu", "hi"))
        assertEquals("कांदा", CommodityNames.localFor("Onion", "tamil-nadu", "mr"))
        assertEquals("வெங்காயம்", CommodityNames.localFor("Onion", "maharashtra", "ta"))
        assertEquals("ਕਣਕ", CommodityNames.localFor("Wheat", "madhya-pradesh", "pa-IN"))
    }

    @Test
    fun anIndianInterfaceFallsBackToHindiNotToTheState() {
        // Marathi has no word of its own for tomato; a Marathi reader gets Hindi, not Tamil.
        assertEquals("टमाटर", CommodityNames.localFor("Tomato", "tamil-nadu", "mr"))
        // Odia has no names in the app, so an Odia reader gets Hindi even in Maharashtra.
        assertEquals("प्याज", CommodityNames.localFor("Onion", "maharashtra", "or"))
    }

    @Test
    fun noNameWhereHindiHasNoneEither() {
        assertNull(CommodityNames.localFor("Leafy Vegetable", "maharashtra", "en"))
        assertNull(CommodityNames.localFor("Leafy Vegetable", "maharashtra", "mr"))
        assertNull(CommodityNames.localFor("Leafy Vegetable", "uttar-pradesh", "hi"))
    }
}
