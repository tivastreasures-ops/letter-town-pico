package com.lettertown.core

import kotlin.random.Random

/**
 * Letter Town Chapter One game rules. No drawing code. Every action changes the save exactly once.
 * A line-by-line port of source-webxr/rules/game.js. `rng` can be swapped for a seeded one in tests.
 */
object Rules {
    var rng: Random = Random.Default

    private fun ok(msg: String) = Result(true, msg)
    private fun no(msg: String, code: String? = null) = Result(false, msg, code)
    private fun rnd(n: Int) = rng.nextInt(n)
    private fun <T> pick(a: List<T>): T = a[rnd(a.size)]
    private fun MutableMap<String, Int>.inc(k: String, by: Int = 1) { this[k] = (this[k] ?: 0) + by }
    private fun MutableMap<String, Int>.dec(k: String) { this[k] = (this[k] ?: 0) - 1 }
    private fun neighborGapMs(): Long {
        val (lo, hi) = Cfg.COMM_NEIGHBOR_MINS
        return 60_000L * (lo + rnd(hi - lo))
    }
    private fun clampDt(now: Long, last: Long?): Double {
        var dt = (now - (last ?: now)) / 1000.0
        if (!(dt > 0)) dt = 0.0
        return minOf(dt, 60.0 * 60 * 24 * 30)   // clock went backwards or absurdly far: stay safe
    }

    // ---------- seeds ----------
    /** A seed key is a flower name (its own packet) or a tier name (a mixed packet). */
    fun seedKeyCount(g: Pouch, k: String): Int = if (Cfg.TIER_OF.containsKey(k)) g.pk[k] ?: 0 else g.seeds[k] ?: 0
    fun ownedSeedKeys(g: Pouch): List<String> =
        Cfg.SPECIES_BY_TIER.values.flatten().filter { (g.pk[it] ?: 0) > 0 } + Cfg.TIERS.filter { (g.seeds[it] ?: 0) > 0 }
    fun seedTotal(g: Pouch): Int = g.seeds.values.sum() + g.pk.values.sum()

    fun colorFor(sp: String): String? = Cfg.FLOWER_COLORS[sp]?.let { pick(it) }
    fun budColor(sp: String?, color: String?): String =
        if (color in listOf("black", "blue", "pink", "purple", "white", "yellow")) color!! else Cfg.BUD_COLOR[sp] ?: "pink"
    /** The model name for a flower. The black and blue peony models were saved as "poppy". */
    fun flowerKey(sp: String, color: String?): String =
        if (sp == "peony" && (color == "black" || color == "blue")) "poppy_$color" else if (color != null) "${sp}_$color" else sp

    private fun newPlant(tier: String, stage: Int, chosen: String? = null): Plant {
        val sp = chosen ?: pick(Cfg.SPECIES)
        return Plant(sp, colorFor(sp), tier, stage)
    }
    private fun mkComm(species: String, stage: Int, tier: String, progress: Double) =
        Plant(species, colorFor(species), tier, stage, progress)

    // ---------- the community garden: twelve shared plots ----------
    private fun newComm(now: Long): Comm {
        val kinds = (0 until 12).shuffled(rng)   // 4 empty, 4 growing, 4 in bloom
        val plots = MutableList(12) { i ->
            val k = kinds.indexOf(i)
            Plot(if (k < 4) null else mkComm(pick(Cfg.SPECIES), if (k < 8) 1 else 2, "common", rng.nextDouble() * 0.8))
        }
        return Comm(plots, now, now + neighborGapMs())
    }

    private fun grow(pl: Plant, dt: Double, total: Double, onBloom: () -> Unit = {}) {
        var t = dt * (if (pl.watered) Cfg.WATER_BOOST else 1.0) / (total / 2)
        while (t > 0 && pl.stage < 2) {
            val need = 1 - pl.progress
            if (t >= need) { t -= need; pl.stage++; pl.progress = 0.0; if (pl.stage == 2) onBloom() } else { pl.progress += t; t = 0.0 }
        }
    }

