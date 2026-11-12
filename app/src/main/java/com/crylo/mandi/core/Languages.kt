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
     * Before adding a language whose default digits aren't 0–9 (Marathi and Bengali, for
     * example): `%d` in a string resource is formatted with the locale's own digits, while
     * prices (`Money`) always use 0–9, so the counts would come out in a different script
     * from the prices next to them.
     */
    val all = listOf(
        Language("en", "English"),
        Language("hi", "हिन्दी"),
    )
}
