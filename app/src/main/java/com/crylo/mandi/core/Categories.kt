package com.crylo.mandi.core

/** Groups on a market's commodity list, in the order they are shown. */
enum class Category { VEGETABLES, FRUITS, CEREALS, PULSES, OILSEEDS, SPICES, FLOWERS, OTHER }

/**
 * Which group a commodity is listed under on the market screen.
 *
 * Keyed by [CommodityNames.baseName], so "Paddy(Common)" and "Paddy(Basmati)" both land
 * on "paddy". Agmarknet has no category field in this dataset, so the table is curated
 * from the names the published files actually carry; a name not listed goes to
 * [Category.OTHER] rather than guessed at. Spellings are Agmarknet's own ("Raddish",
 * "Cucumbar", "Snakeguard"), which is why some look wrong.
 */
object Categories {
    fun of(commodity: String): Category =
        BY_FULL_NAME[commodity.lowercase().replace(Regex("\\s+"), "")]
            ?: BY_BASE[CommodityNames.baseName(commodity)]
            ?: Category.OTHER

    /** Rows under their groups, in [Category] order, each keeping the order it was given. */
    fun group(rows: List<PriceRow>): List<Pair<Category, List<PriceRow>>> =
        rows.groupBy { of(it.key.commodity) }.toSortedMap().toList()

    // A few names where the bracket is what decides the group. Dry ginger is sold as a
    // spice and green ginger as a vegetable; cowpea is a fresh pod in most markets but a
    // dry pulse when reported as Lobia.
    private val BY_FULL_NAME = mapOf(
        "ginger(dry)" to Category.SPICES,
        "cowpea(lobia/karamani)" to Category.PULSES,
    )

    private val VEGETABLES = listOf(
        "tomato", "brinjal", "green chilli", "potato", "onion", "onion green", "bhindi",
        "ladies finger", "bottle gourd", "bitter gourd", "cabbage", "pumpkin", "sweet pumpkin",
        "cauliflower", "raddish", "radish", "banana - green", "carrot", "snakeguard", "snake gourd",
        "ridgeguard", "ridge gourd", "amaranthus", "amranthas red", "ginger", "coriander",
        "drumstick", "cluster beans", "guar", "duster beans", "ashgourd", "ash gourd", "beetroot",
        "cucumbar", "cucumber", "wild cucumber", "green avare", "mint", "beans", "french beans",
        "indian beans", "surat beans", "sem", "elephant yam", "yam", "chow chow", "seemebadnekai",
        "garlic", "capsicum", "chilly capsicum", "thondekai", "sweet potato", "tapioca", "colacasia",
        "taro", "knool khol", "cowpea", "alsandikai", "thogrikai", "field bean", "sweet corn",
        "baby corn", "mushroom", "spinach", "palak", "green peas", "peas wet", "pea pod/pea cod/हरी मटर",
        "peas cod", "little gourd", "pointed gourd", "parval", "turnip", "methi", "tinda",
        "round gourd", "leafy vegetable", "other green and fresh vegetables", "squash",
        "spiny gourd / kartali", "sponge gourd", "long melon", "lettuce", "brocoli", "broccoli",
        "celery", "leek", "parsley", "zucchini", "bunch beans", "curry leaf", "dill", "sorrel",
        "lotus stem", "banana flower", "banana stem", "plantain", "raw banana", "coccinia",
        "kovai", "gherkin", "suran", "arbi",
    )

    private val FRUITS = listOf(
        "banana", "coconut", "tender coconut", "lemon", "lime", "papaya", "guava", "mango", "apple",
        "amla", "mousambi", "pomegranate", "chikoos", "sapota", "pineapple", "water melon",
        "grapes", "orange", "custard apple", "seetapal", "karbuja", "musk melon", "persimon",
        "jack fruit", "pear", "kinnow", "plum", "ber", "peach", "fig", "dragon fruit", "litchi",
        "strawberry", "kiwi fruit", "cherry", "apricot", "jamun", "bael", "star fruit",
        "passion fruit", "avocado", "chakotha", "mangosteen", "wood apple", "water chestnut",
        "phalsa", "cashewnuts", "almond", "walnut", "pista", "dry grapes", "dry fruits", "dates",
        "raisins", "mandarin", "sweet lime",
    )

    private val CEREALS = listOf(
        "wheat", "paddy", "rice", "maize", "bajra", "jowar", "barley", "ragi", "wheat atta",
        "maida atta", "beaten rice", "foxtail millet", "kodo millet", "little millet",
        "proso millet", "barnyard millet", "millets", "hybrid cumbu", "sajje", "navane", "varagu",
        "same/savi", "thinai", "buckwheat", "suji", "broken rice", "puffed rice",
    )

    private val PULSES = listOf(
        "bengal gram", "bengal gram dal", "black gram", "black gram dal", "green gram",
        "green gram dal", "red gram/arhar/tur", "red gram split/arhar dal/tur dal", "arhar",
        "arhar dal", "lentil", "masur dal", "kabuli chana", "gram raw", "moath dal", "moth",
        "field pea", "peas", "white peas", "kulthi", "horse gram", "lak", "rajgir", "avare dal",
        "mataki", "lobia", "alasande gram",
    )

    private val OILSEEDS = listOf(
        "groundnut", "ground nut seed", "groundnut pods", "mustard", "indian colza", "sesamum",
        "soyabean", "sunflower/sunflower seed", "sunflower", "castor seed", "copra", "coconut seed",
        "linseed", "safflower", "niger seed", "toria", "taramira", "cotton seed", "neem seed",
        "mustard oil", "coconut oil", "groundnut oil", "gingelly oil", "sesame oil", "soyabean oil",
        "sunflower oil", "castor oil",
    )

    private val SPICES = listOf(
        "dry chillies", "chili red", "red chilli", "black pepper", "pepper garbled",
        "pepper ungarbled", "cummin seed", "jeera", "corriander seed", "coriander seed", "turmeric",
        "methi seeds", "ajwan", "cardamoms", "large cardamom", "big cardamom", "small cardamom",
        "cloves", "nutmeg", "mace", "cinnamon", "dalchini", "soanf", "fennel", "tamarind fruit",
        "tamarind seed", "kalonji", "asalia", "poppy seeds", "dry ginger", "isabgul",
    )

    private val FLOWERS = listOf(
        "rose", "marigold", "jasmine", "kakada", "tube rose", "tube flower", "chrysanthemum",
        "kanakambra", "crossandra", "lilly", "lily", "gladiolus cut flower", "gladiolus bulb",
        "carnation", "gerbera", "daila", "champa", "lotus", "orchid", "anthorium", "aster",
        "sevanti", "golden rod", "mallige", "kanakambaram", "button rose",
    )

    private val BY_BASE: Map<String, Category> = buildMap {
        listOf(
            Category.VEGETABLES to VEGETABLES,
            Category.FRUITS to FRUITS,
            Category.CEREALS to CEREALS,
            Category.PULSES to PULSES,
            Category.OILSEEDS to OILSEEDS,
            Category.SPICES to SPICES,
            Category.FLOWERS to FLOWERS,
        ).forEach { (category, names) ->
            names.forEach { name ->
                // A name in two lists would silently take the later group; fail loudly instead.
                check(put(name, category) == null) { "$name is listed twice" }
            }
        }
    }
}
