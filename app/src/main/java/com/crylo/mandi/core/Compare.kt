package com.crylo.mandi.core

/** Another market's price, with how much more (or less) it is than this market's modal. */
data class Offer(val row: PriceRow, val difference: Double)

data class Comparison(
    /** Other markets in the same district, best price first. */
    val district: List<Offer>,
    /** Markets in the rest of the state (other districts), best price first. */
    val state: List<Offer>,
    /** True when too few markets reported the same variety and grade, so any variety is listed. */
    val anyVariety: Boolean,
)

/**
 * "Where should I sell?": the same commodity at the other markets of the state, highest
 * modal price first, for a farmer weighing which mandi to take a load to.
 *
 * Rows match on commodity, variety and grade, like favourites (see the README's design
 * notes): one market often reports varieties of a crop at very different prices, and
 * "Red" onion against "White" elsewhere is not a choice the farmer actually has.
 *
 * Agmarknet's variety labels are not consistent from market to market, though ("Other",
 * "Local", "Desi" for the same produce), so a strict match can leave nothing to compare
 * with. When fewer than [MIN_SAME_VARIETY] other markets in the state reported the same
 * variety and grade, every variety is listed instead and [Comparison.anyVariety] says so,
 * so the screen can label it and show each row's variety. The decision is made once for
 * the whole state, so the district and state lists never mix the two rules.
 */
object Compare {
    const val MIN_SAME_VARIETY = 3

    /** How many rows each list shows before "Show all". */
    const val SHOWN = 5

    private val ORDER = compareByDescending<Offer> { it.row.modal }
        // Between equal prices, the more recent report is the one to trust.
        .thenByDescending { it.row.arrival }
        .thenBy { it.row.key.market }
        .thenBy { it.row.key.variety }
        .thenBy { it.row.key.grade }

    fun of(here: PriceRow, stateRows: List<PriceRow>): Comparison {
        val key = here.key
        // Other varieties at this same market are not somewhere else to sell.
        val elsewhere = stateRows.filter {
            it.key.commodity == key.commodity && !(it.key.district == key.district && it.key.market == key.market)
        }
        val same = elsewhere.filter { it.key.variety == key.variety && it.key.grade == key.grade }
        val anyVariety = same.size < MIN_SAME_VARIETY && elsewhere.size > same.size
        val offers = (if (anyVariety) elsewhere else same).map { Offer(it, it.modal - here.modal) }
        val (district, state) = offers.partition { it.row.key.district == key.district }
        return Comparison(district.sortedWith(ORDER), state.sortedWith(ORDER), anyVariety)
    }
}
