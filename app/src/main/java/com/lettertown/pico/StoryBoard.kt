package com.lettertown.pico

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lettertown.core.Cfg
import com.lettertown.core.Content
import com.lettertown.core.GameState
import com.lettertown.core.Rules
import com.lettertown.core.Words
import kotlinx.coroutines.delay

private enum class Page(val label: String) { GARDEN("Garden"), SPELL("Spell"), SHOP("Kit's Shop"), CARTS("Carts"), TOWN("Town"), STORY("Welcome Sign"), HOME("Home") }

private object Board {
    var page by mutableStateOf(Page.GARDEN)
    var word by mutableStateOf("")
    var bouquet by mutableStateOf(mapOf<String, Int>())
}

/** The story board: the same board the Quest build floats over the garden table, as a PICO window. */
@Composable
fun StoryBoard() {
    LaunchedEffect(Unit) { while (true) { delay(1000); GameStore.tick() } }
    @Suppress("UNUSED_VARIABLE") val v = GameStore.version   // redraw after every change
    val s = GameStore.state
    Column(
        Modifier.width(1500.dp).background(Look.page, RoundedCornerShape(28.dp)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (s == null) Welcome() else {
            TopBar(s)
            Across(8.dp) { Page.values().forEach { p -> Btn(p.label, "tab_${p.name.lowercase()}", color = if (Board.page == p) Look.green else Look.purple) { Board.page = p; cueFor(p) } } }
            Speech()
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (Board.page) {
                    Page.GARDEN -> Garden(s)
                    Page.SPELL -> Spell(s)
                    Page.SHOP -> Shop(s)
                    Page.CARTS -> Carts(s)
                    Page.TOWN -> Town(s)
                    Page.STORY -> Story(s)
                    Page.HOME -> Home(s)
                }
            }
        }
    }
}

private fun cueFor(p: Page) = when (p) {
    Page.GARDEN -> GameStore.say("M13")
    Page.SHOP -> GameStore.say("K10")
    Page.CARTS -> GameStore.say("P08")
    Page.TOWN -> GameStore.say("R19")
    Page.STORY -> GameStore.say("R12")
    Page.HOME -> GameStore.say("P09")
    Page.SPELL -> GameStore.say("P02")
}

@Composable
private fun Speech() {
    val line = GameStore.speaking
    val note = GameStore.note
    if (line == null && note.isBlank()) return
    Row(Modifier.fillMaxWidth().background(Look.card, RoundedCornerShape(18.dp)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (line != null) {
            val who = line.who.lowercase().let { if (it == "mayor") "mayor" else it }
            Pic("people/$who.png", 84.dp)
            Column(Modifier.width(1150.dp)) {
                Txt(line.who.lowercase().title().let { if (it == "Mayor") "Mayor Ren" else it }, 18.sp, Look.purple)
                Txt(line.text, 20.sp)
                if (note.isNotBlank()) Txt(note, 18.sp, Look.green)
            }
            Btn("Hush", "hush", color = Look.soft, size = 16.sp) { GameStore.hush() }
        } else Txt(note, 20.sp, Look.green)
    }
}

@Composable
private fun TopBar(s: GameState) {
    val g = s.pouch
    val ctx = LocalContext.current
    Across(18.dp) {
        Txt("Letter Town", 30.sp, Look.purple)
        Txt(if (s.name.isBlank()) "" else "· ${s.name}", 24.sp)
        Txt("Coins ${g.coins}", 22.sp)
        Txt("Letters ${Rules.bankCount(g.bank)}", 22.sp)
        Txt("Seeds ${Rules.seedTotal(g)}", 22.sp)
        Txt("Super Grow ${g.doses}", 22.sp)
        Btn(if (GardenView.open) "Close the 3D garden" else "Open the 3D garden", "toggle_garden", color = Look.green) { toggleGarden(ctx) }
    }
}

// ---------------- first visit ----------------
@Composable
private fun Welcome() {
    var step by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    LaunchedEffect(step) { GameStore.say(listOf("H01", "H02", "H03")[step.coerceAtMost(2)]) }
    Across(24.dp) {
        Pic("people/hudson.png", 260.dp)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Txt("Welcome to Letter Town", 40.sp, Look.purple)
            Speech()
            if (step < 2) Btn("Next", "welcome_next") { step++ }
            else {
                Txt("Your name for the town book: ${name.ifBlank { "…" }}", 26.sp)
                Grid(('A'..'Z').toList(), 13, 6.dp) { c -> Btn(c.toString(), "name_$c", size = 18.sp) { if (name.length < 14) name += if (name.isEmpty()) c else c.lowercaseChar() } }
                Across {
                    Btn("Erase", "name_erase", color = Look.soft) { name = name.dropLast(1) }
                    Btn("Start my town", "welcome_start", color = Look.green) { GameStore.newTown(name); GameStore.say("H04") }
                }
            }
        }
    }
}

