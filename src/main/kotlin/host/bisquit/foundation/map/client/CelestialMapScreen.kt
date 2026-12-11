package host.bisquit.foundation.map.client

import com.mojang.blaze3d.platform.InputConstants
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.map.ChooseDestinationPayload
import host.bisquit.foundation.map.CreateStationPayload
import host.bisquit.foundation.map.MapBodies
import host.bisquit.foundation.map.MapBody
import host.bisquit.foundation.map.MapRole
import host.bisquit.foundation.map.MapRoute
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.map.OpenMapPayload
import host.bisquit.foundation.map.MapScreenClosed
import host.bisquit.foundation.map.RenameStationPayload
import host.bisquit.foundation.map.Station
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.Orbit
import host.bisquit.foundation.space.Star
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.celestialBody
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.PlayerFaceExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.util.ARGB
import net.minecraft.util.Mth
import net.minecraft.util.StringUtil
import net.minecraft.util.Util
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import org.joml.Matrix3x2f
import org.joml.Matrix4f
import org.joml.Vector2f
import org.joml.Vector3f
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The galaxy map. With [travel] null it is only for browsing; otherwise the server opened it as a rocket reached
 * space, and the player picks one of the offered bodies (or one of their stations) and launches.
 *
 * Bodies orbit on an isometric plane that the player pans by dragging or with the movement keys and zooms with the
 * wheel. Clicking a body selects it and shows its information; clicking it again zooms in to its moons and stations.
 */
internal class CelestialMapScreen(var travel: OpenMapPayload?) : Screen(Component.translatable("key.foundation.celestial_map")) {
    private enum class Selection {
        UNSELECTED, SELECTED, ZOOMED;

        fun next() = entries[min(ordinal + 1, ZOOMED.ordinal)]
    }

    private class Hit(val body: MapBody, val x: Float, val y: Float, val half: Float)

    private val mc = Minecraft.getInstance()
    private val bodies = MapBodies(checkNotNull(mc.level) { "The celestial map needs a level" }.registryAccess().celestialBodies)
    private val browsing = travel == null
    private val current = mc.level?.celestialBody?.key()?.let(bodies::get)
    private val drawOrder = bodies.all.filter { it.role != MapRole.SYSTEM }.sortedBy { it.role.ordinal }

    private var selection = Selection.UNSELECTED
    private var selected: MapBody? = null
    private var lastSelected: MapBody? = null
    private var selectedParent: MapBody =
        (current ?: bodies[CelestialBodies.OVERWORLD])?.let(bodies::systemOf) ?: bodies.systems.first()
    private var selectedStation: Station? = null
    private var stationListOffset = 0
    private var renaming: String? = null

    private var zoom = 0f
    private var planetZoom = 0f
    private var preSelectZoom = 0f
    private var doneZooming = false
    private var position = Vector2f()
    private var preSelectPosition = Vector2f()
    private val translation = Vector2f()
    private var dragging = false

    private var lastFrame = Util.getMillis()
    private var frameTime = 0f
    private var sinceOpen = 0f
    private var total = 0f
    private var sinceSelection = 0f
    private var sinceUnselection = -1f
    private var animateGrandchildren = 0f

    private var showStarList = false
    private var smallPage = 0
    private var scroll = 0
    private var createOffset = 0
    private var transit: MapRoute? = null
    private var transitProgress = 0.0
    private var pendingDestination: ChooseDestinationPayload? = null

    private val nebula = NEBULAE.random()
    private val nebulaBlue = Random.nextFloat()
    private val imageOffset = Vector2f()

    private var border = 0
    private var edge = 0
    private var view = Matrix4f()
    /** [view] as seen on the screen, for drawing in the map plane with the GUI's two-dimensional pose. */
    private var flatView = Matrix3x2f()
    private val positions = HashMap<ResourceKey<CelestialBody>, Vector2f>()
    private val hits = mutableListOf<Hit>()
    private val ringPoints = List(RING_POINTS) { Vector2f() }
    private val innerRingPoints = List(RING_POINTS) { Vector2f() }
    private val projected = Vector3f()
    private var info: Pair<MapBody, List<InfoLine>>? = null
    private lateinit var canvas: MapCanvas

    init {
        position = Vector2f(pos(selectedParent))
        preSelectPosition = Vector2f(position)
    }

    private val lhs get() = border + edge
    private val zoomed get() = selection == Selection.ZOOMED
    private val creative get() = mc.player?.abilities?.instabuild == true

    override fun init() {
        border = width / 65
        edge = border / 4
    }

    override fun isPauseScreen() = false

    override fun shouldCloseOnEsc() = browsing

    override fun removed() {
        super.removed()
        if (!browsing && mc.connection != null) ClientPacketDistributor.sendToServer(MapScreenClosed)
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor) {}

    override fun extractRenderState(graphics: GuiGraphicsExtractor) {
        val mouseX = graphics.mouseX()
        val mouseY = graphics.mouseY()
        canvas = MapCanvas(graphics)
        advanceTime()
        drawBackdrop()
        zoom = advancedZoom()
        positions.clear()
        position = advancedTranslation()
        translation.zero()
        view = Matrix4f().translate(width / 2f, (height / 2).toFloat(), 0f)
            .rotateX(Math.toRadians(55.0).toFloat()).rotateZ(Math.toRadians(-45.0).toFloat())
            .scale(1.1f + zoom).translate(-position.x, -position.y, 0f)
        flatView = Matrix3x2f(view.m00(), view.m01(), view.m10(), view.m11(), view.m30(), view.m31())
        if (selected?.role == MapRole.STAR) drawDistanceRings()
        drawOrbits()
        drawVortices()
        drawBodies()
        drawCursor()
        drawPanels(mouseX, mouseY)
        drawBorder()
    }

    override fun tick() {
        if (renaming == null && (selected == null || !zoomed)) {
            val options = mc.options
            fun down(key: KeyMapping) = InputConstants.isKeyDown(key.key.value)
            if (down(options.keyLeft)) pan(-2f, -2f, -1f, 0f)
            if (down(options.keyRight)) pan(2f, 2f, 1f, 0f)
            if (down(options.keyUp)) pan(2f, -2f, 0f, -1f)
            if (down(options.keyDown)) pan(-2f, 2f, 0f, 1f)
        }
    }

    private fun pan(x: Float, y: Float, imageX: Float, imageY: Float) {
        translation.add(x, y)
        imageOffset.set((imageOffset.x + imageX).coerceIn(-150f, 20f), (imageOffset.y + imageY).coerceIn(-80f, 20f))
    }

    /** Animation clocks use [SPEED] units per second; the original advanced once per frame by the partial tick. */
    private fun advanceTime() {
        val now = Util.getMillis()
        frameTime = min((now - lastFrame) / 1000f * SPEED, 5f)
        lastFrame = now
        sinceOpen += frameTime
        total += frameTime
        if (selected != null) sinceSelection += frameTime
        if (selected == null && sinceUnselection >= 0f) sinceUnselection += frameTime
        transit?.let { route ->
            transitProgress += route.speed * frameTime
            if (transitProgress >= route.duration) {
                pendingDestination?.let { ClientPacketDistributor.sendToServer(it) }
                transit = null
                pendingDestination = null
                onClose()
            }
        }
    }

