package com.lettertown.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable data class Slot(val id: Int, val category: String, val prompt: String = "", val key: String? = null)
@Serializable data class Story(val id: String, val title: String, val slots: List<Slot>, val paragraphs: List<String>, val who_label: String? = null)
@Serializable data class MiniBook(val stories: List<Story>)
@Serializable data class Line(val who: String, val text: String, val file: String? = null)

/** The story, the six mini stories and every spoken line, from the approved content files. */
object Content {
    private val json = Json { ignoreUnknownKeys = true }
    val story: Story by lazy { json.decodeFromString(Story.serializer(), Resources.text("story.json")) }
    val mini: List<Story> by lazy { json.decodeFromString(MiniBook.serializer(), Resources.text("mini.json")).stories }
    val dialogue: Map<String, Line> by lazy {
        json.decodeFromString(kotlinx.serialization.builtins.MapSerializer(String.serializer(), Line.serializer()), Resources.text("dialogue.json"))
    }
}

/** Saving and loading the game as JSON. Unknown or missing fields fall back to defaults. */
object Saves {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(s: GameState): String = json.encodeToString(GameState.serializer(), s)
    fun decode(text: String): GameState? = runCatching { json.decodeFromString(GameState.serializer(), text) }.getOrNull()?.takeIf { it.v == 1 }
}
