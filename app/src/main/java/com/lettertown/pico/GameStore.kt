package com.lettertown.pico

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lettertown.core.Content
import com.lettertown.core.GameState
import com.lettertown.core.Line
import com.lettertown.core.Result
import com.lettertown.core.Rules
import com.lettertown.core.Saves
import java.io.File

/** The one save, shared by the board window and the 3D garden (same process). */
object GameStore {
    var state by mutableStateOf<GameState?>(null)
    /** Bumped after every change, so the board and the garden redraw. */
    var version by mutableIntStateOf(0)
    var note by mutableStateOf("")
    var speaking by mutableStateOf<Line?>(null)

    private lateinit var app: Context
    private lateinit var file: File
    private var player: MediaPlayer? = null
    private var lastSave = 0L

    fun init(context: Context) {
        app = context.applicationContext
        file = File(app.filesDir, "lettertown_ch1_v1.json")
        state = runCatching { if (file.exists()) Saves.decode(file.readText()) else null }.getOrNull()
        state?.let { Rules.advance(it, now()) }
    }

    fun now() = System.currentTimeMillis()

    fun newTown(name: String) {
        val s = Rules.newGame(now()); s.name = name.trim()
        Rules.refreshRequests(s)
        state = s; note = ""; changed()
    }

    /** Runs one rule, shows its message, and saves. */
    fun act(block: (GameState) -> Result): Result? {
        val s = state ?: return null
        val r = block(s)
        note = r.msg
        if (r.ok) changed() else version++
        return r
    }

    fun changed() { version++; save(force = true) }

    fun save(force: Boolean = false) {
        val s = state ?: return
        if (!force && now() - lastSave < 10_000) return
        lastSave = now()
        runCatching { file.writeText(Saves.encode(s)) }.onFailure { Log.w("LetterTown", "save failed", it) }
    }

    /** Called about once a second: plants grow, carts sell, the community garden fills. */
    fun tick() {
        val s = state ?: return
        val ev = Rules.advance(s, now())
        when {
            ev.bloomed > 0 -> note = if (ev.bloomed == 1) "A flower bloomed! It is ready to pick." else "${ev.bloomed} flowers bloomed!"
            ev.wordSales.isNotEmpty() -> note = "The Word Cart sold ${ev.wordSales.joinToString { it.w.uppercase() }}. Coins are in the cashbox."
            ev.flowerSales.isNotEmpty() -> note = "The Flower Cart sold a bouquet for ${ev.flowerSales.sumOf { it.value }} coins."
        }
        version++
        save()
    }

    /** A spoken line from the approved dialogue, with her recorded voice. */
    fun say(id: String) {
        val line = Content.dialogue[id] ?: return
        speaking = line
        val muted = state?.settings?.mute == true
        player?.release(); player = null
        val f = line.file ?: return
        if (muted) return
        runCatching {
            app.assets.openFd("audio/$f").use { fd ->
                player = MediaPlayer().apply {
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    setVolume((state?.settings?.volume ?: 0.9).toFloat(), (state?.settings?.volume ?: 0.9).toFloat())
                    prepare(); start()
                }
            }
        }.onFailure { Log.w("LetterTown", "voice line $f did not play", it) }
    }

    fun hush() { player?.release(); player = null; speaking = null }
}
