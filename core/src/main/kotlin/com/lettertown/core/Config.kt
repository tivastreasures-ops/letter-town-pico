package com.lettertown.core

/** The game's numbers. Same values as CFG in source-webxr/rules/game.js (Round 8, R8-24). */
object Cfg {
    const val START_COINS = 100
    const val PLOTS = 8
    const val STARTERS = 4
    const val HARVESTS_PER_SEED = 5
    const val GROW_SECS = 240.0
    const val WATER_BOOST = 2.0
    const val PRACTICE_GROW_SECS = 16.0
    const val FLOWER_CAP = 15
    val SEED_PRICE = mapOf("common" to 5, "uncommon" to 7, "rare" to 10)
    val PACK_PRICE = mapOf("common" to 20, "uncommon" to 30, "rare" to 45)
    const val SUPERGROW_PRICE = 4
    const val MIN_WORD_LEN = 3
    val LETTER_VALUE = mapOf("common" to 1, "uncommon" to 2, "rare" to 3)
    const val PAY_REPEAT = 1
    const val PAY_FRESH = 2
    const val PAY_CART = 2
    const val PAY_REQUEST = 3
    const val PAY_BOUQUET = 2
    val LETTERS = linkedMapOf("common" to "EAIONRTLSU", "uncommon" to "DGBCMPFHVWY", "rare" to "KJXQZ")
    /** For each seed tier: the chance its letter is common / uncommon / rare. */
    val SEED_LETTER_ODDS = mapOf(
        "common" to Triple(0.8, 0.2, 0.0),
        "uncommon" to Triple(0.35, 0.6, 0.05),
        "rare" to Triple(0.15, 0.45, 0.4),
    )
    val SPECIES = listOf(
        "chrysanthemum", "kopsia", "jonquil", "marigold", "zinnia", "rose", "peony",
        "lily", "daisy", "buttercup", "flax", "plumeria", "violet", "sunflower",
    )
    private val SIX = listOf("black", "blue", "pink", "purple", "white", "yellow")
    val FLOWER_COLORS = mapOf("rose" to SIX, "daisy" to SIX, "peony" to SIX, "lily" to listOf("pink", "purple"))
    const val COMM_GROW_MULT = 3.0
    val COMM_NEIGHBOR_MINS = 25 to 70
    const val WORD_SALE_SECS = 75L
    const val FLOWER_SALE_SECS = 110L
    const val TUTORIAL_SALE_SECS = 6L
    const val CART_SHOWN = 6
    const val FLOWER_SLOTS = 6
    const val PRACTICE_COINS = 20
    val REQUEST_WORDS = listOf(
        "tea", "hat", "sun", "rose", "nest", "lamp", "bell", "seed", "rain", "star",
        "tree", "bird", "cake", "door", "moon", "leaf",
    )
    /** Words that become things for the home when crafted (matches the storybook item art). */
    val ITEMS = listOf(
        "bed", "book", "bread", "cabinet", "chair", "clothes", "coffee", "cup", "curtain", "desk", "egg",
        "floor", "game", "lamp", "mug", "oven", "pan", "pasta", "pen", "pencil", "pillow", "plate", "rack",
        "refrigerator", "shelf", "sink", "stove", "table", "window",
    )
    val HOME_SLOTS = mapOf("big" to 6, "small" to 3)

    /** The approved tier list: one list for the whole game. */
    val SPECIES_BY_TIER = linkedMapOf(
        "common" to listOf("rose", "daisy", "peony"),
        "uncommon" to listOf("lily", "sunflower", "buttercup", "marigold", "plumeria", "violet", "chrysanthemum"),
        "rare" to listOf("flax", "jonquil", "kopsia", "zinnia"),
    )
    val TIER_OF: Map<String, String> = SPECIES_BY_TIER.flatMap { (t, l) -> l.map { it to t } }.toMap()
    val TIERS = listOf("common", "uncommon", "rare")
    val BUD_COLOR = mapOf(
        "buttercup" to "yellow", "chrysanthemum" to "pink", "flax" to "blue", "jonquil" to "yellow",
        "kopsia" to "white", "marigold" to "yellow", "plumeria" to "pink", "sunflower" to "yellow",
        "violet" to "purple", "zinnia" to "pink",
    )
    val REQUEST_PEOPLE = listOf("Hudson", "Snowy", "Merry", "Kit", "Phineas", "Mayor Ren")
    val STARTER = mapOf(
        "adjective" to listOf("bright", "tiny", "sleepy", "golden", "silly", "gentle", "cozy", "brave", "sparkly", "curious"),
        "noun" to listOf("lantern", "bridge", "kitten", "teapot", "feather", "pumpkin", "compass", "umbrella", "biscuit", "moon"),
        "verb" to listOf("dance", "giggle", "wander", "sparkle", "whisper", "bounce", "bake", "wave", "sing", "twirl"),
        "plural_noun" to listOf("lanterns", "pebbles", "pancakes", "ribbons", "acorns", "bubbles", "buttons", "snowflakes"),
    )
}
