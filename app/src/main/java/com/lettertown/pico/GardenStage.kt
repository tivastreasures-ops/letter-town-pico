package com.lettertown.pico

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.lettertown.core.Plant
import com.lettertown.core.Rules
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.closeStage
import com.pico.spatial.ui.platform.containers.openStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

const val GARDEN_STAGE_ID = "GardenStage"

object GardenView {
    var open by mutableStateOf(false)
}

fun toggleGarden(context: Context) = CoroutineScope(Dispatchers.Default).launch {
    if (GardenView.open) { closeStage(); GardenView.open = false; return@launch }
    // Mixed: the room stays visible and the garden table sits in front of the player, like the Quest build.
    GardenView.open = context.openStage(GARDEN_STAGE_ID, StageStyle.Mixed) is OpenStageResult.Allowed
}

/** Each model's size as authored, measured by tools/glb_bounds.py, so it can be fitted like the web build's fit(). */
private object Bounds {
    private var table: JSONObject? = null
    fun of(ctx: Context, file: String): Pair<Vector3, Vector3>? {
        val t = table ?: runCatching { JSONObject(ctx.assets.open("model_bounds.json").bufferedReader().use { it.readText() }) }.getOrNull()?.also { table = it } ?: return null
        val b = t.optJSONObject(file) ?: return null
        val lo = b.getJSONArray("min"); val hi = b.getJSONArray("max")
        return Vector3(lo.getDouble(0).toFloat(), lo.getDouble(1).toFloat(), lo.getDouble(2).toFloat()) to
            Vector3(hi.getDouble(0).toFloat(), hi.getDouble(1).toFloat(), hi.getDouble(2).toFloat())
    }
}

private fun holder(pos: Vector3, yawDeg: Float = 0f, scale: Float = 1f) = Entity().apply {
    components.set(TransformComponent(pos, EulerAngles(0f, yawDeg, 0f), Vector3(scale)))
}

/**
 * Loads one of her GLB models and fits it: by height, or by its widest side when `byWidth`.
 * The model ends up standing on y=0, centred on x and z, like fit() and fitW() in source-webxr/app/main.js.
 */
private suspend fun model(ctx: Context, file: String, size: Float, byWidth: Boolean = false): Entity? = runCatching {
    val e = Entity.loadSuspend("asset://models/$file")
    val wrap = Entity().apply { components.set(TransformComponent(Vector3(0f, 0f, 0f), EulerAngles(0f, 0f, 0f), Vector3(1f))) }
    val b = Bounds.of(ctx, file)
    if (b != null) {
        val (lo, hi) = b
        val k = if (byWidth) size / max(max(hi.x - lo.x, hi.z - lo.z), 1e-3f) else size / max(hi.y - lo.y, 1e-3f)
        e.components.set(
            TransformComponent(Vector3(-(lo.x + hi.x) / 2 * k, -lo.y * k, -(lo.z + hi.z) / 2 * k), EulerAngles(0f, 0f, 0f), Vector3(k))
        )
    }
    wrap.addChild(e)
    wrap
}.onFailure { Log.w("LetterTown", "model $file did not load", it) }.getOrNull()

/** What a plot shows, with the same models and heights as drawPlot() in the web build. */
private fun lookFor(pl: Plant?): Pair<String, Float>? = when {
    pl == null -> null
    pl.stage == 0 -> "flowers/seed_magic.glb" to 0.05f
    pl.stage == 1 && pl.progress < 0.5 -> "flowers/sprout_seedling.glb" to 0.1f
    pl.stage == 1 -> "flowers/bud_${Rules.budColor(pl.species, pl.color)}.glb" to 0.14f
    else -> "flowers/${Rules.flowerKey(pl.species, pl.color)}.glb" to if (pl.species == "sunflower") 0.22f else 0.17f
}

private class GardenScene(private val ctx: Context, private val scope: CoroutineScope) {
    val root = holder(Vector3(0f, 0f, 0f))
    private val plots = List(8) { i ->
        // eight plots in a gentle arc on the garden table, the same arc as the Quest build
        val a = (i - 3.5f) * 0.2f
        holder(Vector3(sin(a) * 0.5f, 0f, -cos(a) * 0.5f + 0.5f), yawDeg = -Math.toDegrees(a.toDouble()).toFloat())
    }
    private val growing = List(8) { holder(Vector3(0f, 0.02f, 0f)) }
    private val shown = arrayOfNulls<String>(8)

    init {
        root.addChild(Entity().apply {
            components.set(TransformComponent(Vector3(0.6f, 1.2f, 0.6f), EulerAngles(-40f, 35f, 0f), Vector3(1f)))
            components.set(DirectionalLightComponent(Color4(1f, 0.96f, 0.9f, 1f), 3f))
        })
        plots.forEachIndexed { i, p -> root.addChild(p); p.addChild(growing[i]) }
        scope.launch(Dispatchers.Main) {
            plots.forEach { p ->
                model(ctx, "world/stoneplot.glb", 0.17f, byWidth = true)?.let { p.addChild(it) }
                model(ctx, "flowers/soilmound.glb", 0.03f)?.let { p.addChild(it) }
            }
            // Hudson keeps the player company beside the table, and the Word Cart waits on the other side.
            model(ctx, "hudson.glb", 0.62f)?.let { h -> holder(Vector3(-0.75f, -0.7f, -0.2f), yawDeg = 30f).also { it.addChild(h); root.addChild(it) } }
            model(ctx, "lettercart.glb", 0.9f)?.let { c -> holder(Vector3(0.95f, -0.7f, -0.3f), yawDeg = -35f).also { it.addChild(c); root.addChild(it) } }
        }
    }

    /** Swaps a plot's model when its plant changes stage, species or color. */
    fun sync() {
        val pots = GameStore.state?.pouch?.plots ?: return
        for (i in 0 until 8) {
            val look = lookFor(pots.getOrNull(i)?.plant)
            val key = look?.first
            if (shown[i] == key) continue
            shown[i] = key
            val slot = growing[i]
            slot.getChildren().toList().forEach { it.destroy() }
            if (look == null) continue
            scope.launch(Dispatchers.Main) {
                val m = model(ctx, look.first, look.second) ?: return@launch
                if (shown[i] == key) slot.addChild(m) else m.destroy()
            }
        }
    }
}

/** The garden table at about table height (0.7 m), half a metre in front of the player. */
@Composable
fun GardenStage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scene = remember { GardenScene(ctx, scope) }
    DisposableEffect(Unit) { onDispose { scene.root.destroy(); GardenView.open = false } }
    @Suppress("UNUSED_VARIABLE") val v = GameStore.version
    SpatialView(update = { _, _ -> scene.sync() }) { content, _ ->
        content.addEntity(scene.root)
        // The SpatialView origin is its own centre, not the Stage origin on the floor: convert once, as Measure Twice does.
        val o = scene.root.convertPositionFrom(Vector3(0f, 0f, 0f), null)
        scene.root.components[TransformComponent::class.java]?.setPosition(Vector3(o.x, o.y + 0.7f, o.z - 0.55f))
        scene.sync()
    }
}