    private fun advancedZoom(): Float {
        if (total < 30f) return lerp(-0.75f, 0f, sqrt(clamp01(total / 30f)))
        if (selected == null || !zoomed) {
            if (doneZooming) return zoom
            val unzoom = lerp(zoom, preSelectZoom, clamp01(sinceUnselection / 100f))
            if (unzoom <= preSelectZoom + 0.05f) {
                zoom = preSelectZoom
                sinceUnselection = -1f
                doneZooming = true
            }
            return unzoom
        }
        if (doneZooming) return 12f + planetZoom
        return lerp(zoom, 12f, clamp01((sinceSelection - 20f) / 40f)).also { if (it >= 11.95f) doneZooming = true }
    }

    private fun advancedTranslation(): Vector2f {
        val sel = selected
        if (sel == null) {
            if (sinceUnselection > 0f) {
                val t = clamp01(sinceUnselection / 100f)
                if (t >= 0.999999f) sinceUnselection = 0f
                return lerp(position, preSelectPosition, t)
            }
            return Vector2f(position).add(translation)
        }
        if (!zoomed) {
            if (sel.role == MapRole.SATELLITE) return bodies.parentOf(sel)?.let { Vector2f(pos(it)) } ?: Vector2f(position)
            return Vector2f(position).add(translation)
        }
        val from = lastSelected?.let(::pos) ?: position
        return lerp(from, pos(sel), clamp01((sinceSelection - 18f) / 7.5f))
    }

    private fun project(world: Vector2f) = view.transformPosition(Vector3f(world.x, world.y, 0f)).let { Vector2f(it.x, it.y) }

    /** Position on the map plane: systems by galaxy position, everything else orbiting its parent. */
    private fun pos(body: MapBody): Vector2f = positions.getOrPut(body.key) {
        when (body.role) {
            MapRole.SYSTEM -> body.body.galaxyPosition?.let { Vector2f(it.x.toFloat(), it.y.toFloat()).mul(SYSTEM_SPACING) } ?: Vector2f()
            MapRole.STAR -> bodies.parentOf(body)?.let { Vector2f(pos(it)) } ?: Vector2f()
            MapRole.PLANET, MapRole.SATELLITE -> {
                val parent = bodies.parentOf(body)?.let(::pos) ?: Vector2f()
                val orbit = body.body.orbit
                if (orbit == null) Vector2f(parent) else {
                    val timeScale = if (body.role == MapRole.PLANET) 200f else 2f
                    val angle = if (orbit.period == 0f) orbit.phase else total / (timeScale * orbit.period) + orbit.phase
                    orbitPoint(orbit, orbitRadius(body), angle).add(parent)
                }
            }
        }
    }

    private fun orbitRadius(body: MapBody) = 3f * (body.body.orbit?.distance ?: 0f) * if (body.role == MapRole.PLANET) 25f else 0.2f

    private fun orbitPoint(orbit: Orbit?, radius: Float, angle: Float): Vector2f {
        val x = sin(angle) * radius
        val y = cos(angle) * radius
        if (orbit == null) return Vector2f(x, y)
        fun stretch(value: Float) = if (value > 0f) value else 1f
        return Vector2f((x + orbit.offset.x) * stretch(orbit.stretch.x), (y + orbit.offset.y) * stretch(orbit.stretch.y))
    }

    /**
     * Projects the ring into [into], reused across frames, and returns it, or null when [cull] is set and the ring's screen
     * bounds miss the view.
     */
    private fun ring(center: Vector2f, radius: Float, orbit: Orbit? = null, into: List<Vector2f> = ringPoints, cull: Boolean = true): List<Vector2f>? {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (i in 0 until RING_POINTS) {
            var x = RING_SIN[i] * radius
            var y = RING_COS[i] * radius
            if (orbit != null) {
                x = (x + orbit.offset.x) * if (orbit.stretch.x > 0f) orbit.stretch.x else 1f
                y = (y + orbit.offset.y) * if (orbit.stretch.y > 0f) orbit.stretch.y else 1f
            }
            view.transformPosition(x + center.x, y + center.y, 0f, projected)
            into[i].set(projected.x, projected.y)
            minX = min(minX, projected.x)
            minY = min(minY, projected.y)
            maxX = max(maxX, projected.x)
            maxY = max(maxY, projected.y)
        }
        return into.takeIf { !cull || maxX >= 0f && minX <= width && maxY >= 0f && minY <= height }
    }

    private fun iconWidth(body: MapBody): Int {
        val enlarged = body == selected && selection == Selection.SELECTED
        val size = (if (body.role == MapRole.SATELLITE && body.body.size < 0.9f) 1f else body.body.size).coerceIn(0.3f, 5f)
        return when (body.role) {
            MapRole.STAR -> (if (enlarged) 12 else 8) * size
            MapRole.PLANET, MapRole.SATELLITE -> (if (enlarged) 6 else 4) * size
            MapRole.SYSTEM -> 2f
        }.toInt()
    }

    /** How visible a body's orbit is; satellites at 0 are hidden, other bodies are always drawn. */
    private fun alpha(body: MapBody): Float {
        val sel = selected
        if (body.role == MapRole.SATELLITE) {
            val isSelected = body == sel || (bodies.parentOf(body) == sel && selection != Selection.SELECTED)
            val ready = lastSelected != null || sinceSelection > 35f
            val isSibling = sel != null && body in bodies.siblingsOf(sel)
            val possible = !body.isStation || travel?.bodies?.contains(body.key) == true
            return when {
                (!isSelected && !isSibling) || !possible -> 0f
                zoomed && !(isSelected && ready) && !isSibling -> clamp01((sinceSelection - 30f) / 15f)
                else -> 1f
            }
        }
        val childSelected = sel?.role == MapRole.SATELLITE
        val ownChildSelected = childSelected && bodies.parentOf(sel) == body
        if (sel != body && !ownChildSelected && (zoomed || childSelected)) {
            return if (lastSelected != null || childSelected) 0f else 0.4f - min(sinceSelection / 25f, 0.4f)
        }
        return 1f
    }

    private fun drawBackdrop() {
        canvas.graphics.fill(0, 0, width, height, BLACK)
        if (!AdminConfig.enableImgOnGalaxyMap.get()) return
        var x = -40f + imageOffset.x
        while (x < width) {
            var y = -40f + imageOffset.y
            while (y < height) {
                canvas.image(GALAXY, x, y, 512f, 512f)
                y += 512f
            }
            x += 512f
        }
        canvas.image(
            nebula, -40f + imageOffset.x * 2.5f, -40f + imageOffset.y * 2.5f,
            mc.window.width.toFloat(), mc.window.height.toFloat(), rgba(0.5f, 0.4f, nebulaBlue, 0.5f),
        )
    }

    private fun drawDistanceRings() {
        val star = selected ?: return
        val center = pos(star)
        val pose = canvas.graphics.pose()
        for (count in 1..8) {
            ring(center, 1000f * count)?.let { canvas.loop(it, rgba(0.2f, 0.2f, 0.2f, 0.5f), lineWidth()) }
            pose.pushMatrix()
            pose.mul(flatView)
            canvas.graphics.text(font, "${count * 5} l.y.", (center.x + 1000f * count).toInt(), center.y.toInt(), WHITE, false)
            pose.popMatrix()
        }
    }

