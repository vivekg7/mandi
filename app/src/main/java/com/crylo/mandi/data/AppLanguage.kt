package com.crylo.mandi.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import com.crylo.mandi.core.Languages
import java.util.Locale

/**
 * The interface language picked in the app: one of [Languages.all]'s tags, or null to follow
 * the phone. Many phones are set to English for people who don't read it well, so the app
 * can't rely on the system language alone.
 *
 * From Android 13 (API 33) per-app languages are built in. The platform [LocaleManager]
 * stores the choice, offers the same list in the app's page in system Settings, and recreates
 * the activity when it changes. Android 12 has none of that, so there the tag is kept in
 * SharedPreferences and applied to the activity in [localize].
 *
 * Why not AppCompat's `AppCompatDelegate.setApplicationLocales`: on 33+ it only forwards to
 * [LocaleManager], and on 31–32 it applies the locale only inside an `AppCompatActivity`. Using
 * it would mean moving MainActivity and its theme to AppCompat and shipping that library, all
 * to cover two API levels that the few lines below already handle.
 */
object AppLanguage {
    private const val PREFS = "language"
    private const val KEY = "tag"

    fun current(context: Context): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales
                .takeUnless { it.isEmpty }
                ?.get(0)
                ?.let { locale -> Languages.all.firstOrNull { Locale.forLanguageTag(it.tag).language == locale.language } }
                ?.tag
        } else {
            stored(context)
        }

    /** Switches language now. The activity is recreated; the view model, and so the back stack, survive. */
    fun set(activity: Activity, tag: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else if (tag != stored(activity)) {
            prefs(activity).edit { if (tag == null) remove(KEY) else putString(KEY, tag) }
            activity.recreate()
        }
    }

    /**
     * For `attachBaseContext`: the activity's context in the picked language. On 31–32 only the
     * activity is localized, not the Application, so any user-visible text (a notification,
     * say) must be read through an activity's resources, not the application context's.
     */
    fun localize(base: Context): Context {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) null else stored(base)
        val context = if (tag == null) {
            base
        } else {
            // A full copy of the current configuration, so only the locale changes. A blank
            // Configuration would also reset the font scale, which many users have raised.
            val config = Configuration(base.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(tag)) }
            base.createConfigurationContext(config)
        }
        // Dates are formatted with java.time and Locale.getDefault(). Android sets that from
        // the phone's language, and on 33+ from the per-app one, but the 31–32 path above
        // doesn't touch it. Setting it from the activity's resources makes month names follow
        // the app's language there too; on 33+ it is the value the platform already set.
        LocaleList.setDefault(context.resources.configuration.locales)
        return context
    }

    /**
     * [context] in the picked language, for text shown outside an activity, such as the
     * home-screen widget. [localize] doesn't do here. On 31–32 it counts on the activity being
     * recreated after a change. On 33+ it returns the Application unchanged, and that picks up
     * a change only once the platform has pushed the new configuration to the process, which
     * is too late for a widget refreshed the moment the picker is tapped. So the locale is set
     * from the choice itself on every API level, or the phone's languages when there's no
     * choice. The process's default locale is left alone; that belongs to the activity.
     */
    fun localizeApp(context: Context): Context {
        val tag = current(context)
        val locales = if (tag != null) LocaleList.forLanguageTags(tag) else Resources.getSystem().configuration.locales
        val config = Configuration(context.resources.configuration).apply { setLocales(locales) }
        return context.createConfigurationContext(config)
    }

    /**
     * A phone updated from Android 12 to 13 would lose a language picked on 12, since 13 reads
     * the platform setting instead. Hands it over once; the platform then recreates the activity.
     */
    fun migrate(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val tag = stored(context) ?: return
        val manager = context.getSystemService(LocaleManager::class.java)
        if (manager.applicationLocales.isEmpty) manager.applicationLocales = LocaleList.forLanguageTags(tag)
        prefs(context).edit { remove(KEY) }
    }

    // A tag for a language since dropped from the list falls back to the phone's language.
    private fun stored(context: Context): String? =
        prefs(context).getString(KEY, null)?.takeIf { tag -> Languages.all.any { it.tag == tag } }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