// ---------------- the garden ----------------
private fun stagePic(pl: com.lettertown.core.Plant): String = when {
    pl.stage == 0 -> "blooms/pseed.png"
    pl.stage == 1 && pl.progress < 0.5 -> "blooms/psprout.png"
    pl.stage == 1 -> "blooms/pbud_${Rules.budColor(pl.species, pl.color)}.png"
    else -> "blooms/${pl.species}.png"
}

@Composable
private fun Garden(s: GameState) {
    val g = s.pouch
    Txt("Your garden: eight plots. Water makes a plant grow twice as fast. Each seed gives five harvests.", 20.sp, Look.soft)
    Grid(g.plots.indices.toList(), 4) { i ->
        val pl = g.plots[i].plant
        Card(Modifier.width(340.dp)) {
            Across {
                if (pl != null) Pic(stagePic(pl), 72.dp) else Pic("blooms/soil_tile.jpg", 72.dp)
                Column {
                    Txt("Plot ${i + 1}", 18.sp, Look.purple)
                    Txt(
                        when {
                            pl == null -> "Empty and ready for a seed"
                            pl.stage == 2 -> "${pl.species.title()} in bloom!"
                            else -> "${pl.species.title()} · ${if (pl.stage == 0) "seed" else "growing"}${if (pl.watered) " · watered" else ""}"
                        }, 18.sp,
                    )
                    if (pl != null) Txt("Harvests left ${pl.left}${if (pl.boost) " · Super Grow" else ""}", 16.sp, Look.soft)
                }
            }
            if (pl == null) {
                val keys = Rules.ownedSeedKeys(g)
                if (keys.isEmpty()) Txt("No seeds. Kit's shop sells them.", 16.sp, Look.soft)
                Grid(keys, 3, 6.dp) { k -> Btn("Plant ${k.title()}", "plant_${i}_$k", size = 16.sp, color = Look.green) { GameStore.act { Rules.plant(it, i, k) }?.let { if (it.ok) GameStore.say("M03") } } }
            } else Across(6.dp) {
                if (pl.stage == 2) Btn("Pick", "pick_$i", color = Look.rose) { GameStore.act { Rules.harvest(it, i, it.nextId) }?.let { r -> if (r.ok) GameStore.say(if (r.freed) "M16" else "M15") } }
                else {
                    Btn("Water", "water_$i", enabled = !pl.watered, size = 16.sp) { GameStore.act { Rules.water(it, i) } }
                    Btn("Super Grow", "super_$i", enabled = !pl.boost && g.doses > 0, size = 16.sp, color = Look.gold) { GameStore.act { Rules.superGrow(it, i) } }
                }
            }
        }
    }
}

