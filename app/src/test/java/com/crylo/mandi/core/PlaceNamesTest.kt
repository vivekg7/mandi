package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** State and district names in the interface's language, looked up by the data's English spellings. */
class PlaceNamesTest {
    @Test
    fun theLanguagesAreTheInterfacesIndianOnes() {
        assertEquals(Languages.all.map { it.tag }.toSet() - "en", PlaceNames.LANGUAGES)
    }

    @Test
    fun everyStateHasEveryLanguage() {
        for (state in PlaceNames.states) {
            for (language in PlaceNames.LANGUAGES) {
                assertNotNull("$state in $language", PlaceNames.localState(state, language))
            }
        }
    }

    @Test
    fun everyStateTheDataReportsIsListed() {
        for (state in SAMPLE.keys) assertNotNull(state, PlaceNames.localState(state, "hi"))
    }

    @Test
    fun everyStateWithDistrictsIsAState() {
        for (state in DistrictNames.byState.keys) assertNotNull(state, PlaceNames.localState(state, "hi"))
    }

    @Test
    fun everySampleDistrictHasHindiAndItsStatesLanguage() {
        for ((state, districts) in SAMPLE) {
            val language = StateLanguages.of(Slug.of(state))
            for (district in districts) {
                assertNotNull("$state/$district in Hindi", PlaceNames.localDistrict(district, state, "hi"))
                assertNotNull("$state/$district in $language", PlaceNames.localDistrict(district, state, language))
            }
        }
    }

    @Test
    fun aStateWithItsOwnLanguageHasItForEveryDistrict() {
        for ((state, districts) in DistrictNames.byState) {
            val ownLanguage = StateLanguages.of(Slug.of(state)) != StateLanguages.HINDI
            for (district in districts) {
                assertEquals("$state/${district.english} has a local name", ownLanguage, district.local != null)
            }
        }
    }

    @Test
    fun noEntryIsBlankOrHasLatinLetters() {
        val states = PlaceNames.states.flatMap { state -> PlaceNames.LANGUAGES.map { PlaceNames.localState(state, it)!! } }
        val districts = DistrictNames.byState.values.flatten().flatMap { listOfNotNull(it.hindi, it.local) }
        for (name in states + districts) {
            assertTrue("blank name", name.isNotBlank())
            assertTrue(name, name.none { it in 'a'..'z' || it in 'A'..'Z' })
            assertEquals("spaces around \"$name\"", name.trim(), name)
        }
    }

    @Test
    fun eachNameIsInItsLanguagesScript() {
        for (state in PlaceNames.states) {
            for (language in PlaceNames.LANGUAGES) {
                val name = PlaceNames.localState(state, language)!!
                assertTrue("$state in $language: $name", inScript(name, language))
            }
        }
        for ((state, districts) in DistrictNames.byState) {
            val language = StateLanguages.of(Slug.of(state))
            for (district in districts) {
                assertTrue("${district.english}: ${district.hindi}", inScript(district.hindi, "hi"))
                district.local?.let { assertTrue("${district.english} in $language: $it", inScript(it, language)) }
            }
        }
    }

    @Test
    fun noTwoDistrictsOfAStateShareASpelling() {
        for ((state, districts) in DistrictNames.byState) {
            val seen = HashMap<String, String>()
            for (district in districts) {
                for (name in listOf(district.english) + district.aliases) {
                    val owner = seen.put(PlaceNames.key(name), district.english)
                    assertTrue("$state: \"$name\" is also $owner", owner == null || owner == district.english)
                }
            }
        }
    }

