package com.crylo.mandi.core

import java.text.Normalizer

/**
 * Turns what the speech recogniser heard into a search query.
 *
 * People ask for a price the way they would ask a person: "onion price", "pyaz ka bhav",
 * "प्याज का भाव", "tamatar rate kya hai". Searched as it stands, none of that matches a
 * commodity, so the words around the crop's name are dropped first (see [FILLER]).
 *
 * The recogniser returns several guesses, most likely first. The first one that names a
 * known commodity wins, so a better-sounding guess that is no crop at all doesn't hide the
 * one that is. When none does (the state files may not be loaded yet, or it is a crop the
 * app has no name for), the first guess is used, cleaned, so the user still sees what was
 * heard and can correct it.
 */
object VoiceQuery {
    /**
     * The query to search for, or null when every guess was only filler ("mandi bhav") or
     * there were none. [commodities] are the Agmarknet names to check guesses against.
     */
    fun best(alternatives: List<String>, commodities: Collection<String>): String? {
        val cleaned = alternatives.map(::clean).filter { it.isNotEmpty() }
        fun known(form: String) = commodities.any { CommodityNames.matches(it, form) }
        return cleaned.firstOrNull(::known)
            ?: cleaned.firstNotNullOfOrNull { text -> reshaped(text).firstOrNull(::known) }
            ?: cleaned.firstOrNull()
    }

    /** [spoken] without punctuation or filler words, normalised as [CommodityNames.normalise] does. */
    fun clean(spoken: String): String {
        // NFC because the recogniser may write ड़ or ज़ as one code point, while the Hindi
        // names spell them as letter plus nukta. Those letters are composition exclusions,
        // so NFC splits them into the same two code points the names use. Apostrophes go
        // without a space, so "today's" becomes one word and not "today s".
        val text = nfc(spoken).replace(APOSTROPHE, "").replace(NOT_WORD, " ")
        return CommodityNames.normalise(text).split(' ').filter { it.isNotEmpty() && it !in FILLER }.joinToString(" ")
    }

    /**
     * The recogniser's locale for an interface language tag ("hi", or a phone's "en-US").
     * Always the Indian variant: en-IN knows Indian place and crop names far better than
     * en-US, and every language the app may add (mr, gu, pa, bn, ta, te, kn, ml) has one.
     */
    fun recognitionTag(language: String): String {
        val code = language.substringBefore('-').substringBefore('_').lowercase()
        return "${code.ifEmpty { "en" }}-IN"
    }

    /*
     * Other ways to read one cleaned guess. Hindi speech often comes back with a nukta the
     * Hindi names don't use (प्याज़ for प्याज), and English with a plural that the singular
     * Agmarknet names don't contain (tomatoes, onions). These are tried only once no guess
     * matched as heard: a name that has them (गुड़, Peas Wet) is then never changed, and a
     * cut-down near-miss can't beat a later guess that was right ("pias" would become "pia",
     * the start of piaz, ahead of "pyaz").
     */
    private fun reshaped(text: String): List<String> = buildList {
        if (NUKTA in text) add(text.replace(NUKTA, ""))
        if (text.length > 3 && text.endsWith("es")) add(text.dropLast(2))
        if (text.length > 3 && text.endsWith("s")) add(text.dropLast(1))
    }

    private const val NUKTA = "\u093C"

    private fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

    private val APOSTROPHE = Regex("['\u2019]")

    // Letters and their combining marks stay: Devanagari vowel signs are marks, not letters.
    private val NOT_WORD = Regex("[^\\p{L}\\p{M}\\p{N}\\s]")

    /*
     * Words said around a crop's name, in English, Hindi and Hindi in English letters, as
     * the recogniser writes them after normalising. None is part of a commodity name, which
     * matters more than the list being complete: dropping "green" or "dal" would turn green
     * chilli into chilli and arhar dal into arhar. A filler word left in only costs the
     * match, and the user sees it in the box. Normalised like [clean]'s output, so a nukta
     * written here as one code point still matches.
     */
    private val FILLER = setOf(
        // English
        "price", "prices", "rate", "rates", "today", "todays", "mandi", "market", "markets",
        "what", "is", "the", "of", "for", "in", "current", "latest", "per", "kg", "kilo", "quintal",
        // Hindi in English letters, as the en-IN recogniser often writes it
        "bhav", "bhaav", "bhao", "bhaw", "daam", "dam", "ka", "ki", "ke", "aaj", "aj", "kya", "hai",
        "kitna", "kitni", "kitne", "mein", "keemat", "kimat", "bazar", "bazaar",
        // Hindi
        "भाव", "दाम", "का", "की", "के", "आज", "मंडी", "मण्डी", "रेट", "कीमत", "क़ीमत", "क्या", "है",
        "कितना", "कितनी", "कितने", "में", "बाजार", "बाज़ार", "प्राइस", "किलो", "क्विंटल",
    ).mapTo(HashSet(), ::nfc)
}
