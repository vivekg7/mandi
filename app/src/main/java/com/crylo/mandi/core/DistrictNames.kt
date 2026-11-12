package com.crylo.mandi.core

/**
 * One district's names: the English spelling the data uses, in Hindi (Devanagari), and in its
 * state's own language when that isn't Hindi ([StateLanguages]). [aliases] are the other
 * English spellings the data has used or may use for it: the official name when the data's
 * differs ("Hissar" for Hisar), the name before a rename ("Ahmednagar" for Ahilyanagar),
 * the common English one ("Calicut").
 */
internal class District(val english: String, val hindi: String, val local: String?, val aliases: List<String>)

/** A district in a state with a language of its own: English, Hindi, then that language. */
internal fun d(english: String, hindi: String, local: String, vararg aliases: String) =
    District(english, hindi, local, aliases.toList())

/**
 * A district with a Hindi name only: in the Hindi belt, where the state's language is Hindi,
 * and in states whose language the app has no names in (Odia, Assamese, the north-east).
 */
internal fun h(english: String, hindi: String, vararg aliases: String) =
    District(english, hindi, null, aliases.toList())

/**
 * Every district of India by state, from the region files beside this one
 * (DistrictNames<Region>.kt). Keyed by the state's English name as the data spells it.
 *
 * They are split by region because no one reviewer knows every state's districts, and so no
 * one Kotlin method holds 800 entries (the JVM caps a method at 64 KB of bytecode, and a
 * list literal builds in its initialiser). Each state is its own function for the same reason.
 *
 * Hindi has every district because Hindi is the one Indian language most readers of the app
 * share, and the one the government itself writes every district's name in. The other
 * languages have only their own states' districts: a full table of nine languages by 780
 * districts would be 7,000 names, most of them a Tamil spelling of a Bihar district that no
 * Tamil reader has seen written, nobody could review, and few would miss in English. Market
 * names stay English throughout: there are thousands, and many have no settled spelling in
 * any script but the Roman one Agmarknet uses.
 *
 * None of this has been checked by native speakers yet. Entries marked `unsure` are the ones
 * most likely to be wrong; they are the place to start a review.
 */
internal object DistrictNames {
    val byState: Map<String, List<District>> =
        NORTH_DISTRICTS + CENTRAL_DISTRICTS + SOUTH_DISTRICTS + WEST_DISTRICTS + EAST_DISTRICTS
}
