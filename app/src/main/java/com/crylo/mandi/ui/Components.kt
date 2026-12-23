package com.crylo.mandi.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crylo.mandi.R
import com.crylo.mandi.core.CommodityNames
import com.crylo.mandi.core.Freshness
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.PriceChange
import com.crylo.mandi.core.PlaceNames
import com.crylo.mandi.core.PriceRow
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.core.StateInfo
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Day before month is how dates are written in every Indian language, so the patterns
// aren't translated; the month names come from the locale. Locale.getDefault() follows the
// app's language (see AppLanguage.localize), and these are getters rather than cached
// formatters, so a switch applies as soon as the activity is recreated. java.time keeps
// the digits 0–9 in every locale unless asked otherwise (withDecimalStyle).
private val dayFormat get() = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
private val stampFormat get() = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.getDefault())
private val yearDayFormat get() = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

fun formatDay(date: LocalDate): String = date.format(dayFormat)

/** With the year, for the weekly chart, which spans one: "3 Nov 2025". */
fun formatDayYear(date: LocalDate): String = date.format(yearDayFormat)

// OffsetDateTime, not Instant.parse: the pipeline writes "+00:00", and Instant.parse accepts
// an offset only in Java 12's java.time and later. Older Android versions ship an earlier
// one, where it threw and the raw ISO string was shown.
fun formatStamp(iso: String): String = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).format(stampFormat)
}.getOrDefault(iso)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MandiTopBar(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                }
            }
        },
        actions = { actions() },
    )
}

/**
 * "Onion · कांदा" for a row from Maharashtra: the English name, then the local one that
 * [CommodityNames.localFor] picks for this state and the interface language.
 *
 * The interface language is read from the configuration rather than from AppLanguage: that
 * is null when following the phone, while the configuration's locale is the language the
 * activity is actually shown in, picked or not (AppLanguage.localize sets it on Android 12).
 */
@Composable
fun commodityLabel(commodity: String, stateSlug: String): String =
    commodityLabel(commodity, stateSlug, uiLanguage())

/** The same label outside composition, as the widget draws it, for a known interface language. */
fun commodityLabel(commodity: String, stateSlug: String, language: String?): String =
    CommodityNames.localFor(commodity, stateSlug, language)?.let { "$commodity · $it" } ?: commodity

/** The interface's language, as [commodityLabel] reads it. */
@Composable
fun uiLanguage(): String = LocalConfiguration.current.locales[0].language

/**
 * A state's name in the interface language ([PlaceNames]): "महाराष्ट्र" in Hindi, "Maharashtra"
 * in English. Takes the state's English name or its slug.
 */
@Composable
fun stateLabel(state: String): String = PlaceNames.state(state, uiLanguage())

/** A district's name in the interface language, or English where that language has none. */
@Composable
fun districtLabel(district: String, state: String): String = PlaceNames.district(district, state, uiLanguage())

/** Sorts place names the way a reader of the interface language expects; see [PlaceNames.order]. */
@Composable
fun placeOrder(): Comparator<String> {
    val language = uiLanguage()
    return remember(language) { PlaceNames.order(language) }
}

/**
 * States with their names in the interface language, sorted by those names, so a Hindi list
 * runs in Devanagari order (आंध्र प्रदेश, उत्तर प्रदेश, … बिहार) rather than the English one.
 */
@Composable
fun statesByName(states: List<StateInfo>): List<Pair<String, StateInfo>> {
    val order = placeOrder()
    val language = uiLanguage()
    return remember(states, language) {
        states.map { PlaceNames.state(it.name, language) to it }.sortedWith(compareBy(order) { it.first })
    }
}

/** A state's districts with their names in the interface language, sorted by those names. */
@Composable
fun districtsByName(districts: List<String>, state: String): List<Pair<String, String>> {
    val order = placeOrder()
    val language = uiLanguage()
    return remember(districts, state, language) {
        districts.map { PlaceNames.district(it, state, language) to it }.sortedWith(compareBy(order) { it.first })
    }
}

