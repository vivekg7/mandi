package com.crylo.mandi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crylo.mandi.R
import com.crylo.mandi.core.Compare
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.Offer
import com.crylo.mandi.core.PriceChange
import com.crylo.mandi.core.PriceRow
import kotlin.math.roundToLong

/**
 * "Where to sell": the same crop at the other markets of the district and of the rest
 * of the state, best price first. It uses the state file the detail screen has already
 * loaded, so it costs no download.
 */
@Composable
fun CompareCard(vm: MandiViewModel, here: PriceRow) {
    val key = here.key
    val data = vm.states[key.stateSlug] ?: return
    val comparison = remember(data, here) { Compare.of(here, data.rows) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.compare_title), style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(R.string.compare_subtitle, key.market),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (comparison.anyVariety) {
                    val variety = listOf(key.variety, key.grade).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(
                        stringResource(R.string.compare_any_variety, variety.ifEmpty { key.commodity }),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            OfferList(
                vm,
                title = stringResource(R.string.compare_district, key.district),
                empty = stringResource(R.string.compare_none_district),
                offers = comparison.district,
                showDistrict = false,
                showVariety = comparison.anyVariety,
            )
            OfferList(
                vm,
                title = stringResource(R.string.compare_state, key.state),
                empty = stringResource(R.string.compare_none_state),
                offers = comparison.state,
                showDistrict = true,
                showVariety = comparison.anyVariety,
            )
        }
    }
}

@Composable
private fun OfferList(
    vm: MandiViewModel,
    title: String,
    empty: String,
    offers: List<Offer>,
    showDistrict: Boolean,
    showVariety: Boolean,
) {
    // Saved with the detail screen's entry, so coming back from a tapped market keeps it open.
    var expanded by rememberSaveable { mutableStateOf(false) }
    Text(
        title,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
    )
    if (offers.isEmpty()) {
        Text(
            empty,
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val shown = if (expanded) offers else offers.take(Compare.SHOWN)
    shown.forEachIndexed { i, offer ->
        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        OfferRow(offer, showDistrict, showVariety) { vm.navigate(Screen.Detail(offer.row.key)) }
    }
    if (offers.size > Compare.SHOWN) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                if (expanded) stringResource(R.string.compare_show_fewer)
                else stringResource(R.string.compare_show_all, offers.size.toString()),
            )
        }
    }
}

@Composable
private fun OfferRow(offer: Offer, showDistrict: Boolean, showVariety: Boolean, onClick: () -> Unit) {
    val key = offer.row.key
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (showDistrict) stringResource(R.string.market_line, key.market, key.district) else key.market,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (showVariety) {
                val variety = listOf(key.variety, key.grade).filter { it.isNotBlank() }.joinToString(" · ")
                if (variety.isNotEmpty()) {
                    Text(
                        variety,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ArrivalText(offer.row.arrival)
        }
        HSpace(12)
        Column(horizontalAlignment = Alignment.End) {
            Text(
                stringResource(R.string.per_quintal, Money.quintal(offer.row.modal)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            // The sign carries the meaning; colour only backs it up. Coloured by the rounded
            // figure, so a difference shown as "₹0" is not green.
            val change = PriceChange(offer.difference.roundToLong().toDouble(), 0.0)
            Text(
                Money.signedQuintal(offer.difference),
                style = MaterialTheme.typography.labelMedium,
                color = changeColor(change),
            )
        }
    }
}