    private fun commAdvance(s: GameState, now: Long) {
        val c = s.comm
        val dt = clampDt(now, c.lastAt); c.lastAt = now
        val total = Cfg.GROW_SECS * Cfg.COMM_GROW_MULT
        for (p in c.plots) { val pl = p.plant ?: continue; if (pl.stage >= 2) continue; grow(pl, dt, total) }
        var guard = 0
        while (now >= c.nextAt && guard++ < 12) {
            val free = c.plots.filter { it.plant == null }
            if (free.isNotEmpty()) free[rnd(free.size)].plant = mkComm(pick(Cfg.SPECIES), 0, "common", 0.0)
            c.nextAt += neighborGapMs()
        }
    }

    fun commPlant(s: GameState, i: Int, tier: String): Result {
        val g = s.real; val p = s.comm.plots.getOrNull(i) ?: return no("No such plot.")
        if (p.plant != null) return no("Someone already planted there.", "occupied")
        if (seedKeyCount(g, tier) <= 0) return no("You have no $tier seeds. Kit's seed shop sells them.", "noseed")
        val t = Cfg.TIER_OF[tier]
        if (t != null) { g.pk.dec(tier); p.plant = mkComm(tier, 0, t, 0.0) } else { g.seeds.dec(tier); p.plant = mkComm(pick(Cfg.SPECIES), 0, tier, 0.0) }
        return ok("Planted in the community garden. It grows slowly here.")
    }

    fun commWater(s: GameState, i: Int): Result {
        val pl = s.comm.plots.getOrNull(i)?.plant ?: return no("Nothing is planted there.")
        if (pl.stage >= 2) return no("That one is ready to pick.")
        if (pl.watered) return no("Already watered.")
        pl.watered = true; return ok("Watered. Thank you, neighbor!")
    }

    fun commPick(s: GameState, i: Int): Result {
        val g = s.real; val p = s.comm.plots.getOrNull(i); val pl = p?.plant ?: return no("Nothing is planted there.")
        if (pl.stage < 2) return no("Not quite ready yet.", "growing")
        val l = growLetter(pl.tier, pl.species); g.bank.inc(l)
        addCutFlower(g, pl.species, pl.tier)
        p.plant = null
        return Result(true, "Picked! Letter $l and one cut flower. The plot is free for the next neighbor.", letters = listOf(l), species = pl.species)
    }

    private fun addCutFlower(g: Pouch, sp: String, tier: String) {
        if ((g.flowers[sp] ?: 0) < Cfg.FLOWER_CAP) g.flowers.inc(sp) else g.basket.inc(sp)
        g.flowerTier[sp] = tier
    }

    // ---------- a new save ----------
    private fun newPouch(coins: Int, now: Long) = Pouch(coins = coins, lastAt = now)
    private fun addLetters(bank: MutableMap<String, Int>, s: String) { for (c in s.uppercase()) bank.inc(c.toString()) }
    fun bankCount(bank: Map<String, Int>): Int = bank.values.sum()

    fun newPractice(now: Long): Pouch {
        val p = newPouch(Cfg.PRACTICE_COINS, now); p.practice = true
        repeat(Cfg.PLOTS) { p.plots += Plot() }
        p.plots[2].plant = newPlant("common", 1); p.plots[5].plant = newPlant("common", 2)
        p.seeds["common"] = 2; p.doses = 1; addLetters(p.bank, "FLOWERMILKEAST")
        p.flowers.putAll(mapOf("sunflower" to 3, "marigold" to 3, "buttercup" to 3))
        return p
    }

    fun newGame(now: Long): GameState {
        val r = newPouch(Cfg.START_COINS, now)
        val idx = (0 until Cfg.PLOTS).shuffled(rng).take(Cfg.STARTERS)
        for (i in 0 until Cfg.PLOTS) r.plots += Plot(if (i in idx) newPlant("common", rnd(2)) else null)
        // 25 tiles: the ten needed for FLOWER then MILK (two Ls) plus 15 balanced extras
        addLetters(r.bank, "FLOWERMILK")
        val bag = "EEEEAAAAIIOOUNNRRTTLSSDGBCMPHY"
        repeat(15) { addLetters(r.bank, bag[rnd(bag.length)].toString()) }
        return GameState(createdAt = now, lastSeen = now, real = r, practice = newPractice(now), comm = newComm(now))
    }