    /** Ring colors in [BANDS] mark a belt drawn as a band instead of an orbit line. */
    private fun drawOrbits() {
        var count = 0
        for (body in drawOrder) {
            val alpha = alpha(body) * (zoom + 0.8f)
            if (alpha <= 0f) continue
            val even = count++ % 2 == 0
            val color = when {
                body == selected -> rgba(0f, 0.4f, 0.9f)
                even -> rgba(0f, 0.2857143f, 0.64285713f, alpha / 1.4f)
                else -> rgba(0f, 0.4f, 0.9f, alpha / 2.4f)
            }
            if (body.role == MapRole.STAR) {
                body.body.star?.habitableZone?.takeIf { showZones }?.let { drawZone(pos(body), 72f * it.start, 78f * it.endInclusive, ZONE_GREEN) }
                continue
            }
            val orbit = body.body.orbit ?: continue
            val center = bodies.parentOf(body)?.let(::pos) ?: continue
            val band = BANDS[body.body.ringColor]
            when {
                showZones && body.body.ringColor == 0 -> {}
                showZones && band != null -> {
                    val (inner, outer) = if (body.role == MapRole.PLANET) 72f to 78f else 1 / 1.9f to 1 / 1.5f
                    drawZone(center, inner * orbit.distance, outer * orbit.distance, band)
                }
                else -> ring(center, orbitRadius(body), orbit)?.let { canvas.loop(it, color, lineWidth()) }
            }
        }
    }

    private fun drawZone(center: Vector2f, inner: Float, outer: Float, rgb: Int) {
        val outerRing = ring(center, outer) ?: return
        val innerRing = ring(center, inner, into = innerRingPoints, cull = false) ?: return
        val r = ARGB.red(rgb) / 255f
        val g = ARGB.green(rgb) / 255f
        val b = ARGB.blue(rgb) / 255f
        canvas.loop(outerRing, rgba(r, g, b, 0.5f), lineWidth())
        canvas.loop(innerRing, rgba(r, g, b, 0.5f), lineWidth())
        canvas.band(innerRing, outerRing, rgba(r, g, b, 0.1f))
    }

    private fun drawVortices() {
        val pose = canvas.graphics.pose()
        for (body in drawOrder) {
            if (body.role != MapRole.STAR || body.body.star?.type != Star.Type.BLACK_HOLE) continue
            val p = pos(body)
            val size = iconWidth(body) * 4f
            pose.pushMatrix()
            pose.mul(flatView)
            pose.translate(p.x, p.y)
            pose.rotate((total % 360f * 2f) * Mth.DEG_TO_RAD)
            canvas.image(VORTEX, -size / 2, -size / 2, size, size)
            pose.popMatrix()
        }
    }

    private fun drawBodies() {
        hits.clear()
        val pose = canvas.graphics.pose()
        val drawn = drawOrder.filter { body -> alpha(body).let { if (body.isStation) it > 0f else it >= 0f } }
        for (body in drawn) {
            val p = project(pos(body))
            val scale = bodyScale(body)
            val width = iconWidth(body)
            val extent = scale * max(GLOW_EXTENT * width, HIT_EXTENT)
            if (p.x + extent < 0f || p.x - extent > this.width || p.y + extent < 0f || p.y - extent > height) continue
            pose.pushMatrix()
            pose.translate(p.x, p.y)
            pose.scale(scale, scale)
            spin(body)?.let { pose.rotate(it * Mth.DEG_TO_RAD) }
            body.body.star?.let { drawGlow(it, width) }
            body.body.icon?.let { icon ->
                val nudge = if (width % 2 != 0 && body.body.size < 1f) -0.5f else 0f
                val corner = (-width / 2).toFloat() + nudge
                canvas.image(icon, corner, corner, width.toFloat(), width.toFloat())
            }
            RINGS[body.key.identifier().path]?.draw(width)
            pose.popMatrix()
            val half = 2f * scale * (if (body.role == MapRole.STAR) 2f else 1f) * (if (body == selected) 1.5f else 1f)
            hits += Hit(body, p.x, p.y, half)
        }
        val labelScale = if (zoom + 0.5f > 0f) min(zoom + 0.5f, 0.7f) else 0f
        val marked = if (selection == Selection.UNSELECTED && current?.role == MapRole.SATELLITE) bodies.parentOf(current) else current
        for (body in drawn) {
            val satellite = body.role == MapRole.SATELLITE
            if (!(selection == Selection.UNSELECTED && !satellite) && !(zoomed && satellite)) continue
            val p = project(pos(body))
            val scale = bodyScale(body) * labelScale
            pose.pushMatrix()
            pose.translate(p.x, p.y)
            pose.scale(scale, scale)
            canvas.graphics.text(font, body.name, 4 + iconWidth(body), -5, if (body.role == MapRole.STAR) YELLOW else WHITE, false)
            if (body == marked) mc.player?.let { player ->
                pose.scale(0.25f, 0.25f)
                PlayerFaceExtractor.extractRenderState(canvas.graphics, player.skin, 20 + font.width(body.name) * 5, -18, 32)
            }
            pose.popMatrix()
        }
    }

    private fun bodyScale(body: MapBody) = (1.1f + zoom) * if (body.role == MapRole.SATELLITE) 0.25f else 1f

    private fun drawGlow(star: Star, width: Int) {
        if (star.type == Star.Type.BLACK_HOLE) return
        val rgb = STAR_COLORS.getValue(star.color)
        val radius = width * 4f * min(2f - zoom / 2f, 2f)
        val pose = canvas.graphics.pose()
        pose.pushMatrix()
        pose.scale(radius, radius)
        canvas.fan(ORIGIN, ARGB.color(178, rgb), GLOW_RIM, 0)
        pose.popMatrix()
    }

    private fun spin(body: MapBody): Float? = when {
        body.key.identifier().path == "haumea" -> (Util.getMillis() / 1000 % 360).toFloat()
        body.body.ringColor == 0xFF0000 -> (Util.getMillis() / 10 % 360).toFloat()
        else -> null
    }

    private fun drawCursor() {
        val sel = selected ?: return
        val pose = canvas.graphics.pose()
        val p = project(pos(sel))
        val scale = 1.1f + zoom
        val satellite = sel.role == MapRole.SATELLITE
        pose.pushMatrix()
        pose.translate(p.x, p.y)
        when (selection) {
            Selection.SELECTED -> {
                pose.scale(scale / 15f, scale / 15f)
                val pulse = if (zoom < 4.9f) sin(sinceSelection / 2f) * 0.5f + 0.5f else 1f
                val half = floor(iconWidth(sel) / 2.0 * if (satellite) 9.0 else 30.0).toFloat()
                canvas.sprite(MAIN0, -half, -half, half * 2, half * 2, 266f, 29f, 100f, 100f, rgba(1f, 1f, 0f, pulse))
                val nameScale = if (satellite) 2f else 12f
                pose.scale(nameScale, nameScale)
                canvas.graphics.text(font, sel.name, 4 + iconWidth(sel), -5, if (sel.role == MapRole.STAR) YELLOW else WHITE, false)
            }
            Selection.ZOOMED -> {
                val shrink = max(0.3f, 1.5f / (max(sinceSelection, 0.01f) / 5f)) * 2f / (zoom + 1f - planetZoom)
                pose.scale(scale * shrink, scale * shrink)
                val pulse = if (zoom < 4.9f) sin(sinceSelection) * 0.5f + 0.5f else 1f
                val half = iconWidth(sel) * 13f
                canvas.sprite(MAIN0, -half, -half, half * 2, half * 2, 266f, 29f, 100f, 100f, rgba(0.4f, 0.8f, 1f, pulse))
            }
            Selection.UNSELECTED -> {}
        }
        pose.popMatrix()
    }

