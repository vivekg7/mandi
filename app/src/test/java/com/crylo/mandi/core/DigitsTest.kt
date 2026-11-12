package com.crylo.mandi.core

import com.crylo.mandi.ui.formatDay
import com.crylo.mandi.ui.formatDayYear
import com.crylo.mandi.ui.formatStamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.Locale

/**
 * Digits are 0–9 in every language, as prices are ([Money]). Counts go into string
 * resources as text and dates come from java.time, so neither depends on how the locale
 * was set: the in-app picker, or Android 13+'s per-app language setting.
 */
class DigitsTest {
    // Gradle runs unit tests from the module directory.
    private val res = File("src/main/res")

    // Every language on the roadmap, and the region-qualified forms Android often reports.
    private val tags = listOf("en", "hi", "mr", "gu", "pa", "bn", "ta", "te", "kn", "ml", "or", "as", "ur", "mr-IN", "bn-IN")

    /** Why counts aren't %d: there it takes the locale's digits, so Marathi would show ७. */
    @Test
    fun percentDFollowsTheLocale() {
        assertNotEquals("7", String.format(Locale.forLanguageTag("mr"), "%d", 7))
        assertEquals("7", String.format(Locale.forLanguageTag("mr"), "%s", 7.toString()))
    }

    /** A translation that formats a number itself would bring the locale's digits back. */
    @Test
    fun resourcesFormatOnlyText() {
        val format = Regex("""%(\d+\$)?[-#+0,(]*\d*(\.\d+)?([a-zA-Z])""")
        val comment = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
        val offending = res.listFiles()!!
            .filter { it.isDirectory && it.name.startsWith("values") }
            .flatMap { dir -> dir.listFiles()!!.filter { it.name.startsWith("strings") } }
            .flatMap { file ->
                format.findAll(file.readText().replace(comment, "")).filter { it.groupValues[3] != "s" }
                    .map { "${file.parentFile.name}/${file.name}: ${it.value}" }
            }
        assertEquals(emptyList<String>(), offending)
    }

    @Test
    fun datesKeepWesternDigits() {
        val saved = Locale.getDefault()
        try {
            for (tag in tags) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                val day = formatDay(LocalDate.of(2026, 11, 12))
                assertTrue("$tag: $day", day.startsWith("12 "))
                val withYear = formatDayYear(LocalDate.of(2026, 11, 12))
                assertTrue("$tag: $withYear", withYear.startsWith("12 ") && withYear.endsWith("2026"))
                val stamp = formatStamp("2026-11-12T09:05:00Z")
                assertTrue("$tag: $stamp", stamp.filter(Char::isDigit).all { it in '0'..'9' })
            }
        } finally {
            Locale.setDefault(saved)
        }
    }
}
