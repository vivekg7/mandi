package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.Properties

class LanguagesTest {
    // Gradle runs unit tests from the module directory.
    private val res = File("src/main/res")

    /**
     * The picker lists [Languages.all], while the system's per-app language setting lists the
     * locale config AGP generates from the folders. A language added to one but not the other
     * would be offered in one place only.
     */
    @Test
    fun pickerMatchesTranslatedFolders() {
        val translated = res.listFiles()!!
            .filter { dir -> dir.isDirectory && dir.name.startsWith("values-") && dir.list()!!.any { it.startsWith("strings") } }
            .map { qualifierTag(it.name.removePrefix("values-")) }
        val default = Properties().apply { File(res, "resources.properties").inputStream().use { load(it) } }
            .getProperty("unqualifiedResLocale")
        assertEquals((translated + default).sorted(), Languages.all.map { it.tag }.sorted())
    }

    @Test
    fun qualifiersBecomeTags() {
        assertEquals("hi", qualifierTag("hi"))
        assertEquals("pt-BR", qualifierTag("pt-rBR"))
        assertEquals("sr-Latn", qualifierTag("b+sr+Latn"))
    }

    // values-hi, values-pt-rBR and values-b+sr+Latn name hi, pt-BR and sr-Latn.
    private fun qualifierTag(qualifier: String): String =
        if (qualifier.startsWith("b+")) qualifier.removePrefix("b+").replace('+', '-') else qualifier.replace("-r", "-")
}
