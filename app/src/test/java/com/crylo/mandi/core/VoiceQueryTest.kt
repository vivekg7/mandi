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

    /**
     * "Price of onion" the everyday way in each language, and a few crops whose names change more.
     * A form that is the start of the name (வெங்காய, గోధుమల) already finds it, so it stays as heard.
     */
    @Test
    fun understandsPriceQuestionsInEveryLanguage() {
        val crops = listOf(
            "Onion", "Potato", "Tomato", "Garlic", "Green Chilli", "Wheat", "Rice", "Cotton", "Banana", "Mango", "Coconut",
            "Jaggery(Gur)", "Turmeric", "Paddy(Dhan)(Common)", "Maize", "Bengal Gram(Gram)(Whole)", "Black Gram (Urd Beans)(Whole)",
            "Arhar (Tur/Red Gram)(Whole)", "Sesamum(Sesame,Gingelly,Til)", "Soyabean",
        )
        val cases = mapOf(
            // Hindi
            "केले का भाव" to "केला", "टमाटरों का दाम" to "टमाटर",
            // Marathi
            "कांदा भाव" to "कांदा", "कांद्याचा भाव" to "कांदा", "आजचा कांद्याचा दर काय आहे" to "कांदा",
            "बटाट्याचे दर" to "बटाटा", "गव्हाचा भाव" to "गहू", "लसणाचा भाव" to "लसूण", "कापसाचा भाव" to "कापूस",
            "तांदळाची किंमत" to "तांदूळ", "उडदाचा भाव" to "उडीद", "गुळाचा भाव" to "गूळ", "तुरीचा भाव" to "तूर",
            "हरभऱ्याचा भाव" to "हरभरा", "हरभर\u094D\u200Dयाचा भाव" to "हरभरा", "हळदीचा भाव" to "हळद",
            "हिरव्या मिरचीचा भाव" to "हिरवी मिरची", "मिरचीचा भाव" to "मिरची",
            // Gujarati
            "ડુંગળીનો ભાવ" to "ડુંગળી", "બટાટાનો ભાવ" to "બટાટા", "ઘઉંના ભાવ" to "ઘઉં", "આજનો કપાસનો ભાવ શું છે" to "કપાસ",
            // Punjabi
            "ਪਿਆਜ਼ ਦਾ ਭਾਅ" to "ਪਿਆਜ਼", "ਕੇਲੇ ਦਾ ਰੇਟ" to "ਕੇਲਾ", "ਕਣਕ ਦਾ ਕੀ ਭਾਅ ਹੈ" to "ਕਣਕ",
            // Bengali
            "পেঁয়াজের দাম" to "পেঁয়াজ", "আলুর দাম কত" to "আলু", "আজকের ধানের দর" to "ধান", "কলার দাম" to "কলা",
            // Tamil
            "வெங்காயம் விலை" to "வெங்காயம்", "இன்றைய வெங்காய விலை என்ன" to "வெங்காய", "வெங்காயத்தின் விலை" to "வெங்காயம்",
            "தக்காளியின் விலை" to "தக்காளி", "உருளைக்கிழங்கின் விலை" to "உருளைக்கிழங்கு", "நெல்லின் விலை" to "நெல்",
            // Telugu
            "ఉల్లిపాయ ధర" to "ఉల్లిపాయ", "ఉల్లిపాయల ధర ఎంత" to "ఉల్లిపాయ", "గోధుమల ధర" to "గోధుమల", "అరటిపండ్ల ధర" to "అరటిపండు",
            // Kannada
            "ಈರುಳ್ಳಿ ಬೆಲೆ" to "ಈರುಳ್ಳಿ", "ಈರುಳ್ಳಿಯ ಬೆಲೆ ಎಷ್ಟು" to "ಈರುಳ್ಳಿ", "ಭತ್ತದ ದರ" to "ಭತ್ತ", "ಬಾಳೆಹಣ್ಣಿನ ಬೆಲೆ" to "ಬಾಳೆಹಣ್ಣು",
            // Malayalam
            "സവാള വില" to "സവാള", "സവാളയുടെ വില എത്ര" to "സവാള", "നെല്ലിന്റെ വില" to "നെല്ല്", "ചോളത്തിന്റെ വില" to "ചോളം",
            "മഞ്ഞളിൻറെ വില" to "മഞ്ഞൾ",
        )
        val wrong = cases.mapNotNull { (said, crop) ->
            val query = VoiceQuery.best(listOf(said), crops)
            val finds = query != null && crops.any { CommodityNames.matches(it, query) }
            // Compared after clean(), which writes letters like য় the one way the names may not.
            if (finds && VoiceQuery.clean(query!!) == VoiceQuery.clean(crop)) null else "$said -> $query, not $crop"
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun wordsThatAreNoCropAreLeftAsHeard() {
        val all = CommodityNames.hindiBaseNames()
        for (word in listOf("আমার", "ट्रॅक्टरचा", "ਟਰੈਕਟਰ", "வீட்டின்", "ಮನೆಯ")) {
            assertEquals(VoiceQuery.clean(word), VoiceQuery.best(listOf(word), all))
        }
    }

    /** Every name of every crop still searches as itself, so no filler word or ending damages one. */
    @Test
    fun everyLocalNameSurvives() {
        val all = CommodityNames.hindiBaseNames()
        val damaged = all.flatMap { CommodityNames.namesByLanguage(it) }.map { it.second }.distinct().filter { name ->
            name.split(' ').any { it in VoiceQuery.FILLER } ||
                all.none { CommodityNames.matches(it, VoiceQuery.best(listOf(name), all).orEmpty()) }
        }
        assertEquals(emptyList<String>(), damaged)
    }
}