    @Test
    fun aliasesResolve() {
        assertEquals("अहिल्यानगर", PlaceNames.district("Ahmednagar", "Maharashtra", "hi"))
        assertEquals("अहिल्यानगर", PlaceNames.district("Ahilyanagar", "Maharashtra", "mr"))
        assertEquals("प्रयागराज", PlaceNames.district("Allahabad", "Uttar Pradesh", "hi"))
        assertSame("Bengaluru Urban", "Bangalore", "Karnataka", "kn")
        assertSame("Hissar", "Hisar", "Haryana", "hi")
        assertSame("Gurgaon", "Gurugram", "Haryana", "hi")
        assertEquals(PlaceNames.district("Thirssur", "Keralam", "ml"), PlaceNames.district("Thrissur", "Kerala", "ml"))
        // States by their other spellings, and by the slugs the app keys them by.
        assertEquals("ओडिशा", PlaceNames.state("Orissa", "hi"))
        assertEquals("छत्तीसगढ़", PlaceNames.state("Chhattisgarh", "hi"))
        assertEquals("छत्तीसगढ़", PlaceNames.state("chattisgarh", "hi"))
        assertEquals("കേരളം", PlaceNames.state("Kerala", "ml"))
        assertEquals("புதுச்சேரி", PlaceNames.state("Puducherry", "ta"))
        assertEquals("आंध्र प्रदेश", PlaceNames.state("andhra-pradesh", "hi"))
        assertEquals("दिल्ली", PlaceNames.state("nct-of-delhi", "hi"))
    }

    @Test
    fun caseSpacesPunctuationAndDoubledLettersDoNotMatter() {
        assertSame("Nashik", "  NASHIK ", "Maharashtra", "hi")
        assertSame("Medinipur(E)", "Medinipur (E)", "West Bengal", "bn")
        assertSame("Jhajar", "Jhajjar", "Haryana", "hi")
        assertSame("Mahendragarh-Narnaul", "Mahendragarh Narnaul", "Haryana", "hi")
    }

    @Test
    fun eastAndWestMedinipurStayApart() {
        assertNotEquals(
            PlaceNames.district("Medinipur(E)", "West Bengal", "bn"),
            PlaceNames.district("Medinipur(W)", "West Bengal", "bn"),
        )
        assertSame("Medinipur(W)", "Paschim Medinipur", "West Bengal", "hi")
    }

    @Test
    fun theNameBeforeABracketOrASlashIsTheDistrict() {
        assertSame("Kozhikode", "Kozhikode(Calicut)", "Keralam", "ml")
        assertSame("Kaimur", "Kaimur/Bhabhua", "Bihar", "hi")
        assertSame("East Champaran", "East Champaran/ Motihari", "Bihar", "hi")
    }

    @Test
    fun mergedAndSplitTerritoriesFindTheirDistricts() {
        // Merged in 2020; the data may still name either half.
        assertNotNull(PlaceNames.localDistrict("Daman", "Daman and Diu", "gu"))
        assertNotNull(PlaceNames.localDistrict("Daman", "Dadra and Nagar Haveli and Daman and Diu", "hi"))
        // Part of Jammu and Kashmir until 2019.
        assertNotNull(PlaceNames.localDistrict("Leh", "Jammu and Kashmir", "hi"))
        assertNotNull(PlaceNames.localDistrict("Leh", "Ladakh", "hi"))
    }

    @Test
    fun hindiHasEveryStatesDistrictsAndOtherLanguagesOnlyTheirOwn() {
        assertEquals("आगरा", PlaceNames.district("Agra", "Uttar Pradesh", "hi"))
        assertEquals("मदुरै", PlaceNames.district("Madurai", "Tamil Nadu", "hi"))
        assertEquals("மதுரை", PlaceNames.district("Madurai", "Tamil Nadu", "ta"))
        assertEquals("மதுரை", PlaceNames.district("Madurai", "tamil-nadu", "ta-IN"))
        // A Uttar Pradesh district in Tamil, or a Tamil Nadu one in Marathi, stays English.
        assertEquals("Agra", PlaceNames.district("Agra", "Uttar Pradesh", "ta"))
        assertEquals("Madurai", PlaceNames.district("Madurai", "Tamil Nadu", "mr"))
        // Goa's and Puducherry's languages are StateLanguages' choices for them.
        assertNotNull(PlaceNames.localDistrict("North Goa", "Goa", "mr"))
        assertNotNull(PlaceNames.localDistrict("Karaikal", "Pondicherry", "ta"))
    }

