package com.crylo.mandi.core

import java.time.LocalDate
import kotlin.math.roundToLong

/** Which of a crop's two MSP rates a figure is, for the crops that have two. */
enum class MspKind {
    PADDY_COMMON,
    PADDY_GRADE_A,
    JOWAR_HYBRID,
    JOWAR_MALDANDI,
    COTTON_MEDIUM_STAPLE,
    COTTON_LONG_STAPLE,
}

/**
 * The Minimum Support Price that applies to one report, in rupees per quintal.
 *
 * [kind] is set for crops with two rates. [assumed] means the report's variety and grade
 * did not say which rate applies, so this is the lower one: comparing against the lower
 * rate can miss a below-MSP price, but never flags one that isn't.
 */
data class MspPrice(val season: String, val perQuintal: Int, val kind: MspKind? = null, val assumed: Boolean = false) {
    /** Whole rupees the modal price is below the MSP, or `null` when it is not below. */
    fun shortfall(modal: Double): Long? = (perQuintal - modal.roundToLong()).takeIf { it > 0 }
}

/**
 * MSPs announced by the Government of India, bundled because they change once a year and
 * the app has no server to ask. Only figures checked against the PIB press release are
 * here, since a wrong MSP is worse than none. Copra and raw jute also have an MSP, but it
 * is announced separately, for a calendar year, and they are left out until checked.
 *
 * Each season applies over its marketing season, picked by the report's arrival date:
 * Kharif from October to September, Rabi from April to March. Outside every listed
 * season the lookup returns nothing, so an app that has not been updated stops showing
 * an MSP rather than show last year's as current.
 */
object Msp {
    fun lookup(commodity: String, variety: String, grade: String, arrival: LocalDate): MspPrice? {
        val crop = Crop.of(commodity, variety) ?: return null
        val season = SEASONS.firstOrNull { arrival >= it.from && arrival <= it.until && crop in it.rates }
            ?: return null
        val rate = season.rates.getValue(crop)
        val tiers = crop.tiers
        if (rate.higher == null || tiers == null) return MspPrice(season.label, rate.lower)
        // Only the variety and grade can say which rate: the commodity name
        // "Paddy(Dhan)(Common)" says "common" to mean not basmati, not the MSP grade.
        val text = "$variety $grade".lowercase()
        return when {
            tiers.higherWords.containsMatchIn(text) -> MspPrice(season.label, rate.higher, tiers.higher)
            tiers.lowerWords.containsMatchIn(text) -> MspPrice(season.label, rate.lower, tiers.lower)
            else -> MspPrice(season.label, rate.lower, tiers.lower, assumed = true)
        }
    }

    private class Tiers(val lower: MspKind, val higher: MspKind, val lowerWords: Regex, val higherWords: Regex)

    /**
     * Crops with an MSP, keyed by [CommodityNames.baseName] of the Agmarknet name:
     * "Paddy(Dhan)(Common)" → paddy, "Arhar (Tur/Red Gram)(Whole)" → arhar,
     * "Bengal Gram(Gram)(Whole)" → bengal gram. Processed forms have their own names
     * ("Arhar Dal(Tur Dal)", "Wheat Atta", "Mustard Oil") and so never match.
     * [excluded] words in the name or variety mark produce the MSP does not cover.
     */
    private enum class Crop(val names: Set<String>, val excluded: List<String> = emptyList(), val tiers: Tiers? = null) {
        // Basmati has no MSP; it is traded far above it, and flagging against the
        // common rate would mean nothing.
        PADDY(
            setOf("paddy"),
            listOf("basmati"),
            Tiers(MspKind.PADDY_COMMON, MspKind.PADDY_GRADE_A, Regex("\\bcommon\\b"), Regex("\\bgrade[\\s-]*a\\b")),
        ),
        JOWAR(
            setOf("jowar"),
            tiers = Tiers(MspKind.JOWAR_HYBRID, MspKind.JOWAR_MALDANDI, Regex("\\bhybrid\\b"), Regex("\\bmaldandi\\b")),
        ),
        BAJRA(setOf("bajra")),
        RAGI(setOf("ragi")),
        MAIZE(setOf("maize")),
        TUR(setOf("arhar")),
        MOONG(setOf("green gram")),
        URAD(setOf("black gram")),
        // The MSP is for pods in shell; split kernels are a different product.
        GROUNDNUT(setOf("groundnut"), listOf("split", "kernel")),
        SUNFLOWER(setOf("sunflower", "sunflower seed")),
        // The MSP is for yellow soybean only.
        SOYBEAN(setOf("soyabean", "soybean"), listOf("black")),
        SESAMUM(setOf("sesamum")),
        NIGERSEED(setOf("niger seed", "nigerseed")),
        // The MSP is for kapas (unginned seed cotton), which is what mandis trade; lint
        // is the ginned fibre at several times the price. Agmarknet varieties are mostly
        // cultivar names ("H-4(A) 27mm FIne", "Bunny"), so the staple is rarely stated.
        COTTON(
            setOf("cotton", "kapas"),
            listOf("lint"),
            Tiers(MspKind.COTTON_MEDIUM_STAPLE, MspKind.COTTON_LONG_STAPLE, Regex("\\bmedium staple\\b"), Regex("\\blong staple\\b")),
        ),
        WHEAT(setOf("wheat")),
        BARLEY(setOf("barley")),
        GRAM(setOf("bengal gram")),
        LENTIL(setOf("lentil")),
        MUSTARD(setOf("mustard")),
        SAFFLOWER(setOf("safflower")),
        ;

