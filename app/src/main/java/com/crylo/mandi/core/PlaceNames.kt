package com.crylo.mandi.core

import java.text.Collator
import java.util.Locale

/**
 * State and district names in the interface's language, for a phone set to one of the nine
 * Indian languages the app is translated into. The data is English only, so these are
 * curated tables: states here, districts in [DistrictNames].
 *
 * Unlike commodity names, a place name replaces the English one rather than sitting beside
 * it: "नासिक, महाराष्ट्र" reads as one line, where "Nashik · नासिक" twice over would crowd a
 * row that already holds a market and a crop. And unlike commodity names, an English
 * interface keeps English: a place's English name is one its people already recognise, and
 * guessing a reader's language from the state would turn a Tamil Nadu list into Tamil for a
 * trader in Delhi, where a crop's local name beside the English one costs nothing. Market
 * names stay English everywhere; see [DistrictNames] for why.
 *
 * Lookups are by the data's English spelling, which varies ("Hissar", "Medinipur(E)",
 * "Bangalore" next to "Bengaluru"), so names are compared by [key], and the tables list the
 * other spellings as aliases. A name the tables don't know shows in English, so a district
 * the pipeline reports tomorrow under a new spelling is never blank, only untranslated.
 */
object PlaceNames {
    /** The languages with place names: every Indian language the interface is translated into. */
    val LANGUAGES: Set<String> = setOf("hi", "mr", "gu", "pa", "bn", "ta", "te", "kn", "ml")

    /** [state] (its English name or slug) in [uiLanguage], a BCP 47 tag; English when there's no name. */
    fun state(state: String, uiLanguage: String?): String = localState(state, uiLanguage) ?: state

    /** [district] of [state] in [uiLanguage]; English when that language has no name for it. */
    fun district(district: String, state: String, uiLanguage: String?): String =
        localDistrict(district, state, uiLanguage) ?: district

    fun localState(state: String, uiLanguage: String?): String? {
        val language = language(uiLanguage) ?: return null
        return STATE_INDEX[canonicalState(state)]?.get(language)
    }

    /**
     * Hindi has every district; the other languages only their own states' districts (see
     * [DistrictNames]). So in Tamil a Tamil Nadu district is in Tamil and a Bihar one stays
     * English, rather than spelling Bihar's districts in a script nobody there writes them in.
     */
    fun localDistrict(district: String, state: String, uiLanguage: String?): String? {
        val language = language(uiLanguage) ?: return null
        val canonical = canonicalState(state)
        for (table in DISTRICT_TABLES[canonical] ?: listOf(canonical)) {
            val found = DISTRICT_INDEX[table]?.let { find(it, district) } ?: continue
            return when (language) {
                StateLanguages.HINDI -> found.hindi
                TABLE_LANGUAGE[table] -> found.local
                else -> null
            }
        }
        return null
    }

    /**
     * Sorts names the way a reader of [uiLanguage] expects: Devanagari in its own order in
     * Hindi, rather than by the English names behind them, which put बिहार before उत्तर प्रदेश.
     * Collator also ignores case and accents in English, where String's order doesn't.
     */
    fun order(uiLanguage: String?): Comparator<String> {
        val collator = Collator.getInstance(Locale.forLanguageTag(language(uiLanguage) ?: "en"))
        return Comparator { a, b -> collator.compare(a, b) }
    }

    /**
     * The form names are compared in: lowercase, letters and digits only, and a doubled letter
     * written once. So "Medinipur(E)" and "Medinipur (E)", "Jhajjar" and "Jhajar",
     * "andhra-pradesh" (a slug) and "Andhra Pradesh" all meet. A missing letter or a different
     * vowel ("Dehradoon") isn't caught, which is what the aliases are for.
     */
    internal fun key(name: String): String {
        val out = StringBuilder(name.length)
        for (c in name.lowercase()) {
            if ((c in 'a'..'z' || c in '0'..'9') && (out.isEmpty() || out.last() != c || c.isDigit())) out.append(c)
        }
        return out.toString()
    }

    /** "ta-IN" → "ta" when it's one of [LANGUAGES], otherwise null: English and the rest keep English. */
    private fun language(tag: String?): String? =
        tag?.substringBefore('-')?.substringBefore('_')?.lowercase()?.takeIf { it in LANGUAGES }

    private fun canonicalState(state: String): String = key(state).let { STATE_ALIASES[it] ?: it }

    /**
     * The whole name first, then the part before a bracket or a slash: the data writes
     * "Kozhikode(Calicut)" and "East Champaran/ Motihari", and the first part is the name.
     */
    private fun find(index: Map<String, District>, district: String): District? =
        index[key(district)]
            ?: index[key(district.substringBefore('('))]
            ?: index[key(district.substringBefore('/'))]

