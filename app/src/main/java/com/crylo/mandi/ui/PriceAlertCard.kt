package com.crylo.mandi.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.crylo.mandi.PriceCheckWorker
import com.crylo.mandi.R
import com.crylo.mandi.core.Alerts
import com.crylo.mandi.core.LevelError
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.PriceAlert
import com.crylo.mandi.core.PriceRow
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.data.AlertStore

/**
 * The detail screen's price alert: what is set, a way to set or change it, and a warning
 * when notifications are off, since an alert that can't notify would otherwise fail silently.
 *
 * The notification permission is asked for here, when the first alert is saved, and nowhere
 * else: someone who never sets an alert is never asked.
 *
 * With no recent report ([row] is null) there is no price to set a level against, so an alert
 * already there can only be removed, and without one the card isn't shown.
 */
@Composable
fun PriceAlertCard(key: SeriesKey, row: PriceRow?) {
    val context = LocalContext.current
    val store = remember(context) { AlertStore(context) }
    var alert by remember(key) { mutableStateOf(store.get(key)?.alert) }
    var editing by rememberSaveable(key) { mutableStateOf(false) }
    var notificationsOn by remember { mutableStateOf(AlertNotification.enabled(context)) }
    // While the system's permission prompt is up, the "notifications are off" warning
    // behind it would only be a distraction.
    var asking by remember { mutableStateOf(false) }
    // Coming back from system settings, or from the prompt, may have changed the answer.
    LifecycleResumeEffect(Unit) {
        notificationsOn = AlertNotification.enabled(context)
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        asking = false
        notificationsOn = AlertNotification.enabled(context)
    }

    fun save(new: PriceAlert, row: PriceRow) {
        val first = store.isEmpty()
        store.save(key, new, Alerts.start(new, row))
        alert = new
        AlertNotification.ensureChannel(context)
        PriceCheckWorker.sync(context)
        notificationsOn = AlertNotification.enabled(context)
        if (first && AlertNotification.needsPermission(context)) {
            asking = true
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun remove() {
        store.remove(key)
        alert = null
        PriceCheckWorker.sync(context)
    }

    if (row == null && alert == null) return
    val large = largeText()
    val button: @Composable (Modifier) -> Unit = { modifier ->
        if (row == null) {
            TextButton(onClick = ::remove, modifier = modifier) { Text(stringResource(R.string.alert_remove)) }
        } else {
            EditButton(alert != null, modifier) { editing = true }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val current = alert
                Icon(
                    painterResource(R.drawable.ic_bell),
                    null,
                    tint = if (current != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HSpace(16)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.alert_title), style = MaterialTheme.typography.labelLarge)
                    if (current == null) {
                        Text(
                            stringResource(R.string.alert_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(levelsText(current), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                }
                if (!large) button(Modifier)
            }
            // At large text sizes the button beside the text squeezed it to a word a line.
            if (large) button(Modifier.align(Alignment.End))
            if (alert != null && !notificationsOn && !asking) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.alert_notifications_off),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = { context.startActivity(AlertNotification.settingsIntent(context)) }) {
                        Text(stringResource(R.string.alert_turn_on))
                    }
                }
            }
        }
    }

    if (editing && row != null) {
        PriceAlertDialog(
            row = row,
            current = alert,
            onDismiss = { editing = false },
            onSave = {
                editing = false
                save(it, row)
            },
            onRemove = {
                editing = false
                remove()
            },
        )
    }
}

@Composable
private fun EditButton(set: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(stringResource(if (set) R.string.alert_change else R.string.alert_set))
    }
}

@Composable
fun levelsText(alert: PriceAlert): String = listOfNotNull(
    alert.above?.let { stringResource(R.string.alert_above, Money.quintal(it.toDouble())) },
    alert.below?.let { stringResource(R.string.alert_below, Money.quintal(it.toDouble())) },
).joinToString(" · ")

/**
 * Prefilled about 5% either side of the latest price, so most people only have to nudge a
 * number. An existing alert opens with its own levels, including an empty side.
 */
@Composable
private fun PriceAlertDialog(
    row: PriceRow,
    current: PriceAlert?,
    onDismiss: () -> Unit,
    onSave: (PriceAlert) -> Unit,
    onRemove: () -> Unit,
) {
    val suggested = remember(row.modal) { Alerts.suggest(row.modal) }
    var above by rememberSaveable { mutableStateOf((if (current == null) suggested.first else current.above)?.toString().orEmpty()) }
    var below by rememberSaveable { mutableStateOf((if (current == null) suggested.second else current.below)?.toString().orEmpty()) }
    val (alert, error) = Alerts.levels(above.toLongOrNull(), below.toLongOrNull(), row.modal)
    val latest = Money.quintal(row.modal)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.alert_dialog_title)) },
        text = {
            // Scrolls: at large text sizes the two fields and their help don't fit on one screen.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.alert_dialog_text, latest, formatDay(row.arrival)))
                LevelField(
                    value = above,
                    onValueChange = { above = Alerts.typedDigits(it) },
                    label = stringResource(R.string.alert_goes_above),
                    error = if (error == LevelError.ABOVE_TOO_LOW) stringResource(R.string.alert_error_above, latest) else null,
                )
                LevelField(
                    value = below,
                    onValueChange = { below = Alerts.typedDigits(it) },
                    label = stringResource(R.string.alert_goes_below),
                    error = if (error == LevelError.BELOW_TOO_HIGH) stringResource(R.string.alert_error_below, latest) else null,
                )
                if (error == LevelError.NONE_SET) {
                    Text(
                        stringResource(R.string.alert_error_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { alert?.let(onSave) }, enabled = alert != null) { Text(stringResource(R.string.alert_save)) }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.alert_remove)) }
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        },
    )
}

/** A rupee box. Under it, the same level per kg, for people who think in kilos, or what's wrong with it. */
@Composable
private fun LevelField(value: String, onValueChange: (String) -> Unit, label: String, error: String?) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        prefix = { Text("₹") },
        singleLine = true,
        isError = error != null,
        supportingText = {
            val perKg = value.toLongOrNull()?.let { stringResource(R.string.per_kg, Money.kg(it.toDouble())) }
            (error ?: perKg)?.let { Text(it) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