        companion object {
            private val byName = entries.flatMap { crop -> crop.names.map { it to crop } }.toMap()

            fun of(commodity: String, variety: String): Crop? {
                val crop = byName[CommodityNames.baseName(commodity)] ?: return null
                val text = "$commodity $variety".lowercase()
                return crop.takeIf { c -> c.excluded.none { it in text } }
            }
        }
    }

    /** One rate, or two where the crop has two ([higher] for Grade A, Maldandi, long staple). */
    private class Rate(val lower: Int, val higher: Int? = null)

    private class Season(val label: String, val from: LocalDate, val until: LocalDate, val rates: Map<Crop, Rate>)

    private fun kharif(label: String, startYear: Int, rates: Map<Crop, Rate>) =
        Season(label, LocalDate.of(startYear, 10, 1), LocalDate.of(startYear + 1, 9, 30), rates)

    private fun rabi(label: String, startYear: Int, rates: Map<Crop, Rate>) =
        Season(label, LocalDate.of(startYear, 4, 1), LocalDate.of(startYear + 1, 3, 31), rates)

    private val SEASONS = listOf(
        // Kharif Marketing Season 2025-26. Cabinet decision of 28 May 2025:
        // https://www.pib.gov.in/PressReleasePage.aspx?PRID=2131983
        kharif(
            "2025-26", 2025,
            mapOf(
                Crop.PADDY to Rate(2369, 2389),
                Crop.JOWAR to Rate(3699, 3749),
                Crop.BAJRA to Rate(2775),
                Crop.RAGI to Rate(4886),
                Crop.MAIZE to Rate(2400),
                Crop.TUR to Rate(8000),
                Crop.MOONG to Rate(8768),
                Crop.URAD to Rate(7800),
                Crop.GROUNDNUT to Rate(7263),
                Crop.SUNFLOWER to Rate(7721),
                Crop.SOYBEAN to Rate(5328),
                Crop.SESAMUM to Rate(9846),
                Crop.NIGERSEED to Rate(9537),
                Crop.COTTON to Rate(7710, 8110),
            ),
        ),
        // Kharif Marketing Season 2026-27. Cabinet decision of 13 May 2026:
        // https://www.pib.gov.in/PressReleasePage.aspx?PRID=2260617
        kharif(
            "2026-27", 2026,
            mapOf(
                Crop.PADDY to Rate(2441, 2461),
                Crop.JOWAR to Rate(4023, 4073),
                Crop.BAJRA to Rate(2900),
                Crop.RAGI to Rate(5205),
                Crop.MAIZE to Rate(2410),
                Crop.TUR to Rate(8450),
                Crop.MOONG to Rate(8780),
                Crop.URAD to Rate(8200),
                Crop.GROUNDNUT to Rate(7517),
                Crop.SUNFLOWER to Rate(8343),
                Crop.SOYBEAN to Rate(5708),
                Crop.SESAMUM to Rate(10346),
                Crop.NIGERSEED to Rate(10052),
                Crop.COTTON to Rate(8267, 8667),
            ),
        ),
        // Rabi Marketing Season 2026-27. Cabinet decision of 1 October 2025:
        // https://www.pib.gov.in/PressReleasePage.aspx?PRID=2173566
        rabi(
            "2026-27", 2026,
            mapOf(
                Crop.WHEAT to Rate(2585),
                Crop.BARLEY to Rate(2150),
                Crop.GRAM to Rate(5875),
                Crop.LENTIL to Rate(7000),
                Crop.MUSTARD to Rate(6200),
                Crop.SAFFLOWER to Rate(6540),
            ),
        ),
        // Rabi Marketing Season 2027-28. Cabinet decision of 30 September 2026:
        // https://www.pib.gov.in/PressReleasePage.aspx?PRID=2316941
        rabi(
            "2027-28", 2027,
            mapOf(
                Crop.WHEAT to Rate(2610),
                Crop.BARLEY to Rate(2286),
                Crop.GRAM to Rate(5958),
                Crop.LENTIL to Rate(7390),
                Crop.MUSTARD to Rate(6613),
                Crop.SAFFLOWER to Rate(7215),
            ),
        ),
    )
}
