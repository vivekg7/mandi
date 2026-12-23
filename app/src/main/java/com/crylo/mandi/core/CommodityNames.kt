package com.crylo.mandi.core

/**
 * Local names for common commodities, shown next to the English Agmarknet name: Hindi here,
 * and Marathi, Gujarati, Punjabi, Bengali, Tamil, Telugu, Kannada and Malayalam in
 * [RegionalNames]. [localFor] picks which one a row shows.
 *
 * Agmarknet names carry qualifiers in brackets ("Bhindi(Ladies Finger)",
 * "Arhar (Tur/Red Gram)(Whole)"), so lookups use the part before the first bracket.
 * Names not listed here simply show in English. Search also knows the common ways
 * the Hindi names are written in English letters (`pyaz`, `aloo`); see [matches].
 */
object CommodityNames {
    fun baseName(commodity: String): String = normalise(commodity.substringBefore('('))

    fun hindi(commodity: String): String? = HINDI[baseName(commodity)]

    /**
     * The name in [language], a BCP 47 tag ("mr", "ta-IN"), or null when that language has
     * none for it. No fallback: [localFor] decides what to show instead.
     */
    fun local(commodity: String, language: String): String? {
        val base = baseName(commodity)
        return when (val code = primaryLanguage(language)) {
            StateLanguages.HINDI -> HINDI[base]
            else -> RegionalNames.byLanguage[code]?.get(RegionalNames.canonical(base))
        }
    }

    /**
     * The local name to show beside the English one for a row from [stateSlug], or null for
     * none. [uiLanguage] is the interface's BCP 47 tag, null when unknown.
     *
     * Someone who set the app (or the phone) to an Indian language reads that language, so it
     * wins wherever the row is from; a Marathi reader looking at Tamil Nadu's onions wants
     * कांदा, not வெங்காயம். An Indian language the app has no names in gets Hindi. With an
     * English interface the reader could be anyone, and the likeliest is someone from the
     * state they are looking at, so the name is the state's ([StateLanguages]). Many phones
     * are set to English for people who don't read it well, which is why this isn't simply
     * "no local name in English". Either way a missing name falls back to Hindi, the one
     * list that covers every commodity here.
     */
    fun localFor(commodity: String, stateSlug: String, uiLanguage: String?): String? {
        val ui = uiLanguage?.let(::primaryLanguage)
        val language = when {
            ui == null -> StateLanguages.of(stateSlug)
            ui == StateLanguages.HINDI || ui in RegionalNames.byLanguage -> ui
            ui in StateLanguages.INDIAN -> StateLanguages.HINDI
            else -> StateLanguages.of(stateSlug)
        }
        return local(commodity, language) ?: hindi(commodity)
    }

    /** "ta-IN" → "ta". Android's Locale.language already is just this; a full tag may not be. */
    private fun primaryLanguage(tag: String): String = tag.substringBefore('-').substringBefore('_').lowercase()

    /** Every local name of [commodity], Hindi first, for matching a query typed in any script. */
    private fun localNames(commodity: String): List<String> = namesByLanguage(commodity).map { it.second }

    /** Language tag and name, Hindi first. */
    internal fun namesByLanguage(commodity: String): List<Pair<String, String>> {
        val base = baseName(commodity)
        val regional = RegionalNames.canonical(base)
        return listOfNotNull(HINDI[base]?.let { StateLanguages.HINDI to it }) +
            RegionalNames.byLanguage.mapNotNull { (language, names) -> names[regional]?.let { language to it } }
    }

    /** The local name of [commodity] that [spoken] is an inflected form of, or null; see [SpokenForms]. */
    internal fun plainName(commodity: String, spoken: String): String? =
        namesByLanguage(commodity).firstNotNullOfOrNull { (language, name) -> SpokenForms.plainName(spoken, name, language) }

    /** Lowercase, trimmed, runs of spaces made one, so "Pyaz " and "patta  gobhi" still match. */
    fun normalise(text: String): String = text.trim().lowercase().replace(Regex("\\s+"), " ")

