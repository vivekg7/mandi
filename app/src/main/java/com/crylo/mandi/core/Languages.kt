package com.crylo.mandi.core

/** An interface language: its BCP 47 tag, and its name written in its own script. */
data class Language(val tag: String, val name: String)

object Languages {
    /**
     * Every language the interface is translated into, in the order the picker lists them.
     * Adding one is a line here plus its `res/values-<tag>/` folder. AGP generates the locale
     * config that the system's per-app language settings read from those folders
     * (`generateLocaleConfig` in app/build.gradle.kts), and LanguagesTest fails if this list
     * and the folders disagree.
     *
     * Each name is in its own script, so someone stuck in a language they can't read can
     * still find theirs.
     *
     * Hindi first, as the most widely read; the rest roughly in order of how many rows their
     * states report. All but Hindi are machine translations awaiting a native speaker's review.
     * Counts are passed to strings as text, never `%d` (see DigitsTest), so Marathi's and
     * Bengali's own digits never show up next to prices written in 0–9.
     */
    val all = listOf(
        Language("en", "English"),
        Language("hi", "हिन्दी"),
        Language("mr", "मराठी"),
        Language("gu", "ગુજરાતી"),
        Language("pa", "ਪੰਜਾਬੀ"),
        Language("bn", "বাংলা"),
        Language("ta", "தமிழ்"),
        Language("te", "తెలుగు"),
        Language("kn", "ಕನ್ನಡ"),
        Language("ml", "മലയാളം"),
    )
}