// ---------------- spelling ----------------
@Composable
private fun Spell(s: GameState) {
    val g = s.pouch
    Txt("Tap letters to spell a word, then craft it. Rare letters are worth more.", 20.sp, Look.soft)
    Card(Modifier.fillMaxWidth()) {
        Across { Txt("Word: ", 26.sp); Txt(Board.word.ifBlank { "…" }, 34.sp, Look.purple) }
        val used = Board.word.groupingBy { it.toString() }.eachCount()
        val letters = g.bank.filter { it.value > 0 }.keys.sorted()
        Grid(letters, 13, 6.dp) { c ->
            val left = (g.bank[c] ?: 0) - (used[c] ?: 0)
            Btn("$c ×$left", "letter_$c", enabled = left > 0, size = 18.sp, color = when (Words.letterTier(c[0])) { "rare" -> Look.rose; "uncommon" -> Look.gold; else -> Look.purple }) { Board.word += c }
        }
        Across {
            Btn("Back", "word_back", color = Look.soft) { Board.word = Board.word.dropLast(1) }
            Btn("Clear", "word_clear", color = Look.soft) { Board.word = "" }
            Btn("Craft", "word_craft", enabled = Board.word.length >= Cfg.MIN_WORD_LEN, color = Look.green) {
                GameStore.act { Rules.craft(it, Board.word) }?.let { if (it.ok) { Board.word = ""; GameStore.say("P03") } }
            }
            if (Board.word.length >= Cfg.MIN_WORD_LEN) Txt("Worth ${Words.wordValue(Board.word)}", 18.sp, Look.soft)
        }
    }
    Txt("Word Inventory", 24.sp, Look.purple)
    if (g.words.isEmpty()) Txt("Nothing crafted yet.", 18.sp, Look.soft)
    Grid(g.words.toList(), 3) { w ->
        Card(Modifier.width(460.dp)) {
            Across {
                if (w.w in Cfg.ITEMS) Pic("items/${w.w}.png", 48.dp)
                Txt(w.w.uppercase(), 24.sp); Txt("worth ${w.value}", 16.sp, Look.soft)
            }
            Across(6.dp) {
                Btn("Sell now", "sell_${w.id}", size = 16.sp) { GameStore.act { Rules.sellNow(it, w.id) } }
                Btn("Word Cart", "stock_${w.id}", size = 16.sp, color = Look.green) { GameStore.act { Rules.stockWord(it, w.id, GameStore.now()) } }
                s.requests.firstOrNull { it.word == w.w }?.let { r -> Btn("Give to ${r.who}", "give_${w.id}", size = 16.sp, color = Look.rose) { GameStore.act { Rules.giveWord(it, w.id, r.id) } } }
            }
        }
    }
}

// ---------------- Kit's shop ----------------
@Composable
private fun Shop(s: GameState) {
    val g = s.pouch
    Across { Pic("people/kit.png", 90.dp); Txt("Mixed packets grow a surprise flower. Named packets grow that flower.", 20.sp, Look.soft) }
    Grid(Cfg.TIERS, 3) { t ->
        Card(Modifier.width(460.dp)) {
            Txt("${t.title()} seeds", 22.sp, Look.purple)
            Across(6.dp) {
                Btn("1 for ${Rules.price("seed:$t")}", "buy_seed_$t", enabled = g.coins >= Rules.price("seed:$t")!!, size = 16.sp) { buy(s, "seed:$t") }
                Btn("5-pack ${Rules.price("pack:$t")}", "buy_pack_$t", enabled = g.coins >= Rules.price("pack:$t")!!, size = 16.sp, color = Look.green) { buy(s, "pack:$t") }
            }
        }
    }
    Card(Modifier.width(460.dp)) {
        Txt("Super Grow: the next pick gives double letters", 20.sp)
        Btn("Buy for ${Cfg.SUPERGROW_PRICE}", "buy_supergrow", enabled = g.coins >= Cfg.SUPERGROW_PRICE, color = Look.gold) { buy(s, "supergrow") }
    }
    Txt("Flower packets", 24.sp, Look.purple)
    Grid(Cfg.SPECIES_BY_TIER.values.flatten(), 4) { sp ->
        Card(Modifier.width(340.dp)) {
            Across { Pic("seeds/${if (sp == "peony") "peony" else sp}.png", 64.dp); Column { Txt(sp.title(), 20.sp); Txt("${Cfg.TIER_OF[sp]} · you have ${g.pk[sp] ?: 0}", 16.sp, Look.soft) } }
            Across(6.dp) {
                Btn("1 for ${Rules.price("sp:$sp")}", "buy_sp_$sp", enabled = g.coins >= Rules.price("sp:$sp")!!, size = 16.sp) { buy(s, "sp:$sp") }
                Btn("5 for ${Rules.price("sp5:$sp")}", "buy_sp5_$sp", enabled = g.coins >= Rules.price("sp5:$sp")!!, size = 16.sp, color = Look.green) { buy(s, "sp5:$sp") }
            }
        }
    }
}

