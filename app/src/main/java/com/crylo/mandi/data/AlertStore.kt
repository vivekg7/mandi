package com.crylo.mandi.data

import android.content.Context
import androidx.core.content.edit
import com.crylo.mandi.core.AlertState
import com.crylo.mandi.core.Alerts
import com.crylo.mandi.core.PriceAlert
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.core.StoredAlert

/**
 * Price alerts, stored on the device only, one entry per series keyed by [SeriesKey.encode].
 * Each entry holds the levels and what the last check saw, in the form [Alerts.encode] writes.
 *
 * The screen and [PriceCheckWorker] both write here. [saveState] only lands if the levels are
 * still the ones the worker checked against, so an edit made while a check was running isn't
 * overwritten with the old levels.
 */
class AlertStore(context: Context) {
    private val prefs = context.getSharedPreferences("alerts", Context.MODE_PRIVATE)

    fun all(): Map<SeriesKey, StoredAlert> = prefs.all.mapNotNull { (name, value) ->
        val key = SeriesKey.decode(name) ?: return@mapNotNull null
        val stored = (value as? String)?.let(Alerts::decode) ?: return@mapNotNull null
        key to stored
    }.toMap()

    fun get(key: SeriesKey): StoredAlert? = prefs.getString(key.encode(), null)?.let(Alerts::decode)

    fun isEmpty(): Boolean = all().isEmpty()

    /** New or changed levels start again from [state], the price the user was looking at. */
    fun save(key: SeriesKey, alert: PriceAlert, state: AlertState?) {
        prefs.edit { putString(key.encode(), Alerts.encode(StoredAlert(alert, state))) }
    }

    fun saveState(key: SeriesKey, checked: PriceAlert, state: AlertState) {
        // Changed or removed while the check ran: the screen's write is the newer one.
        if (get(key)?.alert != checked) return
        save(key, checked, state)
    }

    fun remove(key: SeriesKey) {
        prefs.edit { remove(key.encode()) }
    }
}