    /**
     * State → language → name. The data's English spelling first, as the index spells it
     * ("Chattisgarh", "Keralam"), then the other spellings, then the name in each language.
     * Each name is the one that state's own people and the language's newspapers use.
     */
    private class State(val english: String, val aliases: List<String>, val names: Map<String, String>)

    private fun s(
        english: String,
        hi: String, mr: String, gu: String, pa: String, bn: String, ta: String, te: String, kn: String, ml: String,
        vararg aliases: String,
    ) = State(
        english,
        aliases.toList(),
        mapOf("hi" to hi, "mr" to mr, "gu" to gu, "pa" to pa, "bn" to bn, "ta" to ta, "te" to te, "kn" to kn, "ml" to ml),
    )

    // Columns: hi, mr, gu, pa, bn, ta, te, kn, ml. None of the non-Hindi names has been checked
    // by a native speaker; the ones marked unsure least of all.
    private val STATES: List<State> = listOf(
        s(
            "Andaman and Nicobar",
            "अंडमान और निकोबार", "अंदमान आणि निकोबार", "આંદામાન અને નિકોબાર", "ਅੰਡੇਮਾਨ ਅਤੇ ਨਿਕੋਬਾਰ", "আন্দামান ও নিকোবর",
            "அந்தமான் நிக்கோபார்", "అండమాన్ నికోబార్", "ಅಂಡಮಾನ್ ಮತ್ತು ನಿಕೋಬಾರ್", "ആൻഡമാൻ നിക്കോബാർ",
            "Andaman and Nicobar Islands", "Andaman & Nicobar", "Andaman & Nicobar Islands",
        ),
        s(
            "Andhra Pradesh",
            "आंध्र प्रदेश", "आंध्र प्रदेश", "આંધ્ર પ્રદેશ", "ਆਂਧਰਾ ਪ੍ਰਦੇਸ਼", "অন্ধ্রপ্রদেশ",
            "ஆந்திரப் பிரதேசம்", "ఆంధ్రప్రదేశ్", "ಆಂಧ್ರಪ್ರದೇಶ", "ആന്ധ്രാപ്രദേശ്",
        ),
        s(
            "Arunachal Pradesh",
            "अरुणाचल प्रदेश", "अरुणाचल प्रदेश", "અરુણાચલ પ્રદેશ", "ਅਰੁਣਾਚਲ ਪ੍ਰਦੇਸ਼", "অরুণাচল প্রদেশ",
            "அருணாசலப் பிரதேசம்", "అరుణాచల్ ప్రదేశ్", "ಅರುಣಾಚಲ ಪ್ರದೇಶ", "അരുണാചൽ പ്രദേശ്",
        ),
        s(
            "Assam",
            "असम", "आसाम", "આસામ", "ਅਸਾਮ", "আসাম",
            "அசாம்", "అస్సాం", "ಅಸ್ಸಾಂ", "അസം",
        ),
        s(
            "Bihar",
            "बिहार", "बिहार", "બિહાર", "ਬਿਹਾਰ", "বিহার",
            "பீகார்", "బీహార్", "ಬಿಹಾರ", "ബിഹാർ",
        ),
        s(
            "Chandigarh",
            "चंडीगढ़", "चंदीगड", "ચંડીગઢ", "ਚੰਡੀਗੜ੍ਹ", "চণ্ডীগড়",
            "சண்டிகர்", "చండీగఢ్", "ಚಂಡೀಗಢ", "ചണ്ഡീഗഢ്",
        ),
        // The data's spelling; the state spells itself Chhattisgarh.
        s(
            "Chattisgarh",
            "छत्तीसगढ़", "छत्तीसगड", "છત્તીસગઢ", "ਛੱਤੀਸਗੜ੍ਹ", "ছত্তিশগড়",
            "சத்தீஸ்கர்", "ఛత్తీస్‌గఢ్", "ಛತ್ತೀಸ್‌ಗಢ", "ഛത്തീസ്ഗഢ്",
            "Chhattisgarh",
        ),
        // One territory since 2020; the two before it are below, as the data may still name them.
        s(
            "Dadra and Nagar Haveli and Daman and Diu",
            "दादरा और नगर हवेली और दमन और दीव", "दादरा आणि नगर हवेली आणि दमण आणि दीव",
            "દાદરા અને નગર હવેલી અને દમણ અને દીવ", "ਦਾਦਰਾ ਅਤੇ ਨਗਰ ਹਵੇਲੀ ਅਤੇ ਦਮਨ ਅਤੇ ਦੀਉ", // unsure: pa
            "দাদরা ও নগর হাভেলি এবং দমন ও দিউ", // unsure: bn
            "தாத்ரா நகர் ஹவேலி, டாமன் டையூ", // unsure: ta
            "దాద్రా నగర్ హవేలీ, డామన్ డయ్యూ", // unsure: te
            "ದಾದ್ರಾ ಮತ್ತು ನಗರ್ ಹವೇಲಿ ಮತ್ತು ದಮನ್ ಮತ್ತು ದಿಯು", // unsure: kn
            "ദാദ്ര നഗർ ഹവേലി, ദമൻ ദിയു", // unsure: ml
            "Dadra & Nagar Haveli and Daman & Diu",
        ),
        s(
            "Dadra and Nagar Haveli",
            "दादरा और नगर हवेली", "दादरा आणि नगर हवेली", "દાદરા અને નગર હવેલી", "ਦਾਦਰਾ ਅਤੇ ਨਗਰ ਹਵੇਲੀ", "দাদরা ও নগর হাভেলি",
            "தாத்ரா நகர் ஹவேலி", "దాద్రా నగర్ హవేలీ", "ದಾದ್ರಾ ಮತ್ತು ನಗರ್ ಹವೇಲಿ", "ദാദ്ര നഗർ ഹവേലി",
            "Dadra & Nagar Haveli",
        ),
        s(
            "Daman and Diu",
            "दमन और दीव", "दमण आणि दीव", "દમણ અને દીવ", "ਦਮਨ ਅਤੇ ਦੀਉ", "দমন ও দিউ",
            "டாமன் டையூ", "డామన్ డయ్యూ", "ದಮನ್ ಮತ್ತು ದಿಯು", "ദമൻ ദിയു",
            "Daman & Diu",
        ),
        s(
            "Goa",
            "गोवा", "गोवा", "ગોવા", "ਗੋਆ", "গোয়া",
            "கோவா", "గోవా", "ಗೋವಾ", "ഗോവ",
        ),
        s(
            "Gujarat",
            "गुजरात", "गुजरात", "ગુજરાત", "ਗੁਜਰਾਤ", "গুজরাট",
            "குஜராத்", "గుజరాత్", "ಗುಜರಾತ್", "ഗുജറാത്ത്",
        ),
        s(
            "Haryana",
            "हरियाणा", "हरियाणा", "હરિયાણા", "ਹਰਿਆਣਾ", "হরিয়ানা",
            "ஹரியானா", "హర్యానా", "ಹರಿಯಾಣ", "ഹരിയാന",
        ),
        s(
            "Himachal Pradesh",
            "हिमाचल प्रदेश", "हिमाचल प्रदेश", "હિમાચલ પ્રદેશ", "ਹਿਮਾਚਲ ਪ੍ਰਦੇਸ਼", "হিমাচল প্রদেশ",
            "ஹிமாச்சலப் பிரதேசம்", "హిమాచల్ ప్రదేశ్", "ಹಿಮಾಚಲ ಪ್ರದೇಶ", "ഹിമാചൽ പ്രദേശ്",
        ),
        s(
            "Jammu and Kashmir",
            "जम्मू और कश्मीर", "जम्मू आणि काश्मीर", "જમ્મુ અને કાશ્મીર", "ਜੰਮੂ ਅਤੇ ਕਸ਼ਮੀਰ", "জম্মু ও কাশ্মীর",
            "ஜம்மு காஷ்மீர்", "జమ్మూ కాశ్మీర్", "ಜಮ್ಮು ಮತ್ತು ಕಾಶ್ಮೀರ", "ജമ്മു കശ്മീർ",
            "Jammu & Kashmir", "Jammu Kashmir",
        ),
        s(
            "Jharkhand",
            "झारखंड", "झारखंड", "ઝારખંડ", "ਝਾਰਖੰਡ", "ঝাড়খণ্ড",
            "ஜார்க்கண்ட்", "జార్ఖండ్", "ಜಾರ್ಖಂಡ್", "ഝാർഖണ്ഡ്",
        ),
        s(
            "Karnataka",
            "कर्नाटक", "कर्नाटक", "કર્ણાટક", "ਕਰਨਾਟਕ", "কর্ণাটক",
            "கர்நாடகா", "కర్ణాటక", "ಕರ್ನಾಟಕ", "കർണാടക",
        ),
        // The data's spelling, the state's name in Malayalam. Other languages still write Kerala
        // their usual way, as their newspapers do.
        s(
            "Keralam",
            "केरल", "केरळ", "કેરળ", "ਕੇਰਲ", "কেরল",
            "கேரளா", "కేరళ", "ಕೇರಳ", "കേരളം",
            "Kerala",
        ),
        s(
            "Ladakh",
            "लद्दाख", "लडाख", "લદ્દાખ", "ਲੱਦਾਖ", "লাদাখ",
            "லடாக்", "లడఖ్", "ಲಡಾಖ್", "ലഡാക്ക്",
        ),
        s(
            "Lakshadweep",
            "लक्षद्वीप", "लक्षद्वीप", "લક્ષદ્વીપ", "ਲਕਸ਼ਦੀਪ", "লাক্ষাদ্বীপ",
            "லட்சத்தீவு", "లక్షద్వీప్", "ಲಕ್ಷದ್ವೀಪ", "ലക്ഷദ്വീപ്",
        ),
        s(
            "Madhya Pradesh",
            "मध्य प्रदेश", "मध्य प्रदेश", "મધ્ય પ્રદેશ", "ਮੱਧ ਪ੍ਰਦੇਸ਼", "মধ্যপ্রদেশ",
            "மத்தியப் பிரதேசம்", "మధ్యప్రదేశ్", "ಮಧ್ಯಪ್ರದೇಶ", "മധ്യപ്രദേശ്",
        ),
        s(
            "Maharashtra",
            "महाराष्ट्र", "महाराष्ट्र", "મહારાષ્ટ્ર", "ਮਹਾਰਾਸ਼ਟਰ", "মহারাষ্ট্র",
            "மகாராஷ்டிரா", "మహారాష్ట్ర", "ಮಹಾರಾಷ್ಟ್ರ", "മഹാരാഷ്ട്ര",
        ),
        s(
            "Manipur",
            "मणिपुर", "मणिपूर", "મણિપુર", "ਮਨੀਪੁਰ", "মণিপুর",
            "மணிப்பூர்", "మణిపూర్", "ಮಣಿಪುರ", "മണിപ്പൂർ",
        ),
        s(
            "Meghalaya",
            "मेघालय", "मेघालय", "મેઘાલય", "ਮੇਘਾਲਿਆ", "মেঘালয়",
            "மேகாலயா", "మేఘాలయ", "ಮೇಘಾಲಯ", "മേഘാലയ",
        ),
        s(
            "Mizoram",
            "मिजोरम", "मिझोरम", "મિઝોરમ", "ਮਿਜ਼ੋਰਮ", "মিজোরাম",
            "மிசோரம்", "మిజోరాం", "ಮಿಜೋರಾಂ", "മിസോറം",
        ),
        s(
            "Nagaland",
            "नागालैंड", "नागालँड", "નાગાલેન્ડ", "ਨਾਗਾਲੈਂਡ", "নাগাল্যান্ড",
            "நாகாலாந்து", "నాగాలాండ్", "ನಾಗಾಲ್ಯಾಂಡ್", "നാഗാലാൻഡ്",
        ),
        // Delhi, as everyone says it; the data's name is the territory's formal one.
        s(
            "NCT of Delhi",
            "दिल्ली", "दिल्ली", "દિલ્હી", "ਦਿੱਲੀ", "দিল্লি",
            "டெல்லி", "ఢిల్లీ", "ದೆಹಲಿ", "ഡൽഹി",
            "Delhi", "National Capital Territory of Delhi",
        ),
        s(
            "Odisha",
            "ओडिशा", "ओडिशा", "ઓડિશા", "ਓਡੀਸ਼ਾ", "ওড়িশা",
            "ஒடிசா", "ఒడిశా", "ಒಡಿಶಾ", "ഒഡീഷ",
            "Orissa",
        ),
        // The data's spelling; the territory has been Puducherry since 2006.
        s(
            "Pondicherry",
            "पुडुचेरी", "पुदुच्चेरी", "પુડુચેરી", "ਪੁਡੂਚੇਰੀ", "পুদুচেরি",
            "புதுச்சேரி", "పుదుచ్చేరి", "ಪುದುಚೇರಿ", "പുതുച്ചേരി",
            "Puducherry",
        ),
        s(
            "Punjab",
            "पंजाब", "पंजाब", "પંજાબ", "ਪੰਜਾਬ", "পাঞ্জাব",
            "பஞ்சாப்", "పంజాబ్", "ಪಂಜಾಬ್", "പഞ്ചാബ്",
        ),
        s(
            "Rajasthan",
            "राजस्थान", "राजस्थान", "રાજસ્થાન", "ਰਾਜਸਥਾਨ", "রাজস্থান",
            "ராஜஸ்தான்", "రాజస్థాన్", "ರಾಜಸ್ಥಾನ", "രാജസ്ഥാൻ",
        ),
        s(
            "Sikkim",
            "सिक्किम", "सिक्कीम", "સિક્કિમ", "ਸਿੱਕਮ", "সিকিম",
            "சிக்கிம்", "సిక్కిం", "ಸಿಕ್ಕಿಂ", "സിക്കിം",
        ),
        s(
            "Tamil Nadu",
            "तमिलनाडु", "तमिळनाडू", "તમિલનાડુ", "ਤਾਮਿਲਨਾਡੂ", "তামিলনাড়ু",
            "தமிழ்நாடு", "తమిళనాడు", "ತಮಿಳುನಾಡು", "തമിഴ്നാട്",
        ),
        s(
            "Telangana",
            "तेलंगाना", "तेलंगणा", "તેલંગાણા", "ਤੇਲੰਗਾਨਾ", "তেলেঙ্গানা",
            "தெலங்கானா", "తెలంగాణ", "ತೆಲಂಗಾಣ", "തെലങ്കാന",
            "Telengana",
        ),
        s(
            "Tripura",
            "त्रिपुरा", "त्रिपुरा", "ત્રિપુરા", "ਤ੍ਰਿਪੁਰਾ", "ত্রিপুরা",
            "திரிபுரா", "త్రిపుర", "ತ್ರಿಪುರ", "ത്രിപുര",
        ),
        s(
            "Uttar Pradesh",
            "उत्तर प्रदेश", "उत्तर प्रदेश", "ઉત્તર પ્રદેશ", "ਉੱਤਰ ਪ੍ਰਦੇਸ਼", "উত্তরপ্রদেশ",
            "உத்தரப் பிரதேசம்", "ఉత్తర ప్రదేశ్", "ಉತ್ತರ ಪ್ರದೇಶ", "ഉത്തർപ്രദേശ്",
        ),
        s(
            "Uttarakhand",
            "उत्तराखंड", "उत्तराखंड", "ઉત્તરાખંડ", "ਉੱਤਰਾਖੰਡ", "উত্তরাখণ্ড",
            "உத்தராகண்ட்", "ఉత్తరాఖండ్", "ಉತ್ತರಾಖಂಡ", "ഉത്തരാഖണ്ഡ്",
            "Uttaranchal",
        ),
        s(
            "West Bengal",
            "पश्चिम बंगाल", "पश्चिम बंगाल", "પશ્ચિમ બંગાળ", "ਪੱਛਮੀ ਬੰਗਾਲ", "পশ্চিমবঙ্গ",
            "மேற்கு வங்காளம்", "పశ్చిమ బెంగాల్", "ಪಶ್ಚಿಮ ಬಂಗಾಳ", "പശ്ചിമ ബംഗാൾ",
        ),
    )

