package com.crylo.mandi.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.crylo.mandi.core.Area
import com.crylo.mandi.core.AreaCommodity
import com.crylo.mandi.core.AreaSummary
import com.crylo.mandi.core.MandiIndex
import com.crylo.mandi.core.PriceRow
import com.crylo.mandi.core.Search
import com.crylo.mandi.core.SearchResult
import com.crylo.mandi.core.SearchSort
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.core.StateData
import com.crylo.mandi.core.StateHistory
import com.crylo.mandi.data.Favourites
import com.crylo.mandi.data.HomeArea
import com.crylo.mandi.data.MandiRepository
import com.crylo.mandi.ui.widget.MandiWidget
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

sealed interface Screen {
    data object Home : Screen
    data object States : Screen
    data class Districts(val slug: String) : Screen
    data class Markets(val slug: String, val district: String) : Screen
    data class Market(val slug: String, val district: String, val market: String) : Screen
    data object Search : Screen
    data class Detail(val key: SeriesKey) : Screen
}

class MandiViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = MandiRepository(File(app.filesDir, "data"))
    private val favouriteStore = Favourites(app)
    private val homeAreaStore = HomeArea(app)

    val backStack = mutableStateListOf<Screen>(Screen.Home)

    var index by mutableStateOf<MandiIndex?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set

    /** True when what is on screen is the saved copy because the last download failed. */
    var offline by mutableStateOf(false)
        private set

    /** True when there is nothing to show at all: no network and nothing cached. */
    var failed by mutableStateOf(false)
        private set

    val states = mutableStateMapOf<String, StateData>()
    val histories = mutableStateMapOf<String, StateHistory>()
    val loadingStates = mutableStateListOf<String>()
    val favourites = mutableStateListOf<SeriesKey>().apply { addAll(favouriteStore.load()) }

    /** The state and district the user chose; `null` until they do. */
    var homeArea by mutableStateOf(homeAreaStore.load())
        private set

    /** True once the user skipped choosing a home area, so the home screen stops asking. */
    var homeAreaSkipped by mutableStateOf(homeAreaStore.skipped())
        private set

    var query by mutableStateOf("")
        private set
    var searchLoading by mutableStateOf(false)
        private set

    /** The state search is narrowed to, by slug; `null` is all India. */
    var searchState by mutableStateOf<String?>(null)
        private set

    /** Once the user picks a chip, stop choosing a state for them. */
    private var searchStatePicked = false

    /** Kept here rather than in the screen so it survives opening a result and coming back. */
    var searchSort by mutableStateOf(SearchSort.HIGHEST)
        private set

    var searchLimit by mutableIntStateOf(SEARCH_PAGE)
        private set

    init {
        viewModelScope.launch {
            // Show the saved copy straight away, then refresh over it.
            repository.cachedIndex()?.let { index = it }
            refresh()
        }
    }

    fun navigate(screen: Screen) {
        backStack.add(screen)
        when (screen) {
            is Screen.Districts -> ensureState(screen.slug)
            is Screen.Markets -> ensureState(screen.slug)
            is Screen.Market -> ensureState(screen.slug)
            is Screen.Detail -> {
                ensureState(screen.key.stateSlug)
                ensureHistory(screen.key.stateSlug)
            }
            Screen.Search -> {
                if (!searchStatePicked) searchState = homeState()
                if (query.isNotBlank()) loadAllStates()
            }
            else -> Unit
        }
    }

    fun back(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    fun refresh() {
        if (refreshing) return
        viewModelScope.launch {
            refreshing = true
            try {
                val loaded = repository.index()
                index = loaded.value
                offline = loaded.offline
                failed = false
                // States already opened, every state that holds a favourite, and the home
                // state, whose markets the home screen summarises.
                val slugs = (states.keys + histories.keys + favourites.map { it.stateSlug } + listOfNotNull(homeArea?.stateSlug))
                    .toSet()
                slugs.map { slug ->
                    async {
                        loadState(slug)
                        if (slug in histories || favourites.any { it.stateSlug == slug }) loadHistory(slug)
                    }
                }.awaitAll()
                MandiWidget.requestRefresh(getApplication())
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                offline = true
                failed = index == null
            } finally {
                refreshing = false
            }
        }
    }

    private fun generatedFor(slug: String): String? = index?.generated?.takeIf { index?.states?.any { it.slug == slug } == true }

    private suspend fun loadState(slug: String) {
        if (slug in loadingStates) return
        loadingStates.add(slug)
        try {
            val loaded = repository.state(slug, generatedFor(slug))
            states[slug] = loaded.value
            if (loaded.offline) offline = true
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            offline = true
        } finally {
            loadingStates.remove(slug)
        }
    }

    private suspend fun loadHistory(slug: String) {
        try {
            histories[slug] = repository.history(slug, generatedFor(slug)).value
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // A missing trend line is not worth an error on screen.
        }
    }

    private fun ensureState(slug: String) {
        if (states[slug]?.generated != generatedFor(slug) || slug !in states) {
            viewModelScope.launch { loadState(slug) }
        }
    }

    private fun ensureHistory(slug: String) {
        if (histories[slug]?.generated != generatedFor(slug) || slug !in histories) {
            viewModelScope.launch { loadHistory(slug) }
        }
    }

    fun isFavourite(key: SeriesKey) = key in favourites

    fun toggleFavourite(key: SeriesKey) {
        if (!favourites.remove(key)) {
            favourites.add(key)
            favourites.sortWith(compareBy({ it.commodity }, { it.market }))
            ensureHistory(key.stateSlug)
        }
        favouriteStore.save(favourites)
        MandiWidget.requestRefresh(getApplication())
    }

    /** Loads a state's file ahead of showing its districts, as the area picker does. */
    fun prepareState(slug: String) = ensureState(slug)

    fun chooseHomeArea(area: Area) {
        homeArea = area
        homeAreaSkipped = false
        homeAreaStore.save(area)
        ensureState(area.stateSlug)
    }

    fun skipHomeArea() {
        homeAreaSkipped = true
        homeAreaStore.skip()
    }

    /** The most widely reported commodities in the home area, or nothing until it is set and loaded. */
    fun homeAreaSummary(): List<AreaCommodity> {
        val area = homeArea ?: return emptyList()
        return AreaSummary.top(states[area.stateSlug]?.rows.orEmpty(), area.district)
    }

    /** Search for one commodity in the home state, as a tap on the home area summary does. */
    fun searchCommodity(commodity: String) {
        updateQuery(commodity)
        navigate(Screen.Search)
        // Narrowed even when the user once picked "All India": they tapped a local price,
        // so local rows are what they expect to see first. It is still one chip away.
        searchState = homeState()
    }

    fun rowFor(key: SeriesKey): PriceRow? = states[key.stateSlug]?.find(key)

    fun historyFor(key: SeriesKey): List<Double?> = histories[key.stateSlug]?.valuesFor(key).orEmpty()

    fun historyDays(key: SeriesKey) = histories[key.stateSlug]?.days.orEmpty()

    fun updateQuery(text: String) {
        if (text.trim() != query.trim()) searchLimit = SEARCH_PAGE
        query = text
        if (text.isNotBlank()) loadAllStates()
    }

    /** Commodity search is all-India, so it needs every state file (small, and cached). */
    private fun loadAllStates() {
        val all = index?.states?.map { it.slug } ?: return
        val missing = all.filter { states[it]?.generated != generatedFor(it) }
        if (missing.isEmpty() || searchLoading) return
        viewModelScope.launch {
            searchLoading = true
            try {
                missing.map { async { loadState(it) } }.awaitAll()
            } finally {
                searchLoading = false
            }
        }
    }

    fun searchResults(): SearchResult =
        Search.run(
            states.values.asSequence().flatMap { it.rows.asSequence() },
            query,
            searchState,
            searchLimit,
            searchSort,
            LocalDate.now(),
        )

    fun pickSearchState(slug: String?) {
        searchStatePicked = true
        searchState = slug
        searchLimit = SEARCH_PAGE
    }

    /** A new order is a new list, so it starts again from the first page. */
    fun pickSearchSort(sort: SearchSort) {
        searchSort = sort
        searchLimit = SEARCH_PAGE
    }

    fun showMoreResults() {
        searchLimit += SEARCH_PAGE
    }

    /**
     * Where the user is: the home state they chose, or else the state most of the
     * favourites are in. Most people follow their own area's markets, and without a
     * filter they would scroll past hundreds of Tamil Nadu rows to reach them.
     */
    fun homeState(): String? = homeArea?.stateSlug
        ?: favourites.groupingBy { it.stateSlug }.eachCount().maxByOrNull { it.value }?.key

    /** Display name for a state slug, for a chosen state that has no matches. */
    fun stateName(slug: String): String =
        index?.states?.firstOrNull { it.slug == slug }?.name ?: states[slug]?.name ?: slug

    private companion object {
        const val SEARCH_PAGE = 300
    }
}
