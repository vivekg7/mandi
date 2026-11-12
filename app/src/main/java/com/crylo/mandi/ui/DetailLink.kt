package com.crylo.mandi.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.crylo.mandi.MainActivity
import com.crylo.mandi.core.SeriesKey

/**
 * Opens one price's detail screen from outside the app: a notification, or anything else that
 * starts MainActivity with [intent]. The series travels as its encoded [SeriesKey], the same
 * string favourites and alerts are stored by.
 */
object DetailLink {
    private const val EXTRA_SERIES = "com.crylo.mandi.extra.SERIES"

    /**
     * Brings the app's task forward and hands the key to the activity already running there
     * (onNewIntent), rather than stacking a second copy of the app with its own back stack.
     */
    fun intent(context: Context, key: SeriesKey): Intent = Intent(context, MainActivity::class.java)
        .putExtra(EXTRA_SERIES, key.encode())
        // PendingIntents that differ only in extras count as the same one, so without this
        // every notification would open whichever price was posted last. The identifier
        // takes part in that comparison but not in choosing the activity.
        .setIdentifier(key.encode())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun pendingIntent(context: Context, key: SeriesKey): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        intent(context, key),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * The series [intent] points at, or null. Null too when the app is reopened from Recents:
     * Android hands back the intent that first started the task, and that notification was
     * dealt with long ago.
     */
    fun key(intent: Intent?): SeriesKey? {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        return intent.getStringExtra(EXTRA_SERIES)?.let(SeriesKey::decode)
    }

    /** Shows the linked price, unless it is already the screen on top. */
    fun open(vm: MandiViewModel, intent: Intent?) {
        val screen = Screen.Detail(key(intent) ?: return)
        if (vm.backStack.lastOrNull() != screen) vm.navigate(screen)
    }
}
