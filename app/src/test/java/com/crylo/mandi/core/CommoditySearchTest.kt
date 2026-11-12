package com.crylo.mandi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Search over the per-commodity files must find exactly what it found over every state file:
 * the same rows in the same order, the same totals and the same counts per state.
 */
class CommoditySearchTest {
    private val day = LocalDate.of(2026, 11, 12)

    // State files as the pipeline writes them: rows sorted by district, market, commodity.
    // Two Pune markets in different districts tie on everything Search sorts by, so their
    // order comes from the files and must be the same from both sources.
    private val stateTexts = listOf(
        """{"v":1,"state":"Maharashtra","generated":"g1","rows":[
            ["Nashik","Lasalgaon","Onion","Red","FAQ","2026-11-12",1800,2400,2200,"2026-11-11",2100],
            ["Nashik","Lasalgaon","Tomato","Hybrid","FAQ","2026-11-12",900,1300,1100,null,null],
            ["Pune","Pune","Bitter gourd","Other","FAQ","2026-11-12",2500,3500,3000,null,null],
            ["Pune","Pune","Onion","Red","FAQ","2026-11-12",1700,2300,2200,null,null],
            ["Satara","Pune","Onion","Red","FAQ","2026-11-12",1700,2300,2200,null,null]
        ]}""",
        """{"v":1,"state":"Tamil Nadu","generated":"g1","rows":[
            ["Chennai","Koyambedu","Bottle gourd","Other","FAQ","2026-11-10",800,1200,1000,null,null],
            ["Chennai","Koyambedu","Onion","Bellary","FAQ","2026-11-12",2000,2600,2500,null,null],
            ["Chennai","Koyambedu","Onion Green","Other","FAQ","2026-11-11",3000,3400,3200,null,null],
            ["Madurai","Madurai","Mango","Other","FAQ","2026-11-12",4000,5000,4500,null,null],
            ["Madurai","Madurai","Onion","Bellary","FAQ","2026-11-08",2900,3100,3000,null,null]
        ]}""",
        """{"v":1,"state":"Uttar Pradesh","generated":"g1","rows":[
            ["Agra","Achnera","Wheat","Dara","FAQ","2026-11-12",2400,2500,2450,"2026-11-11",2400],
            ["Agra","Agra","Onion","Red","FAQ","2026-11-12",1800,2000,1900,null,null]
        ]}""",
    )
    private val states = stateTexts.map(MandiJson::parseState)

    /** The pipeline's regrouping (build_commodity_outputs), done again from the parsed state files. */
    private val commodityTexts: Map<String, String> = states
        .flatMap { state -> state.rows.map { state.name to it } }
        .groupBy { (_, row) -> Slug.of(row.key.commodity) }
        .mapValues { (_, rows) ->
            val json = rows.joinToString(",") { (state, r) ->
                val k = r.key
                fun n(d: Double?) = d?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "null"
                fun t(s: Any?) = s?.let { "\"$it\"" } ?: "null"
                "[${t(state)},${t(k.district)},${t(k.market)},${t(k.commodity)},${t(k.variety)},${t(k.grade)}," +
                    "${t(r.arrival)},${n(r.min)},${n(r.max)},${n(r.modal)},${t(r.previousDate)},${n(r.previousModal)}]"
            }
            """{"v":1,"generated":"g1","rows":[$json]}"""
        }

    private val list = MandiJson.parseCommodityList(
        """{"v":1,"generated":"g1","commodities":[""" +
            states.flatMap { s -> s.rows.map { it.key.commodity } }.distinct().sorted()
                .joinToString(",") { """["$it","${Slug.of(it)}"]""" } +
            "]}",
    )
    private val files = commodityTexts.mapValues { (_, text) -> MandiJson.parseCommodity(text) }

    private fun search(rows: Sequence<PriceRow>, query: String, state: String? = null, sort: SearchSort = SearchSort.HIGHEST, limit: Int = 300) =
        Search.run(rows, query, state, limit, sort, day)

    private val queries = listOf("onion", "on", "gourd", "go", "pyaz", "प्याज", "tomato", "wheat", "o", "xyz")

    @Test
    fun commodityFilesFindWhatStateFilesFind() {
        for (query in queries) {
            for (sort in SearchSort.entries) {
                for (state in listOf(null, "maharashtra", "tamil-nadu", "goa")) {
                    for (limit in listOf(1, 3, 300)) {
                        val fromStates = search(Search.rows(null, emptyMap(), states, query), query, state, sort, limit)
                        // Only the files the query needs, and no state file at all.
                        val needed = files.filterKeys { it in Search.filesFor(list, query) }
                        val fromFiles = search(Search.rows(list, needed, emptyList(), query), query, state, sort, limit)
                        assertEquals("$query/$sort/$state/$limit", fromStates, fromFiles)
                    }
                }
            }
        }
    }

    @Test
    fun aMixOfFilesAndStatesCountsEachRowOnce() {
        // Half the files have arrived and every state is loaded, as when a broad query is still loading.
        val some = files.filterKeys { it in setOf("onion", "bitter-gourd") }
        for (query in queries) {
            val fromStates = search(Search.rows(null, emptyMap(), states, query), query)
            assertEquals(query, fromStates, search(Search.rows(list, some, states, query), query))
            assertEquals(query, fromStates, search(Search.rows(list, files, states, query), query))
        }
    }

    @Test
    fun aMissingFileFallsBackToTheLoadedStates() {
        // Offline with only the home state saved and no onion files: Maharashtra's onions still show.
        val result = search(Search.rows(list, files - "onion" - "onion-green", states.take(1), "onion"), "onion")
        assertEquals(3, result.total)
        assertTrue(result.rows.all { it.key.state == "Maharashtra" })
        // Without a list (an older data branch), it is the states alone.
        assertEquals(result, search(Search.rows(null, files, states.take(1), "onion"), "onion"))
    }

    @Test
    fun filesForMatchesAsSearchDoes() {
        assertEquals(setOf("onion", "onion-green"), Search.filesFor(list, "onion"))
        // A romanised spelling names one crop, not every name it sits in.
        assertEquals(setOf("onion"), Search.filesFor(list, " Pyaz "))
        assertEquals(setOf("bitter-gourd", "bottle-gourd"), Search.filesFor(list, "gourd"))
        assertEquals(setOf("bitter-gourd", "bottle-gourd", "mango"), Search.filesFor(list, "go"))
        assertEquals(emptySet<String>(), Search.filesFor(list, "o"))
        assertEquals(emptySet<String>(), Search.filesFor(list, "xyz"))
    }

    @Test
    fun namesSharingAFileAreBothSearched() {
        val shared = MandiJson.parseCommodityList(
            """{"v":1,"generated":"g","commodities":[["Bhindi (Ladies Finger)","bhindi-ladies-finger"],["Bhindi(Ladies Finger)","bhindi-ladies-finger"]]}""",
        )
        assertEquals(setOf("bhindi-ladies-finger"), Search.filesFor(shared, "bhindi"))
        assertEquals("bhindi-ladies-finger", shared.slugOf("Bhindi(Ladies Finger)"))
    }
}