private fun buy(s: GameState, item: String) {
    GameStore.act { Rules.buy(it, item) }?.let { GameStore.say(if (it.ok) "K12" else "K13") }
}

// ---------------- carts and bouquets ----------------
@Composable
private fun Carts(s: GameState) {
    val g = s.pouch
    Across(18.dp) {
        Card(Modifier.width(700.dp)) {
            Across { Pic("scene/word_cart.png", 90.dp); Txt("Word Cart", 26.sp, Look.purple) }
            Txt(if (g.wordCart.items.isEmpty()) "Empty. Stock crafted words from the Spell page." else "On the cart: " + g.wordCart.items.joinToString { "${it.w.uppercase()} (${it.value})" }, 18.sp)
            Across { Txt("Cashbox ${g.wordCart.cashbox}", 22.sp); Btn("Collect", "collect", enabled = g.wordCart.cashbox > 0, color = Look.gold) { GameStore.act { Rules.collect(it) } } }
        }
        Card(Modifier.width(700.dp)) {
            Across { Pic("scene/flower_cart.png", 90.dp); Txt("Flower Cart", 26.sp, Look.purple) }
            Txt(if (g.flowerCart.items.isEmpty()) "Empty. Make a bouquet below." else "On the cart: " + g.flowerCart.items.joinToString { "bouquet of ${it.size} (${it.value})" }, 18.sp)
            Txt("Earned so far ${g.flowerCart.earned}", 18.sp, Look.soft)
        }
    }
    Txt("Cut flowers (${Rules.flowerTotal(g)})", 24.sp, Look.purple)
    val have = (g.flowers.keys + g.basket.keys).filter { (g.flowers[it] ?: 0) + (g.basket[it] ?: 0) > 0 }.distinct().sorted()
    if (have.isEmpty()) Txt("Pick blooms in the garden to collect cut flowers.", 18.sp, Look.soft)
    Grid(have, 4) { sp ->
        val n = (g.flowers[sp] ?: 0) + (g.basket[sp] ?: 0); val chosen = Board.bouquet[sp] ?: 0
        Card(Modifier.width(340.dp)) {
            Across { Pic("blooms/$sp.png", 56.dp); Txt("${sp.title()} ×$n", 20.sp) }
            Across(6.dp) {
                Btn("−", "arr_less_$sp", enabled = chosen > 0, size = 18.sp, color = Look.soft) { Board.bouquet = Board.bouquet + (sp to chosen - 1) }
                Txt("$chosen", 22.sp)
                Btn("+", "arr_more_$sp", enabled = chosen < n && Board.bouquet.values.sum() < 9, size = 18.sp) { Board.bouquet = Board.bouquet + (sp to chosen + 1) }
            }
        }
    }
    Across {
        Btn("Arrange my bouquet", "arrange", enabled = Board.bouquet.values.sum() > 0, color = Look.rose) {
            GameStore.act { Rules.arrange(it, Board.bouquet.filterValues { n -> n > 0 }) }?.let { if (it.ok) Board.bouquet = emptyMap() }
        }
        listOf(3, 6, 9).forEach { n -> Btn("Quick bouquet of $n", "bouquet_$n", enabled = Rules.flowerTotal(g) >= n, color = Look.green) { GameStore.act { Rules.makeBouquet(it, n) } } }
    }
    if (g.bouquets.isNotEmpty()) {
        Txt("Bouquets ready", 24.sp, Look.purple)
        Grid(g.bouquets.toList(), 3) { b ->
            Card(Modifier.width(460.dp)) {
                Txt("Bouquet of ${b.size} · worth ${b.value}", 20.sp)
                Txt(b.used.entries.joinToString { "${it.value} ${it.key}" }, 16.sp, Look.soft)
                Btn("Put on the Flower Cart", "stock_bouquet_${b.id}", enabled = g.flowerCart.items.size < Cfg.FLOWER_SLOTS, color = Look.green) { GameStore.act { Rules.stockBouquet(it, b.id, GameStore.now()) } }
            }
        }
    }
}

