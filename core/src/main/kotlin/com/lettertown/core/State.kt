package com.lettertown.core

import kotlinx.serialization.Serializable

/** The save. Same shape as the web build's save (version 1), so the rules read the same way. */

@Serializable
data class Plant(
    var species: String,
    var color: String? = null,
    var tier: String = "common",
    var stage: Int = 0,          // 0 seed, 1 sprout, 2 bloom
    var progress: Double = 0.0,
    var watered: Boolean = false,
    var boost: Boolean = false,
    var left: Int = Cfg.HARVESTS_PER_SEED,
)

@Serializable data class Plot(var plant: Plant? = null)
@Serializable data class WordItem(val id: Int, val w: String, val value: Int)
@Serializable data class Bouquet(val id: Int, val size: Int, val value: Int, val used: Map<String, Int>)
@Serializable data class WordCart(val items: MutableList<WordItem> = mutableListOf(), var cashbox: Int = 0, var nextAt: Long = 0)
@Serializable data class FlowerCart(val items: MutableList<Bouquet> = mutableListOf(), var nextAt: Long = 0, var earned: Int = 0)

/** One set of belongings: the real game, or the practice set used by lessons. */
@Serializable
data class Pouch(
    var coins: Int,
    val seeds: MutableMap<String, Int> = mutableMapOf("common" to 0, "uncommon" to 0, "rare" to 0),
    val pk: MutableMap<String, Int> = mutableMapOf(),          // named flower seed packets
    var doses: Int = 0,                                         // Super Grow
    val plots: MutableList<Plot> = mutableListOf(),
    val bank: MutableMap<String, Int> = mutableMapOf(),         // letter tiles
    val flowers: MutableMap<String, Int> = mutableMapOf(),
    val basket: MutableMap<String, Int> = mutableMapOf(),
    val words: MutableList<WordItem> = mutableListOf(),
    val bouquets: MutableList<Bouquet> = mutableListOf(),
    val wordCart: WordCart = WordCart(),
    val flowerCart: FlowerCart = FlowerCart(),
    val sold: MutableMap<String, Int> = mutableMapOf(),
    val flowerTier: MutableMap<String, String> = mutableMapOf(),
    var lastAt: Long? = null,
    var practice: Boolean = false,
)

@Serializable data class Comm(val plots: MutableList<Plot>, var lastAt: Long? = null, var nextAt: Long = 0)
@Serializable data class Request(val id: Int, val who: String, val word: String, val pay: Int)
@Serializable data class JournalEntry(val id: String, val at: Long, val text: String)
@Serializable data class StoryRecord(val at: Long, val picks: Map<Int, String>, val text: List<String>)

@Serializable
data class Home(
    var cottage: String? = null,
    var gift: String? = null,
    val storage: MutableList<String> = mutableListOf(),
    val placed: MutableMap<String, String> = mutableMapOf(),
    val wall: MutableMap<String, String?> = mutableMapOf("big" to null, "small" to null),
    val floor: MutableMap<String, String?> = mutableMapOf("big" to null, "small" to null),
)

@Serializable
data class MadLib(
    val picks: MutableMap<Int, String> = mutableMapOf(),
    val stories: MutableList<StoryRecord> = mutableListOf(),
    var restored: Boolean = false,
    var nudged: Boolean = false,
)

@Serializable
data class Mini(
    val done: MutableMap<String, Int> = mutableMapOf(),
    val offered: MutableMap<String, Boolean> = mutableMapOf(),
    val picks: MutableMap<Int, String> = mutableMapOf(),
    val stories: MutableList<StoryRecord> = mutableListOf(),
)

@Serializable data class Gifts(val given: MutableMap<String, String> = mutableMapOf(), var sales: Int = 0)

@Serializable
data class Settings(
    var text: Double = 1.0, var volume: Double = 0.9, var mute: Boolean = false,
    var tableDrop: Double = 0.45, var reach: Double = 0.62, var auto: Boolean = true,
    var boardDist: Double = 0.95, var boardHeight: Double = 0.6, var boardScale: Double = 1.0,
    var pinch: Double = 1.0, var poke: Boolean = true, var toolX: Double = 0.5, var adjusted: Boolean = false,
)

@Serializable
data class GameState(
    val v: Int = 1,
    var name: String = "",
    val createdAt: Long,
    var lastSeen: Long,
    val real: Pouch,
    val practice: Pouch,
    var usePractice: Boolean = false,
    val discovered: MutableMap<String, String> = mutableMapOf(),
    val lessons: MutableMap<String, Boolean> = mutableMapOf(),
    var tutorialDone: Boolean = false,
    var lessonStep: Int = 0,
    var lesson: String? = null,
    val home: Home = Home(),
    val madlib: MadLib = MadLib(),
    val journal: MutableList<JournalEntry> = mutableListOf(),
    val requests: MutableList<Request> = mutableListOf(),
    var nextId: Int = 1,
    val done: MutableMap<String, Int> = mutableMapOf(),
    val mini: Mini = Mini(),
    val gifts: Gifts = Gifts(),
    val comm: Comm,
    val settings: Settings = Settings(),
) {
    /** The belongings in use right now: practice during a lesson, otherwise the real ones. */
    val pouch: Pouch get() = if (usePractice) practice else real
}

/** What an action did. ok=false means nothing changed. */
data class Result(
    val ok: Boolean,
    val msg: String,
    val code: String? = null,
    val letters: List<String> = emptyList(),
    val species: String? = null,
    val freed: Boolean = false,
    val pay: Int = 0,
    val fresh: Boolean = false,
    val coins: Int = 0,
    val item: WordItem? = null,
    val kinds: String = "",
    val bouquet: Bouquet? = null,
    val first: Boolean = false,
)

/** What happened while time moved forward (blooms and cart sales). */
data class AdvanceEvents(
    var bloomed: Int = 0,
    val wordSales: MutableList<WordItem> = mutableListOf(),
    val flowerSales: MutableList<Bouquet> = mutableListOf(),
    var practiceSale: WordItem? = null,
)
