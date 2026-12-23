package com.crylo.mandi.data

import com.crylo.mandi.core.CommodityData
import com.crylo.mandi.core.CommodityList
import com.crylo.mandi.core.MandiIndex
import com.crylo.mandi.core.MandiJson
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.core.StateData
import com.crylo.mandi.core.StateHistory
import com.crylo.mandi.core.Weekly
import com.crylo.mandi.core.WeeklyHistory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A value plus whether it came from the on-device copy because the network failed. */
data class Loaded<T>(val value: T, val offline: Boolean)

/**
 * Downloads the pipeline's JSON from the repository's `data` branch and keeps the last
 * good copy of every file on disk, so the app still shows prices without a connection.
 *
 * raw.githubusercontent.com rather than GitHub Pages: it serves any branch of a public
 * repository with no extra setup, sends gzip, and its five-minute cache is far shorter
 * than the pipeline's three-hour schedule.
 */
class MandiRepository(
    private val cacheDir: File,
    private val baseUrl: String = BASE_URL,
    private val download: (String) -> String = ::httpGet,
) {
    private val states = mutableMapOf<String, StateData>()
    private val histories = mutableMapOf<String, StateHistory>()
    private val commodityLists = mutableMapOf<String, CommodityList>()
    private val commodities = mutableMapOf<String, CommodityData>()
    private val weeklies = mutableMapOf<String, WeeklyHistory>()

    /** Always tries the network: the index is what tells us whether anything changed. */
    suspend fun index(): Loaded<MandiIndex> = load("index.json", MandiJson::parseIndex)

    /** The cached index, without touching the network. */
    suspend fun cachedIndex(): MandiIndex? = readCache("index.json", MandiJson::parseIndex)

    /**
     * A state's latest prices. Served from memory or disk while their `generated` stamp
     * matches the index; otherwise downloaded again.
     */
    suspend fun state(slug: String, generated: String?): Loaded<StateData> =
        cachedOrLoad(states, "states/$slug.json", slug, generated, { it.generated }, MandiJson::parseState)

    /**
     * A state's saved prices, without touching the network: for the home-screen widget, which
     * shows what the app last downloaded and leaves downloading to the app and its worker, and
     * for the app itself to show while it waits for the network.
     */
    suspend fun cachedState(slug: String): StateData? = readCache("states/$slug.json", MandiJson::parseState)

    /** A state's saved 30-day history, without touching the network. */
    suspend fun cachedHistory(slug: String): StateHistory? = readCache("history/$slug.json", MandiJson::parseHistory)

    suspend fun history(slug: String, generated: String?): Loaded<StateHistory> =
        cachedOrLoad(histories, "history/$slug.json", slug, generated, { it.generated }, MandiJson::parseHistory)

    /**
     * The list of commodity files, checked against the index's stamp as a state file is.
     * Fetched when search opens rather than folded into the index, which every refresh and
     * the background price check download; most of those never search.
     */
    suspend fun commodityList(generated: String?): Loaded<CommodityList> =
        cachedOrLoad(commodityLists, "commodities.json", "", generated, { it.generated }, MandiJson::parseCommodityList)

    /** One commodity's rows from every state, checked against the commodity list's stamp. */
    suspend fun commodity(slug: String, generated: String?): Loaded<CommodityData> =
        cachedOrLoad(commodities, "commodities/$slug.json", slug, generated, { it.generated }, MandiJson::parseCommodity)

    /**
     * The weekly prices of [key]'s district, cached like history. Only the detail screen asks for
     * it. Throws when the file is missing, which is normal: the data branch had no weekly files
     * before they were added, and a district that hasn't reported since has none yet.
     */
    suspend fun weekly(key: SeriesKey, generated: String?): Loaded<WeeklyHistory> {
        val path = Weekly.path(key)
        return cachedOrLoad(weeklies, path, path, generated, { it.generated }, MandiJson::parseWeekly)
    }

    private suspend fun <T> cachedOrLoad(
        memory: MutableMap<String, T>,
        path: String,
        slug: String,
        generated: String?,
        stamp: (T) -> String,
        parse: (String) -> T,
    ): Loaded<T> {
        memory[slug]?.let { if (generated == null || stamp(it) == generated) return Loaded(it, false) }
        readCache(path, parse)?.let {
            if (generated == null || stamp(it) == generated) {
                memory[slug] = it
                return Loaded(it, false)
            }
        }
        return load(path, parse).also { memory[slug] = it.value }
    }

    private suspend fun <T> load(path: String, parse: (String) -> T): Loaded<T> = withContext(Dispatchers.IO) {
        val file = File(cacheDir, path)
        try {
            val text = download("$baseUrl/$path")
            val value = parse(text) // Validate before replacing a good cached copy.
            file.parentFile?.mkdirs()
            // A fresh name each time: the background price check can write the same file
            // while the app does, and a shared temp file would let one write cut into the other.
            val tmp = File.createTempFile(file.name, ".tmp", file.parentFile)
            tmp.writeText(text)
            if (!tmp.renameTo(file)) {
                tmp.delete()
                throw IOException("could not write $file")
            }
            Loaded(value, offline = false)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val cached = readCacheBlocking(file, parse) ?: throw e
            Loaded(cached, offline = true)
        }
    }

    private suspend fun <T> readCache(path: String, parse: (String) -> T): T? =
        withContext(Dispatchers.IO) { readCacheBlocking(File(cacheDir, path), parse) }

    private fun <T> readCacheBlocking(file: File, parse: (String) -> T): T? =
        if (!file.exists()) null else runCatching { parse(file.readText()) }.getOrNull()

    companion object {
        const val BASE_URL = "https://raw.githubusercontent.com/vivekg7/mandi/data"

        fun httpGet(url: String): String {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            // A generic client name; nothing that identifies the user or device.
            connection.setRequestProperty("User-Agent", "Mandi")
            try {
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code for $url")
                // HttpURLConnection asks for gzip and inflates it transparently.
                return connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
    }
}