/**
 * "Lasalgaon, नासिक, महाराष्ट्र": a row's place, with the district and state in the given
 * language and the market in English. Outside composition, for the share text and the alert
 * notification; [placeLine] is the same on screen.
 */
fun placeLine(context: Context, key: SeriesKey, language: String?): String = context.getString(
    R.string.place_line,
    key.market,
    PlaceNames.district(key.district, key.state, language),
    PlaceNames.state(key.state, language),
)

@Composable
fun placeLine(key: SeriesKey): String =
    stringResource(R.string.place_line, key.market, districtLabel(key.district, key.state), stateLabel(key.state))

/** "Lasalgaon, नासिक": a market and its district, for rows that already say which state. */
@Composable
fun marketLine(key: SeriesKey): String =
    stringResource(R.string.market_line, key.market, districtLabel(key.district, key.state))

/** Today, from [MandiViewModel.today], so every "Reported today" on screen moves on when the day does. */
val LocalToday = compositionLocalOf<LocalDate> { LocalDate.now() }

/**
 * Markets report late and some not every day, so the arrival date is always shown,
 * and highlighted once it is two or more days old.
 */
@Composable
fun ArrivalText(date: LocalDate, modifier: Modifier = Modifier) {
    val days = Freshness.daysOld(date, LocalToday.current)
    val text = when (days) {
        0L -> stringResource(R.string.arrival_today)
        1L -> stringResource(R.string.arrival_yesterday)
        else -> pluralStringResource(R.plurals.arrival_days_old, days.toInt(), formatDay(date), days.toString())
    }
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = if (days >= 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun changeColor(change: PriceChange): Color = when (change.direction) {
    1 -> if (MaterialTheme.colorScheme.background.luminanceIsDark()) Color(0xFF81C784) else Color(0xFF2E7D32)
    -1 -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun Color.luminanceIsDark() = (0.299 * red + 0.587 * green + 0.114 * blue) < 0.5

@Composable
fun ChangeText(change: PriceChange?, modifier: Modifier = Modifier) {
    if (change == null) {
        Text(
            stringResource(R.string.change_unknown),
            modifier = modifier,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val arrow = when (change.direction) {
        1 -> R.drawable.ic_arrow_up
        -1 -> R.drawable.ic_arrow_down
        else -> null
    }
    val description = when (change.direction) {
        1 -> stringResource(R.string.change_up)
        -1 -> stringResource(R.string.change_down)
        else -> stringResource(R.string.change_none)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (arrow != null) Icon(painterResource(arrow), description, tint = changeColor(change))
        Text(
            "${Money.signedQuintal(change.absolute)} (${Money.signedPercent(change.percent)})",
            style = MaterialTheme.typography.labelMedium,
            color = changeColor(change),
        )
    }
}

/** A price line used by the market and search lists. */
@Composable
fun PriceRowItem(row: PriceRow, showPlace: Boolean, onClick: () -> Unit) {
    val key = row.key
    // The whole row in the headline slot, so PriceBeside can move the price under the details.
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            PriceBeside(
                details = {
                    Text(commodityLabel(key.commodity, key.stateSlug), fontWeight = FontWeight.Medium)
                    SupportingText {
                        val variety = listOf(key.variety, key.grade).filter { it.isNotBlank() }.joinToString(" · ")
                        if (variety.isNotEmpty()) Text(variety, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (showPlace) {
                            Text(
                                placeLine(key),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        ArrivalText(row.arrival)
                    }
                },
                price = { RowPrice(row, it) },
            )
        },
    )
}

@Composable
private fun RowPrice(row: PriceRow, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment) {
        Text(
            stringResource(R.string.per_quintal, Money.quintal(row.modal)),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            stringResource(R.string.per_kg, Money.kg(row.modal)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChangeText(row.change)
    }
}

/** A list item's supporting style, for rows that put everything in the headline slot. */
@Composable
fun SupportingText(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
        ProvideTextStyle(MaterialTheme.typography.bodyMedium) { Column { content() } }
    }
}

@Composable
fun SimpleRow(title: String, subtitle: String?, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), null) },
    )
}

@Composable
fun HSpace(width: Int) = Spacer(Modifier.width(width.dp))