    // ---------- time: plants and carts move forward to "now", also after the game was closed ----------
    fun advance(s: GameState, now: Long): AdvanceEvents {
        val ev = AdvanceEvents()
        for (g in listOf(s.real, s.practice)) {
            val dt = clampDt(now, g.lastAt); g.lastAt = now
            val total = if (g.practice) Cfg.PRACTICE_GROW_SECS else Cfg.GROW_SECS
            for (p in g.plots) {
                val pl = p.plant ?: continue
                if (pl.stage >= 2) continue
                if (g.practice && !pl.watered) continue   // practice plants wait for their drink so a lesson never gets ahead of you
                grow(pl, dt, total) { if (!g.practice) ev.bloomed++ }
            }
            val wc = g.wordCart
            while (wc.items.isNotEmpty() && wc.nextAt != 0L && now >= wc.nextAt) {
                val it = wc.items.removeAt(0); wc.cashbox += it.value
                if (!g.practice) ev.wordSales += it else ev.practiceSale = it
                wc.nextAt = if (wc.items.isNotEmpty()) wc.nextAt + Cfg.WORD_SALE_SECS * 1000 else 0
            }
            val fc = g.flowerCart
            while (fc.items.isNotEmpty() && fc.nextAt != 0L && now >= fc.nextAt) {
                val it = fc.items.removeAt(0); g.coins += it.value; fc.earned += it.value
                if (!g.practice) ev.flowerSales += it
                fc.nextAt = if (fc.items.isNotEmpty()) fc.nextAt + Cfg.FLOWER_SALE_SECS * 1000 else 0
            }
        }
        commAdvance(s, now); s.lastSeen = now
        return ev
    }

    // ---------- garden ----------
    fun plant(s: GameState, i: Int, key: String): Result {
        val g = s.pouch; val p = g.plots.getOrNull(i) ?: return no("No such plot.")
        if (p.plant != null) return no("That plot already has a plant.", "occupied")
        if (seedKeyCount(g, key) <= 0) return no("You have no $key seeds. Kit's seed shop sells them.", "noseed")
        val t = Cfg.TIER_OF[key]
        if (t != null) { g.pk.dec(key); p.plant = newPlant(t, 0, key) } else { g.seeds.dec(key); p.plant = newPlant(key, 0) }
        return ok("Planted! A tiny beginning.")
    }

    fun water(s: GameState, i: Int): Result {
        val pl = s.pouch.plots.getOrNull(i)?.plant ?: return no("Nothing is planted there.")
        if (pl.stage >= 2) return no("That one is ready to pick. No water needed.")
        if (pl.watered) return no("Already watered. It is growing twice as fast.", "watered")
        pl.watered = true; return ok("Watered! It will grow twice as fast.")
    }

    fun superGrow(s: GameState, i: Int): Result {
        val g = s.pouch; val pl = g.plots.getOrNull(i)?.plant ?: return no("Nothing is planted there.")
        if (pl.boost) return no("This plant already has Super Grow. Nothing was used.", "blocked")
        if (g.doses <= 0) return no("No Super Grow left. Kit's shop sells it.", "none")
        g.doses--; pl.boost = true; return ok("Super Grow added! The next pick gives double letters.")
    }

    private fun rollTier(tier: String): String {
        val (c, u, _) = Cfg.SEED_LETTER_ODDS[tier] ?: Cfg.SEED_LETTER_ODDS.getValue("common")
        val r = rng.nextDouble()
        return if (r < c) "common" else if (r < c + u) "uncommon" else "rare"
    }

    /** A flower can only grow letters that are in its own name. */
    fun growLetter(tier: String, species: String?): String {
        if (species != null) {
            val own = species.uppercase().toList().distinct()
            val t = rollTier(tier)
            val pool = own.filter { it in Cfg.LETTERS.getValue(t) }
            val any = own.filter { ch -> Cfg.LETTERS.values.any { ch in it } }
            return (if (pool.isNotEmpty()) pool[rnd(pool.size)] else any[rnd(any.size)]).toString()
        }
        val pool = Cfg.LETTERS.getValue(rollTier(tier))
        return pool[rnd(pool.length)].toString()
    }

