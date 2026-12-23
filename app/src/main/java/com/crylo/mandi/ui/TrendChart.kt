package com.crylo.mandi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.crylo.mandi.R
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.PriceScale
import com.crylo.mandi.core.SeriesKey
import com.crylo.mandi.core.TrendSummary
import com.crylo.mandi.core.WeekPrice
import com.crylo.mandi.core.Weekly
import java.time.LocalDate

/**
 * The detail screen's trend: the price of the selected day or week (the latest by default),
 * a chart with a rupee scale that can be tapped or dragged, and the dates and the range under
 * it. Once the district's weekly file has loaded and holds enough weeks ([Weekly.showsYear]),
 * a switch offers a year of weekly averages beside the 30 days; and when it has the same week
 * a year ago, the card ends with that price. [day] is the day "a year ago" counts from: the
 * price's arrival date, or today for a price no longer reported, such as a crop out of season.
 */
@Composable
internal fun TrendCard(vm: MandiViewModel, key: SeriesKey, day: LocalDate) {
    val weekly = vm.weeklyFor(key)
    val weeklyValues = weekly?.valuesFor(key).orEmpty()
    val canShowYear = Weekly.showsYear(weeklyValues)
    var yearPicked by rememberSaveable(key) { mutableStateOf(false) }
    val showYear = yearPicked && canShowYear && weekly != null
    val lastYear = weekly?.let { Weekly.lastYear(it, key, day) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(if (showYear) R.string.year_title else R.string.trend_title),
                style = MaterialTheme.typography.labelLarge,
            )
            if (canShowYear) {
                // A FlowRow, so at a large text size the second chip wraps instead of being cut.
                FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showYear,
                        onClick = { yearPicked = false },
                        label = { Text(stringResource(R.string.year_show_days)) },
                    )
                    FilterChip(
                        selected = showYear,
                        onClick = { yearPicked = true },
                        label = { Text(stringResource(R.string.year_show_year)) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (showYear && weekly != null) {
                TrendBody(weeklyValues, weekly.weeks, TrendLabels.Weeks)
            } else {
                TrendBody(vm.historyFor(key), vm.historyDays(key), TrendLabels.Days)
            }
            lastYear?.let { LastYear(it) }
        }
    }
}

/** The strings and date format that differ between the daily and the weekly chart. */
private enum class TrendLabels(
    val selected: Int,
    val description: Int,
    val reportedOf: Int,
    val gapNote: Int,
    val note: Int?,
    val date: (LocalDate) -> String,
) {
    Days(
        R.string.trend_selected,
        R.string.trend_chart_description,
        R.plurals.trend_reported_of,
        R.string.trend_gap_note,
        null,
        ::formatDay,
    ),

    // Weeks by their Monday, with the year, since the chart spans one.
    Weeks(
        R.string.year_selected,
        R.string.year_chart_description,
        R.plurals.year_reported_of,
        R.string.year_gap_note,
        R.string.year_note,
        ::formatDayYear,
    ),
}