    private fun drawBorder() {
        val g = canvas.graphics
        g.fill(0, 0, border, height, GREY2)
        g.fill(width - border, 0, width, height, GREY2)
        g.fill(0, 0, width, border, GREY2)
        g.fill(0, height - border, width, height, GREY2)
        g.fill(border, border, border + edge, height - border, GREY0)
        g.fill(border, border, width - border, border + edge, GREY0)
        g.fill(width - border - edge, border, width - border, height - border, GREY1)
        g.fill(border + edge, height - border - edge, width - border, height - border, GREY1)
    }

    private fun drawPanels(mouseX: Int, mouseY: Int) {
        val rhs = width - lhs
        val top = lhs
        val bot = height - lhs
        canvas.sprite(MAIN0, lhs, top, 74, 11, 0, 392, 148, 22, BLUE)
        centered(upper("catalog"), lhs + 40, top + 1, WHITE)

        val slide = min(95f, sinceOpen * 12f).toInt()
        val sel = selected
        val planetZoomedNotMoon = zoomed && selectedParent.role != MapRole.PLANET
        canvas.sprite(MAIN0, lhs - 95 + slide, top + 12, 95, 41, 0, 436, 95, 41, BLUE)
        if (bodies.systems.size > 1) canvas.sprite(MAIN0, lhs - 11 + slide, top + 37, 5, 5, 110, 448, 5, 5, YELLOW, flipY = true)
        text(if (planetZoomedNotMoon && sel != null) sel.name else parentName(), lhs + 9 - 95 + slide, top + 34, YELLOW)
        canvas.sprite(MAIN0, lhs + 2 - 95 + slide, top + 14, 93, 17, 95, 436, 93, 17, YELLOW)
        text(if (planetZoomedNotMoon) parentName() else grandparentName(), lhs + 7 - 95 + slide, top + 16, LIGHT_BLUE)
        if (showStarList) drawStarList(slide)
        drawCatalog(catalog(), 0, 0, true)

        if (browsing) {
            canvas.sprite(MAIN0, rhs - 74, top, 74, 11, 0, 392, 148, 22, RED, flipX = true)
            centered(upper("exit"), rhs - 40, top + 1, WHITE)
        }
        val toggles = listOf(
            if (small) "small_mode" else "normal_mode",
            if (showInfo) "disable_info" else "enable_info",
            if (showZones) "disable_zones" else "enable_zones",
        )
        toggles.forEachIndexed { i, key ->
            val y = bot - 44 + i * 14
            canvas.sprite(MAIN0, rhs - 40, y, 40, 12, 0, 456, 40, 12, BLUE, flipX = true)
            canvas.sprite(MAIN0, rhs - 85, y, 45, 12, 50, 456, 45, 12, BLUE, flipX = true)
            text(mapText(key), rhs - 77, y + 2, WHITE)
        }

        if (sel != null) {
            if (sel.isStation) drawStationList(sel, rhs, top) else if (showInfo) drawInfo(sel, rhs, top, bot)
            if (!sel.isStation) costOf(sel)?.let { drawStationCost(it, rhs, top, mouseX, mouseY) }
            canvas.sprite(MAIN0, lhs, top, 74, 11, 0, 392, 148, 22, rgba(1f, 1f, 1f, 0.3f - min(0.3f, sinceSelection / 50f)))
            centered(upper("catalog"), lhs + 40, top + 1, WHITE)
            val nameBox = when {
                !sel.isStation -> BLUE
                selectedStation?.owner == mc.player?.uuid -> GREEN
                else -> RED
            }
            canvas.sprite(MAIN0, width / 2 - 47, top, 94, 11, 0, 414, 188, 22, nameBox)
            if (!sel.isStation) {
                val reach = canReach(sel)
                val tint = if (reach) GREEN else RED
                canvas.sprite(MAIN0, width / 2 - 30, top + 11, 30, 11, 0, 414, 60, 22, tint)
                canvas.sprite(MAIN0, width / 2, top + 11, 30, 11, 128, 414, 60, 22, tint)
                val rocket = mc.player?.vehicle as? RocketEntity
                val source = current ?: bodies[CelestialBodies.OVERWORLD]
                val tier = if (!browsing && rocket != null && source != null)
                    MapRoute.between(bodies, source, sel, rocket.tier.tier, rocket.engine, rocket.fuel, creative).tier else sel.body.tier
                centered(mapText("tier", tier?.toString() ?: "?"), width / 2, top + 13, if (reach) GREY4 else RED3)
            }
            centered(if (sel.isStation) upper("rename") else sel.name, width / 2, top + 2, WHITE)
            canvas.sprite(MAIN0, lhs + 4, top, 83, 12, 0, 477, 83, 12, BLUE)
            if (!browsing) {
                canvas.sprite(MAIN0, rhs - 74, top, 74, 11, 0, 392, 148, 22, if (canLaunch(sel)) GREEN else RED, flipX = true)
                centered(transit?.let { Component.literal("${(transitProgress * 100 / it.duration).toInt()}%") } ?: upper("launch"), rhs - 40, top + 2, WHITE)
            }
            if (selection == Selection.SELECTED && !sel.isStation) drawZoomHint(sel, rhs)
            renaming?.takeIf { sel.isStation }?.let(::drawRenameDialog)
        }
    }

    private fun drawStarList(slide: Int) {
        bodies.systems.forEachIndexed { index, system ->
            val x = lhs + index / 7 * 150 + slide
            val y = lhs + 30 * (index % 7)
            canvas.sprite(MAIN2, x + 3, y + 8, 140, 30, 275, 160, 140, 30, rgba(0f, 0.6f, 1f, slide / 95f))
            bodies.mainStar(system)?.body?.icon?.let { canvas.image(it, x + 14f, y + 15f, 16f, 16f) }
            text(system.name, x + 43, y + 19, YELLOW)
        }
    }

    /** The bodies the catalog lists: a zoomed planet's moons, or the selected parent's children, a page at a time in small mode. */
    private fun catalog(all: Boolean = false): List<MapBody> {
        val parent = selected?.takeIf { zoomed && selectedParent.role != MapRole.PLANET } ?: selectedParent
        val listed = listedUnder(parent)
        return if (small && !all) listed.drop(scroll).take(CATALOG_PAGE) else listed
    }

