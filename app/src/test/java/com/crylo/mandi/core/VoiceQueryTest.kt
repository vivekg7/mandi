package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Guesses written the way the Google recogniser returns them for en-IN and hi-IN. */
class VoiceQueryTest {
    private val commodities = listOf(
        "Onion", "Potato", "Tomato", "Garlic", "Green Chilli", "Jaggery(Gur)", "Black Gram (Urd Beans)(Whole)",
        "Arhar Dal(Tur Dal)", "Peas Wet",
    )

    private fun best(vararg alternatives: String) = VoiceQuery.best(alternatives.toList(), commodities)

    @Test
    fun englishFillerIsDropped() {
        assertEquals("onion", VoiceQuery.clean("Onion price"))
        assertEquals("onion", VoiceQuery.clean("onion prices today"))
        assertEquals("onion", VoiceQuery.clean("today's onion rate"))
        assertEquals("onion", VoiceQuery.clean("What is the price of onion?"))
    }

    @Test
    fun romanisedHindiFillerIsDropped() {
        assertEquals("pyaz", VoiceQuery.clean("pyaz ka bhav"))
        assertEquals("tamatar", VoiceQuery.clean("Tamatar rate"))
        assertEquals("aloo", VoiceQuery.clean("aaj aloo ka daam kya hai"))
        assertEquals("lahsun", VoiceQuery.clean("mandi mein lahsun ki keemat"))
    }

    @Test
    fun hindiFillerIsDropped() {
        assertEquals("प्याज", VoiceQuery.clean("प्याज का भाव"))
        assertEquals("टमाटर", VoiceQuery.clean("आज टमाटर का भाव क्या है"))
        assertEquals("आलू", VoiceQuery.clean("मंडी में आलू के दाम"))
        // Nukta written as one code point here, as some keyboards and recognisers do.
        assertEquals("आलू", VoiceQuery.clean("आलू की क़ीमत"))
        assertEquals("आलू", VoiceQuery.clean("आलू की क़ीमत"))
    }

    @Test
    fun wordsInsideCommodityNamesStay() {
        assertEquals("green chilli", VoiceQuery.clean("green chilli price"))
        assertEquals("arhar dal", VoiceQuery.clean("arhar dal ka bhav"))
        assertEquals("peas wet", VoiceQuery.clean("Peas wet rate"))
    }

    @Test
    fun firstGuessThatNamesACommodityWins() {
        // The recogniser's first guess is often a near-miss of a word that isn't a crop.
        assertEquals("pyaz", best("pias ka bhav", "pyaz ka bhav", "piyaz ka bhav"))
        assertEquals("tamatar", best("tamatar rate", "tomato rate"))
        assertEquals("प्याज", best("प्याज का भाव"))
    }

    @Test
    fun noCommodityFallsBackToTheFirstCleanedGuess() {
        assertEquals("brocoli", best("brocoli price", "broccoli rate"))
        assertEquals("pyaz", VoiceQuery.best(listOf("pyaz ka bhav"), emptyList()))
    }

    @Test
    fun guessesThatAreOnlyFillerAreSkipped() {
        assertEquals("aloo", best("mandi bhav", "aloo bhav"))
        assertNull(best("mandi ka bhav", "aaj ka rate"))
        assertNull(best())
    }

    @Test
    fun nuktaAndPluralsAreTriedWhenNoGuessMatchesAsHeard() {
        assertEquals("प्याज", best("प्याज़ का भाव"))
        assertEquals("प्याज", best("प्याज़ का भाव"))
        assertEquals("tomato", best("tomatoes price"))
        assertEquals("onion", best("onions rate"))
        assertEquals("green chilli", best("green chillies"))
        // A later guess that matches as heard beats a cut-down earlier one.
        assertEquals("pyaz", best("pias", "pyaz"))
        // Names that carry a nukta keep it, however the recogniser wrote it.
        val gur = CommodityNames.hindi("Jaggery(Gur)")!!
        val urad = CommodityNames.hindi("Black Gram (Urd Beans)(Whole)")!!
        assertEquals(gur, best("$gur का भाव"))
        assertEquals(gur, best("गुड़ का भाव"))
        assertEquals(urad, best("$urad का दाम"))
    }

    @Test
    fun recognitionIsInTheIndianVariantOfTheLanguage() {
        assertEquals("hi-IN", VoiceQuery.recognitionTag("hi"))
        assertEquals("en-IN", VoiceQuery.recognitionTag("en"))
        assertEquals("en-IN", VoiceQuery.recognitionTag("en-US"))
        assertEquals("mr-IN", VoiceQuery.recognitionTag("mr_IN"))
        assertEquals("ta-IN", VoiceQuery.recognitionTag("TA"))
        assertEquals("en-IN", VoiceQuery.recognitionTag(""))
    }
}
