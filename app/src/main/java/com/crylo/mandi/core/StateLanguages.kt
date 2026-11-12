package com.crylo.mandi.core

/**
 * The language a state's farmers and traders name their crops in, for commodity names on a
 * phone whose interface is in English (see [CommodityNames.localFor]). Only the languages
 * [RegionalNames] has names in, plus Hindi.
 *
 * Keys are the slugs of the `data` branch's index.json, spelled as the pipeline spells them
 * ("chattisgarh", "keralam"). A state not listed, or one whose language the app has no names
 * in (Odia, Assamese, Kashmiri, the north-east), gets Hindi, the most widely read second
 * language there. So does any slug the pipeline adds later, until it is listed here.
 *
 * It is also the language a state's district names are kept in besides Hindi ([DistrictNames]),
 * so a state moved here to a new language needs its districts named in that language too
 * (PlaceNamesTest fails until they are).
 */
object StateLanguages {
    const val HINDI = "hi"

    fun of(stateSlug: String): String = BY_STATE[stateSlug] ?: HINDI

    internal val BY_STATE: Map<String, String> = mapOf(
        "andhra-pradesh" to "te",
        "telangana" to "te",
        "gujarat" to "gu",
        // Gujarati-speaking enclaves in Gujarat. They were merged into one territory in 2020,
        // so the data may name them either way.
        "dadra-and-nagar-haveli" to "gu",
        "daman-and-diu" to "gu",
        "dadra-and-nagar-haveli-and-daman-and-diu" to "gu",
        "karnataka" to "kn",
        "keralam" to "ml",
        "kerala" to "ml",
        "lakshadweep" to "ml",
        "maharashtra" to "mr",
        // Goa's own language is Konkani, which the app has no names in. Its crop names are
        // close to Marathi's (कांदो, कांदा), and Marathi is widely read there.
        "goa" to "mr",
        "punjab" to "pa",
        "tamil-nadu" to "ta",
        // Puducherry is mostly Tamil; Mahe (Malayalam) and Yanam (Telugu) are small enclaves.
        "pondicherry" to "ta",
        "puducherry" to "ta",
        "west-bengal" to "bn",
        "tripura" to "bn",
        // The Hindi belt, listed so a reader can see they weren't forgotten. Chandigarh's
        // mandis are as much Hindi as Punjabi, and its rows sit beside Haryana's.
        "bihar" to HINDI,
        "chandigarh" to HINDI,
        "chattisgarh" to HINDI,
        "haryana" to HINDI,
        "himachal-pradesh" to HINDI,
        "jharkhand" to HINDI,
        "madhya-pradesh" to HINDI,
        "nct-of-delhi" to HINDI,
        "rajasthan" to HINDI,
        "uttar-pradesh" to HINDI,
        "uttarakhand" to HINDI,
    )

    /**
     * The 22 languages of the Eighth Schedule, by ISO 639 code. An interface in one of these
     * means the user reads an Indian language; when it isn't one the app has names in, Hindi
     * is a better guess for them than the language of whichever state a row is from.
     */
    internal val INDIAN: Set<String> = setOf(
        "as", "bn", "brx", "doi", "gu", "hi", "kn", "kok", "ks", "mai", "ml", "mni", "mr", "ne", "or", "pa",
        "sa", "sat", "sd", "ta", "te", "ur",
    )
}