    /**
     * True when the query matches the English name, a local name in any of the languages
     * above, or a romanised Hindi spelling, ignoring case.
     *
     * English and the local names match anywhere in the name, in whatever script the query
     * is typed: a Tamil keyboard finds வெங்காயம், a Marathi one कांदा. Romanised spellings
     * are stricter, because many are short words that sit inside other words: the query
     * must be a whole spelling (`aloo`), or the start of one once it is [MIN_PREFIX]
     * letters long (`tam` for tamatar). A query that is itself a whole spelling never
     * also matches as a prefix, so `dhan` is paddy and not dhaniya (coriander) too, and
     * `mung` is moong and not mungphali (groundnut).
     */
    fun matches(commodity: String, query: String): Boolean {
        val q = normalise(query)
        if (q.isEmpty()) return false
        if (commodity.contains(q, ignoreCase = true) || localNames(commodity).any { it.contains(q) }) return true
        val spellings = hindi(commodity)?.let { ROMANISED[it] } ?: return false
        if (q in ALL_SPELLINGS) return q in spellings
        return q.length >= MIN_PREFIX && spellings.any { it.startsWith(q) }
    }

    /** Romanised spellings filed under a Devanagari name the Hindi map does not use; for tests. */
    internal fun romanisedWithoutHindi(): Set<String> = ROMANISED.keys - HINDI.values.toSet()

    /** The base names the Hindi map lists; for tests. */
    internal fun hindiBaseNames(): Set<String> = HINDI.keys

    /** Shorter prefixes are mostly noise: `ka` would start kela, karela, kaddu and kapas. */
    private const val MIN_PREFIX = 3

    private val HINDI = mapOf(
        "wheat" to "गेहूं",
        "paddy" to "धान",
        "rice" to "चावल",
        "maize" to "मक्का",
        "bajra" to "बाजरा",
        "jowar" to "ज्वार",
        "barley" to "जौ",
        "ragi" to "रागी",
        "onion" to "प्याज",
        "potato" to "आलू",
        "tomato" to "टमाटर",
        "brinjal" to "बैंगन",
        "cabbage" to "पत्ता गोभी",
        "cauliflower" to "फूल गोभी",
        "green chilli" to "हरी मिर्च",
        "dry chillies" to "सूखी मिर्च",
        "bhindi" to "भिंडी",
        "carrot" to "गाजर",
        "raddish" to "मूली",
        "radish" to "मूली",
        "spinach" to "पालक",
        "methi" to "मेथी",
        "coriander" to "धनिया",
        "garlic" to "लहसुन",
        "ginger" to "अदरक",
        "bottle gourd" to "लौकी",
        "bitter gourd" to "करेला",
        "ridgeguard" to "तोरई",
        "sponge gourd" to "तोरई",
        "pumpkin" to "कद्दू",
        "cucumbar" to "खीरा",
        "cucumber" to "खीरा",
        "capsicum" to "शिमला मिर्च",
        "peas wet" to "हरी मटर",
        "green peas" to "हरी मटर",
        "beans" to "बीन्स",
        "tinda" to "टिंडा",
        "colacasia" to "अरबी",
        "sweet potato" to "शकरकंद",
        "drumstick" to "सहजन",
        "lemon" to "नींबू",
        "banana" to "केला",
        "apple" to "सेब",
        "mango" to "आम",
        "papaya" to "पपीता",
        "guava" to "अमरूद",
        "grapes" to "अंगूर",
        "orange" to "संतरा",
        "pomegranate" to "अनार",
        "water melon" to "तरबूज",
        "pineapple" to "अनानास",
        "mousambi" to "मौसमी",
        "coconut" to "नारियल",
        "mustard" to "सरसों",
        "soyabean" to "सोयाबीन",
        "groundnut" to "मूंगफली",
        "sesamum" to "तिल",
        "castor seed" to "अरंडी",
        "cotton" to "कपास",
        "sugarcane" to "गन्ना",
        "jaggery" to "गुड़",
        "gur" to "गुड़",
        "turmeric" to "हल्दी",
        "jeera" to "जीरा",
        "bengal gram" to "चना",
        "gram raw" to "हरा चना",
        "kabuli chana" to "काबुली चना",
        "arhar" to "अरहर",
        "arhar dal" to "अरहर दाल",
        "green gram" to "मूंग",
        "black gram" to "उड़द",
        "lentil" to "मसूर",
        "moath dal" to "मोठ",
        "field pea" to "मटर",
        "guar" to "ग्वार",
        "isabgul" to "इसबगोल",
        "methi seeds" to "मेथी दाना",
    )

