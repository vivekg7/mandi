package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Commodity names as Agmarknet writes them, brackets and all. */
class CommodityNamesTest {
    private fun assertMatches(query: String, vararg commodities: String) {
        for (c in commodities) assertTrue("\"$query\" should match $c", CommodityNames.matches(c, query))
    }

    private fun assertNoMatch(query: String, vararg commodities: String) {
        for (c in commodities) assertFalse("\"$query\" should not match $c", CommodityNames.matches(c, query))
    }

    @Test
    fun englishAndHindiNamesStillMatchAnywhere() {
        assertMatches("onion", "Onion")
        assertMatches("ladies", "Bhindi(Ladies Finger)")
        assertMatches("प्याज", "Onion")
        assertMatches("गोभी", "Cabbage", "Cauliflower")
    }

    @Test
    fun commonRomanisedSpellingsMatch() {
        assertMatches("pyaz", "Onion")
        assertMatches("pyaj", "Onion")
        assertMatches("piyaz", "Onion")
        assertMatches("kanda", "Onion")
        assertMatches("aloo", "Potato")
        assertMatches("alu", "Potato")
        assertMatches("tamatar", "Tomato")
        assertMatches("lahsun", "Garlic")
        assertMatches("lehsun", "Garlic")
        assertMatches("gehun", "Wheat")
        assertMatches("gehu", "Wheat")
        assertMatches("dhaan", "Paddy(Dhan)(Common)")
        assertMatches("bhendi", "Bhindi(Ladies Finger)")
        assertMatches("mirchi", "Green Chilli", "Dry Chillies")
        assertMatches("adrak", "Ginger(Green)", "Ginger(Dry)")
        assertMatches("chana", "Bengal Gram(Gram)(Whole)")
        assertMatches("sarson", "Mustard")
        assertMatches("makka", "Maize")
        assertMatches("mooli", "Radish", "Raddish")
        assertMatches("gud", "Gur(Jaggery)", "Jaggery")
        assertMatches("matar", "Peas Wet", "Field Pea")
    }

    @Test
    fun caseAndSpacesDoNotMatter() {
        assertMatches("  PYAZ ", "Onion")
        assertMatches("Patta   Gobhi", "Cabbage")
        assertMatches("phool gobhi", "Cauliflower")
        assertMatches("Hari  Mirch", "Green Chilli")
    }

    @Test
    fun theStartOfASpellingMatchesFromThreeLetters() {
        assertMatches("tam", "Tomato")
        assertMatches("pya", "Onion")
        assertMatches("lah", "Garlic")
        assertMatches("bhin", "Bhindi(Ladies Finger)")
        assertMatches("moongph", "Groundnut")
    }

    @Test
    fun twoLettersNeverMatchAsTheStartOfASpelling() {
        // kela, karela, kaddu and kapas all start with "ka".
        assertNoMatch("ka", "Banana", "Bitter gourd", "Pumpkin", "Cotton")
        assertNoMatch("al", "Potato")
        assertNoMatch("pi", "Onion")
    }

    @Test
    fun aWholeSpellingDoesNotAlsoMatchAsAPrefixOfAnother() {
        // dhan is paddy; dhaniya is coriander.
        assertNoMatch("dhan", "Coriander(Leaves)")
        assertMatches("dhani", "Coriander(Leaves)")
        // mung and moong are green gram; mungphali is groundnut.
        assertNoMatch("mung", "Groundnut")
        assertNoMatch("moong", "Groundnut")
        assertMatches("moong", "Green Gram (Moong)(Whole)")
        // tur is arhar; turai is ridge gourd.
        assertNoMatch("tur", "Ridgeguard(Tori)", "Sponge gourd")
        assertMatches("tura", "Ridgeguard(Tori)", "Sponge gourd")
        // gobhi on its own means cauliflower; cabbage is patta or band gobhi.
        assertNoMatch("gobhi", "Cabbage")
        assertMatches("gobhi", "Cauliflower")
    }

    @Test
    fun theMiddleOfASpellingDoesNotMatch() {
        assertNoMatch("yaz", "Onion")
        assertNoMatch("sun", "Garlic")
        assertNoMatch("son", "Mustard")
        assertNoMatch("ela", "Banana", "Bitter gourd")
        assertNoMatch("irch", "Green Chilli", "Dry Chillies")
    }

    @Test
    fun shortSpellingsMatchOnlyTheirOwnCrop() {
        assertMatches("aam", "Mango")
        assertNoMatch("aam", "Banana", "Papaya", "Apple", "Pomegranate")
        assertMatches("til", "Sesamum(Sesame,Gingelly,Til)")
        assertNoMatch("til", "Tinda", "Turmeric")
        assertMatches("jau", "Barley (Jau)")
        assertNoMatch("jau", "Jowar(Sorghum)")
        assertNoMatch("mirch", "Capsicum")
    }

    @Test
    fun aCommodityWithoutAHindiNameHasNoRomanisedSpellings() {
        assertNoMatch("pyaz", "Leafy Vegetable")
        assertNoMatch("aloo", "Elephant Yam (Suran)")
    }

    @Test
    fun everySpellingListBelongsToAHindiName() {
        // A list filed under a mistyped Devanagari key would never be used.
        assertEquals(emptySet<String>(), CommodityNames.romanisedWithoutHindi())
    }

