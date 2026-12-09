package host.bisquit.foundation.display.client

import host.bisquit.foundation.display.DisplayBlockEntity
import host.bisquit.foundation.display.TelemetryText
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.space.childrenOf
import host.bisquit.foundation.space.parentOf
import host.bisquit.foundation.utility.TelemetryData
import net.minecraft.client.Minecraft
import net.minecraft.core.Holder
import net.minecraft.network.chat.Component
import java.util.WeakHashMap
import kotlin.jvm.optionals.getOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

internal fun interface ScreenContent {
    fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, state: DisplayRenderState)
}

internal val SCREEN_CONTENTS: List<ScreenContent> = listOf(LogoContent, WorldMapContent, PlanetContent, SolarSystemContent, TelemetryContent)

private object LogoContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, state: DisplayRenderState) {
        canvas.fill(0xFF171717.toInt())
        val aspect = 256f / 140f
        val width = min(canvas.width - ScreenCanvas.BORDER * 2, (canvas.height - ScreenCanvas.BORDER * 2) * aspect)
        val height = width / aspect
        canvas.image(DisplayTextures.LOGO, (canvas.width - width) / 2, (canvas.height - height) / 2, width, height)
    }
}

private object WorldMapContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, state: DisplayRenderState) {
        val texture = DisplayClient.map(screen) ?: return
        val u = if (canvas.width < canvas.height) (1 - canvas.width / canvas.height) / 2 else 0f
        val v = if (canvas.height < canvas.width) (1 - canvas.height / canvas.width) / 2 else 0f
        canvas.image(texture, ScreenCanvas.BORDER, ScreenCanvas.BORDER, canvas.width - ScreenCanvas.BORDER * 2, canvas.height - ScreenCanvas.BORDER * 2,
            u0 = u, v0 = v, u1 = 1 - u, v1 = 1 - v)
    }
}

private object PlanetContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, state: DisplayRenderState) {
        val world = screen.level ?: return
        val bodies = world.registryAccess().celestialBodies
        val body = world.celestialBody ?: bodies.get(CelestialBodies.OVERWORLD).getOrNull() ?: return
        bodyIcon(canvas, body, canvas.width / 2, canvas.height / 2, 11f / 70 * (max(canvas.width, canvas.height) - 0.2f))
        bodies.childrenOf(body.key()).forEach { orbit(canvas, it, state.ticks, planet = false) }
    }
}

private object SolarSystemContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, state: DisplayRenderState) {
        val world = screen.level ?: return
        val bodies = world.registryAccess().celestialBodies
        var star = world.celestialBody ?: bodies.get(CelestialBodies.OVERWORLD).getOrNull() ?: return
        while (star.value().kind != CelestialBody.Kind.STAR) star = bodies.parentOf(star.value()) ?: return
        bodyIcon(canvas, star, canvas.width / 2, canvas.height / 2, 6f / 70 * (max(canvas.width, canvas.height) - 0.2f))
        bodies.childrenOf(star.key()).forEach { orbit(canvas, it, state.ticks, planet = true) }
    }
}

private fun bodyIcon(canvas: ScreenCanvas, body: Holder.Reference<CelestialBody>, x: Float, y: Float, size: Float) {
    body.value().icon?.let { canvas.image(it, x - size / 2, y - size / 2, size, size) }
}

private const val RING_SEGMENTS = 90
private val RING_SIN = FloatArray(RING_SEGMENTS + 1) { sin((it * 2 * PI / RING_SEGMENTS).toFloat()) }
private val RING_COS = FloatArray(RING_SEGMENTS + 1) { cos((it * 2 * PI / RING_SEGMENTS).toFloat()) }
/** A ring whose every chord lies past the canvas corners draws nothing. */
private val RING_CHORD = cos(PI / RING_SEGMENTS).toFloat()

private fun orbit(canvas: ScreenCanvas, body: Holder.Reference<CelestialBody>, ticks: Float, planet: Boolean) {
    val orbit = body.value().orbit ?: return
    var distance = orbit.distance
    if (distance >= 1.375f) distance = if (distance >= 1.5f) distance * 1.15f else distance + 0.075f
    val normalized = distance / 140 * if (planet) 25f else 3.5f
    val scale = max(canvas.width, canvas.height) - 0.2f
    val radius = normalized * scale
    val grey = ((0.1f + 0.65f * max(0f, 0.5f - normalized)) * 255).toInt()
    val color = 0xFF000000.toInt() or (grey shl 16) or (grey shl 8) or grey
    val centerX = canvas.width / 2
    val centerY = canvas.height / 2
    if (radius * RING_CHORD <= sqrt(centerX * centerX + centerY * centerY)) for (segment in 0 until RING_SEGMENTS) {
        canvas.line(centerX + RING_SIN[segment] * radius, centerY + RING_COS[segment] * radius,
            centerX + RING_SIN[segment + 1] * radius, centerY + RING_COS[segment + 1] * radius, 0.002f, color)
    }
    if (orbit.period == 0f) return
    val angle = ticks / ((if (planet) 200f else 2f) * orbit.period) + orbit.phase
    val relSize = if (planet) { if (orbit.distance < 1.5f) 2f else 2.8f } else if (body.value().kind == CelestialBody.Kind.STATION) 3f else 4f
    bodyIcon(canvas, body, canvas.width / 2 + sin(angle) * radius, canvas.height / 2 + cos(angle) * radius, relSize / 70 * scale)
}

/** Rows are rebuilt only when the screen's telemetry snapshot or its displayed clock changes. */
private object TelemetryContent : ScreenContent {
    private class Lines(val data: TelemetryData, val clock: Long, val rows: List<Component>, val widest: Int)
    private val lines = WeakHashMap<DisplayBlockEntity, Lines>()

    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, state: DisplayRenderState) {
        val portrait = state.portrait
        portrait?.let { TelemetryPreview.submit(canvas, it) }
        val data = screen.telemetry
        val clock = if (data.name.isEmpty() && !data.unitPresent) screen.level?.defaultClockTime ?: 0L else 0L
        val cached = lines[screen]?.takeIf { it.data === data && it.clock == clock } ?: run {
            val rows = TelemetryText.lines(data, clock).filterIndexed { index, text -> index < 4 || text.string.isNotEmpty() }
            Lines(data, clock, rows, rows.maxOf(Minecraft.getInstance().font::width)).also { lines[screen] = it }
        }
        canvas.text(cached.rows, cached.widest, TelemetryText.COLOR, reserveEntity = portrait != null)
    }
}
