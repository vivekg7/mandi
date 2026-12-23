package com.crylo.mandi.ui

import android.app.Application
import android.os.SystemClock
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
import com.crylo.mandi.core.CommodityData
import com.crylo.mandi.core.CommodityList
import com.crylo.mandi.core.LoadUnit
import com.crylo.mandi.core.MandiIndex
import com.crylo.mandi.core.PriceRow
import com.crylo.mandi.core.Search
import com.crylo.mandi.core.SearchResult
import com.crylo.mandi.core.SearchSort
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.core.StateData
import com.crylo.mandi.core.StateHistory
import com.crylo.mandi.core.Weekly
import com.crylo.mandi.core.WeeklyHistory
import com.crylo.mandi.data.AlertStore
import com.crylo.mandi.data.Favourites
import com.crylo.mandi.data.HomeArea
import com.crylo.mandi.data.MandiRepository
import com.crylo.mandi.ui.widget.MandiWidget
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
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
    data object Alerts : Screen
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

    /** The day "Reported today" is counted from; moved on by [onStart], as the app can stay in memory overnight. */
    var today: LocalDate by mutableStateOf(LocalDate.now())
        private set

    /** When the last refresh began, on the clock that keeps counting while the phone sleeps. */
    private var refreshedAt = SystemClock.elapsedRealtime()

    /** The load typed on a detail screen. Kept here so it is still filled in at the next market opened. */
    var loadQuantity by mutableStateOf("")
    var loadUnit by mutableStateOf(LoadUnit.QUINTAL)

    val states = mutableStateMapOf<String, StateData>()
    val histories = mutableStateMapOf<String, StateHistory>()

    /** Weekly prices by file path ([Weekly.path]): loaded only for the detail screen. */
    val weeklies = mutableStateMapOf<String, WeeklyHistory>()

    /**
     * Weekly files that failed to load, with the `generated` stamp they failed under, so a
     * missing file costs one request per pipeline run rather than one per detail screen.
     */
    private val weeklyFailed = mutableMapOf<String, String?>()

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

    /** True while search is waiting to download, or downloading, what the query needs. */
    val searchLoading: Boolean get() = searchWaiting || searchDownloads > 0
    private var searchWaiting by mutableStateOf(false)
    private var searchDownloads by mutableIntStateOf(0)
    private var searchWait: Job? = null

    /**
     * The list of per-commodity files, which search fetches when it opens. Null until then,
     * and when the data branch has none (it predates them) or the phone is offline with none
     * saved: search then reads every state file, as it did before these files existed.
     */
    private var commodityList by mutableStateOf<CommodityList?>(null)

    /** The index stamp [commodityList] was last asked for at, whatever came of it; see [loadCommodityList]. */
    private var commodityListAskedFor: String? = null
    private var commodityListAsked = false
    private var commodityListLoad: Deferred<CommodityList?>? = null

    /** Commodity files search has loaded, by slug. */
    private val commodityFiles = mutableStateMapOf<String, CommodityData>()
    private val loadingCommodities = mutableSetOf<String>()

    /** Changes whenever search has new commodity data, so the screen knows to search again. */
    var searchData by mutableIntStateOf(0)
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
            // Show the saved copy straight away, then refresh over it. The prices go in as well as
            // the index: the refresh asks the network for the index before it reads any state, and
            // on a connection that is up but passes nothing that wait can last over a minute.
            // They go in first, so the home screen never shows an index with no prices under it.
            homeSlugs().forEach { showSaved(it) }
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
                ensureWeekly(screen.key)
            }
            Screen.Alerts -> AlertStore(getApplication()).all().keys.map { it.stateSlug }.distinct().forEach(::ensureState)
            Screen.Search -> {
                if (!searchStatePicked) searchState = homeState()
                // Now, even with no query: the commodity list is what tells the first keystrokes
                // which files to fetch.
                loadSearchData(wait = false)
            }
            else -> Unit
        }
    }

    fun back(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    /**
     * The app came to the front. Android keeps it in memory for days, so without this, opening
     * it in the morning showed last night's prices, still marked "Reported today", until the
     * user thought to refresh. Not more than every [REFRESH_AFTER_MS], unless the last try
     * failed: this also runs on every rotation and on coming back from the share sheet.
     */
    fun onStart() {
        today = LocalDate.now()
        if (offline || failed || SystemClock.elapsedRealtime() - refreshedAt >= REFRESH_AFTER_MS) refresh()
    }

    fun refresh() {
        if (refreshing) return
        refreshedAt = SystemClock.elapsedRealtime()
        viewModelScope.launch {
            refreshing = true
            try {
                val loaded = repository.index()
                index = loaded.value
                offline = loaded.offline
                failed = false
                // Online again, or a new run: a list that couldn't be had is worth asking for again.
                if (!loaded.offline && commodityList == null) commodityListAsked = false
                // States already opened, every state that holds a favourite, and the home
                // state, whose markets the home screen summarises.
                val slugs = states.keys + histories.keys + homeSlugs()
                slugs.map { slug ->
                    async {
                        loadState(slug)
                        if (slug in histories || favourites.any { it.stateSlug == slug }) loadHistory(slug)
                    }
                }.awaitAll()
                // Weekly files only for the price on screen: they are fetched lazily, and a
                // refresh shouldn't download one for every price opened since the app started.
                (backStack.lastOrNull() as? Screen.Detail)?.let { ensureWeekly(it.key) }
                // Search reads its own files, which the loop above doesn't cover.
                if (backStack.lastOrNull() == Screen.Search) loadSearchData(wait = false)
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

    /** The states the home screen shows prices from: those with a favourite, and the home area's. */
    private fun homeSlugs(): Set<String> = (favourites.map { it.stateSlug } + listOfNotNull(homeArea?.stateSlug)).toSet()

    /** Puts a state's saved prices on screen, however old, unless something is there already. */
    private suspend fun showSaved(slug: String) {
        if (slug !in states) {
            // Looked at again after reading: a download may have finished meanwhile.
            repository.cachedState(slug)?.let { if (slug !in states) states[slug] = it }
        }
        if (slug !in histories && favourites.any { it.stateSlug == slug }) {
            repository.cachedHistory(slug)?.let { if (slug !in histories) histories[slug] = it }
        }
    }

    private suspend fun loadState(slug: String) {
        if (slug in loadingStates) return
        loadingStates.add(slug)
        try {
            showSaved(slug)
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

    private suspend fun loadWeekly(key: SeriesKey) {
        val path = Weekly.path(key)
        val generated = generatedFor(key.stateSlug)
        try {
            weeklies[path] = repository.weekly(key, generated).value
            weeklyFailed.remove(path)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Not an error worth showing: the file is new, so it is missing from data published
            // before it was added, and its format may be newer than this app. Without it the
            // detail screen shows the 30-day chart alone.
            weeklyFailed[path] = generated
        }
    }

    private fun ensureWeekly(key: SeriesKey) {
        val path = Weekly.path(key)
        val generated = generatedFor(key.stateSlug)
        if (path in weeklyFailed && weeklyFailed[path] == generated) return
        if (weeklies[path]?.generated != generated || path !in weeklies) {
            viewModelScope.launch { loadWeekly(key) }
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

    /**
     * The state file's row. Until that file arrives, as when a search result is opened before
     * its state has been loaded, the same row from the commodity file search read it from.
     */
    fun rowFor(key: SeriesKey): PriceRow? {
        states[key.stateSlug]?.let { return it.find(key) }
        return commodityFiles.values.firstNotNullOfOrNull { it.find(key) }
    }

    /** Every commodity name search knows of, for matching what the voice recogniser heard. */
    fun knownCommodities(): Set<String> =
        states.values.flatMapTo(HashSet()) { state -> state.rows.map { it.key.commodity } }
            .apply { commodityList?.commodities?.mapTo(this) { it.name } }

    fun historyFor(key: SeriesKey): List<Double?> = histories[key.stateSlug]?.valuesFor(key).orEmpty()

    fun historyDays(key: SeriesKey) = histories[key.stateSlug]?.days.orEmpty()

    /** The weekly prices of [key]'s district, or `null` until (or unless) they load. */
    fun weeklyFor(key: SeriesKey): WeeklyHistory? = weeklies[Weekly.path(key)]

    fun updateQuery(text: String) {
        if (text.trim() != query.trim()) searchLimit = SEARCH_PAGE
        query = text
        loadSearchData(wait = true)
    }

    /**
     * Downloads what the query needs: the files of the commodities it matches, or, without
     * those files, every state's file.
     *
     * While the user is typing, the download waits for a pause ([SEARCH_WAIT_MS]). Each
     * prefix of a word matches different commodities ("on" matches 17, from coconut to
     * water melon, where "onion" matches two), and on 2G fetching every prefix's files would
     * cost more than the one search asked for. A two-letter query someone stops at still
     * loads, so [Search.MIN_QUERY] means what it did. Only the wait is cancelled by the next
     * keystroke; a download that has started is finished and saved.
     */
    private fun loadSearchData(wait: Boolean) {
        searchWait?.cancel()
        searchWaiting = false
        if (!searchNeedsDownload()) return
        // The first letter downloads at once when there are no commodity files, as before.
        val waitFirst = wait && query.trim().length >= Search.MIN_QUERY
        searchWaiting = waitFirst
        searchWait = viewModelScope.launch {
            if (waitFirst) delay(SEARCH_WAIT_MS)
            searchWaiting = false
            val q = query
            viewModelScope.launch {
                searchDownloads++
                try {
                    fetchSearchData(q)
                } finally {
                    searchDownloads--
                }
            }
        }
    }

    /** False when everything the query needs is loaded and current, so typing on costs nothing. */
    private fun searchNeedsDownload(): Boolean {
        if (!commodityListAsked || commodityListAskedFor != index?.generated) return true
        val list = commodityList
            ?: return query.isNotBlank() && index?.states?.any { states[it.slug]?.generated != generatedFor(it.slug) } == true
        return Search.filesFor(list, query).any { commodityFiles[it]?.generated != list.generated }
    }

    private suspend fun fetchSearchData(query: String) {
        val list = loadCommodityList()
        if (list == null) {
            if (query.isNotBlank()) loadAllStates()
            return
        }
        val loaded = coroutineScope {
            Search.filesFor(list, query).map { async { loadCommodity(it, list.generated) } }.awaitAll()
        }
        // A file that couldn't be had (offline with no saved copy): the same rows are in the
        // state files, which Search.rows falls back to.
        if (false in loaded) loadAllStates()
    }

    /**
     * The commodity list for the current index, asked for once per index stamp. A data branch
     * from before these files answers 404; asking again on every keystroke would only repeat
     * that, so search reads state files until a new run or a refresh that goes through.
     */
    private suspend fun loadCommodityList(): CommodityList? {
        val stamp = index?.generated
        if (commodityListAsked && commodityListAskedFor == stamp) return commodityList
        // Opening search and the first keystrokes can both ask before the first answer is back.
        commodityListLoad?.takeIf { it.isActive }?.let { return it.await() }
        val load = viewModelScope.async {
            try {
                val loaded = repository.commodityList(stamp)
                if (loaded.offline) offline = true
                commodityList = loaded.value
                searchData++
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                // Keeps a list already loaded for an earlier stamp: its files are still good to read.
            }
            commodityListAsked = true
            commodityListAskedFor = stamp
            commodityList
        }
        commodityListLoad = load
        return load.await()
    }

    /** True when the file is loaded (or being loaded by another search); false when it can't be had. */
    private suspend fun loadCommodity(slug: String, generated: String): Boolean {
        if (commodityFiles[slug]?.generated == generated || !loadingCommodities.add(slug)) return true
        return try {
            val loaded = repository.commodity(slug, generated)
            commodityFiles[slug] = loaded.value
            searchData++
            if (loaded.offline) offline = true
            true
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            false
        } finally {
            loadingCommodities.remove(slug)
        }
    }

    /** Without commodity files, search needs every state's file (cached until the next run). */
    private suspend fun loadAllStates() {
        val all = index?.states?.map { it.slug } ?: return
        val missing = all.filter { states[it]?.generated != generatedFor(it) }
        coroutineScope { missing.map { async { loadState(it) } }.awaitAll() }
    }

    fun searchResults(): SearchResult =
        Search.run(
            Search.rows(commodityList, commodityFiles, states.values, query),
            query,
            searchState,
            searchLimit,
            searchSort,
            today,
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

        /** A pause in typing, long enough to skip the letters of a word typed in one go. */
        const val SEARCH_WAIT_MS = 400L

        /** Prices change every three hours; this keeps quick app switches from downloading anything. */
        const val REFRESH_AFTER_MS = 15 * 60 * 1000L
    }
}