    private fun drawCatalog(children: List<MapBody>, xBase: Int, yPrior: Int, recursive: Boolean): Int {
        val x0 = xBase + lhs
        val yBase = lhs + 50 + yPrior
        var y = 0
        children.forEachIndexed { i, child ->
            val isSelected = child == selected
            val x = x0 + if (isSelected) 5 else 0
            val shown = (sinceOpen * 25f - 95f * i).coerceIn(0f, 95f)
            val a = shown / 95f
            val glow = if (isSelected) 0.2f else 0f
            val bar = when {
                child.body.reachable -> if (isSelected) rgba(0f, 1f, 1f, a) else rgba(0f, 0.6f + glow, 0f, a)
                child.body.star != null -> rgba(0f, 0.4f, 0.6f + glow, a)
                listedUnder(child).any { it.body.reachable } -> rgba(0.6f + glow, 0.6f, 0f, a)
                else -> rgba(0.6f + glow, 0f, 0f, a)
            }
            canvas.sprite(MAIN0, 3 + x, yBase + y + 1, 86, 10, 0, 489, 86, 10, bar)
            canvas.sprite(MAIN0, 2 + x, yBase + y, 93, 12, 95, 464, 93, 12, rgba(3 * glow, 0.6f + 2 * glow, 1f, a))
            if (shown > 0f) {
                child.body.icon?.let { canvas.image(it, x + 7f, yBase + y + 2f, 8f, 8f) }
                text(if (child.isStation) mapText("space_station") else child.name, 17 + x, yBase + y + 2, 0xFFE0E0E0.toInt())
            }
            y += 14
            val grandchildren = if (recursive && isSelected) listedUnder(child).take(if (small) CATALOG_PAGE else Int.MAX_VALUE) else emptyList()
            if (grandchildren.isNotEmpty()) {
                val full = 14f * grandchildren.size
                if (animateGrandchildren >= full) {
                    animateGrandchildren = full
                    y += drawCatalog(grandchildren, 10, y, false)
                } else {
                    if (animateGrandchildren >= 14f) drawCatalog(grandchildren.take((animateGrandchildren / 14f).toInt()), 10, y, false)
                    y += animateGrandchildren.toInt()
                    animateGrandchildren += frameTime * 4f
                }
            }
        }
        if (small && recursive) {
            canvas.sprite(MAIN2, border + 18, yBase + y - 1, 62, 4, 280, 74, 62, 4, BLUE, flipY = true)
            if (scroll != 0) canvas.sprite(MAIN2, border + 47, yBase - 4, 7, 3, 344, 74, 7, 3, YELLOW)
            if (scroll < catalog(all = true).size - CATALOG_PAGE) canvas.sprite(MAIN2, border + 47, yBase + y, 7, 3, 344, 74, 7, 3, YELLOW, flipY = true)
        }
        return y
    }

    private fun drawInfo(sel: MapBody, rhs: Int, top: Int, bot: Int) {
        val slider = min(sinceSelection * 8f, 125f).toInt()
        val x = rhs - slider
        var panelTop = lhs + 100
        when {
            !sel.body.reachable -> {
                if (small) panelTop = height - edge - 250
                canvas.sprite(MAIN2, x - 7, panelTop + 12, 133, 31, 0, 79, 266, 62, BLUE, flipX = true)
                canvas.sprite(MAIN2, x - 7, panelTop + 43, 133, 37, 0, 442, 266, 70, BLUE, flipX = true)
            }
            !small -> canvas.sprite(MAIN2, x - 7, panelTop + 13, 133, 237, 0, 79, 266, 433, BLUE, flipX = true)
            else -> {
                panelTop = height - edge - 250
                canvas.sprite(MAIN2, x - 7, panelTop + 13, 133, 80, 0, 79, 266, 142, BLUE, flipX = true)
                canvas.sprite(MAIN2, x - 7, panelTop + 93, 133, 17, 0, 472, 266, 40, BLUE, flipX = true)
                canvas.sprite(MAIN0, x + 5, panelTop + 112, 30, 11, 0, 414, 60, 22, BLUE)
                canvas.sprite(MAIN0, x + 35, panelTop + 112, 50, 11, 128, 414, 40, 22, BLUE)
                canvas.sprite(MAIN0, x + 85, panelTop + 112, 30, 11, 128, 414, 60, 22, BLUE)
                text(Component.literal("<-"), x + 13, panelTop + 114, CYAN)
                text(mapText("page", "${smallPage + 1}"), x + 45, panelTop + 114, CYAN)
                text(Component.literal("->"), x + 100, panelTop + 114, CYAN)
            }
        }
        val lines = info?.takeIf { it.first == sel }?.second ?: BodyInfo.lines(sel, bodies).also { info = sel to it }
        for (line in lines) {
            val color = if (line.header) CYAN else WHITE
            when {
                !small -> text(line.text, x, top + 115 + line.y, color)
                line.page == null || line.page == smallPage -> text(line.text, x, bot - 225 + line.smallY, color)
            }
        }
    }

    private fun drawStationList(sel: MapBody, rhs: Int, top: Int) {
        val stations = stationsAt(sel)
        val shown = min(height / 2 / 14, stations.size)
        val station = selectedStation
        canvas.sprite(MAIN1, rhs - 95, top, 95, 53, if (station == null) 95 else 0, 186, 95, 53, BLUE)
        canvas.sprite(MAIN1, rhs - 85, top + 45, 61, 4, 0, 239, 61, 4, if (stationListOffset <= 0) GREY_TINT else BLUE)
        canvas.sprite(MAIN1, rhs - 85, top + 49 + shown * 14, 61, 4, 0, 239, 61, 4,
            if (shown + stationListOffset >= stations.size) GREY_TINT else BLUE, flipY = true)
        if (station == null) split(mapText("select_station"), rhs - 47, top + 20, 91, WHITE) else {
            text(mapText("station_owner"), rhs - 85, top + 18, WHITE)
            centered(Component.literal(station.ownerName), rhs - 47, top + 30, WHITE)
        }
        stations.drop(stationListOffset).take(shown).forEachIndexed { i, entry ->
            val x = rhs - 95 - if (entry.id == station?.id) 5 else 0
            canvas.sprite(MAIN0, x, top + 50 + i * 14, 93, 12, 95, 464, 93, 12, BLUE, flipX = true)
            val name = if (font.width(entry.name) < 80) entry.name else font.plainSubstrByWidth(entry.name, 80 - font.width("...")) + "..."
            text(Component.literal(name), x + 7, top + 52 + i * 14, WHITE)
        }
    }

    private fun drawStationCost(cost: List<SizedIngredient>, rhs: Int, top: Int, mouseX: Int, mouseY: Int) {
        val g = canvas.graphics
        val notice = mapText("can_create_station")
        val extraLines = max(0, font.split(notice, 91).size - 2)
        val rows = (cost.size + 3) / 4
        createOffset = extraLines * font.lineHeight
        canvas.sprite(MAIN1, rhs - 95, top + 16, 93, 4, 159, 102, 93, 4, BLUE)
        repeat(extraLines) { canvas.sprite(MAIN1, rhs - 95, top + 20 + it * font.lineHeight, 93, font.lineHeight, 159, 106, 93, font.lineHeight, BLUE) }
        canvas.sprite(MAIN1, rhs - 69, top + 12, 61, 4, 0, 170, 61, 4, BLUE)
        canvas.sprite(MAIN1, rhs - 95, top + 20 + createOffset, 93, 43 + max(0, rows - 1) * 25, 159, 106, 93, 43, BLUE)
        var affordable = true
        var hovered: ItemStack? = null
        cost.forEachIndexed { i, ingredient ->
            val items = ingredient.ingredient().items().map(::ItemStack).toList()
            if (items.isEmpty()) return@forEachIndexed
            val x = rhs - 95 + i % 4 * 93 / 4 + 5
            val y = top + 35 + createOffset + 24 * min(i / 4, 2)
            val stack = items[(sinceSelection / 20f).toInt() % items.size]
            g.item(stack, x, y)
            if (mouseX in x..x + 16 && mouseY in y..y + 16) hovered = stack
            val enough = amountHeld(ingredient) >= ingredient.count()
            affordable = affordable && enough
            centered(Component.literal("${ingredient.count()}"), x + 8, y + 15, if (enough || creative) GREEN else RED)
        }
        createOffset += max(0, rows - 1) * 25 + 1
        canvas.sprite(MAIN1, rhs - 95, top + 62 + createOffset, 93, 12, 0, 174, 93, 12, if (affordable || creative) rgba(0f, 1f, 0.1f) else RED)
        val pulse = ((sin(sinceSelection / 5.0) * 0.5 + 0.5) * 255).toInt()
        split(notice, rhs - 48, top + 18, 91, ARGB.color(255, pulse, 255, pulse))
        split(upper("create_station"), rhs - 48, top + 65 + createOffset, 91, WHITE)
        hovered?.let { g.setTooltipForNextFrame(font, it, mouseX, mouseY) }
    }

