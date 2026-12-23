package com.crylo.mandi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crylo.mandi.PriceCheckWorker
import com.crylo.mandi.R
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.PriceAlert
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.data.AlertStore

/**
 * Every price alert in one place. An alert can be set on a price that isn't starred, and
 * without this list the only way back to it was to remember which market it was.
 */
@Composable
fun AlertsScreen(vm: MandiViewModel) {
    val context = LocalContext.current
    val store = remember(context) { AlertStore(context) }
    var alerts by remember { mutableStateOf(store.sorted()) }
    Scaffold(topBar = { MandiTopBar(stringResource(R.string.alert_channel), onBack = { vm.back() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (alerts.any { it.first.stateSlug in vm.loadingStates }) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.fillMaxSize()) {
                if (alerts.isEmpty()) {
                    item { Text(stringResource(R.string.alerts_empty), Modifier.padding(16.dp)) }
                }
                items(alerts, key = { it.first.encode() }) { (key, alert) ->
                    AlertRow(vm, key, alert) {
                        store.remove(key)
                        PriceCheckWorker.sync(context)
                        alerts = store.sorted()
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

private fun AlertStore.sorted(): List<Pair<SeriesKey, PriceAlert>> = all()
    .map { (key, stored) -> key to stored.alert }
    .sortedWith(compareBy({ it.first.commodity }, { it.first.market }, { it.first.encode() }))

@Composable
private fun AlertRow(vm: MandiViewModel, key: SeriesKey, alert: PriceAlert, onRemove: () -> Unit) {
    val row = vm.rowFor(key)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable { vm.navigate(Screen.Detail(key)) }
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
    ) {
        PriceBeside(
            details = {
                Text(
                    commodityLabel(key.commodity, key.stateSlug),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
                SupportingText {
                    val variety = listOf(key.variety, key.grade).filter { it.isNotBlank() }.joinToString(" · ")
                    if (variety.isNotEmpty()) Text(variety)
                    Text(placeLine(key))
                    row?.let { ArrivalText(it.arrival) }
                }
            },
            price = {
                if (row != null) {
                    Text(
                        stringResource(R.string.per_quintal, Money.quintal(row.modal)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
        )
        if (row == null && key.stateSlug !in vm.loadingStates) {
            Text(
                stringResource(R.string.no_recent_report),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // On a line of its own under the levels, so the levels keep the full width.
        Text(levelsText(alert), Modifier.padding(top = 4.dp), fontWeight = FontWeight.Medium)
        TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.alert_remove)) }
    }
}