    @Test
    fun englishAndOtherInterfacesKeepEnglish() {
        assertEquals("Maharashtra", PlaceNames.state("Maharashtra", "en"))
        assertEquals("Nashik", PlaceNames.district("Nashik", "Maharashtra", "en-IN"))
        assertEquals("Nashik", PlaceNames.district("Nashik", "Maharashtra", null))
        assertEquals("Nashik", PlaceNames.district("Nashik", "Maharashtra", "fr"))
        // Odia has no interface translation, so the strings around the name are English too.
        assertEquals("Cuttack", PlaceNames.district("Cuttack", "Odisha", "or"))
    }

    @Test
    fun unknownPlacesKeepTheirEnglishName() {
        assertEquals("Somewhere New", PlaceNames.district("Somewhere New", "Maharashtra", "hi"))
        assertEquals("Agra", PlaceNames.district("Agra", "Somewhere New", "hi"))
        assertEquals("Somewhere New", PlaceNames.state("Somewhere New", "hi"))
        assertNull(PlaceNames.localState("", "hi"))
    }

    @Test
    fun namesSortInTheReadersOrder() {
        val names = listOf("Uttar Pradesh", "Bihar", "Andhra Pradesh").map { PlaceNames.state(it, "hi") }
        // By the English names behind them this would be आंध्र, बिहार, उत्तर.
        assertEquals(listOf("आंध्र प्रदेश", "उत्तर प्रदेश", "बिहार"), names.sortedWith(PlaceNames.order("hi")))
        assertEquals(listOf("agra", "Bihar", "Ujjain"), listOf("Ujjain", "agra", "Bihar").sortedWith(PlaceNames.order("en")))
    }

    @Test
    fun keysIgnoreCasePunctuationAndDoubledLetters() {
        assertEquals("medinipure", PlaceNames.key("Medinipur (E)"))
        assertEquals(PlaceNames.key("Jhajjar"), PlaceNames.key("jhajar"))
        assertEquals(PlaceNames.key("andhra-pradesh"), PlaceNames.key("Andhra Pradesh"))
    }

    /** Both spellings find the same, non-English name. */
    private fun assertSame(spelling: String, other: String, state: String, language: String) {
        val name = PlaceNames.localDistrict(spelling, state, language)
        assertNotNull("$state/$spelling in $language", name)
        assertEquals("$state/$other", name, PlaceNames.localDistrict(other, state, language))
    }

    private fun inScript(name: String, language: String): Boolean {
        val range = SCRIPTS.getValue(language)
        // Bengal writes 24 Parganas in its own digits; ZWNJ and ZWJ choose how a conjunct is drawn.
        return name.all { it in range || it.isDigit() || it in " -.,()‌‍" }
    }