    fun harvest(s: GameState, i: Int, txn: Int? = null): Result {
        val g = s.pouch; val p = g.plots.getOrNull(i) ?: return no("No such plot.")
        val key = (if (g.practice) "ph" else "h") + txn
        if (txn != null && s.done.containsKey(key)) return no("Already picked.", "dup")
        val pl = p.plant ?: return no("Nothing is planted there.")
        if (pl.stage < 2) return no("Not quite ready yet.", "growing")
        if (txn != null) s.done[key] = 1
        val per = if (pl.tier == "rare") 3 else 4
        val n = if (pl.boost) per * 2 else per
        val got = List(n) { growLetter(pl.tier, pl.species).also { g.bank.inc(it) } }
        addCutFlower(g, pl.species, pl.tier)
        pl.boost = false; pl.left--
        var freed = false
        if (pl.left > 0) { pl.stage = 0; pl.progress = 0.0; pl.watered = false } else { p.plant = null; freed = true }
        return Result(
            true,
            "Picked! Letter${if (n > 1) "s" else ""} ${got.joinToString(" and ")} and one cut flower." + if (freed) " That was the fifth harvest. The plot is free." else "",
            letters = got, freed = freed, species = pl.species,
        )
    }

    // ---------- Kit's seed shop ----------
    /** Item names: "seed:common", "pack:rare", "sp:rose", "sp5:lily", "supergrow". */
    fun price(item: String): Int? {
        val parts = item.split(":"); val kind = parts[0]; val tier = parts.getOrNull(1)
        return when (kind) {
            "supergrow" -> Cfg.SUPERGROW_PRICE
            "sp" -> Cfg.TIER_OF[tier]?.let { Cfg.SEED_PRICE[it] }
            "sp5" -> Cfg.TIER_OF[tier]?.let { Cfg.PACK_PRICE[it] }
            "seed" -> Cfg.SEED_PRICE[tier]
            "pack" -> Cfg.PACK_PRICE[tier]
            else -> null
        }
    }

    fun buy(s: GameState, item: String, qty: Int = 1): Result {
        val g = s.pouch; val parts = item.split(":"); val kind = parts[0]; val tier = parts.getOrNull(1) ?: ""
        val n = qty.coerceIn(1, 99)
        val one = price(item) ?: return no("The shop does not sell that.")
        val cost = one * n
        if (g.coins < cost) return no("Not enough coins. You need ${cost - g.coins} more.", "coins")
        g.coins -= cost
        when (kind) {
            "sp" -> g.pk.inc(tier, n)
            "sp5" -> g.pk.inc(tier, 5 * n)
            "seed" -> g.seeds.inc(tier, n)
            "pack" -> g.seeds.inc(tier, 5 * n)
            else -> g.doses += n
        }
        return ok(
            when (kind) {
                "supergrow" -> if (n == 1) "One Super Grow, all yours." else "$n Super Grow, all yours."
                "sp" -> "$n $tier seed${if (n > 1) "s" else ""}, all yours."
                "sp5" -> "A 5-pack of $tier seeds, all yours."
                else -> "${if (kind == "pack") "Five" else "One"} $tier seed${if (kind == "pack") "s" else ""}, all yours."
            }
        )
    }

    // ---------- spelling ----------
    fun craft(s: GameState, word: String?): Result {
        val g = s.pouch; val w = (word ?: "").lowercase()
        if (w.length < Cfg.MIN_WORD_LEN) return no("Words need at least ${Cfg.MIN_WORD_LEN} letters.")
        val k = Words.kinds(w)
        if (k.isEmpty()) {
            val sg = Words.suggest(w, g.bank)
            return no("\"${w.uppercase()}\" is not in the town dictionary." + if (sg.isNotEmpty()) " Did you mean " + sg.joinToString(", ") { it.uppercase() } + "?" else "", "unknown")
        }
        if (!Words.canSpell(g.bank, w)) return no("You need more letters: ${Words.missing(g.bank, w).joinToString(", ")}.", "letters")
        for (c in w.uppercase()) g.bank.dec(c.toString())
        val it = WordItem(s.nextId++, w, Words.wordValue(w)); g.words += it
        if (!g.practice) s.discovered[w] = k
        return Result(true, "You crafted ${w.uppercase()}! It is in your Word Inventory.", item = it, kinds = k)
    }