    /*
     * Romanised Hindi spellings, keyed by the Devanagari name above so that two
     * Agmarknet spellings of one crop ("Radish", "Raddish") share one list.
     *
     * Most people type Hindi on an English keyboard rather than switch to a Devanagari
     * one, and there is no single spelling: onion is pyaz, pyaj, piyaz or kanda;
     * garlic is lahsun or lehsun. Searching only the English and Devanagari names found
     * nothing for any of these. The lists are spellings people actually write, not a
     * transliteration scheme, and every word in them is at least three letters long:
     * shorter ones ("jo" for barley) are left out because they would only match by
     * accident. Spellings are written already normalised (lowercase, single spaces).
     * A spelling can sit under more than one crop where the word is shared, such as
     * mirch (green and dry chillies) and matar (green peas and field pea).
     */
    private val ROMANISED: Map<String, List<String>> = mapOf(
        "गेहूं" to listOf("gehun", "gehu", "gehoon", "gehoo", "gehum", "genhu", "gahu"),
        "धान" to listOf("dhan", "dhaan"),
        "चावल" to listOf("chawal", "chaawal", "chaval"),
        "मक्का" to listOf("makka", "makkaa", "makki", "makai"),
        "बाजरा" to listOf("bajra", "bajara", "baajra"),
        "ज्वार" to listOf("jowar", "jwar", "juar", "jawar", "jowari"),
        "जौ" to listOf("jau", "jaun", "jav"),
        "रागी" to listOf("ragi", "mandua", "mandwa", "nachni"),
        "प्याज" to listOf("pyaz", "pyaj", "pyaaz", "pyaaj", "piyaz", "piyaj", "piaz", "piaj", "kanda"),
        "आलू" to listOf("aloo", "alu", "aalu", "aaloo"),
        "टमाटर" to listOf("tamatar", "tamaatar", "tamater", "tamator", "timatar"),
        "बैंगन" to listOf("baingan", "baigan", "bengan", "bangan", "baingun"),
        "पत्ता गोभी" to listOf(
            "patta gobhi", "patta gobi", "pattagobhi", "pattagobi", "band gobhi", "bandh gobhi", "band gobi",
            "bandgobhi",
        ),
        "फूल गोभी" to listOf(
            "phool gobhi", "phool gobi", "phul gobhi", "phul gobi", "phoolgobhi", "phoolgobi", "fool gobhi",
            "ful gobhi", "gobhi", "gobi",
        ),
        "हरी मिर्च" to listOf("hari mirch", "hari mirchi", "harimirch", "mirch", "mirchi", "mirchee"),
        "सूखी मिर्च" to listOf(
            "sukhi mirch", "sookhi mirch", "sukhi mirchi", "lal mirch", "lal mirchi", "laal mirch", "mirch",
            "mirchi", "mirchee",
        ),
        "भिंडी" to listOf("bhindi", "bhindee", "bhendi"),
        "गाजर" to listOf("gajar", "gaajar"),
        "मूली" to listOf("mooli", "muli", "moolee"),
        "पालक" to listOf("palak", "paalak"),
        "मेथी" to listOf("methi", "methee"),
        "धनिया" to listOf("dhaniya", "dhania", "dhaniyan"),
        "लहसुन" to listOf("lahsun", "lehsun", "lahsoon", "lehsoon", "lahasun", "lasun", "lasan", "lassan"),
        "अदरक" to listOf("adrak", "adarak", "adrakh"),
        "लौकी" to listOf("lauki", "lowki", "loki", "ghiya", "ghia", "dudhi", "doodhi"),
        "करेला" to listOf("karela", "karaila", "karella"),
        "तोरई" to listOf("torai", "tori", "turai", "toroi", "turiya"),
        "कद्दू" to listOf("kaddu", "kaddoo", "kadu"),
        "खीरा" to listOf("kheera", "khira", "kakdi", "kakri"),
        "शिमला मिर्च" to listOf("shimla mirch", "shimla mirchi", "simla mirch", "shimla"),
        "हरी मटर" to listOf("hari matar", "hara matar", "matar", "mattar", "mutter"),
        "बीन्स" to listOf("sem", "sem phali", "semphali"),
        "टिंडा" to listOf("tinda", "tinde", "tindsi"),
        "अरबी" to listOf("arbi", "arvi", "ghuiyan", "ghuiya"),
        "शकरकंद" to listOf("shakarkand", "shakarkandi", "shakarqand"),
        "सहजन" to listOf("sahjan", "sehjan", "sahijan", "saijan", "munga", "moringa"),
        "नींबू" to listOf("nimbu", "neembu", "nimboo", "neemboo", "nibu", "limbu"),
        "केला" to listOf("kela", "kelaa"),
        "सेब" to listOf("seb", "saeb"),
        "आम" to listOf("aam"),
        "पपीता" to listOf("papita", "papeeta"),
        "अमरूद" to listOf("amrud", "amrood", "amarud"),
        "अंगूर" to listOf("angoor", "angur"),
        "संतरा" to listOf("santra", "santara", "narangi"),
        "अनार" to listOf("anar", "anaar"),
        "तरबूज" to listOf("tarbooj", "tarbuj", "tarbooz", "tarbuz"),
        "अनानास" to listOf("ananas", "annanas"),
        "मौसमी" to listOf("mausami", "mausambi", "mosambi", "mosami", "mousami"),
        "नारियल" to listOf("nariyal", "nariyel", "nariel"),
        "सरसों" to listOf("sarson", "sarso", "sarsun", "sarsom", "sarsoon"),
        "सोयाबीन" to listOf("soybean", "soyabin", "soyabeen"),
        "मूंगफली" to listOf("moongphali", "mungphali", "moongfali", "mungfali", "moongphalli"),
        "तिल" to listOf("til", "teel"),
        "अरंडी" to listOf("arandi", "arandee", "erandi", "arand"),
        "कपास" to listOf("kapas", "kapaas"),
        "गन्ना" to listOf("ganna", "gannaa"),
        "गुड़" to listOf("gud", "gur", "gudh", "gurh"),
        "हल्दी" to listOf("haldi", "haldee"),
        "जीरा" to listOf("jeera", "jira", "zeera", "zira"),
        "चना" to listOf("chana", "channa", "chanaa", "kala chana"),
        "हरा चना" to listOf("hara chana", "chholia", "choliya", "hare chane"),
        "काबुली चना" to listOf("kabuli chana", "kabuli", "chhole", "chole"),
        "अरहर" to listOf("arhar", "tur", "toor", "tuar"),
        "अरहर दाल" to listOf("arhar dal", "tur dal", "toor dal", "tuar dal"),
        "मूंग" to listOf("moong", "mung"),
        "उड़द" to listOf("urad", "udad", "urd"),
        "मसूर" to listOf("masoor", "masur"),
        "मोठ" to listOf("moth", "moath"),
        "मटर" to listOf("matar", "mattar", "mutter", "sukhi matar", "safed matar"),
        "ग्वार" to listOf("gwar", "guar", "gawar", "gavar", "guwar"),
        "इसबगोल" to listOf("isabgol", "isabgul", "isubgol", "isapgol"),
        "मेथी दाना" to listOf("methi dana", "methidana"),
    )

    private val ALL_SPELLINGS: Set<String> = ROMANISED.values.flatten().toSet()
}
