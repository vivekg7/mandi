package com.crylo.mandi.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate

/**
 * Parses the files the pipeline publishes (format described in docs/data-format.md).
 * Rows are positional arrays to keep downloads small, so the indices below are the
 * contract with pipeline/fetch_mandi.py.
 */
object MandiJson {
    const val SUPPORTED_VERSION = 1

    /**
     * The commodity files (`commodities.json`, `commodities/<slug>.json`) carry their own
     * version, separate from the state files', so their layout can change without touching
     * the files every installed app reads. An unknown one makes search read state files.
     */
    const val COMMODITY_VERSION = 1

    /**
     * The weekly files have a version of their own: they were added after v1 shipped, beside
     * the v1 files rather than inside them, so neither can force a bump on the other.
     */
    const val WEEKLY_VERSION = 1

    class FormatException(message: String) : Exception(message)

    fun parseIndex(text: String): MandiIndex {
        val root = parseRoot(text)
        val states = root.array("states").map { element ->
            val o = element.jsonObject
            StateInfo(
                slug = o.string("slug"),
                name = o.string("name"),
                markets = (o["markets"] as? JsonPrimitive)?.intOrNull ?: 0,
                rows = (o["rows"] as? JsonPrimitive)?.intOrNull ?: 0,
                latest = o.stringOrNull("latest")?.let(::date),
            )
        }
        return MandiIndex(root.string("generated"), states)
    }

    fun parseState(text: String): StateData {
        val root = parseRoot(text)
        val state = root.string("state")
        val rows = root.array("rows").mapNotNull { element -> priceRow(state, element as? JsonArray, 0) }
        return StateData(state, root.string("generated"), rows)
    }

    /** The list of commodity files: `[name, slug]` pairs. */
    fun parseCommodityList(text: String): CommodityList {
        val root = parseRoot(text, COMMODITY_VERSION)
        val commodities = root.array("commodities").mapNotNull { element ->
            val c = element as? JsonArray ?: return@mapNotNull null
            if (c.size < 2) return@mapNotNull null
            CommodityEntry(c.text(0), c.text(1)).takeIf { it.name.isNotEmpty() && it.slug.isNotEmpty() }
        }
        return CommodityList(root.string("generated"), commodities)
    }

    /** A commodity file: state file rows with the state name put in front. */
    fun parseCommodity(text: String): CommodityData {
        val root = parseRoot(text, COMMODITY_VERSION)
        val rows = root.array("rows").mapNotNull { element ->
            val r = element as? JsonArray ?: return@mapNotNull null
            if (r.isEmpty()) return@mapNotNull null
            priceRow(r.text(0).ifEmpty { return@mapNotNull null }, r, 1)
        }
        return CommodityData(root.string("generated"), rows)
    }

    /** A state file row, read from position [at] on; null if it is short or a price is missing. */
    private fun priceRow(state: String, r: JsonArray?, at: Int): PriceRow? {
        if (r == null || r.size < at + 11) return null
        return PriceRow(
            key = SeriesKey(state, r.text(at), r.text(at + 1), r.text(at + 2), r.text(at + 3), r.text(at + 4)),
            arrival = date(r.text(at + 5)) ?: return null,
            min = r.number(at + 6) ?: return null,
            max = r.number(at + 7) ?: return null,
            modal = r.number(at + 8) ?: return null,
            previousDate = date(r.text(at + 9)),
            previousModal = r.number(at + 10),
        )
    }

    fun parseHistory(text: String): StateHistory {
        val root = parseRoot(text)
        val state = root.string("state")
        val days = root.array("days").map { date((it as JsonPrimitive).content) ?: throw FormatException("bad day") }
        val series = root.array("series").mapNotNull { element ->
            val s = element as? JsonArray ?: return@mapNotNull null
            if (s.size < 6) return@mapNotNull null
            val key = SeriesKey(state, s.text(0), s.text(1), s.text(2), s.text(3), s.text(4))
            val values = (s[5] as? JsonArray)?.map { (it as? JsonPrimitive)?.doubleOrNull } ?: return@mapNotNull null
            key to values
        }.toMap()
        return StateHistory(root.string("generated"), days, series)
    }

    fun parseWeekly(text: String): WeeklyHistory {
        val root = parseRoot(text, WEEKLY_VERSION)
        val state = root.string("state")
        val weeks = root.array("weeks").map { date((it as? JsonPrimitive)?.content) ?: throw FormatException("bad week") }
        val series = root.array("series").mapNotNull { element ->
            val s = element as? JsonArray ?: return@mapNotNull null
            if (s.size < 6) return@mapNotNull null
            val key = SeriesKey(state, s.text(0), s.text(1), s.text(2), s.text(3), s.text(4))
            val values = (s[5] as? JsonArray)?.map { (it as? JsonPrimitive)?.doubleOrNull } ?: return@mapNotNull null
            key to values
        }.toMap()
        return WeeklyHistory(root.string("generated"), weeks, series)
    }

    private fun parseRoot(text: String, supported: Int = SUPPORTED_VERSION): JsonObject {
        val root = try {
            Json.parseToJsonElement(text).jsonObject
        } catch (e: IllegalArgumentException) {
            throw FormatException("not a JSON object: ${e.message}")
        }
        val version = (root["v"] as? JsonPrimitive)?.intOrNull
        // A newer pipeline may change the row layout; refuse rather than misread prices.
        if (version != supported) throw FormatException("unsupported format version $version")
        return root
    }

    private fun date(text: String?): LocalDate? =
        text?.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun JsonObject.array(name: String): JsonArray =
        this[name] as? JsonArray ?: throw FormatException("missing $name")

    private fun JsonObject.stringOrNull(name: String): String? =
        (this[name] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content

    private fun JsonObject.string(name: String): String =
        stringOrNull(name) ?: throw FormatException("missing $name")

    private fun JsonArray.text(i: Int): String =
        (this[i] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content ?: ""

    private fun JsonArray.number(i: Int): Double? =
        (this[i] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.doubleOrNull
}