    @Test
    fun localNamesInEachLanguage() {
        assertEquals("प्याज", CommodityNames.local("Onion", "hi"))
        assertEquals("कांदा", CommodityNames.local("Onion", "mr"))
        assertEquals("ડુંગળી", CommodityNames.local("Onion", "gu"))
        assertEquals("ਪਿਆਜ਼", CommodityNames.local("Onion", "pa"))
        assertEquals("পেঁয়াজ", CommodityNames.local("Onion", "bn"))
        assertEquals("வெங்காயம்", CommodityNames.local("Onion", "ta"))
        assertEquals("ఉల్లిపాయ", CommodityNames.local("Onion", "te"))
        assertEquals("ಈರುಳ್ಳಿ", CommodityNames.local("Onion", "kn"))
        assertEquals("സവാള", CommodityNames.local("Onion", "ml"))
        assertEquals("तूर", CommodityNames.local("Arhar (Tur/Red Gram)(Whole)", "mr"))
        assertEquals("ਝੋਨਾ", CommodityNames.local("Paddy(Dhan)(Common)", "pa"))
    }

    @Test
    fun languageTagsMayCarryARegion() {
        assertEquals("வெங்காயம்", CommodityNames.local("Onion", "ta-IN"))
        assertEquals("कांदा", CommodityNames.local("Onion", "mr_IN"))
        assertEquals("प्याज", CommodityNames.local("Onion", "HI"))
    }

    @Test
    fun noNameWhereTheLanguageHasNoWordOfItsOwn() {
        // Tamil says ஆப்பிள், Marathi टोमॅटो: the English word, so nothing to add.
        assertNull(CommodityNames.local("Apple", "ta"))
        assertNull(CommodityNames.local("Tomato", "mr"))
        assertNull(CommodityNames.local("Onion", "fr"))
        assertNull(CommodityNames.local("Dragon fruit", "mr"))
    }

    @Test
    fun bothAgmarknetSpellingsGetTheRegionalName() {
        assertEquals("முள்ளங்கி", CommodityNames.local("Raddish", "ta"))
        assertEquals("முள்ளங்கி", CommodityNames.local("Radish", "ta"))
        assertEquals("ಸೌತೆಕಾಯಿ", CommodityNames.local("Cucumbar(Kheera)", "kn"))
        assertEquals("బెల్లం", CommodityNames.local("Gur(Jaggery)", "te"))
        assertEquals("মটরশুঁটি", CommodityNames.local("Peas Wet", "bn"))
    }

    @Test
    fun localNamesMatchInEveryScript() {
        assertMatches("कांदा", "Onion")
        assertMatches("ડુંગળી", "Onion")
        assertMatches("ਕਣਕ", "Wheat")
        assertMatches("পেঁয়াজ", "Onion")
        assertMatches("வெங்காயம்", "Onion")
        assertMatches("ఉల్లి", "Onion")
        assertMatches("ಈರುಳ್ಳಿ", "Onion")
        assertMatches("സവാള", "Onion")
        assertMatches("துவரம்", "Arhar Dal(Tur Dal)")
        assertMatches("முள்ளங்கி", "Raddish")
    }

    @Test
    fun localNamesMatchAsSubstrings() {
        // Like Devanagari: part of a name is enough, so a half-typed word already finds it.
        assertMatches("வெங்கா", "Onion")
        assertMatches("മുളക്", "Green Chilli", "Dry Chillies")
        assertMatches("ಮೆಣಸಿನಕಾಯಿ", "Green Chilli", "Dry Chillies", "Capsicum")
        assertNoMatch("வெங்காயம்", "Garlic", "Potato")
        assertNoMatch("कांदा", "Garlic")
    }

    @Test
    fun everyRegionalNameIsForABaseNameTheHindiMapHas() {
        // A mistyped base name ("ridge gourd" for Agmarknet's "ridgeguard") would never be shown.
        val hindi = CommodityNames.hindiBaseNames()
        for ((language, names) in RegionalNames.byLanguage) {
            assertEquals("unknown base names in $language", emptySet<String>(), names.keys - hindi)
        }
    }

    @Test
    fun regionalMapsListOnlyOneSpellingOfACrop() {
        // The second spelling is looked up through the first, so an entry under it is dead.
        for ((language, names) in RegionalNames.byLanguage) {
            assertEquals("variant spellings in $language", emptySet<String>(), names.keys.intersect(RegionalNames.variantSpellings))
        }
    }

    @Test
    fun everyRegionalNameIsInItsLanguagesScript() {
        // Catches a name pasted into the wrong language's map.
        val scripts = mapOf(
            "mr" to 'ऀ'..'ॿ',
            "gu" to '઀'..'૿',
            "pa" to '਀'..'੿',
            "bn" to 'ঀ'..'৿',
            "ta" to '஀'..'௿',
            "te" to 'ఀ'..'౿',
            "kn" to 'ಀ'..'೿',
            "ml" to 'ഀ'..'ൿ',
        )
        assertEquals(scripts.keys, RegionalNames.byLanguage.keys)
        for ((language, names) in RegionalNames.byLanguage) {
            val block = scripts.getValue(language)
            for ((base, name) in names) {
                assertTrue("$language $base: \"$name\"", name.isNotBlank() && name.all { it == ' ' || it in block })
                assertEquals("$language $base: \"$name\" has stray spaces", CommodityNames.normalise(name), name)
            }
        }
    }
}
