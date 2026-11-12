package com.crylo.mandi.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.crylo.mandi.R
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.PlaceNames
import com.crylo.mandi.core.PriceAlert
import com.crylo.mandi.core.PriceRow
import com.crylo.mandi.core.Zone

/**
 * The price alert notification and its one channel. Every string is read through the
 * context passed in, which must be in the app's language (see AppLanguage.localize): on
 * Android 12 the application context the worker gets is in the phone's language.
 */
object AlertNotification {
    private const val CHANNEL = "price_alerts"

    /**
     * Creates the channel, or renames it after a language change. Called when an alert is
     * saved, so the channel is in system settings before the first notification arrives.
     */
    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL,
            context.getString(R.string.alert_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.alert_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** False when the user has turned off the app's notifications, or this channel, or not yet allowed them on 13+. */
    fun enabled(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        return manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** True on Android 13+ when the app hasn't been allowed to post notifications yet. */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /** The system page where the user can turn the app's notifications back on. */
    fun settingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    /**
     * "Onion · प्याज above ₹2,500/qtl" over "₹2,610/qtl at Lasalgaon, Nashik · 11 Nov",
     * with the district in the app's language when it is Indian, as on screen.
     * One notification per series, replaced by its next crossing rather than stacked.
     */
    fun show(context: Context, row: PriceRow, alert: PriceAlert, crossed: Zone) {
        if (needsPermission(context)) return
        ensureChannel(context)
        val key = row.key
        val up = crossed == Zone.ABOVE
        val level = (if (up) alert.above else alert.below) ?: return
        // The context is localized by the caller, so its locale is the app's language.
        val language = context.resources.configuration.locales[0].language
        val title = context.getString(
            if (up) R.string.alert_notification_above else R.string.alert_notification_below,
            commodityLabel(key.commodity, key.stateSlug, language),
            Money.quintal(level.toDouble()),
        )
        val text = context.getString(
            R.string.alert_notification_text,
            Money.quintal(row.modal),
            key.market,
            PlaceNames.district(key.district, key.state, language),
            formatDay(row.arrival),
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(DetailLink.pendingIntent(context, key))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(key.encode(), NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Revoked between the check above and here. The card on the detail screen says so.
        }
    }

    // Each series is told apart by its tag, the encoded key, so the id can be one constant.
    private const val NOTIFICATION_ID = 1
}