    private fun takeWord(g: Pouch, id: Int): WordItem? {
        val i = g.words.indexOfFirst { it.id == id }
        return if (i < 0) null else g.words.removeAt(i)
    }

    fun sellNow(s: GameState, id: Int): Result {
        val g = s.pouch; val it = takeWord(g, id) ?: return no("That word is not in your inventory.")
        val fresh = (g.sold[it.w] ?: 0) == 0
        val pay = it.value * if (fresh) Cfg.PAY_FRESH else Cfg.PAY_REPEAT
        g.sold.inc(it.w); g.coins += pay
        return Result(true, "Sold ${it.w.uppercase()} for $pay coins." + if (fresh) " New-word bonus!" else "", pay = pay, fresh = fresh)
    }

    fun stockWord(s: GameState, id: Int, now: Long): Result {
        val g = s.pouch; val it = takeWord(g, id) ?: return no("That word is not in your inventory.")
        val c = g.wordCart; c.items += WordItem(it.id, it.w, it.value * Cfg.PAY_CART)
        if (c.nextAt == 0L) c.nextAt = now + (if (g.practice) Cfg.TUTORIAL_SALE_SECS else Cfg.WORD_SALE_SECS) * 1000
        return ok("${it.w.uppercase()} is on the Word Cart.")
    }

    fun collect(s: GameState): Result {
        val g = s.pouch; val c = g.wordCart
        if (c.cashbox <= 0) return no("The cashbox is empty.")
        val n = c.cashbox; c.cashbox = 0; g.coins += n
        return Result(true, "Collected $n coins from the cashbox.", coins = n)
    }

    fun giveWord(s: GameState, id: Int, toRequest: Int?): Result {
        val g = s.pouch; val idx = g.words.indexOfFirst { it.id == id }
        if (idx < 0) return no("That word is not in your inventory.")
        val it = g.words[idx]
        if (g.practice) { g.words.removeAt(idx); return ok("${it.w.uppercase()} delivered!") }
        val r = s.requests.find { q -> q.id == toRequest } ?: return no("That request is gone.")
        if (r.word != it.w) return no("${r.who} asked for ${r.word.uppercase()}.")
        g.words.removeAt(idx); val pay = it.value * Cfg.PAY_REQUEST; g.coins += pay
        s.requests.remove(r); s.mini.done.inc(r.who)
        return Result(true, "${r.who} thanks you! $pay coins.", pay = pay)
    }

    fun refreshRequests(s: GameState): List<Request> {
        while (s.requests.size < 3) {
            val w = pick(Cfg.REQUEST_WORDS)
            if (s.requests.any { it.word == w }) continue
            s.requests += Request(s.nextId++, pick(Cfg.REQUEST_PEOPLE), w, Words.wordValue(w) * Cfg.PAY_REQUEST)
        }
        return s.requests
    }

    // ---------- bouquets and the Flower Cart ----------
    fun flowerTotal(g: Pouch): Int = g.flowers.values.sum() + g.basket.values.sum()
    private fun flowerValue(g: Pouch, sp: String) = Cfg.LETTER_VALUE.getValue(g.flowerTier[sp] ?: "common")

    fun makeBouquet(s: GameState, size: Int): Result {
        val g = s.pouch
        if (size !in listOf(3, 6, 9)) return no("Bouquets come in 3, 6 or 9 flowers.")
        if (flowerTotal(g) < size) return no("You need $size cut flowers. You have ${flowerTotal(g)}.")
        var value = 0; val used = linkedMapOf<String, Int>()
        repeat(size) {
            val src = if (g.basket.any { it.value > 0 }) g.basket else g.flowers
            val sp = src.filter { it.value > 0 }.entries.sortedByDescending { it.value }.first().key
            src.dec(sp); used.inc(sp); value += flowerValue(g, sp)
        }
        val b = Bouquet(s.nextId++, size, value * Cfg.PAY_BOUQUET, used); g.bouquets += b
        return Result(true, "A bouquet of $size is ready.", bouquet = b)
    }

