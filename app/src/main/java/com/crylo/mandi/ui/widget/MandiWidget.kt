package com.crylo.mandi.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.crylo.mandi.MainActivity
import com.crylo.mandi.PriceCheckWorker
import com.crylo.mandi.R
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.core.WidgetLine
import com.crylo.mandi.core.WidgetPicker
import com.crylo.mandi.data.AppLanguage
import com.crylo.mandi.data.Favourites
import com.crylo.mandi.data.MandiRepository
import com.crylo.mandi.ui.DetailLink
import com.crylo.mandi.ui.commodityLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// The two layouts. Narrower than WIDE (about four launcher columns, the default size), the
// price moves under the commodity name rather than squeezing it to a few letters.
private val COMPACT = DpSize(180.dp, 110.dp)
private val WIDE = DpSize(260.dp, 110.dp)

/**
 * The home-screen widget: a few starred prices, read from the files the app has saved.
 *
 * It never downloads anything. The app redraws it after each successful download and when a
 * star changes, and the background price check does after its own downloads; in between it
 * keeps what it last read. Every row carries its arrival date, so an old price is never
 * mistaken for today's.
 */
class MandiWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(COMPACT, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val seen = changes.value
        val first = WidgetContent.load(context)
        provideContent {
            // A session stays open for a while after it draws, and an update in that time only
            // recomposes it; provideGlance isn't called again. Counting changes is what makes
            // such an update read the files afresh instead of redrawing the old content.
            val change by changes.collectAsState()
            val content by produceState(first, change) {
                if (change != seen) value = WidgetContent.load(context)
            }
            GlanceTheme { Widget(content) }
        }
    }

    companion object {
        private val changes = MutableStateFlow(0)

        // Not tied to a screen: the language picker recreates the activity right after asking
        // for a redraw, which would cancel it.
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /**
         * Redraws every placed widget from the saved files; with none placed it does nothing.
         * The entry point for a background worker, after it has downloaded prices.
         */
        suspend fun refresh(context: Context) {
            markChanged()
            try {
                MandiWidget().updateAll(context)
            } catch (e: Exception) {
                // A widget that misses one redraw is not worth failing a download or a tap over.
                if (e is CancellationException) throw e
            }
        }

        /** [refresh] without waiting, for the app's own screens. */
        fun requestRefresh(context: Context) {
            val app = context.applicationContext
            scope.launch { refresh(app) }
        }

        internal fun markChanged() = changes.update { it + 1 }
    }
}

class MandiWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MandiWidget()

    // The system's own redraws: a widget placed, or the phone's language changed (Glance turns
    // LOCALE_CHANGED into this), which matters when the app follows the phone's language.
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        MandiWidget.markChanged()
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // A widget was placed: the background check now keeps its starred prices fresh.
        PriceCheckWorker.sync(context)
    }

    // The last widget removed. Its id is already gone, so the check stops unless alerts need it.
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        PriceCheckWorker.sync(context, widgetPlaced = false)
    }
}

