package com.crylo.mandi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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

/**
 * The detail screen's 30-day trend: the price of the selected day (the latest by
 * default), a chart with a rupee scale that can be tapped or dragged, and the dates and
 * the range under it.
 */
@Composable
internal fun TrendCard(vm: MandiViewModel, key: SeriesKey) {
    val values = vm.historyFor(key)
    val days = vm.historyDays(key)
    val summary = TrendSummary.of(values)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.trend_title), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            if (summary == null) {
                Text(
                    stringResource(R.string.trend_not_enough),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            fun day(index: Int) = days.getOrNull(index)?.let(::formatDay).orEmpty()
            fun price(value: Double) = Money.quintal(value)

            var selected by remember(values) { mutableIntStateOf(summary.lastIndex) }
            // Above the chart rather than beside the marker, where the finger would hide it.
            Text(
                stringResource(
                    R.string.trend_selected,
                    day(selected),
                    stringResource(R.string.per_quintal, price(values[selected] ?: summary.last)),
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            val reportedText = pluralStringResource(R.plurals.trend_reported_of, days.size, summary.reported.toString(), days.size.toString())
            val description = stringResource(
                R.string.trend_chart_description,
                price(summary.first), day(summary.firstIndex),
                price(summary.last), day(summary.lastIndex),
                price(summary.low), price(summary.high),
            ) + " " + reportedText
            TrendChart(
                values,
                summary,
                selected,
                onSelect = { selected = it },
                description = description,
                startLabel = day(summary.firstIndex),
                endLabel = day(summary.lastIndex),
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
            if (summary.hasGaps) {
                Text(
                    stringResource(R.string.trend_gap_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Modal price with a rupee scale on the left and a dot on every reported day. Days with
 * no report are bridged with a dashed line, so the trend reads through a holiday or a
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
            points.forEach { (_, p) -> drawCircle(line, radius = 3.dp.toPx(), center = p) }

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