@Composable
private fun TrendBody(values: List<Double?>, dates: List<LocalDate>, labels: TrendLabels) {
    val summary = TrendSummary.of(values)
    if (summary == null) {
        Text(
            stringResource(R.string.trend_not_enough),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    fun date(index: Int) = dates.getOrNull(index)?.let(labels.date).orEmpty()
    fun price(value: Double) = Money.quintal(value)

    var selected by remember(values) { mutableIntStateOf(summary.lastIndex) }
    // Above the chart rather than beside the marker, where the finger would hide it.
    Text(
        stringResource(
            labels.selected,
            date(selected),
            stringResource(R.string.per_quintal, price(values[selected] ?: summary.last)),
        ),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(8.dp))
    val reportedText = pluralStringResource(labels.reportedOf, dates.size, summary.reported.toString(), dates.size.toString())
    val description = stringResource(
        labels.description,
        price(summary.first), date(summary.firstIndex),
        price(summary.last), date(summary.lastIndex),
        price(summary.low), price(summary.high),
    ) + " " + reportedText
    TrendChart(
        values,
        summary,
        selected,
        onSelect = { selected = it },
        description = description,
        startLabel = date(summary.firstIndex),
        endLabel = date(summary.lastIndex),
    )
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.trend_range, price(summary.low), price(summary.high)),
        style = MaterialTheme.typography.bodySmall,
    )
    Text(
        reportedText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val notes = listOfNotNull(labels.note, labels.gapNote.takeIf { summary.hasGaps })
    notes.forEach {
        Text(
            stringResource(it),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * "Same time last year": the label above the price and the week under it, always stacked.
 * Beside each other, as the detail facts are at normal size, the long label in most of the
 * languages would leave the price a narrow column; stacked, it reads the same at any text size.
 */
@Composable
private fun LastYear(price: WeekPrice) {
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    Text(stringResource(R.string.last_year_title), style = MaterialTheme.typography.labelLarge)
    Text(
        stringResource(R.string.per_quintal, Money.quintal(price.price)),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        stringResource(R.string.last_year_week, formatDayYear(price.week)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Modal price with a rupee scale on the left and a dot on every reported day (or week).
 * Days with no report are bridged with a dashed line, so the trend reads through a holiday or a
 * missed report but nobody mistakes the bridge for prices. A tap or a horizontal drag
 * selects the nearest reported day; a vertical drag is left to the list, so the screen
 * still scrolls over the chart. [startLabel] and [endLabel] go under the plot's ends,
 * which are the first and last reported days.
 */
@Composable
private fun TrendChart(
    values: List<Double?>,
    summary: TrendSummary,
    selected: Int,
    onSelect: (Int) -> Unit,
    description: String,
    startLabel: String,
    endLabel: String,
) {
    val colors = MaterialTheme.colorScheme
    val line = colors.primary
    val grid = colors.outlineVariant
    val marker = colors.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val scale = remember(summary) { PriceScale.of(summary.low, summary.high) }
    val measurer = rememberTextMeasurer()
    val labels = remember(scale, labelStyle, measurer) { scale.ticks.map { measurer.measure(Money.quintal(it), labelStyle) } }

    val density = LocalDensity.current
    val labelGap = with(density) { 8.dp.toPx() }
    val plotLeft = labels.maxOf { it.size.width } + labelGap
    // Room for the selected dot's halo at the right edge, and for the top and bottom
    // labels, which are centred on their grid lines.
    val plotEndPad = with(density) { PlotEndPad.toPx() }
    val labelHalf = labels.maxOf { it.size.height } / 2f
    val currentOnSelect by rememberUpdatedState(onSelect)

    fun select(x: Float, width: Int) {
        val plotWidth = width - plotLeft - plotEndPad
        if (plotWidth <= 0f) return
        currentOnSelect(summary.nearestReported(values, ((x - plotLeft) / plotWidth).toDouble()))
    }

    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .semantics { contentDescription = description }
                .pointerInput(values, plotLeft) { detectTapGestures { select(it.x, size.width) } }
                .pointerInput(values, plotLeft) {
                    detectHorizontalDragGestures(
                        onDragStart = { select(it.x, size.width) },
                    ) { change, _ ->
                        change.consume()
                        select(change.position.x, size.width)
                    }
                },
        ) {
            val stroke = 2.5.dp.toPx()
            val top = labelHalf
            val bottom = size.height - labelHalf
            val right = size.width - plotEndPad
            fun x(index: Int) = plotLeft + (right - plotLeft) * summary.fraction(index).toFloat()
            fun y(value: Double) = bottom - (bottom - top) * scale.fraction(value).toFloat()

            scale.ticks.forEachIndexed { i, tick ->
                val ty = y(tick)
                drawLine(grid, Offset(plotLeft, ty), Offset(right, ty), strokeWidth = 1.dp.toPx())
                val label = labels[i]
                drawText(label, topLeft = Offset(plotLeft - labelGap - label.size.width, ty - label.size.height / 2f))
            }

            val points = (summary.firstIndex..summary.lastIndex).mapNotNull { i -> values[i]?.let { i to Offset(x(i), y(it)) } }
            val solid = Path()
            val bridged = Path()
            points.zipWithNext { (i, a), (j, b) ->
                val path = if (j == i + 1) solid else bridged
                path.moveTo(a.x, a.y)
                path.lineTo(b.x, b.y)
            }
            drawPath(solid, line, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(
                bridged,
                line.copy(alpha = 0.6f),
                style = Stroke(
                    width = stroke * 0.6f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                ),
            )
            // A year of weeks puts the points twice as close as 30 days do, and full-size dots
            // would run together into a thick line; so they shrink to a third of the spacing.
            val spacing = (right - plotLeft) / (summary.lastIndex - summary.firstIndex)
            val dot = minOf(3.dp.toPx(), spacing / 3f)
            points.forEach { (_, p) -> drawCircle(line, radius = dot, center = p) }

            val chosen = values.getOrNull(selected)
            if (chosen != null) {
                val p = Offset(x(selected), y(chosen))
                drawLine(marker, Offset(p.x, top), Offset(p.x, bottom), strokeWidth = 1.dp.toPx())
                drawCircle(line.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = p)
                drawCircle(line, radius = 5.dp.toPx(), center = p)
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = with(density) { plotLeft.toDp() }, end = PlotEndPad, top = 4.dp)) {
            Text(startLabel, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(endLabel, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private val PlotEndPad = 10.dp