    private fun drawZoomHint(sel: MapBody, rhs: Int) {
        val slider = min(sinceSelection * 2f, 38f).toInt()
        val x = rhs - 222
        val bottom = height - border - edge
        canvas.sprite(MAIN0, x, bottom - slider, 83, 38, 346, 436, 166, 76, BLUE, flipX = true)
        val hasStations = bodies.stationsAround(sel).isNotEmpty()
        val hasMoons = sel.role == MapRole.PLANET && bodies.listedUnder(sel).isNotEmpty()
        val (key, dy) = when {
            hasStations && hasMoons -> "moons_and_stations" to 2
            hasMoons -> "moons" to 6
            hasStations -> "stations" to 6
            else -> "zoom" to 11
        }
        split(mapText("click_again.$key"), x + 41, bottom + dy - slider, 79, GREY5)
    }

    private fun drawRenameDialog(name: String) {
        val g = canvas.graphics
        val cx = width / 2
        val cy = height / 2
        g.fillGradient(0, 0, width, height, -1072689136, -804253680)
        canvas.sprite(MAIN1, cx - 90, cy - 38, 179, 67, 159, 0, 179, 67, BLUE)
        canvas.sprite(MAIN1, cx - 86, cy - 36, 171, 10, 159, 92, 171, 10, BLUE)
        canvas.sprite(MAIN1, cx - 82, cy - 20, 161, 13, 159, 67, 161, 13, BLUE)
        canvas.sprite(MAIN1, cx - 73, cy + 21, 72, 12, 159, 80, 72, 12, BLUE, flipX = true)
        canvas.sprite(MAIN1, cx, cy + 21, 72, 12, 159, 80, 72, 12, BLUE)
        centered(mapText("assign_name"), cx, cy - 35, WHITE)
        centered(mapText("apply"), cx - 36, cy + 23, WHITE)
        centered(mapText("cancel"), cx + 36, cy + 23, WHITE)
        val caret = if ((total / 10f).toInt() % 2 == 0) "_" else ""
        text(Component.literal(name + caret), cx - font.width(name) / 2, cy - 17, WHITE)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (transit != null) return true
        val x = event.x.toInt()
        val y = event.y.toInt()
        val rhs = width - lhs
        val top = lhs
        val bot = height - lhs
        var handled = false
        if (x in rhs - 84..rhs - 6) when (y) {
            in bot - 43..bot - 34 -> small = !small
            in bot - 29..bot - 20 -> showInfo = !showInfo
            in bot - 15..bot - 6 -> showZones = !showZones
        }
        if (x in lhs + 7..lhs + 92 && y in top + 13..top + 25) showStarList = false
        if (x in lhs + 7..lhs + 92 && y in top + 33..top + 42 && bodies.systems.size > 1) showStarList = !showStarList
        if (showStarList) bodies.systems.forEachIndexed { index, system ->
            val left = lhs + index / 7 * 150
            val boxTop = top + 30 * (index % 7)
            if (x in left + 101..left + 192 && y in boxTop + 9..boxTop + 36) {
                val star = bodies.mainStar(system) ?: return@forEachIndexed
                selectedParent = system
                showStarList = false
                selected = star
                selection = Selection.SELECTED
                zoom = -0.2f
                if (small) scroll = 0
                position = Vector2f(pos(star))
                handled = true
            }
        }
        val sel = selected
        if (sel != null && x in lhs + 1..lhs + 87 && y in top + 1..top + 12) {
            unselect()
            return true
        }
        if (sel != null && !sel.isStation && x in rhs - 95 until rhs && y in top + 63 + createOffset..top + 73 + createOffset) {
            val cost = costOf(sel)
            if (cost != null) {
                if (creative || cost.all { amountHeld(it) >= it.count() }) {
                    ClientPacketDistributor.sendToServer(CreateStationPayload(sel.key))
                    if (!zoomed) {
                        selection = Selection.ZOOMED
                        preSelectZoom = zoom
                        preSelectPosition = Vector2f(position)
                        sinceSelection = 0f
                        doneZooming = false
                    }
                    return true
                }
                handled = true
            }
        }
        if (browsing && x in rhs - 87..rhs - 1 && y in top + 1..top + 12) {
            onClose()
            return true
        }
        if (sel != null && !browsing && sel.role != MapRole.STAR && x in rhs - 87..rhs - 1 && y in top + 1..top + 12) {
            if (!sel.isStation || selectedStation != null) launch()
            handled = true
        }
        if (sel != null && sel.isStation && !browsing) handled = clickStations(sel, x, y, rhs, top) || handled

        val planetZoomedMoon = zoomed && selectedParent.role == MapRole.PLANET
        if (x in lhs + 2..lhs + 95 && y in top + 10..top + 22 && selectedParent.role == MapRole.PLANET) {
            selectParent()
            if (zoomed && !planetZoomedMoon) sinceOpen = 0f
            handled = true
        }
        if (x in lhs + 2..lhs + 95 && y in top + 32..top + 44) {
            if (planetZoomedMoon) selectParent()
            handled = true
        }
        if (!handled) handled = clickCatalog(x, y)
        if (!handled) handled = clickMap(event.x.toFloat(), event.y.toFloat())
        if (!handled) {
            if (selected != null) {
                when {
                    x in rhs - 34..rhs - 11 && y in bot - 129..bot - 116 -> smallPage = min(smallPage + 1, BodyInfo.PAGES - 1)
                    x in rhs - 119..rhs - 91 && y in bot - 129..bot - 116 -> smallPage = max(smallPage - 1, 0)
                    else -> unselect()
                }
                planetZoom = 0f
            }
            dragging = true
        }
        updateParent()
        return true
    }

