package com.lettertown.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The town dictionary: about 36,000 words with their kinds
 * (n noun, v verb, a adjective, r adverb). Same list as source-webxr/rules/words.js.
 */
object Words {
    private val EXTRA = mapOf("refrigerator" to "n", "milk" to "nv", "flower" to "nv")

    val all: Map<String, String> by lazy {
        val text = Resources.text("words.json")
        (Json.parseToJsonElement(text) as JsonObject).mapValues { it.value.jsonPrimitive.content }
    }

    fun raw(w: String): String = all[w] ?: EXTRA[w] ?: ""

    fun pluralOf(w: String): String = when {
        Regex("(s|x|z|ch|sh)$").containsMatchIn(w) -> w + "es"
        Regex("[^aeiou]y$").containsMatchIn(w) -> w.dropLast(1) + "ies"
        w.endsWith("f") && w in listOf("shelf", "leaf", "loaf", "wolf", "calf", "half") -> w.dropLast(1) + "ves"
        else -> w + "s"
    }

    fun singularOf(w: String): String? = when {
        w.endsWith("ies") -> w.dropLast(3) + "y"
        w.endsWith("ves") -> w.dropLast(3) + "f"
        Regex("(ses|xes|zes|ches|shes)$").containsMatchIn(w) -> w.dropLast(2)
        w.endsWith("s") -> w.dropLast(1)
        else -> null
    }

    /** The kinds of word this is: n, v, a, r, and p for a plural noun. Empty means not a known word. */
    fun kinds(word: String?): String {
        val w = (word ?: "").lowercase()
        if (!Regex("^[a-z]+$").matches(w)) return ""
        var k = raw(w)
        val s = singularOf(w)
        if (s != null && s != w) {
            val b = raw(s)
            if ('n' in b && pluralOf(s) == w && 'p' !in k) k += "p"
        }
        return k
    }

    fun letterTier(ch: Char): String {
        val c = ch.uppercaseChar()
        return when {
            c in Cfg.LETTERS.getValue("rare") -> "rare"
            c in Cfg.LETTERS.getValue("uncommon") -> "uncommon"
            else -> "common"
        }
    }

    fun wordValue(w: String): Int = w.sumOf { Cfg.LETTER_VALUE.getValue(letterTier(it)) }

    private fun need(word: String): Map<String, Int> =
        word.uppercase().groupingBy { it.toString() }.eachCount()

    fun canSpell(bank: Map<String, Int>, word: String): Boolean =
        need(word).all { (c, n) -> (bank[c] ?: 0) >= n }

    /** The letters still needed, like "L×2". */
    fun missing(bank: Map<String, Int>, word: String): List<String> =
        need(word).filter { (c, n) -> (bank[c] ?: 0) < n }.map { (c, n) ->
            val short = n - (bank[c] ?: 0)
            c + if (short > 1) "×$short" else ""
        }

    private fun lev(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }

    /** Up to five close dictionary words, the ones the player can spell first. */
    fun suggest(word: String, bank: Map<String, Int>?): List<String> {
        val w = word.lowercase()
        data class F(val c: String, val d: Int, val ok: Boolean)
        val found = mutableListOf<F>()
        for (c in all.keys) {
            if (kotlin.math.abs(c.length - w.length) > 1 || c.length < Cfg.MIN_WORD_LEN) continue
            val d = lev(w, c)
            if (d <= 2) found += F(c, d, bank == null || canSpell(bank, c))
        }
        val sorted = found.sortedWith(
            compareBy<F> { it.d }
                .thenBy { if (it.ok) 0 else 1 }
                .thenBy { if (it.c.length < w.length) 1 else 0 }
                .thenBy { it.c.length }
        )
        return sorted.take(5).map { it.c }
    }

    fun article(word: String): String {
        val w = word.lowercase()
        if (Regex("^(hour|honest|honor|heir)").containsMatchIn(w)) return "an"
        if (Regex("^(uni|use|usu|eu|one|once)").containsMatchIn(w)) return "a"
        return if (Regex("^[aeiou]").containsMatchIn(w)) "an" else "a"
    }

    /** The letters a flower can give: vowels first, then the rest in alphabetical order, each once. */
    fun letterOrder(word: String): String {
        val u = word.uppercase().filter { it in 'A'..'Z' }.toList().distinct()
        val vowels = "AEIOU"
        return (u.filter { it in vowels }.sorted() + u.filter { it !in vowels }.sorted()).joinToString(" ")
    }
}

internal object Resources {
    fun text(name: String): String {
        val stream = Resources::class.java.getResourceAsStream("/lettertown/$name")
            ?: error("Missing game file lettertown/$name")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
