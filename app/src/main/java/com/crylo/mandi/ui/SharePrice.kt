package com.crylo.mandi.ui

import android.content.Context
import android.content.Intent
import com.crylo.mandi.R
import com.crylo.mandi.core.CommodityNames
import com.crylo.mandi.core.Money
import com.crylo.mandi.core.PriceRow

/**
 * A price as a short text for forwarding, mostly on WhatsApp, where mandi prices travel
 * in rural India. Plain text with no link: it reads the same in any chat app, and the
 * last line says where it came from.
 *
 * ```
 * Onion (कांदा) · Red · FAQ
 * Lasalgaon, Nashik, Maharashtra
 * ₹1,993/qtl (₹19.93/kg) · 10 Nov
 * Min ₹1,800 · Max ₹2,100
 * via Mandi app
 * ```
 *
 * The local name is the one the screen shows ([commodityLabel]): the sender's language, or
 * the market's state's when the app is in English. A forward mostly goes to people near the
 * sender, so either is a fair guess at what the reader reads. The district and state are in
 * the sender's language too when it is Indian ("Lasalgaon, नासिक, महाराष्ट्र"), the market in
 * English, as on screen ([PlaceNames][com.crylo.mandi.core.PlaceNames]).
 */
fun shareText(context: Context, row: PriceRow): String {
    val key = row.key
    val language = context.resources.configuration.locales[0].language
    val name = CommodityNames.localFor(key.commodity, key.stateSlug, language)
        ?.let { context.getString(R.string.share_commodity, key.commodity, it) }
        ?: key.commodity
    return listOf(
        listOf(name, key.variety, key.grade).filter { it.isNotBlank() }.joinToString(" · "),
        placeLine(context, key, language),
        context.getString(R.string.share_price, Money.quintal(row.modal), Money.kg(row.modal), formatDay(row.arrival)),
        context.getString(R.string.share_range, Money.quintal(row.min), Money.quintal(row.max)),
        context.getString(R.string.share_via),
    ).joinToString("\n")
}

/** Opens the system share sheet. ACTION_SEND needs no permission and no app to be named. */
fun sharePrice(context: Context, row: PriceRow) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText(context, row))
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
}