    private fun clickStations(sel: MapBody, x: Int, y: Int, rhs: Int, top: Int): Boolean {
        val cx = width / 2
        val cy = height / 2
        val name = renaming
        if (name != null) {
            if (x !in cx - 90..cx + 90 || y !in cy - 38..cy + 38) return false
            if (y in cy + 21..cy + 33) {
                if (x in cx - 73..cx - 1) {
                    selectedStation?.let { station ->
                        ClientPacketDistributor.sendToServer(RenameStationPayload(station.id, name))
                        selectedStation = station.copy(name = name)
                    }
                    renaming = null
                }
                if (x in cx..cx + 72) renaming = null
            }
            return true
        }
        val station = selectedStation
        if (x in cx - 47..cx + 47 && y in top..top + 11 && station != null && station.owner == mc.player?.uuid) {
            renaming = station.name
            return true
        }
        val stations = stationsAt(sel)
        val shown = min(height / 2 / 14, stations.size)
        if (x in rhs - 85..rhs - 24) {
            if (y in top + 45..top + 49) {
                if (stationListOffset > 0) stationListOffset--
                return true
            }
            if (y in top + 49 + shown * 14..top + 53 + shown * 14) {
                if (shown + stationListOffset < stations.size) stationListOffset++
                return true
            }
        }
        stations.drop(stationListOffset).take(shown).forEachIndexed { i, entry ->
            val left = rhs - 95 - if (entry.id == station?.id) 5 else 0
            if (x in left..left + 93 && y in top + 50 + i * 14..top + 62 + i * 14) {
                selectedStation = entry
                return true
            }
        }
        return false
    }

    private fun selectParent() {
        if (selected == null) {
            preSelectZoom = zoom
            preSelectPosition = Vector2f(position)
        }
        val previous = selection
        if (selection != Selection.UNSELECTED) unselect()
        if (previous == Selection.ZOOMED) selection = Selection.SELECTED
        selected = selectedParent
        sinceSelection = 0f
        selection = selection.next()
    }

    private fun clickCatalog(x: Int, y: Int): Boolean {
        var row = lhs + 50
        for (child in catalog()) {
            if (testClicked(child, if (child == selected) 5 else 0, row, x, y, false)) return true
            row += 14
            if (!zoomed && child == selected) {
                var offset = 0
                for (grandchild in listedUnder(child)) {
                    if (offset + 14 > animateGrandchildren) break
                    if (testClicked(grandchild, 10, row, x, y, true)) return true
                    row += 14
                    offset += 14
                }
                row += animateGrandchildren.toInt() - offset
            }
        }
        return false
    }

    private fun testClicked(body: MapBody, xOffset: Int, row: Int, x: Int, y: Int, grandchild: Boolean): Boolean {
        val left = lhs + 2 + xOffset
        if (x !in left..left + 93 || y !in row..row + 12 || (selected == body && zoomed)) return false
        if (selected == null) {
            preSelectZoom = zoom
            preSelectPosition = Vector2f(position)
        }
        if (zoomed) selection = Selection.SELECTED
        doneZooming = false
        planetZoom = 0f
        if (body != selected) {
            lastSelected = selected
            selection = Selection.SELECTED
            if (small) scroll = 0
        } else {
            selection = selection.next()
        }
        selected = body
        sinceSelection = 0f
        smallPage = 0
        if (grandchild) selection = Selection.ZOOMED
        if (zoomed) sinceOpen = 0f
        animateGrandchildren = 0f
        return true
    }

    private fun clickMap(x: Float, y: Float): Boolean {
        val sel = selected
        val hit = hits.asReversed().firstOrNull { hit ->
            !(sel == null && hit.body.role == MapRole.SATELLITE) && !(sel == hit.body && zoomed) &&
                abs(x - hit.x) <= hit.half && abs(y - hit.y) <= hit.half
        } ?: return false
        val body = hit.body
        if (selection != Selection.UNSELECTED && sel != body) {
            if (zoomed) selection = Selection.SELECTED
            if (small) scroll = 0
        }
        if (body != sel) {
            lastSelected = sel
            animateGrandchildren = 0f
            if (!(sel?.role == MapRole.SATELLITE && bodies.parentOf(sel) == body)) selection = Selection.UNSELECTED
        } else {
            doneZooming = false
            planetZoom = 0f
        }
        selected = body
        sinceSelection = 0f
        selection = selection.next()
        if (zoomed) sinceOpen = 0f
        if (body.isStation) selectedStation = stationsAt(body).singleOrNull()
        return true
    }

    /** Keeps the catalog's parent in step with the selection: a moon's planet, or a planet's or star's system. */
    private fun updateParent() {
        val sel = selected
        val parent = when (sel?.role) {
            MapRole.SATELLITE -> bodies.parentOf(sel)
            MapRole.PLANET, MapRole.STAR -> bodies.systemOf(sel)
            null -> lastSelected?.takeIf { it.role == MapRole.PLANET || it.role == MapRole.SATELLITE }?.let(bodies::systemOf)
            MapRole.SYSTEM -> null
        } ?: selectedParent
        if (parent != selectedParent) {
            selectedParent = parent
            sinceOpen = 0f
        }
    }