    /** The states listed, by their data spelling; for tests. */
    internal val states: List<String> get() = STATES.map { it.english }

    /** Every alias's key → its state's key. */
    private val STATE_ALIASES: Map<String, String> =
        STATES.flatMap { state -> state.aliases.map { key(it) to key(state.english) } }.toMap()

    private val STATE_INDEX: Map<String, Map<String, String>> = STATES.associate { key(it.english) to it.names }

    /**
     * The district tables a state's rows are looked up in, where that isn't just its own. The
     * two territories merged in 2020 keep their own state names above, for data that still uses
     * them, but their districts are listed once, under the merged one. Ladakh was part of Jammu
     * and Kashmir until 2019, and the data may file Leh and Kargil under either.
     */
    private val DISTRICT_TABLES: Map<String, List<String>> = mapOf(
        "Dadra and Nagar Haveli" to listOf("Dadra and Nagar Haveli and Daman and Diu"),
        "Daman and Diu" to listOf("Dadra and Nagar Haveli and Daman and Diu"),
        "Jammu and Kashmir" to listOf("Jammu and Kashmir", "Ladakh"),
    ).entries.associate { (state, tables) -> key(state) to tables.map(::key) }

    /** State key → district key (the English name's and every alias's) → district. */
    private val DISTRICT_INDEX: Map<String, Map<String, District>> =
        DistrictNames.byState.entries.associate { (state, districts) ->
            key(state) to buildMap {
                for (district in districts) {
                    for (name in listOf(district.english) + district.aliases) put(key(name), district)
                }
            }
        }

    /** The language a state table's `local` names are in, from its slug as StateLanguages keys it. */
    private val TABLE_LANGUAGE: Map<String, String> =
        DistrictNames.byState.keys.associate { key(it) to StateLanguages.of(Slug.of(it)) }
}
