package com.crylo.mandi.data

import android.content.Context
import androidx.core.content.edit
import com.crylo.mandi.core.Area

/**
 * The state and district the user chose as theirs, stored on the device only. Chosen by
 * hand rather than by GPS, so the app needs no location permission.
 */
class HomeArea(context: Context) {
    private val prefs = context.getSharedPreferences("home_area", Context.MODE_PRIVATE)

    fun load(): Area? = prefs.getString(STATE, null)?.let { Area(it, prefs.getString(DISTRICT, null)) }

    fun save(area: Area) {
        prefs.edit {
            putString(STATE, area.stateSlug)
            if (area.district == null) remove(DISTRICT) else putString(DISTRICT, area.district)
            remove(SKIPPED)
        }
    }

    /** True once the user said "Skip", so the home screen stops asking. */
    fun skipped(): Boolean = prefs.getBoolean(SKIPPED, false)

    fun skip() {
        prefs.edit { putBoolean(SKIPPED, true) }
    }

    private companion object {
        const val STATE = "state"
        const val DISTRICT = "district"
        const val SKIPPED = "skipped"
    }
}
