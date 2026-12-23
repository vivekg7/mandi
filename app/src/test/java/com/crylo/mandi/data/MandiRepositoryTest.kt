package com.crylo.mandi.data

import com.crylo.mandi.core.SeriesKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class MandiRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private val index = """{"v":1,"generated":"g1","states":[{"slug":"goa","name":"Goa","markets":1,"rows":1,"latest":"2026-11-10"}]}"""
    private val goa = """{"v":1,"state":"Goa","generated":"g1","rows":[["North Goa","Mapusa","Onion","Red","FAQ","2026-11-10",2000,2200,2100,null,null]]}"""

    @Test
    fun fallsBackToTheSavedCopyWhenOffline() = runBlocking {
        var online = true
        val files = mapOf("base/index.json" to index, "base/states/goa.json" to goa)
        val download = { url: String -> if (online) files.getValue(url) else throw IOException("offline") }

        val first = MandiRepository(folder.root, "base", download)
        assertFalse(first.index().offline)
        assertEquals(1, first.state("goa", "g1").value.rows.size)

        online = false
        val second = MandiRepository(folder.root, "base", download)
        val loaded = second.index()
        assertTrue(loaded.offline)
        assertEquals("g1", loaded.value.generated)
        // Same generated stamp: served from disk without a download.
        assertEquals("Goa", second.state("goa", "g1").value.name)
    }

    @Test
    fun aBadDownloadDoesNotReplaceAGoodCopy() = runBlocking {
        var body = index
        val repository = MandiRepository(folder.root, "base") { body }
        repository.index()
        body = "<html>rate limited</html>"
        val loaded = MandiRepository(folder.root, "base") { body }.index()
        assertTrue(loaded.offline)
        assertEquals("g1", loaded.value.generated)
    }

    @Test
    fun cachedStateNeverDownloads() = runBlocking {
        var downloads = 0
        val files = mapOf("base/states/goa.json" to goa)
        val repository = MandiRepository(folder.root, "base") { url -> downloads++; files.getValue(url) }
        assertNull(repository.cachedState("goa"))
        assertEquals(0, downloads)

        repository.state("goa", "g1")
        val reader = MandiRepository(folder.root, "base") { throw AssertionError("downloaded $it") }
        assertEquals("Goa", reader.cachedState("goa")?.name)
        assertEquals(1, downloads)
    }

    @Test
    fun cachedHistoryNeverDownloads() = runBlocking {
        val history = """{"v":1,"state":"Goa","generated":"g1","days":["2026-11-10"],"series":[["North Goa","Mapusa","Onion","Red","FAQ",[2100]]]}"""
        val offline = MandiRepository(folder.root, "base") { throw AssertionError("downloaded $it") }
        assertNull(offline.cachedHistory("goa"))

        MandiRepository(folder.root, "base") { history }.history("goa", "g1")
        assertEquals("g1", offline.cachedHistory("goa")?.generated)
    }

    private val list = """{"v":1,"generated":"g1","commodities":[["Onion","onion"]]}"""
    private val onion = """{"v":1,"generated":"g1","rows":[["Goa","North Goa","Mapusa","Onion","Red","FAQ","2026-11-10",2000,2200,2100,null,null]]}"""

    @Test
    fun commodityFilesAreSavedAndCheckedAgainstTheListStamp() = runBlocking {
        var downloads = 0
        val files = mapOf("base/commodities.json" to list, "base/commodities/onion.json" to onion)
        val repository = MandiRepository(folder.root, "base") { url -> downloads++; files.getValue(url) }
        assertEquals("onion", repository.commodityList("g1").value.slugOf("Onion"))
        assertEquals(1, repository.commodity("onion", "g1").value.rows.size)
        assertEquals(2, downloads)

        // Same stamp from a fresh start: read from disk. Offline at a newer stamp: the saved copy.
        val offline = MandiRepository(folder.root, "base") { throw IOException("offline") }
        assertFalse(offline.commodity("onion", "g1").offline)
        assertTrue(offline.commodity("onion", "g2").offline)
        assertTrue(offline.commodityList("g2").offline)
    }

    @Test
    fun aDataBranchWithoutCommodityFilesFailsSoSearchCanFallBack() = runBlocking {
        // raw.githubusercontent.com answers 404 for a file the branch lacks.
        val repository = MandiRepository(folder.root, "base") { url ->
            if ("commodities" in url) throw IOException("HTTP 404 for $url") else goa
        }
        assertTrue(runCatching { repository.commodityList("g1") }.exceptionOrNull() is IOException)
        assertTrue(runCatching { repository.commodity("onion", "g1") }.exceptionOrNull() is IOException)
        assertEquals("Goa", repository.state("goa", "g1").value.name)
    }

    private val key = SeriesKey("Goa", "North Goa", "Mapusa", "Onion", "Red", "FAQ")
    private val weekly = """{"v":1,"state":"Goa","generated":"g1","weeks":["2026-11-09"],"series":[["North Goa","Mapusa","Onion","Red","FAQ",[2100]]]}"""

    @Test
    fun weeklyIsCachedLikeHistory() = runBlocking {
        var downloads = 0
        val files = mapOf("base/weekly/goa/north-goa.json" to weekly)
        val repository = MandiRepository(folder.root, "base") { url -> downloads++; files.getValue(url) }
        assertEquals(listOf(2100.0), repository.weekly(key, "g1").value.valuesFor(key))
        repository.weekly(key, "g1")
        // Same stamp: memory, then disk, without another download.
        MandiRepository(folder.root, "base") { throw AssertionError("downloaded $it") }.weekly(key, "g1")
        assertEquals(1, downloads)
    }

    /** Data published before weekly files existed has none: a 404, which the caller ignores. */
    @Test(expected = IOException::class)
    fun aMissingWeeklyFileThrows(): Unit = runBlocking {
        MandiRepository(folder.root, "base") { throw IOException("HTTP 404 for $it") }.weekly(key, "g1")
    }

    @Test(expected = IOException::class)
    fun failsWhenOfflineWithNothingSaved(): Unit = runBlocking {
        MandiRepository(folder.root, "base") { throw IOException("offline") }.index()
    }
}