/** Everything the widget shows, already in the app's language. */
private data class WidgetContent(
    val title: String,
    /** "Updated 10 Nov, 13:30", and the bare stamp for a narrow widget. */
    val updated: String?,
    val stamp: String?,
    /** Set when there are no favourites; the list is empty then. */
    val empty: String?,
    val lines: List<Line>,
    val more: String?,
) {
    data class Line(val key: SeriesKey, val commodity: String, val price: String?, val detail: String)

    companion object {
        suspend fun load(context: Context): WidgetContent = withContext(Dispatchers.IO) {
            // The widget has no activity, and on 31–32 only an activity is in the app's language.
            val text = AppLanguage.localizeApp(context)
            val locale = text.resources.configuration.locales[0]
            val title = text.getString(R.string.app_name)
            val favourites = Favourites(context).load()
            if (favourites.isEmpty()) {
                return@withContext WidgetContent(title, null, null, text.getString(R.string.widget_empty), emptyList(), null)
            }
            // The directory MandiViewModel downloads into.
            val repository = MandiRepository(File(context.filesDir, "data"))
            val states = favourites.map { it.stateSlug }.distinct()
                .mapNotNull { slug -> repository.cachedState(slug)?.let { slug to it } }
                .toMap()
            val picks = WidgetPicker.pick(favourites, states)
            val stamp = picks.generated?.let { formatStamp(it, locale) }
            WidgetContent(
                title = title,
                updated = stamp?.let { text.getString(R.string.widget_updated, it) },
                stamp = stamp,
                empty = null,
                lines = picks.lines.map { line ->
                    // A date, never "today": the widget isn't redrawn at midnight, so a relative
                    // day would be wrong by morning.
                    val status = when (line) {
                        is WidgetLine.Priced -> DateTimeFormatter.ofPattern("d MMM", locale).format(line.row.arrival)
                        is WidgetLine.NoReport -> text.getString(R.string.no_recent_report)
                        is WidgetLine.NotLoaded -> text.getString(R.string.widget_not_loaded)
                    }
                    Line(
                        key = line.key,
                        commodity = commodityLabel(line.key.commodity, line.key.stateSlug, locale.language),
                        price = (line as? WidgetLine.Priced)?.let { text.getString(R.string.per_quintal, Money.quintal(it.row.modal)) },
                        detail = "${line.key.market} · $status",
                    )
                },
                more = picks.more.takeIf { it > 0 }?.let { text.resources.getQuantityString(R.plurals.widget_more, it, it.toString()) },
            )
        }

        // ui/Components.kt formats through Locale.getDefault(), which follows the app's language
        // only once the activity has started; the widget can be drawn before it ever has.
        private fun formatStamp(iso: String, locale: Locale): String = runCatching {
            OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("d MMM, HH:mm", locale))
        }.getOrDefault(iso)
    }
}

@Composable
private fun Widget(content: WidgetContent) {
    val open = actionStartActivity<MainActivity>()
    val compact = LocalSize.current.width < WIDE.width
    Column(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(android.R.dimen.system_app_widget_background_radius)
            .padding(12.dp)
            .clickable(open),
    ) {
        Row(GlanceModifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                content.title,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            val updated = if (compact) content.stamp else content.updated
            if (updated != null) {
                Text(updated, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp), maxLines = 1)
            }
        }
        if (content.empty != null) {
            Empty(content.empty)
        } else {
            LazyColumn(GlanceModifier.fillMaxSize()) {
                items(content.lines, itemId = { it.key.encode().hashCode().toLong() }) { line -> PriceLine(line, compact) }
                content.more?.let { more ->
                    item {
                        Text(
                            more,
                            modifier = GlanceModifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp).clickable(open),
                            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Empty(message: String) {
    Column(
        GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            ImageProvider(R.drawable.ic_star),
            contentDescription = null,
            modifier = GlanceModifier.size(28.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
        )
        Spacer(GlanceModifier.height(8.dp))
        Text(
            message,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, textAlign = TextAlign.Center),
        )
    }
}

/** Wide: name and place on the left, price on the right. Narrow: the price gets its own line. */
@Composable
private fun PriceLine(line: WidgetContent.Line, compact: Boolean) {
    // Straight to that price, as a notification does; the rest of the widget opens the app.
    val open = actionStartActivity(DetailLink.intent(LocalContext.current, line.key))
    val name = TextStyle(color = GlanceTheme.colors.onSecondaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val price = TextStyle(color = GlanceTheme.colors.onSecondaryContainer, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    val detail = TextStyle(color = GlanceTheme.colors.onSecondaryContainer, fontSize = 12.sp)
    Column(GlanceModifier.fillMaxWidth()) {
        Row(
            GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.secondaryContainer)
                .cornerRadius(android.R.dimen.system_app_widget_inner_radius)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clickable(open),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(GlanceModifier.defaultWeight()) {
                Text(line.commodity, style = name, maxLines = 1)
                if (compact && line.price != null) Text(line.price, style = price, maxLines = 1)
                Text(line.detail, style = detail, maxLines = 1)
            }
            if (!compact && line.price != null) Text(line.price, modifier = GlanceModifier.padding(start = 8.dp), style = price, maxLines = 1)
        }
        Spacer(GlanceModifier.height(6.dp))
    }
}