// ---------------- town: requests and the community garden ----------------
@Composable
private fun Town(s: GameState) {
    Txt("Neighbors' requests: craft the word, then give it from the Spell page.", 22.sp, Look.purple)
    Grid(s.requests.toList(), 3) { r ->
        Card(Modifier.width(460.dp)) {
            val face = mapOf("Mayor Ren" to "mayor").getOrDefault(r.who, r.who.lowercase())
            Across { Pic("people/$face.png", 64.dp); Column { Txt(r.who, 20.sp, Look.purple); Txt("would like ${r.word.uppercase()}", 22.sp); Txt("pays ${r.pay}", 16.sp, Look.soft) } }
        }
    }
    Btn("New requests", "refresh_requests", enabled = s.requests.size < 3) { Rules.refreshRequests(s); GameStore.changed() }
    Txt("The community garden: twelve shared plots. Neighbors plant here too. Plants grow three times slower.", 22.sp, Look.purple)
    Grid(s.comm.plots.indices.toList(), 6) { i ->
        val pl = s.comm.plots[i].plant
        Card(Modifier.width(220.dp)) {
            if (pl != null) Pic(stagePic(pl), 56.dp)
            Txt(if (pl == null) "Empty" else if (pl.stage == 2) "${pl.species.title()} ready" else "${pl.species.title()} growing", 16.sp)
            when {
                pl == null -> Rules.ownedSeedKeys(s.real).firstOrNull()?.let { k -> Btn("Plant ${k.title()}", "cplant_$i", size = 14.sp, color = Look.green) { GameStore.act { Rules.commPlant(it, i, k) } } }
                pl.stage == 2 -> Btn("Pick", "cpick_$i", size = 14.sp, color = Look.rose) { GameStore.act { Rules.commPick(it, i) } }
                !pl.watered -> Btn("Water", "cwater_$i", size = 14.sp) { GameStore.act { Rules.commWater(it, i) } }
                else -> Txt("Watered", 14.sp, Look.soft)
            }
        }
    }
}

// ---------------- the Welcome Sign (the chapter's story) ----------------
@Composable
private fun Story(s: GameState) {
    val story = Content.story
    Across { Pic(if (s.madlib.restored) "scene/sign_restored.png" else "ui/quest_board.png", 150.dp); Column { Txt(story.title, 30.sp, Look.purple); Txt(if (s.madlib.restored) "The Welcome Sign shines again! You can tell the story again with new words." else "Fill every blank with a word you know to restore the Welcome Sign.", 20.sp) } }
    story.slots.forEach { slot ->
        Card(Modifier.fillMaxWidth()) {
            Across { Txt("${slot.id}. ${slot.prompt}", 20.sp, Look.purple); Txt(s.madlib.picks[slot.id]?.uppercase() ?: "___", 22.sp) }
            Grid(Rules.slotOptions(s, slot, true).take(16), 8, 6.dp) { w ->
                Btn(w, "slot_${slot.id}_$w", size = 15.sp, color = if (s.madlib.picks[slot.id] == w) Look.green else Look.purple) { GameStore.act { Rules.choose(it, story, slot.id, w) } }
            }
        }
    }
    Across {
        Btn("Surprise me", "story_surprise", color = Look.gold) { GameStore.act { Rules.surprise(it, story) } }
        Btn("Read it aloud and restore", "story_complete", enabled = story.slots.all { s.madlib.picks.containsKey(it.id) }, color = Look.green) {
            GameStore.act { Rules.completeStory(it, story, GameStore.now(), Rules::journalText) }?.let { if (it.ok) GameStore.say(if (it.first) "R16" else "R22") }
        }
    }
    s.madlib.stories.lastOrNull()?.let { last -> Card(Modifier.fillMaxWidth()) { last.text.forEach { Txt(it, 20.sp) } } }
    s.journal.lastOrNull()?.let { j -> Card(Modifier.fillMaxWidth()) { Txt("Cat Girl's journal", 22.sp, Look.purple); j.text.split("\n").forEach { Txt(it, 18.sp) } } }
}

