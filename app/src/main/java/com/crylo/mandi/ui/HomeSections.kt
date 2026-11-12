package com.crylo.mandi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crylo.mandi.R
import com.crylo.mandi.core.Area
import com.crylo.mandi.core.AreaCommodity
import com.crylo.mandi.core.Money

/**
 * The home screen's area section: a picker while no home area is set, a link to it once
 * the user skipped, and "Today in <district>" once one is chosen.
 *
 * The picker sits in the list rather than in a dialog, so the first screen a new user
 * sees is still the app (favourites, the browse button, the source note), and they can
 * ignore it entirely.
 */
fun LazyListScope.homeAreaItems(vm: MandiViewModel, picking: Boolean, onPicking: (Boolean) -> Unit) {
    val area = vm.homeArea
    when {
        picking -> item(key = "area/picker") {
            AreaPicker(
                vm,
                // First time round there is nothing to go back to, so the way out is Skip.
                dismissLabel = stringResource(if (area == null) R.string.home_area_skip else R.string.home_area_cancel),
                onDismiss = {
                    if (area == null) vm.skipHomeArea()
                    onPicking(false)
                },
                onChosen = {
                    vm.chooseHomeArea(it)
                    onPicking(false)
                },
            )
        }
        area == null -> item(key = "area/ask") {
            TextButton(onClick = { onPicking(true) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.home_area_ask))
            }
        }
        else -> todayItems(vm, area, onChange = { onPicking(true) })
    }
}

private fun LazyListScope.todayItems(vm: MandiViewModel, area: Area, onChange: () -> Unit) {
    val stateName = vm.stateName(area.stateSlug)
    item(key = "area/title") {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.today_in, area.district?.let { districtLabel(it, stateName) } ?: stateLabel(stateName)),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onChange) { Text(stringResource(R.string.home_area_change)) }
        }
    }
    val summary = vm.homeAreaSummary()
    if (summary.isEmpty()) {
        item(key = "area/empty") {
            val loading = vm.states[area.stateSlug] == null && (area.stateSlug in vm.loadingStates || vm.refreshing)
            Text(
                stringResource(if (loading) R.string.loading else R.string.today_empty),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    item(key = "area/hint") {
        Text(
            stringResource(R.string.today_hint, stateLabel(stateName)),
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    items(summary, key = { "area/" + it.commodity }) { commodity ->
        AreaCommodityRow(commodity, area.stateSlug) { vm.searchCommodity(commodity.commodity) }
    }
}

@Composable
private fun AreaCommodityRow(item: AreaCommodity, stateSlug: String, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            PriceBeside(
                details = {
                    Text(commodityLabel(item.commodity, stateSlug), fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    SupportingText {
                        Text(pluralStringResource(R.plurals.market_count, item.markets, item.markets.toString()))
                        ArrivalText(item.latest)
                    }
                },
                price = { AreaPrice(item, it) },
            )
        },
    )
}

@Composable
private fun AreaPrice(item: AreaCommodity, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment) {
        Text(
            priceRange(item, perKg = false),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            priceRange(item, perKg = true),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "₹1,800 – ₹2,400/qtl", or a single price when every market agrees. */
@Composable
private fun priceRange(item: AreaCommodity, perKg: Boolean): String {
    val format: (Double) -> String = if (perKg) Money::kg else Money::quintal
    val low = format(item.lowModal)
    val high = format(item.highModal)
    return when {
        low == high -> stringResource(if (perKg) R.string.per_kg else R.string.per_quintal, low)
        perKg -> stringResource(R.string.price_range_kg, low, high)
        else -> stringResource(R.string.price_range_quintal, low, high)
    }
}

/** State, then district, as chips: a district list is long, and chips fit several a line. */
@Composable
private fun AreaPicker(
    vm: MandiViewModel,
    dismissLabel: String,
    onDismiss: () -> Unit,
    onChosen: (Area) -> Unit,
) {
    var slug by rememberSaveable { mutableStateOf<String?>(null) }
    // Back from the district step goes to the state step, not out of the app.
    BackHandler(enabled = slug != null) { slug = null }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val chosen = slug
            if (chosen == null) {
                Text(stringResource(R.string.home_area_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.home_area_body), style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    statesByName(vm.index?.states.orEmpty()).forEach { (name, state) ->
                        SuggestionChip(
                            onClick = {
                                slug = state.slug
                                vm.prepareState(state.slug)
                            },
                            label = { Text(name) },
                        )
                    }
                }
            } else {
                Text(
                    stringResource(R.string.home_area_district, stateLabel(vm.stateName(chosen))),
                    style = MaterialTheme.typography.titleMedium,
                )
                val data = vm.states[chosen]
                val districts = districtsByName(data?.districts.orEmpty(), data?.name ?: chosen)
                when {
                    data != null -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SuggestionChip(
                            onClick = { onChosen(Area(chosen, null)) },
                            label = { Text(stringResource(R.string.home_area_whole_state), fontWeight = FontWeight.SemiBold) },
                        )
                        districts.forEach { (name, district) ->
                            SuggestionChip(onClick = { onChosen(Area(chosen, district)) }, label = { Text(name) })
                        }
                    }
                    chosen in vm.loadingStates -> Text(stringResource(R.string.loading))
                    else -> Text(stringResource(R.string.load_failed))
                }
            }
            Row(Modifier.fillMaxWidth()) {
                if (chosen != null) {
                    TextButton(onClick = { slug = null }) { Text(stringResource(R.string.home_area_change_state)) }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(dismissLabel) }
            }
        }
    }
}
