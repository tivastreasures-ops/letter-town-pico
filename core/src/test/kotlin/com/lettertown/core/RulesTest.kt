package com.lettertown.core

import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RulesTest {
    private val t0 = 1_700_000_000_000L

    @BeforeTest fun seed() { Rules.rng = Random(42) }

    @Test fun dictionaryKnowsWordsAndKinds() {
        assertTrue(Words.all.size > 36_000)
        assertTrue('n' in Words.kinds("flower"))
        assertTrue('p' in Words.kinds("lanterns"))
        assertEquals("", Words.kinds("qzxv"))
        assertEquals("", Words.kinds("two words"))
    }

    @Test fun lettersAndValues() {
        assertEquals("rare", Words.letterTier('q'))
        assertEquals("uncommon", Words.letterTier('M'))
        assertEquals(1 + 1 + 1 + 1 + 2 + 2, Words.wordValue("flower"))   // F, W uncommon
        assertEquals("A E I O U B C D N T", Words.letterOrder("education b"))
        assertEquals("an", Words.article("owl")); assertEquals("a", Words.article("unicorn")); assertEquals("an", Words.article("hour"))
        assertEquals(listOf("lanterns", "boxes", "ponies", "leaves"), listOf("lantern", "box", "pony", "leaf").map(Words::pluralOf))
    }

    @Test fun spellingChecks() {
        val bank = mapOf("M" to 1, "I" to 1, "L" to 1, "K" to 1)
        assertTrue(Words.canSpell(bank, "milk"))
        assertFalse(Words.canSpell(bank, "mill"))
        assertEquals(listOf("L"), Words.missing(bank, "mill"))
        assertEquals(listOf("L×2"), Words.missing(mapOf("M" to 1, "I" to 1), "mill"))
        assertTrue(Words.suggest("flowr", null).contains("flower"))
    }

    @Test fun newGameMatchesTheWebBuild() {
        val s = Rules.newGame(t0)
        assertEquals(100, s.real.coins)
        assertEquals(8, s.real.plots.size)
        assertEquals(4, s.real.plots.count { it.plant != null })
        assertEquals(25, Rules.bankCount(s.real.bank))
        assertTrue(Words.canSpell(s.real.bank, "flower"))
        assertEquals(12, s.comm.plots.size)
        assertEquals(4, s.comm.plots.count { it.plant == null })
        assertTrue(s.practice.practice)
    }

    @Test fun craftFlowerThenMilk() {
        val s = Rules.newGame(t0)
        val r1 = Rules.craft(s, "flower"); assertTrue(r1.ok, r1.msg)
        val r2 = Rules.craft(s, "milk"); assertTrue(r2.ok, r2.msg)
        assertEquals(2, s.real.words.size)
        assertTrue(s.discovered.containsKey("milk"))
        val bad = Rules.craft(s, "xx"); assertFalse(bad.ok)
        val unknown = Rules.craft(s, "flowr"); assertEquals("unknown", unknown.code)
        assertTrue(unknown.msg.contains("FLOWER"))
    }

    @Test fun gardenGrowsAndHarvests() {
        val s = Rules.newGame(t0)
        val empty = s.real.plots.indexOfFirst { it.plant == null }
        s.real.seeds["common"] = 1
        assertTrue(Rules.plant(s, empty, "common").ok)
        assertEquals("occupied", Rules.plant(s, empty, "common").code)
        assertTrue(Rules.water(s, empty).ok)
        assertEquals("watered", Rules.water(s, empty).code)
        // watered: seed to bloom takes growSecs / 2 = 120 s
        Rules.advance(s, t0 + 119_000); assertEquals(1, s.real.plots[empty].plant!!.stage)
        val ev = Rules.advance(s, t0 + 121_000); assertTrue(ev.bloomed >= 1)
        assertEquals(2, s.real.plots[empty].plant!!.stage)
        val before = Rules.bankCount(s.real.bank)
        val h = Rules.harvest(s, empty, 7); assertTrue(h.ok, h.msg)
        assertEquals(4, h.letters.size)
        assertEquals(before + 4, Rules.bankCount(s.real.bank))
        h.letters.forEach { assertTrue(it.lowercase() in h.species!!, "$it comes from ${h.species}") }
        assertEquals(4, s.real.plots[empty].plant!!.left)
        assertEquals("dup", Rules.harvest(s, empty, 7).code)
    }

    @Test fun fifthHarvestFreesThePlot() {
        val s = Rules.newGame(t0)
        s.real.plots[0].plant = Plant("rose", "pink", "common", 2, left = 1)
        val h = Rules.harvest(s, 0)
        assertTrue(h.freed); assertEquals(null, s.real.plots[0].plant)
    }

    @Test fun superGrowDoublesLetters() {
        val s = Rules.newGame(t0)
        s.real.plots[0].plant = Plant("zinnia", null, "rare", 2)
        assertEquals("none", Rules.superGrow(s, 0).code)
        s.real.doses = 1
        assertTrue(Rules.superGrow(s, 0).ok)
        assertEquals(6, Rules.harvest(s, 0).letters.size)   // rare gives 3, doubled
    }

    @Test fun shopPrices() {
        val s = Rules.newGame(t0)
        assertEquals(5, Rules.price("seed:common")); assertEquals(45, Rules.price("pack:rare")); assertEquals(10, Rules.price("sp:kopsia"))
        assertTrue(Rules.buy(s, "pack:common").ok); assertEquals(80, s.real.coins); assertEquals(5, s.real.seeds["common"])
        assertTrue(Rules.buy(s, "sp:rose", 2).ok); assertEquals(70, s.real.coins); assertEquals(2, s.real.pk["rose"])
        assertEquals("coins", Rules.buy(s, "pack:rare", 9).code)
        assertFalse(Rules.buy(s, "tractor").ok)
    }

    @Test fun sellingAndTheWordCart() {
        val s = Rules.newGame(t0)
        val flower = Rules.craft(s, "flower").item!!
        val sold = Rules.sellNow(s, flower.id)
        assertTrue(sold.fresh); assertEquals(flower.value * 2, sold.pay)
        val milk = Rules.craft(s, "milk").item!!
        assertTrue(Rules.stockWord(s, milk.id, t0).ok)
        val ev = Rules.advance(s, t0 + 75_000)
        assertEquals(1, ev.wordSales.size)
        assertEquals(milk.value * 2, s.real.wordCart.cashbox)
        assertTrue(Rules.collect(s).ok); assertEquals("The cashbox is empty.", Rules.collect(s).msg)
    }

    @Test fun bouquetsAndFlowerCart() {
        val s = Rules.newGame(t0)
        assertFalse(Rules.makeBouquet(s, 3).ok)
        s.real.flowers.putAll(mapOf("rose" to 4, "zinnia" to 2)); s.real.flowerTier["zinnia"] = "rare"
        val b = Rules.makeBouquet(s, 3); assertTrue(b.ok)
        val a = Rules.arrange(s, mapOf("rose" to 1, "zinnia" to 2)); assertTrue(a.ok)
        assertEquals((1 + 3 + 3) * 2, a.bouquet!!.value)
        assertTrue(Rules.stockBouquet(s, a.bouquet!!.id, t0).ok)
        val coins = s.real.coins
        Rules.advance(s, t0 + 110_000)
        assertEquals(coins + a.bouquet!!.value, s.real.coins)
    }

    @Test fun requestsAndHome() {
        val s = Rules.newGame(t0)
        Rules.refreshRequests(s); assertEquals(3, s.requests.size)
        assertTrue(Rules.chooseCottage(s, "honey").ok); assertFalse(Rules.chooseCottage(s, "pink").ok)
        assertTrue(Rules.chooseGift(s, "lamp").ok)
        val ref = Rules.homeItems(s).first()
        assertTrue(Rules.placeItem(s, ref, "big-1").ok)
        assertEquals("lamp", s.home.placed["big-1"])
        assertTrue(Rules.putAway(s, "big-1").ok); assertEquals(listOf("lamp"), s.home.storage)
    }

    @Test fun madLibRestoresTheWelcomeSign() {
        val s = Rules.newGame(t0)
        val story = Content.story
        assertEquals(12, story.slots.size)
        assertFalse(Rules.madReady(s, story))
        assertTrue(Rules.surprise(s, story).ok)   // the town lends starter words
        val done = Rules.completeStory(s, story, t0, Rules::journalText)
        assertTrue(done.ok); assertTrue(done.first)
        assertTrue(s.madlib.restored)
        assertTrue(s.journal.single().text.startsWith("Dear Journal,"))
        assertFalse(s.madlib.stories.single().text.joinToString().contains("{{"))
        assertEquals(4, Content.mini.size)
        assertTrue(Content.dialogue.size >= 100)
    }

    @Test fun communityGarden() {
        val s = Rules.newGame(t0)
        val free = s.comm.plots.indexOfFirst { it.plant == null }
        s.real.seeds["rare"] = 1
        assertTrue(Rules.commPlant(s, free, "rare").ok)
        assertTrue(Rules.commWater(s, free).ok)
        Rules.advance(s, t0 + 360_000)   // 3x slower, watered: 360 s
        assertTrue(Rules.commPick(s, free).ok)
    }

    @Test fun saveRoundTrip() {
        val s = Rules.newGame(t0); Rules.craft(s, "flower"); s.name = "Tiva"
        val back = Saves.decode(Saves.encode(s))
        assertNotNull(back)
        assertEquals(s, back)
        assertEquals(null, Saves.decode("{\"v\":2}"))
    }

    @Test fun clockGoingBackwardsIsSafe() {
        val s = Rules.newGame(t0)
        val before = s.real.plots.map { it.plant?.copy() }
        Rules.advance(s, t0 - 50_000)
        assertEquals(before, s.real.plots.map { it.plant?.copy() })
    }
}
