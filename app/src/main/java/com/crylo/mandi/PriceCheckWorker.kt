package com.crylo.mandi

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.crylo.mandi.core.Alerts
import com.crylo.mandi.core.StateData
import com.crylo.mandi.data.AlertStore
import com.crylo.mandi.data.AppLanguage
import com.crylo.mandi.data.Favourites
import com.crylo.mandi.data.MandiRepository
import com.crylo.mandi.ui.AlertNotification
import com.crylo.mandi.ui.widget.MandiWidget
import com.crylo.mandi.ui.widget.MandiWidgetReceiver
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Checks price alerts on the phone and keeps the home-screen widget fresh. It downloads the
 * published files for the states that have alerts, and while a widget is placed the states of
 * the starred prices too, as the app would; then it compares each alerted price with what the
 * last check saw and redraws the widget. The widget itself never downloads (see MandiWidget). Nothing about the alerts leaves the device: the requests are the same plain file
 * downloads the app makes when it is open.
 *
 * The pipeline publishes at about 10:45, 13:45, 16:45 and 19:45 IST, so a run every three
 * hours sees each publish within a few hours without trying to line up with it. Periodic work
 * drifts with Doze and the network constraint anyway, and a run that finds nothing new costs
 * one small index download.
 */
class PriceCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val store = AlertStore(applicationContext)
        val alerts = store.all()
        val widget = widgetPlaced(applicationContext)
        if (alerts.isEmpty() && !widget) {
            sync(applicationContext)
            return Result.success()
        }
        val slugs = alerts.keys.mapTo(mutableSetOf()) { it.stateSlug }
        if (widget) Favourites(applicationContext).load().mapTo(slugs) { it.stateSlug }
        val states = try {
            downloadStates(applicationContext, slugs)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // No network and nothing cached yet: try again with WorkManager's backoff.
            return Result.retry()
        }
        if (widget) MandiWidget.refresh(applicationContext)
        // On Android 12 the application context is in the phone's language, not the app's.
        val localized = AppLanguage.localize(applicationContext)
        for ((key, stored) in alerts) {
            val row = states[key.stateSlug]?.find(key) ?: continue
            val check = Alerts.check(stored.alert, stored.state, row)
            // Kept even when notifications are off, so turning them on later doesn't bring
            // a burst of crossings the user has long since seen in the app.
            if (check.state != stored.state) store.saveState(key, stored.alert, check.state)
            check.crossed?.let { AlertNotification.show(localized, row, stored.alert, it) }
        }
        return Result.success()
    }

    companion object {
        const val NAME = "price-check"

        private fun widgetPlaced(context: Context): Boolean =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, MandiWidgetReceiver::class.java))
                .isNotEmpty()

        /**
         * Downloads the latest files for [slugs] into the app's own cache, so the app opens
         * on fresh prices too. A state that fails is left out of the result; only a missing
         * index, with nothing cached, throws.
         */
        suspend fun downloadStates(context: Context, slugs: Set<String>): Map<String, StateData> {
            val repository = MandiRepository(File(context.filesDir, "data"))
            val index = repository.index().value
            val result = mutableMapOf<String, StateData>()
            for (slug in slugs) {
                // As in MandiViewModel: the stamp tells the repository whether its copy is current.
                val generated = index.generated.takeIf { index.states.any { it.slug == slug } }
                try {
                    result[slug] = repository.state(slug, generated).value
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                }
            }
            return result
        }

        /**
         * Schedules the check while at least one alert exists or a widget is placed, and cancels
         * it once neither is. [widgetPlaced] overrides the lookup for the moment the last widget
         * goes, when the system may still list it.
         */
        fun sync(context: Context, widgetPlaced: Boolean = widgetPlaced(context)) {
            val work = WorkManager.getInstance(context)
            val needed = widgetPlaced || !AlertStore(context).isEmpty()
            if (!needed) {
                work.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<PriceCheckWorker>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            // UPDATE rather than KEEP: a newer app version's request replaces the old one, while
            // the schedule keeps its timing, so saving another alert doesn't push the next check back.
            work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