    fun arrange(s: GameState, spec: Map<String, Int>): Result {
        val g = s.pouch; val n = spec.values.sum()
        if (n < 1) return no("Choose at least one flower.")
        if (n > 9) return no("A bouquet holds up to 9 flowers.")
        for ((k, v) in spec) if (v > (g.flowers[k] ?: 0) + (g.basket[k] ?: 0)) return no("You do not have that many cut flowers.")
        var value = 0; val used = linkedMapOf<String, Int>()
        for ((k, v) in spec) repeat(v) {
            if ((g.basket[k] ?: 0) > 0) g.basket.dec(k) else g.flowers.dec(k)
            used.inc(k); value += flowerValue(g, k)
        }
        val b = Bouquet(s.nextId++, n, value * Cfg.PAY_BOUQUET, used); g.bouquets += b
        return Result(true, "A bouquet of $n is ready.", bouquet = b)
    }

    fun stockBouquet(s: GameState, id: Int, now: Long): Result {
        val g = s.pouch; val c = g.flowerCart
        if (c.items.size >= Cfg.FLOWER_SLOTS) return no("The Flower Cart is full.")
        val i = g.bouquets.indexOfFirst { it.id == id }
        if (i < 0) return no("That bouquet is not in your inventory.")
        c.items += g.bouquets.removeAt(i)
        if (c.nextAt == 0L) c.nextAt = now + Cfg.FLOWER_SALE_SECS * 1000
        return ok("The bouquet is on the Flower Cart.")
    }

    // ---------- home ----------
    fun chooseCottage(s: GameState, c: String): Result {
        if (s.home.cottage != null) return no("You already chose your cottage.")
        s.home.cottage = c; return ok("Your cottage is chosen.")
    }

    fun chooseGift(s: GameState, gift: String): Result {
        if (s.home.gift != null) return no("You already chose your gift.")
        s.home.gift = gift; s.home.storage += gift
        return ok("A delightful choice! It is in Home Storage.")
    }

    /** A home item: from Home Storage (by index) or a crafted item word (by id). */
    data class ItemRef(val fromStorage: Boolean, val index: Int = -1, val id: Int = -1, val w: String)

    fun homeItems(s: GameState): List<ItemRef> =
        s.home.storage.mapIndexed { i, w -> ItemRef(true, index = i, w = w) } +
            s.real.words.filter { it.w in Cfg.ITEMS }.map { ItemRef(false, id = it.id, w = it.w) }

    /** slot is like "big-3" or "small-1": the room, a dash, the spot. */
    fun placeItem(s: GameState, ref: ItemRef, slot: String): Result {
        val h = s.home
        val w: String = if (ref.fromStorage) {
            h.storage.getOrNull(ref.index) ?: return no("That item is gone.")
        } else {
            val it = s.real.words.find { it.id == ref.id }
            if (it == null || it.w !in Cfg.ITEMS) return no("That word is not a home item.")
            it.w
        }
        val room = slot.substringBefore("-")
        if (w == "wallpaper" || w == "floor") {
            val surface = if (w == "floor") h.floor else h.wall
            surface[room]?.let { h.storage += it }
            surface[room] = w
        } else {
            if (h.placed.containsKey(slot)) return no("That spot is taken. Put the item away first.")
            h.placed[slot] = w
        }
        if (ref.fromStorage) h.storage.removeAt(ref.index) else takeWord(s.real, ref.id)
        return ok("${w.replaceFirstChar { it.uppercase() }} placed.")
    }

    fun putAway(s: GameState, slot: String): Result {
        val h = s.home; val w = h.placed.remove(slot) ?: return no("Nothing is there.")
        h.storage += w; return ok("Put away in Home Storage.")
    }

