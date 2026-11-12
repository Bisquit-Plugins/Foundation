package host.bisquit.foundation.display.client

import host.bisquit.foundation.display.DisplayBlockEntity
import host.bisquit.foundation.display.TelemetryText
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.space.childrenOf
import host.bisquit.foundation.space.parentOf
import net.minecraft.core.Holder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal fun interface ScreenContent {
    fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, ticks: Float)
}

internal val SCREEN_CONTENTS: List<ScreenContent> = listOf(LogoContent, WorldMapContent, PlanetContent, SolarSystemContent, TelemetryContent)

private object LogoContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, ticks: Float) {
        canvas.fill(0xFF171717.toInt())
        val aspect = 256f / 140f
        val width = min(canvas.width - ScreenCanvas.BORDER * 2, (canvas.height - ScreenCanvas.BORDER * 2) * aspect)
        val height = width / aspect
        canvas.image(DisplayTextures.LOGO, (canvas.width - width) / 2, (canvas.height - height) / 2, width, height)
    }
}

private object WorldMapContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, ticks: Float) {
        val texture = DisplayClient.map(screen) ?: return
        val u = if (canvas.width < canvas.height) (1 - canvas.width / canvas.height) / 2 else 0f
        val v = if (canvas.height < canvas.width) (1 - canvas.height / canvas.width) / 2 else 0f
        canvas.image(texture, ScreenCanvas.BORDER, ScreenCanvas.BORDER, canvas.width - ScreenCanvas.BORDER * 2, canvas.height - ScreenCanvas.BORDER * 2,
            u0 = u, v0 = v, u1 = 1 - u, v1 = 1 - v)
    }
}

private object PlanetContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, ticks: Float) {
        val world = screen.level ?: return
        val bodies = world.registryAccess().celestialBodies
        val body = world.celestialBody ?: bodies.getHolder(CelestialBodies.OVERWORLD).orElse(null) ?: return
        bodyIcon(canvas, body, canvas.width / 2, canvas.height / 2, 11f / 70 * (max(canvas.width, canvas.height) - 0.2f))
        bodies.childrenOf(body.key()).forEach { orbit(canvas, it, ticks, planet = false) }
    }
}

private object SolarSystemContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, ticks: Float) {
        val world = screen.level ?: return
        val bodies = world.registryAccess().celestialBodies
        var star = world.celestialBody ?: bodies.getHolder(CelestialBodies.OVERWORLD).orElse(null) ?: return
        while (star.value().kind != CelestialBody.Kind.STAR) star = bodies.parentOf(star.value()) ?: return
        bodyIcon(canvas, star, canvas.width / 2, canvas.height / 2, 6f / 70 * (max(canvas.width, canvas.height) - 0.2f))
        bodies.childrenOf(star.key()).forEach { orbit(canvas, it, ticks, planet = true) }
    }
}

private fun bodyIcon(canvas: ScreenCanvas, body: Holder.Reference<CelestialBody>, x: Float, y: Float, size: Float) {
    body.value().icon?.let { canvas.image(it, x - size / 2, y - size / 2, size, size) }
}

private fun orbit(canvas: ScreenCanvas, body: Holder.Reference<CelestialBody>, ticks: Float, planet: Boolean) {
    val orbit = body.value().orbit ?: return
    var distance = orbit.distance
    if (distance >= 1.375f) distance = if (distance >= 1.5f) distance * 1.15f else distance + 0.075f
    val normalized = distance / 140 * if (planet) 25f else 3.5f
    val scale = max(canvas.width, canvas.height) - 0.2f
    val radius = normalized * scale
    val grey = ((0.1f + 0.65f * max(0f, 0.5f - normalized)) * 255).toInt()
    val color = 0xFF000000.toInt() or (grey shl 16) or (grey shl 8) or grey
    for (segment in 0 until 90) {
        val a = (segment * 2 * PI / 90).toFloat()
        val b = ((segment + 1) * 2 * PI / 90).toFloat()
        canvas.line(canvas.width / 2 + sin(a) * radius, canvas.height / 2 + cos(a) * radius,
            canvas.width / 2 + sin(b) * radius, canvas.height / 2 + cos(b) * radius, 0.002f, color)
    }
    if (orbit.period == 0f) return
    val angle = ticks / ((if (planet) 200f else 2f) * orbit.period) + orbit.phase
    val relSize = if (planet) { if (orbit.distance < 1.5f) 2f else 2.8f } else if (body.value().kind == CelestialBody.Kind.STATION) 3f else 4f
    bodyIcon(canvas, body, canvas.width / 2 + sin(angle) * radius, canvas.height / 2 + cos(angle) * radius, relSize / 70 * scale)
}

private object TelemetryContent : ScreenContent {
    override fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, ticks: Float) {
        val entity = TelemetryPreview.draw(canvas, screen, ticks % 1)
        canvas.text(TelemetryText.lines(screen.telemetry, screen.level?.dayTime ?: 0), TelemetryText.COLOR, reserveEntity = entity)
    }
}