// ---------------- home ----------------
// The approved choices from the web build: four cottages and three housewarming gifts.
private val COTTAGES = listOf("pink" to "Pink Cottage", "white" to "White Cottage", "flowerbox" to "Flower Box Cottage", "forest" to "Forest Green Cottage")
private val GIFTS = listOf(Triple("wallpaper", "Floral wallpaper", "items/wallpaper.png"), Triple("floor", "Honey oak floor", "items/floorgift.png"), Triple("stool", "Wooden stool", "items/stool.png"))

@Composable
private fun Home(s: GameState) {
    val h = s.home
    if (h.cottage == null) {
        Txt("Choose your cottage", 26.sp, Look.purple)
        Grid(COTTAGES, 4) { (c, name) -> Card(Modifier.width(340.dp)) { Pic("houses/$c.png", 160.dp); Txt(name, 22.sp); Btn("Choose this one", "cottage_$c", color = Look.green) { GameStore.act { Rules.chooseCottage(it, c) }; GameStore.say("R07") } } }
        return
    }
    Across { Pic("houses/${h.cottage}.png", 140.dp); Txt("Your ${COTTAGES.firstOrNull { it.first == h.cottage }?.second ?: "cottage"}", 26.sp, Look.purple) }
    if (h.gift == null) {
        Txt("A housewarming gift from Mayor Ren: choose one", 22.sp)
        Grid(GIFTS, 3) { (gift, name, icon) -> Card(Modifier.width(460.dp)) { Pic(icon, 120.dp); Txt(name, 22.sp); Btn("Choose", "gift_$gift", color = Look.green) { GameStore.act { Rules.chooseGift(it, gift) }; GameStore.say("R09") } } }
    }
    val items = Rules.homeItems(s)
    Txt("Home items (${items.size}). Crafted item words like LAMP or CHAIR show up here.", 20.sp, Look.soft)
    val free = (1..Cfg.HOME_SLOTS.getValue("big")).map { "big-$it" } + (1..Cfg.HOME_SLOTS.getValue("small")).map { "small-$it" }
    Grid(items, 4) { ref ->
        Card(Modifier.width(340.dp)) {
            Across { Pic(itemPic(ref.w), 64.dp); Txt(ref.w.title(), 20.sp) }
            val spot = free.firstOrNull { !h.placed.containsKey(it) }
            if (spot != null) Btn("Place in the ${if (spot.startsWith("big")) "big room" else "small room"}", "place_${ref.w}_${ref.index}_${ref.id}", size = 16.sp, color = Look.green) { GameStore.act { Rules.placeItem(it, ref, spot) } }
        }
    }
    Txt("Placed", 22.sp, Look.purple)
    Grid(h.placed.entries.sortedBy { it.key }.map { it.key to it.value }, 4) { (slot, w) ->
        Card(Modifier.width(340.dp)) {
            Across { Pic(itemPic(w), 64.dp); Txt("${w.title()} · ${if (slot.startsWith("big")) "big room" else "small room"}", 18.sp) }
            Btn("Put away", "putaway_$slot", size = 16.sp, color = Look.soft) { GameStore.act { Rules.putAway(it, slot) } }
        }
    }
}

private fun itemPic(w: String) = if (w == "floor") "items/floorgift.png" else "items/$w.png"
