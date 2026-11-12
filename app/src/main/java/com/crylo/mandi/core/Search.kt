package com.crylo.mandi.core

import java.time.LocalDate

/** How many matches one state has for the current query. */
data class StateMatches(val slug: String, val name: String, val count: Int)

data class SearchResult(
    /** The rows to show, sorted, cut to the limit asked for. */
    val rows: List<PriceRow>,
    /** Matches in the chosen scope (one state, or all India) before the limit. */
    val total: Int,
    /** Matches across all India, whichever state is chosen. */
    val allIndia: Int,
    /** Matches per state across all India, most first. */
    val perState: List<StateMatches>,
) {
    companion object {
        val EMPTY = SearchResult(emptyList(), 0, 0, emptyList())
    }
}

/** How search results are ordered within each commodity. */
enum class SearchSort {
    /** Best price first: what a farmer selling a crop wants, so it is the default. */
    HIGHEST,

    /** Cheapest first, for a trader buying. */
    LOWEST,

    /** Most recent report first, then by place: for seeing which markets have reported today. */
    LATEST,
}

/**
 * Commodity search over every loaded state.
 *
 * The state filter is applied before the limit, and the result always says how many
 * rows matched. Cutting first would silently drop whole states: Tamil Nadu alone
 * reports more than half of the rows for common vegetables, so a limit over the
 * all-India list left whole states out without saying so.
 *
 * Rows are grouped by commodity, alphabetically, whatever the [SearchSort]: a query
 * like "gourd" matches bitter, bottle and sponge gourd, and comparing the price of one
 * with another means nothing. Within a commodity:
 * - [SearchSort.HIGHEST] and [SearchSort.LOWEST] put prices reported today or
 *   yesterday first, by modal price, and older ones after them, also by price (see
 *   [STALE_DAYS] for why). Equal prices go most recent first.
 * - [SearchSort.LATEST] goes by arrival date, newest first.
 * Remaining ties go by state, market, variety and grade, so the order is the same
 * every time and the limit always cuts the same rows.
 */
object Search {
    const val MIN_QUERY = 2

    /**
     * From this many days old a price sorts after every fresher one, however high or
     * low it is. This is the age at which the app already shows the date in red.
     *
     * Prices are carried forward for up to 7 days, so a market that stopped reporting
     * keeps its last price. Sorted by price alone, those old prices rise to the top
     * whenever the market has since fallen (or, for the lowest first, risen), which is
     * exactly when they are most wrong, and the first row is the one a seller acts on.
     * A fixed cut-off is easier to read than weighting price against age: the list is
     * plainly "fresh prices by price, then old prices by price", and an old price is
     * still in the list, with its date, for anyone who scrolls to it. Yesterday counts
     * as fresh because many markets report the day's prices late.
     */
    const val STALE_DAYS = 2L

    private val TIES = compareBy<PriceRow>({ it.key.state }, { it.key.market }, { it.key.variety }, { it.key.grade })

    private fun order(sort: SearchSort, today: LocalDate): Comparator<PriceRow> {
        val byCommodity = compareBy<PriceRow> { it.key.commodity }
        val stale = { row: PriceRow -> Freshness.daysOld(row.arrival, today) >= STALE_DAYS }
        val within = when (sort) {
            SearchSort.HIGHEST -> byCommodity.thenBy(stale).thenByDescending { it.modal }
            SearchSort.LOWEST -> byCommodity.thenBy(stale).thenBy { it.modal }
            SearchSort.LATEST -> byCommodity
        }
        return within.thenByDescending { it.arrival }.then(TIES)
    }

    /**
     * The commodity files a search for [query] needs: those of every commodity it matches, by
     * the same rule [run] filters rows with, so no matching row can be in a file left out.
     * Empty below [MIN_QUERY], where [run] finds nothing anyway.
     */
    fun filesFor(list: CommodityList, query: String): Set<String> {
        val q = query.trim()
        if (q.length < MIN_QUERY) return emptySet()
        return list.commodities.filter { CommodityNames.matches(it.name, q) }.mapTo(LinkedHashSet()) { it.slug }
    }

    /**
     * The rows to search: each matching commodity's own file where it is loaded, and the
     * loaded state files' rows for the rest.
     *
     * Search only needs the commodities that match, and their files together are a few
     * per cent of every state's (see docs/data-format.md). Until a file arrives, or when it
     * can't be had (an older data branch has none, or the phone is offline with nothing
     * saved), the same rows come from whichever state files are loaded, as they did before
     * these files existed. A commodity's rows come from one source only, so none is counted
     * twice, and both sources hold the same rows, so the result is the same either way.
     *
     * [files] are by slug; [list] null means there are no commodity files to use.
     */
    fun rows(
        list: CommodityList?,
        files: Map<String, CommodityData>,
        states: Collection<StateData>,
        query: String,
    ): Sequence<PriceRow> {
        val fromFiles = list?.let { filesFor(it, query) }.orEmpty().filter { it in files }.toSet()
        val fromStates = states.asSequence().flatMap { it.rows.asSequence() }
        if (fromFiles.isEmpty()) return fromStates
        val covered = HashMap<String, Boolean>()
        return fromFiles.asSequence().flatMap { files.getValue(it).rows.asSequence() } +
            fromStates.filter { row -> !covered.getOrPut(row.key.commodity) { list?.slugOf(row.key.commodity) in fromFiles } }
    }

    fun run(
        rows: Sequence<PriceRow>,
        query: String,
        stateSlug: String?,
        limit: Int,
        sort: SearchSort,
        today: LocalDate,
    ): SearchResult {
        val q = query.trim()
        if (q.length < MIN_QUERY) return SearchResult.EMPTY
        // A few hundred commodity names across tens of thousands of rows: match each once.
        val matched = HashMap<String, Boolean>()
        val matches = rows
            .filter { matched.getOrPut(it.key.commodity) { CommodityNames.matches(it.key.commodity, q) } }
            .toList()
        val bySlug = matches.groupBy { it.key.stateSlug }
        val perState = bySlug
            .map { (slug, list) -> StateMatches(slug, list.first().key.state, list.size) }
            .sortedWith(compareByDescending<StateMatches> { it.count }.thenBy { it.name })
        val scoped = if (stateSlug == null) matches else bySlug[stateSlug].orEmpty()
        return SearchResult(
            rows = scoped.sortedWith(order(sort, today)).take(limit),
            total = scoped.size,
            allIndia = matches.size,
            perState = perState,
        )
    }
}
