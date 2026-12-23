package com.crylo.mandi.core

/**
 * Recognises a crop's name with a grammatical ending on it, as it comes in "the price of
 * onion": Marathi says कांद्याचा भाव, not कांदा भाव, and Bengali পেঁয়াজের দাম. Search matches the
 * plain name only, so voice search turns the spoken form back into it.
 *
 * This is not a stemmer. It never cuts a word down and hopes: it asks whether a known name,
 * with one of its own language's few "of" or plural endings, gives the word that was heard.
 * A word that is no crop therefore stays as it is. Like [RegionalNames], the endings have not
 * been checked by native speakers yet.
 */
internal object SpokenForms {
    /**
     * The part of [name] (all of it, or some of its words) that [spoken] is a form of, or null.
     * मिरचीचा is a form of the मिरची in हिरवी मिरची, as typing मिरची finds it too.
     */
    fun plainName(spoken: String, name: String, language: String): String? {
        val heard = spoken.split(' ')
        return name.split(' ').windowed(heard.size)
            .firstOrNull { words -> words.indices.all { isFormOf(heard[it], words[it], language) } }
            ?.joinToString(" ")
    }

    private fun isFormOf(heard: String, name: String, language: String): Boolean {
        val h = fold(heard)
        val n = fold(name)
        if (h == n) return true
        // Vowel signs and the like at the end of the name, which many endings replace.
        val stem = n.trimEnd { it.isMark() }
        // One letter is too little to tell a crop by, and most words fail here cheaply.
        if (stem.count { it.isLetter() } < 2 || h.first() != n.first()) return false
        return when (language) {
            // केला, केले का; टमाटर, टमाटरों का. The "of" is its own word, dropped as filler.
            "hi", "pa" -> h.after(stem)?.all { it.isMark() } == true
            "mr" -> {
                val base = MARATHI_OF.fold(h) { word, of -> if (word == h) word.removeSuffix(of) else word }
                MARATHI_IRREGULAR[base] == name ||
                    base.after(stem)?.let { rest -> rest.removePrefix("्य").all { it.isMark() } } == true
            }
            "gu" -> {
                val base = GUJARATI_OF.fold(h) { word, of -> if (word == h) word.removeSuffix(of) else word }
                base.after(stem)?.all { it.isMark() } == true
            }
            "bn" -> h.after(n) in BENGALI_OF
            "ta" -> h.after(n) in setOf("யின்", "வின்", "லின்", "யோட", "வோட") ||
                h.after(stem) in setOf("ின்", "ோட") ||
                n.endsWith("ம்") && h.after(n.removeSuffix("ம்")) in setOf("", "த்தின்", "த்தோட")
            "te" -> h.after(n) in setOf("ల", "లు") ||
                h.after(stem) in setOf("్ల", "్లు") ||
                n.endsWith("లు") && h == n.removeSuffix("లు") + "ల"
            "kn" -> h.after(n) in setOf("ಯ", "ದ", "ಗಳ", "ವಿನ") || h.after(stem) == "ಿನ"
            "ml" -> h.after(n) in setOf("യുടെ", "ന്റെ", "വിന്റെ") ||
                h.after(stem) in setOf("ിന്റെ", "ത്തിന്റെ") ||
                n.endsWith("ൾ") && h == n.dropLast(1) + "ളിന്റെ" ||
                n.endsWith("ർ") && h == n.dropLast(1) + "റിന്റെ"
            else -> false
        }
    }

    /** What follows [start], or null when the word doesn't begin with it. */
    private fun String.after(start: String): String? = if (startsWith(start)) substring(start.length) else null

    private fun Char.isMark(): Boolean =
        category == CharCategory.NON_SPACING_MARK || category == CharCategory.COMBINING_SPACING_MARK

    /**
     * Marathi shortens a long i or u when an ending follows (गूळ, गुळाचा; तूर, तुरीचा) and turns
     * र into ऱ (हरभरा, हरभऱ्याचा), so those pairs count as the same letter. Malayalam's "of" is
     * written two ways.
     */
    private fun fold(word: String): String = word
        .replace('ी', 'ि').replace('ू', 'ु').replace('ई', 'इ').replace('ऊ', 'उ').replace('ऱ', 'र')
        .replace("ൻറെ", "ന്റെ")

    // Longest first where one ends in another. Folded, as the words they are compared with are.
    private val MARATHI_OF = listOf("च्या", "चा", "चे", "ची", "चं").map(::fold)
    private val GUJARATI_OF = listOf("નાં", "નું", "નો", "ની", "ના")
    private val BENGALI_OF = setOf("র", "ের", "এর", "য\u09BCের", "টার", "টির")

    /** Marathi names that lose or change a vowel inside the word before an ending. */
    private val MARATHI_IRREGULAR = mapOf(
        "गव्हा" to "गहू",
        "लसणा" to "लसूण",
        "तांदळा" to "तांदूळ",
        "कापसा" to "कापूस",
        "उडदा" to "उडीद",
    )
}
