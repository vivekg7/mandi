package com.crylo.mandi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.crylo.mandi.R
import com.crylo.mandi.core.Categories
import com.crylo.mandi.core.Category
import com.crylo.mandi.core.CommodityNames
import com.crylo.mandi.core.PriceRow
import kotlinx.coroutines.launch

/**
 * Below this many rows a market's list fits on a screen or two, and a filter box would
 * only push the prices down.
 */
private const val FILTER_FROM = 12

/**
 * One market's commodities under group headers, with a filter box once the list is long.
 * A big market reports 100+ rows, and scrolling an alphabetical list for one crop is slow.
 */
@Composable
fun MarketList(
    rows: List<PriceRow>,
    loading: Boolean,
    onOpen: (PriceRow) -> Unit,
    modifier: Modifier = Modifier,
    footer: @Composable () -> Unit,
) {
    // Saved with the screen, so coming back from a price keeps the filter and the place.
    var filter by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val groups = remember(rows, filter) {
        val q = filter.trim()
        Categories.group(if (q.isEmpty()) rows else rows.filter { CommodityNames.matches(it.key.commodity, q) })
    }
    Column(modifier) {
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (rows.size >= FILTER_FROM || filter.isNotEmpty()) {
            OutlinedTextField(
                value = filter,
                onValueChange = {
                    filter = it
                    // Matches may all sit above the current place; start from the first.
                    scope.launch { listState.scrollToItem(0) }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = { Text(stringResource(R.string.market_filter_hint)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                trailingIcon = {
                    if (filter.isNotEmpty()) {
                        IconButton(onClick = { filter = "" }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(4.dp))
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            if (groups.isEmpty() && filter.isNotBlank()) {
                item(key = "none") {
                    Text(
                        stringResource(R.string.market_filter_none, filter.trim()),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            groups.forEach { (category, list) ->
                stickyHeader(key = "group/${category.name}", contentType = "header") {
                    CategoryHeader(category, list.size)
                }
                items(list, key = { it.key.encode() }, contentType = { "row" }) { row ->
                    PriceRowItem(row, showPlace = false) { onOpen(row) }
                    HorizontalDivider()
                }
            }
            item(key = "footer") { footer() }
        }
    }
}

@Composable
private fun CategoryHeader(category: Category, count: Int) {
    Text(
        stringResource(R.string.category_header, stringResource(categoryName(category)), count.toString()),
        modifier = Modifier
            .fillMaxWidth()
            // Opaque, so rows scrolling under a stuck header do not show through it.
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

private fun categoryName(category: Category): Int = when (category) {
    Category.VEGETABLES -> R.string.category_vegetables
    Category.FRUITS -> R.string.category_fruits
    Category.CEREALS -> R.string.category_cereals
    Category.PULSES -> R.string.category_pulses
    Category.OILSEEDS -> R.string.category_oilseeds
    Category.SPICES -> R.string.category_spices
    Category.FLOWERS -> R.string.category_flowers
    Category.OTHER -> R.string.category_other
}
