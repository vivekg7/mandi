package com.crylo.mandi.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * True when the phone's text size is 150% or more. Many people who use the app are older and
 * raise it. Layouts that put a label beside its value check this and stack them instead; price
 * rows measure instead (see [PriceBeside]), since their problem isn't only the text size.
 */
@Composable
fun largeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

private const val LARGE_TEXT_SCALE = 1.5f

/**
 * A row's details with its price beside them, or under them when the price would take more
 * than [PRICE_SHARE] of the width.
 *
 * With the price always beside, two things squeezed the details to a few letters: a large
 * system text size (at 200% "Bottle gourd" became "Bottle …" and a market "APMC Pun…"), and the
 * unit in languages that spell out quintal (Tamil's "₹2,850/குவிண்டால்" took two-thirds of a
 * card at normal size). Measuring the price catches both, and any language added later, where a
 * font-scale threshold would catch only the first. Under the details, both get the full width.
 *
 * [price] is told how to align its lines: to the end beside the details, to the start under them.
 */
@Composable
fun PriceBeside(
    modifier: Modifier = Modifier,
    gap: Dp = 12.dp,
    details: @Composable () -> Unit,
    price: @Composable (Alignment.Horizontal) -> Unit,
) {
    SubcomposeLayout(modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val width = constraints.maxWidth
        val gapPx = gap.roundToPx()
        val beside = subcompose(Slot.PriceBeside) { Column(horizontalAlignment = Alignment.End) { price(Alignment.End) } }
            .map { it.measure(loose) }
        val priceWidth = beside.maxOfOrNull { it.width } ?: 0
        if (!constraints.hasBoundedWidth || priceWidth <= width * PRICE_SHARE) {
            val detailWidth = if (constraints.hasBoundedWidth) (width - priceWidth - gapPx).coerceAtLeast(0) else constraints.maxWidth
            val shown = subcompose(Slot.Details) { Column { details() } }.map { it.measure(loose.copy(maxWidth = detailWidth)) }
            val detailsHeight = shown.sumOf { it.height }
            val priceHeight = beside.sumOf { it.height }
            val height = max(detailsHeight, priceHeight)
            val layoutWidth = if (constraints.hasBoundedWidth) width else (shown.maxOfOrNull { it.width } ?: 0) + gapPx + priceWidth
            layout(layoutWidth, height) {
                var y = (height - detailsHeight) / 2
                shown.forEach { it.place(0, y); y += it.height }
                y = (height - priceHeight) / 2
                beside.forEach { it.place(layoutWidth - it.width, y); y += it.height }
            }
        } else {
            val shown = subcompose(Slot.Details) { Column { details() } }.map { it.measure(loose) }
            val under = subcompose(Slot.PriceUnder) { Column { price(Alignment.Start) } }.map { it.measure(loose) }
            val top = 4.dp.roundToPx()
            val height = shown.sumOf { it.height } + top + under.sumOf { it.height }
            layout(width, height) {
                var y = 0
                shown.forEach { it.place(0, y); y += it.height }
                y += top
                under.forEach { it.place(0, y); y += it.height }
            }
        }
    }
}

private enum class Slot { PriceBeside, Details, PriceUnder }

/** Above this share of the row, the price goes under the details. */
private const val PRICE_SHARE = 0.45f