    // ---------- the Mad Lib ----------
    /** The words that fit a blank: the player's own spelled words first, then the town's loaned words. */
    fun slotOptions(s: GameState, slot: Slot, loan: Boolean = false): List<String> {
        val own = mutableListOf<String>()
        val lent = if (loan) Cfg.STARTER[slot.category].orEmpty() else emptyList()
        for ((w, k) in s.discovered) when (slot.category) {
            "adjective" -> if ('a' in k) own += w
            "verb" -> if ('v' in k) own += w
            "noun" -> if ('n' in k) own += w
            "plural_noun" -> if ('p' in k) own += w else if ('n' in k) own += Words.pluralOf(w)
        }
        val mine = own.distinct().sorted()
        return mine + lent.distinct().filter { it !in mine }.sorted()
    }

    fun madReady(s: GameState, story: Story): Boolean = story.slots.all { slotOptions(s, it).isNotEmpty() }

    fun choose(s: GameState, story: Story, slotId: Int, word: String): Result {
        val sl = story.slots.find { it.id == slotId } ?: return no("No such blank.")
        if (word !in slotOptions(s, sl, true)) return no("That word does not fit this blank.")
        s.madlib.picks[slotId] = word; return ok("Chosen.")
    }

    fun surprise(s: GameState, story: Story): Result {
        var n = 0
        for (sl in story.slots) { val o = slotOptions(s, sl, true); if (o.isNotEmpty()) { s.madlib.picks[sl.id] = pick(o); n++ } }
        return if (n == story.slots.size) ok("Surprise! Every blank is filled. Change any you like.")
        else no("You know words for $n of ${story.slots.size} blanks so far. Craft more kinds of words.", "partial")
    }

    fun renderStory(story: Story, picks: Map<Int, String>, blank: (Slot?) -> String): List<String> =
        story.paragraphs.map { p ->
            p.replace(Regex("\\{\\{article:(\\d+)\\}\\}")) { m -> picks[m.groupValues[1].toInt()]?.let { Words.article(it) } ?: "a" }
                .replace(Regex("\\{\\{(\\d+)\\}\\}")) { m ->
                    val n = m.groupValues[1].toInt()
                    picks[n]?.uppercase() ?: blank(story.slots.find { it.id == n })
                }
        }

    fun completeStory(s: GameState, story: Story, now: Long, journalText: (GameState) -> String): Result {
        if (!story.slots.all { s.madlib.picks.containsKey(it.id) }) return no("Some blanks are still empty.")
        val text = renderStory(story, s.madlib.picks) { "___" }
        val first = !s.madlib.restored
        s.madlib.stories += StoryRecord(now, s.madlib.picks.toMap(), text); s.madlib.picks.clear()
        if (first) { s.madlib.restored = true; s.journal += JournalEntry("ch1", now, journalText(s)) }
        return Result(true, if (first) "The Welcome Sign shines again!" else "A new telling is saved in your Storybook.", first = first)
    }

    /** Cat Girl's journal page, written when the Welcome Sign shines again. */
    fun journalText(s: GameState): String {
        val n = s.name.ifBlank { "our new neighbor" }
        val cot = mapOf("pink" to "pink", "white" to "white", "flowerbox" to "flower box", "forest" to "forest green", "rose" to "rose", "sky" to "bluebell", "honey" to "honey")[s.home.cottage] ?: "cozy"
        return listOf(
            "Dear Journal,",
            "Today a new neighbor named $n arrived in Letter Town, and nothing has been the same since. In a good way. Mostly.",
            "Hudson did the welcoming. Snowy did the organizing. Merry did the gardening, Kit did the selling, Phineas did the building, and Mayor Ren did the speeches. I did the supervising, which is the hardest job.",
            "$n got a garden with eight plots and the $cot cottage, and grows flowers that grow LETTERS, which I still think is showing off.",
            "Then the Welcome Sign got its welcome back. The whole town cheered. I cheered loudest. Somebody had to.",
            "I wonder what happens next. I have several ideas. Most of them are windy.",
            "— Cat Girl",
        ).joinToString("\n")
    }
}