    private fun unselect() {
        selection = Selection.UNSELECTED
        sinceUnselection = 0f
        lastSelected = selected
        selected = null
        doneZooming = false
        selectedStation = null
        renaming = null
        animateGrandchildren = 0f
    }

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        if (transit != null) return true
        if (dragging && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            val speed = when {
                zoom >= 0.15f -> -0.25f
                zoom >= -0.25f -> -0.2f
                zoom == -1f -> -10.5f
                else -> -abs(zoom)
            }
            val sensitivity = AdminConfig.mapMouseScrollSensitivity.get().toFloat() * if (AdminConfig.invertMapMouseScroll.get()) -1f else 1f
            val dx = dragX.toFloat() * sensitivity
            val dy = dragY.toFloat() * sensitivity
            pan((dx - dy) * speed * 0.2f, (dy + dx) * speed * 0.2f, dx * speed / 4f, dy * speed / 4f)
        }
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        dragging = false
        return true
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (transit != null) return true
        val wheel = (scrollY * 120 / if (selected == null) 500 else 250).toFloat()
        when {
            wheel == 0f -> {}
            mouseX < 105 && small -> {
                if (wheel > 0f && scroll > 0) scroll--
                if (wheel < 0f && scroll < catalog(all = true).size - CATALOG_PAGE) scroll++
            }
            selected == null || !zoomed -> zoom = (zoom + wheel * (zoom + 2f) / 10f).coerceIn(-1.095f, 3f)
            else -> planetZoom = (planetZoom + wheel).coerceIn(-4.9f, 5f)
        }
        return true
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (transit != null) return true
        if (event.isEscape) {
            if (selected != null) unselect()
            if (browsing) onClose()
            return true
        }
        renaming?.let { name ->
            if (event.key() == InputConstants.KEY_BACKSPACE) renaming = name.dropLast(1)
            if (event.isPaste) renaming = (name + StringUtil.filterText(mc.keyboardHandler.clipboard)).take(Station.MAX_NAME_LENGTH)
            return true
        }
        if (event.isConfirmation) {
            launch()
            return true
        }
        return super.keyPressed(event)
    }

    override fun charTyped(event: CharacterEvent): Boolean {
        val name = renaming ?: return false
        if (event.isAllowedChatCharacter) renaming = (name + event.codepointAsString()).take(Station.MAX_NAME_LENGTH)
        return true
    }

    private fun canReach(body: MapBody) = body.body.reachable && (browsing || travel?.bodies?.contains(body.key) == true)

    private fun canLaunch(body: MapBody) = !browsing && body.role != MapRole.STAR && canReach(body) && (!body.isStation || selectedStation != null)

    private fun launch() {
        val sel = selected ?: return
        if (!canLaunch(sel) || transit != null) return
        val payload = ChooseDestinationPayload(sel.key, selectedStation?.id?.takeIf { sel.isStation })
        val rocket = mc.player?.vehicle as? RocketEntity
        val source = current ?: bodies[CelestialBodies.OVERWORLD]
        val route = if (rocket != null && source != null) MapRoute.between(bodies, source, sel, rocket.tier.tier, rocket.engine, rocket.fuel,
            creative) else null
        if (route != null && (!route.allowed || rocket != null && route.tier > rocket.tier.tier)) return
        if (creative || route == null) {
            ClientPacketDistributor.sendToServer(payload)
            onClose()
        } else {
            pendingDestination = payload
            transitProgress = 0.0
            transit = route
        }
    }

    /** What the catalog lists under [parent]: [MapBodies.listedUnder], then under a planet the stations the player can reach */
    private fun listedUnder(parent: MapBody) = bodies.listedUnder(parent) +
        if (parent.role == MapRole.PLANET) bodies.stationsAround(parent).filter { travel?.bodies?.contains(it.key) == true } else emptyList()

    private fun stationsAt(station: MapBody) = station.body.parent?.let { travel?.stations?.get(it) }.orEmpty()

    private fun costOf(planet: MapBody) = travel?.takeIf { it.canCreateStations && planet.key in it.bodies }?.costs?.get(planet.key)

    private fun amountHeld(ingredient: SizedIngredient): Int {
        val inventory = mc.player?.inventory ?: return 0
        return (0 until inventory.containerSize).sumOf { slot -> inventory.getItem(slot).takeIf(ingredient.ingredient()::test)?.count ?: 0 }
    }

    private fun parentName(): Component {
        val sel = selected
        val named = when (sel?.role) {
            MapRole.PLANET, MapRole.STAR -> bodies.systemOf(sel)
            MapRole.SATELLITE -> bodies.parentOf(sel)
            else -> selectedParent.takeIf { it.role == MapRole.SYSTEM }
        }
        return named?.name ?: Component.literal("Null")
    }

    private fun grandparentName(): Component = when (selectedParent.role) {
        MapRole.PLANET, MapRole.SATELLITE -> bodies.systemOf(selectedParent)?.name ?: GALAXY_NAME
        else -> GALAXY_NAME
    }

    private fun upper(key: String): Component = Component.literal(mapText(key).string.uppercase())

    private fun text(text: Component, x: Int, y: Int, color: Int) {
        canvas.graphics.text(font, text, x, y, color, false)
    }

    private fun centered(text: Component, x: Int, y: Int, color: Int) = text(text, x - font.width(text) / 2, y, color)

    /** Wraps [text] to [width] and centers each line on [x]. */
    private fun split(text: Component, x: Int, y: Int, width: Int, color: Int) {
        font.split(text, width).forEachIndexed { i, line ->
            canvas.graphics.text(font, line, x - font.width(line) / 2, y + i * font.lineHeight, color, false)
        }
    }

    private fun lineWidth() = 2f / mc.window.guiScale.toFloat()

    /** A ring texture drawn over a planet's icon, sized from the icon width. */
    private class Rings(name: String, val x: Float, val y: Float, val w: Float, val h: Float, val divisor: Float = 6f, val v: Float = 1f,
        val rotation: Float = 0f) {
        val texture = Foundation.id("textures/gui/celestialbodies/$name.png")
    }

    private fun Rings.draw(iconWidth: Int) {
        val size = iconWidth / divisor
        val pose = canvas.graphics.pose()
        pose.pushMatrix()
        if (rotation != 0f) pose.rotate(rotation * Mth.DEG_TO_RAD)
        canvas.sprite(texture, x * size, y * size, w * size, h * size, 0f, 0f, 1f, v, texW = 1f, texH = 1f)
        pose.popMatrix()
    }

    private companion object {
        const val SPEED = 30f
        const val SYSTEM_SPACING = 500f
        const val RING_POINTS = 90
        const val CATALOG_PAGE = 8
        const val TAU = (2 * PI).toFloat()
        val RING_SIN = FloatArray(RING_POINTS) { sin(it * TAU / RING_POINTS) }
        val RING_COS = FloatArray(RING_POINTS) { cos(it * TAU / RING_POINTS) }
        val ORIGIN = Vector2f()
        val GLOW_RIM = List(7) { Vector2f(cos(it * PI / 3).toFloat(), sin(it * PI / 3).toFloat()) }

        /** A body's drawing reaches at most this many icon widths (its star glow) or hit half-sizes from its center, in scaled units. */
        const val GLOW_EXTENT = 8f
        const val HIT_EXTENT = 6f

        var small = Minecraft.getInstance().options.guiScale().get() == 0
        var showInfo = true
        var showZones = true

        val MAIN0 = Foundation.id("textures/gui/celestialselection.png")
        val MAIN1 = Foundation.id("textures/gui/celestialselection1.png")
        val MAIN2 = Foundation.id("textures/gui/celestialselection2_ac.png")
        val GALAXY = Foundation.id("textures/gui/galaxymap_1.png")
        val NEBULAE = listOf(0, 1).map { Foundation.id("textures/gui/galaxymap_nebula_$it.png") }
        val VORTEX = Foundation.id("textures/gui/celestialbodies/vortex.png")
        val GALAXY_NAME: Component = mapText("galaxy.milky_way")

        const val BLACK = 0xFF000000.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
        const val YELLOW = 0xFFFFFF00.toInt()
        const val LIGHT_BLUE = 0xFF00FFFF.toInt()
        const val CYAN = 0xFF96C8FF.toInt()
        const val GREEN = 0xFF00FF00.toInt()
        const val RED = 0xFFFF0000.toInt()
        const val RED3 = 0xFFFF6464.toInt()
        const val GREY5 = 0xFF969696.toInt()
        const val GREY4 = 0xFF8C8C8C.toInt()
        const val GREY2 = 0xFF646464.toInt()
        const val GREY1 = 0xFF505050.toInt()
        const val GREY0 = 0xFF282828.toInt()
        const val GREY_TINT = 0xFFA6A6A6.toInt()
        val BLUE = rgba(0f, 0.6f, 1f)
        const val ZONE_GREEN = 0x00B300

        val BANDS = mapOf(0xFF0000 to 0xB30000, 0x00FF00 to 0x00B300, 0x0000FF to 0x0000B3)

        val STAR_COLORS = mapOf(
            Star.Color.BROWN to 0x4A0203, Star.Color.RED to 0xE10200, Star.Color.ORANGE to 0xFF7900, Star.Color.YELLOW to 0xFEE608,
            Star.Color.WHITE to 0x969696, Star.Color.LIGHT_BLUE to 0x36C7FE, Star.Color.BLUE to 0x0B2AF1,
        )

        val RINGS = mapOf(
            "saturn" to Rings("saturn_rings", -7.5f, -1.75f, 16f, 3.5f, v = 2f / 7f),
            "uranus" to Rings("uranus_rings", -1.75f, -7f, 8.5f, 16f),
            "haumea" to Rings("sol/haumea_rings", -4.45f, -8f, 9.5f, 16f, rotation = 45f),
            "barnarda_b" to Rings("rings_type_1", -8.6f, -0.7f, 17.9f, 3.5f, divisor = 6.1f),
        )

        fun clamp01(value: Float) = value.coerceIn(0f, 1f)

        fun lerp(from: Float, to: Float, t: Float) = from + t * (to - from)

        fun lerp(from: Vector2f, to: Vector2f, t: Float) = Vector2f(lerp(from.x, to.x, t), lerp(from.y, to.y, t))
    }
}