    private companion object {
        val SCRIPTS = mapOf(
            "hi" to 'ऀ'..'ॿ', "mr" to 'ऀ'..'ॿ', "gu" to '઀'..'૿',
            "pa" to '਀'..'੿', "bn" to 'ঀ'..'৿', "ta" to '஀'..'௿',
            "te" to 'ఀ'..'౿', "kn" to 'ಀ'..'೿', "ml" to 'ഀ'..'ൿ',
        )

        /**
         * Every state and district in the data on 12 Nov 2026, spelled as each state's file
         * spells them, so a table edit that drops one fails here.
         */
        val SAMPLE: Map<String, List<String>> = mapOf(
        "Andaman and Nicobar" to listOf(
            "North and Middle Andaman",
        ),
        "Andhra Pradesh" to listOf(
            "Alluri Sitharama Raju", "Anakapally", "Ananthapuramu", "Annamayya", "Bapatla", "Chittor",
            "Dr.B.R.A.Konaseema", "East Godavari", "Eluru", "Guntur", "Kakinada", "Krishna", "Kurnool", "Markapuram",
            "NTR", "Nandyal", "Palnadu", "Parvathipuram Manyam", "Polavaram", "Prakasam", "SPSR Nellore",
            "Sri Sathya Sai", "Srikakulam", "Tirupathi", "Vijayanagaram", "Visakhapatnam", "West Godavari",
            "YSR Kadapa",
        ),
        "Assam" to listOf(
            "Hailakandi", "Kamrup", "Karimganj", "Sonitpur",
        ),
        "Bihar" to listOf(
            "Aurangabad", "Banka", "Bhagalpur", "Buxar", "East Champaran/ Motihari", "Kaimur/Bhabhua", "Khagaria",
            "Madhubani", "Sheikhpura", "Siwan", "Supaul", "Vaishali",
        ),
        "Chandigarh" to listOf(
            "Chandigarh",
        ),
        "Chattisgarh" to listOf(
            "Bilaspur", "Koriya", "Rajnandgaon", "Surajpur",
        ),
        "Gujarat" to listOf(
            "Amreli", "Anand", "Dahod", "Gir Somnath", "Mehsana", "Porbandar", "Rajkot", "Surat", "Surendranagar",
            "Valsad",
        ),
        "Haryana" to listOf(
            "Faridabad", "Gurgaon", "Hissar", "Jhajar", "Kaithal", "Karnal", "Kurukshetra", "Mahendragarh-Narnaul",
            "Mewat", "Panchkula", "Panipat", "Rewari", "Rohtak", "Sonipat",
        ),
        "Himachal Pradesh" to listOf(
            "Bilaspur", "Chamba", "Hamirpur", "Kangra", "Kullu", "Mandi", "Shimla", "Solan", "Una",
        ),
        "Jammu and Kashmir" to listOf(
            "Jammu", "Kathua", "Udhampur",
        ),
        "Karnataka" to listOf(
            "Bagalkot", "Belagavi", "Bengaluru South", "Chamarajanagar", "Chikkaballapur", "Chitradurga", "Davangere",
            "Haveri", "Koppal", "Raichur", "Shivamogga", "Uttara Kannada", "Vijayanagara",
        ),
        "Keralam" to listOf(
            "Alappuzha", "Ernakulam", "Idukki", "Kannur", "Kollam", "Kottayam", "Kozhikode(Calicut)", "Malappuram",
            "Palakad", "Pathanamthitta", "Thirssur", "Thiruvananthapuram", "Wayanad",
        ),
        "Madhya Pradesh" to listOf(
            "Alirajpur", "Ashoknagar", "Badwani", "Balaghat", "Betul", "Bhind", "Bhopal", "Burhanpur", "Chhatarpur",
            "Chhindwara", "Datia", "Dewas", "Dhar", "Guna", "Gwalior", "Indore", "Jhabua", "Khandwa", "Khargone",
            "Mandla", "Mandsaur", "Morena", "Narmadapuram", "Narsinghpur", "Pandhurna", "Raisen", "Rajgarh", "Ratlam",
            "Rewa", "Sagar", "Satna", "Sehore", "Seoni", "Shajapur", "Shehdol", "Sheopur", "Shivpuri", "Sidhi",
            "Ujjain", "Umariya",
        ),
        "Maharashtra" to listOf(
            "Ahilyanagar", "Amarawati", "Chattrapati Sambhajinagar", "Gadchiroli", "Gondiya", "Mumbai", "Nagpur",
            "Nashik", "Palghar", "Parbhani", "Pune", "Raigad", "Ratnagiri", "Satara", "Solapur",
        ),
        "Manipur" to listOf(
            "Imphal East",
        ),
        "Nagaland" to listOf(
            "Wokha",
        ),
        "Odisha" to listOf(
            "Angul", "Balasore", "Bargarh", "Bhadrak", "Bolangir", "Boudh", "Cuttack", "Dhenkanal", "Gajapati",
            "Ganjam", "Jagatsinghpur", "Jharsuguda", "Kalahandi", "Kandhamal", "Mayurbhanja", "Nayagarh", "Rayagada",
            "Sambalpur", "Sonepur", "Sundergarh",
        ),
        "Pondicherry" to listOf(
            "Pondicherry",
        ),
        "Punjab" to listOf(
            "Amritsar", "Bhatinda", "Fatehgarh", "Fazilka", "Gurdaspur", "Hoshiarpur", "Jalandhar", "Ludhiana",
            "Mohali", "Patiala", "Sangrur", "Tarntaran",
        ),
        "Rajasthan" to listOf(
            "Beawar", "Bharatpur", "Bikaner", "Chittorgarh", "Churu", "Dungarpur", "Jaipur", "Jaisalmer", "Jalore",
            "Jhunjhunu", "Sikar",
        ),
        "Tamil Nadu" to listOf(
            "Ariyalur", "Chengalpet", "Coimbatore", "Cuddalore", "Dharmapuri", "Dindigul", "Erode", "Kallakurichi",
            "Kancheepuram", "Kannyiakumari", "Karur", "Krishnagiri", "Madurai", "Mayiladuthurai", "Nagapattinam",
            "Namakkal", "Perambalur", "Pudukkottai", "Ramanathapuram", "Ranipet", "Salem", "Sivagangai", "Thanjavur",
            "The Nilgiris", "Theni", "Thenkasi", "Thiruchirappalli", "Thirupathur", "Thiruppur", "Thiruvallur",
            "Thiruvannamalai", "Thoothukudi", "Tirunelveli", "Tiruvarur", "Vellore", "Villupuram", "Virudhunagar",
        ),
        "Telangana" to listOf(
            "Adilabad", "Bhadradri Kothagudem", "Bhupalapally", "Hanumakonda", "Hyderabad", "Jogulamba Gadwal",
            "Karimnagar", "Khammam", "Mahbubnagar", "Mancherial", "Medak", "Medchal Malkajgiri", "Nalgonda",
            "Rajanna Siricilla", "Ranga Reddy", "Sangareddy", "Siddipet", "Suryapet", "Warangal",
        ),
        "Tripura" to listOf(
            "Dhalai", "North Tripura", "South Tripura",
        ),
        "Uttar Pradesh" to listOf(
            "Agra", "Ambedkarnagar", "Amethi", "Amroha", "Auraiya", "Ayodhya", "Azamgarh", "Badaun", "Bahraich",
            "Ballia", "Balrampur", "Banda", "Barabanki", "Bareilly", "Basti", "Bhadohi(Sant Ravi Nagar)", "Bijnor",
            "Bulandshahar", "Chitrakut", "Deoria", "Etah", "Etawah", "Farukhabad", "Fatehpur", "Firozabad",
            "Ghaziabad", "Ghazipur", "Hamirpur", "Hardoi", "Hathras", "Jalaun (Orai)", "Jaunpur", "Jhansi", "Kannuj",
            "Kanpur", "Kanpur Dehat", "Kasganj", "Kaushambi", "Khiri (Lakhimpur)", "Lakhimpur", "Lalitpur",
            "Maharajganj", "Mahoba", "Mainpuri", "Mathura", "Pratapgarh", "Prayagraj", "Raebarelli", "Rampur",
            "Sambhal", "Sant Kabir Nagar", "Shahjahanpur", "Shamli", "Shravasti", "Siddharth Nagar", "Sitapur",
            "Sonbhadra", "Unnao", "Varanasi",
        ),
        "Uttarakhand" to listOf(
            "Dehradoon", "Haridwar", "Nanital", "Udhamsinghnagar",
        ),
        "West Bengal" to listOf(
            "Darjeeling", "Medinipur(E)",
        ),
        )
    }
}
