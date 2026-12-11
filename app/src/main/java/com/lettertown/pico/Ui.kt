package com.lettertown.pico

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text

/** The storybook look from the web build's board: cream pages, brown ink, purple and green buttons. */
object Look {
    val page = Color(0xFFFFF6E6)
    val card = Color(0xFFFCEBCF)
    val ink = Color(0xFF4A3426)
    val soft = Color(0xFF8A6E58)
    val purple = Color(0xFF8E6CC9)
    val green = Color(0xFF4F9A52)
    val gold = Color(0xFFE2A93B)
    val rose = Color(0xFFD9708F)
    val off = Color(0xFFD9CDBB)
}

/** Her pictures from source-webxr/assets, decoded once. */
object Art {
    private val cache = HashMap<String, ImageBitmap?>()
    fun get(ctx: Context, path: String): ImageBitmap? = cache.getOrPut(path) {
        runCatching { ctx.assets.open(path).use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
    }
}

@Composable
fun Pic(path: String, size: Dp, modifier: Modifier = Modifier) {
    val bmp = Art.get(LocalContext.current, path) ?: return
    Image(bitmap = bmp, contentDescription = null, modifier = modifier.size(size))
}

@Composable
fun Txt(text: String, size: TextUnit = 20.sp, color: Color = Look.ink, modifier: Modifier = Modifier) =
    Text(text, color = color, fontSize = size, modifier = modifier)

/**
 * A board button. Works with a hand pinch, a finger poke, or a controller ray and trigger
 * (the PICO window system turns all three into the same click). The id lets the PICO test tools press it by name.
 */
@Composable
fun Btn(label: String, id: String, enabled: Boolean = true, color: Color = Look.purple, size: TextUnit = 20.sp, onClick: () -> Unit) {
    Text(
        label,
        color = if (enabled) Color.White else Look.soft,
        fontSize = size,
        modifier = Modifier
            .semantics { contentDescription = id }
            .background(if (enabled) color else Look.off, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.background(Look.card, RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
fun Across(gap: Dp = 10.dp, content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) { content() }
}

/** Lays items out in rows of `perRow`, since a wrapping row is not part of the PICO UI kit. */
@Composable
fun <T> Grid(items: List<T>, perRow: Int, gap: Dp = 10.dp, cell: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(perRow).forEach { row -> Across(gap) { row.forEach { cell(it) } } }
    }
}

fun String.title(): String = replaceFirstChar { it.uppercase() }
