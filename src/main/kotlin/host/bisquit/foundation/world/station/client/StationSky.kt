package host.bisquit.foundation.world.station.client

import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import com.mojang.renderpearl.api.commands.RenderPass
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.fluid.client.FluidClient
import host.bisquit.foundation.sky.Angle
import host.bisquit.foundation.sky.ColorCurve
import host.bisquit.foundation.sky.ImageLight
import host.bisquit.foundation.sky.Motion
import host.bisquit.foundation.sky.SkyColor
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.SkyImage
import host.bisquit.foundation.sky.SkyProfile
import host.bisquit.foundation.sky.SkyTransform
import host.bisquit.foundation.sky.Stars
import host.bisquit.foundation.sky.Sun
import host.bisquit.foundation.sky.client.SkyFrame
import host.bisquit.foundation.sky.client.SkyState
import host.bisquit.foundation.sky.client.SpaceSkyRenderer
import host.bisquit.foundation.sky.rgb
import net.minecraft.client.Camera
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.client.renderer.state.level.SkyRenderState
import net.minecraft.resources.Identifier
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.material.FogType
import net.neoforged.neoforge.client.CustomSkyboxRenderer
import org.joml.Matrix4fc
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A station's sky, drawn in place of the vanilla one unless the camera is in fog, fluid, blindness or darkness, as the
 * planet skies do. [StationClient] has it [prepare] each frame before any render pass opens.
 */
internal sealed class StationSky : CustomSkyboxRenderer {
    protected val painter = SkyPainter()

    /** Records this frame's sky. */
    protected abstract fun paint(level: ClientLevel, sky: SkyRenderState, levelState: LevelRenderState)

    fun prepare(level: ClientLevel, levelState: LevelRenderState, camera: Camera) {
        val entity = camera.entity()
        if (levelState.cameraRenderState.fogType != FogType.NONE || FluidClient.submerged(camera) ||
            entity is LivingEntity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))) painter.prepare {}
        else paint(level, levelState.skyRenderState, levelState)
    }

    override fun renderSky(renderPass: RenderPass, levelRenderState: LevelRenderState, skyRenderState: SkyRenderState,
        modelViewMatrix: Matrix4fc): Boolean {
        painter.draw(renderPass, modelViewMatrix)
        return true
    }
}

private val black = SkyColor(0f, 0f, 0f)

/** 1.12's `SkyProviderOrbit` over the Overworld: a fixed star field, the orbital sun, the moon and Earth below. */
internal object OrbitSky : StationSky() {
    private val sun = Foundation.id("textures/gui/planets/orbitalsun.png")
    private val moon = Identifier.withDefaultNamespace("textures/environment/moon_phases.png")
    private val earth = SkyData.bodyTexture("overworld")
    private val stars by lazy { SkyPainter.StarField(::starField) }

    override fun paint(level: ClientLevel, sky: SkyRenderState, levelState: LevelRenderState) =
        painter.prepare {
            val pose = PoseStack()
            rectangle(pose, -384f, -384f, 448f, 448f, 16f, black)
            pose.pushPose()
            pose.rotateDegrees(Axis.YP, -90f)
            stars(pose, stars, .8f)

            pose.pushPose()
            pose.rotate(Axis.XP, sky.sunAngle)
            rectangle(pose, -8f, -8f, 8f, 8f, 99.9f, black)
            glow(pose, sun, 28f, 100f)
            rectangle(pose, -11.3f, -11.3f, 11.3f, 11.3f, -99.9f, black)
            glow(pose, moon, 40f, -100f, sky.moonPhase.index())
            pose.popPose()

            val lift = 400f + levelState.cameraRenderState.pos.y.toFloat() / 2f
            val scale = (100f * (.3f - lift / 10000f)).coerceAtLeast(.2f)
            pose.translate(0f, -lift / 10f, 0f)
            pose.rotateDegrees(Axis.YP, 90f)
            image(pose, earth, scale, tint = .5f, height = 0f)
            pose.popPose()
        }

    /** 1.12's orbit star field with its "more stars" default: 20000 small stars 75 to 125 blocks out. */
    private fun starField(vertices: BufferBuilder) {
        val random = Random(10842L)
        repeat(20000) {
            var x = (random.nextFloat() * 2f - 1f).toDouble()
            var y = (random.nextFloat() * 2f - 1f).toDouble()
            var z = (random.nextFloat() * 2f - 1f).toDouble()
            val size = (.07f + random.nextFloat() * .06f).toDouble()
            val lengthSquared = x * x + y * y + z * z
            if (lengthSquared >= 1.0 || lengthSquared <= .01) return@repeat
            val reciprocal = 1.0 / sqrt(lengthSquared)
            x *= reciprocal
            y *= reciprocal
            z *= reciprocal
            val centerX = x * (random.nextDouble() * 50.0 + 75.0)
            val centerY = y * (random.nextDouble() * 50.0 + 75.0)
            val centerZ = z * (random.nextDouble() * 50.0 + 75.0)
            val yaw = atan2(x, z)
            val pitch = atan2(sqrt(x * x + z * z), y)
            val roll = random.nextDouble() * PI * 2.0
            for (corner in 0..3) {
                val localX = ((corner and 2) - 1) * size
                val localY = (((corner + 1) and 2) - 1) * size
                val rotatedX = localX * cos(roll) - localY * sin(roll)
                val rotatedY = localY * cos(roll) + localX * sin(roll)
                val vertical = rotatedX * sin(pitch)
                val horizontal = -rotatedX * cos(pitch)
                vertices.addVertex(
                    (centerX + horizontal * sin(yaw) - rotatedY * cos(yaw)).toFloat(),
                    (centerY + vertical).toFloat(),
                    (centerZ + rotatedY * sin(yaw) + horizontal * cos(yaw)).toFloat(),
                )
            }
        }
    }
}

/**
 * GalaxySpace's Mars and Venus station skies (`SkyProviderMarsSS`, `SkyProviderVenusSS`): AsmodeusCore's base sky of
 * [profile], then the planet below with its night side sweeping across it through the day.
 */
internal class PlanetStationSky(val profile: SkyProfile, private val below: SkyPainter.(PoseStack, SkyState) -> Unit) : StationSky() {
    private val base = SpaceSkyRenderer(profile)

    override fun paint(level: ClientLevel, sky: SkyRenderState, levelState: LevelRenderState) {
        val state = SkyState(level, profile, levelState.worldPartialTicks, levelState.cameraRenderState.pos)
        val frame = SkyFrame(state, true)
        levelState.setRenderData(SkyFrame.KEY, frame)
        base.prepare(frame)
        painter.prepare { below(PoseStack(), state) }
    }

    override fun renderSky(renderPass: RenderPass, levelRenderState: LevelRenderState, skyRenderState: SkyRenderState,
        modelViewMatrix: Matrix4fc): Boolean {
        base.renderSky(renderPass, levelRenderState, skyRenderState, modelViewMatrix)
        return super.renderSky(renderPass, levelRenderState, skyRenderState, modelViewMatrix)
    }

    companion object {
        private val mars = SkyData.bodyTexture("mars")
        private val venus = SkyData.bodyTexture("venus")

        val MARS = PlanetStationSky(
            SkyProfile("SkyProviderMarsSS", "WorldProviderMarsSS", Sun(5.2f, SkyData.blankSun, smooth = true), planetBelow = false, images = listOf(
                SkyImage(SkyData.bodyTexture("overworld"), .8f, listOf(y(40f), dayX(-1f)), "overworld", light = ImageLight.STARS),
                SkyImage(SkyData.bodyTexture("phobos"), 4f, listOf(y(80f), dayX(-1f), z(40f)), "phobos", light = ImageLight.STARS),
                SkyImage(SkyData.bodyTexture("deimos"), 4f, listOf(y(80f), dayX(-.5f), z(195f)), "deimos", light = ImageLight.STARS),
                SkyImage(mars, 180f, listOf(), "mars", shadow = .4f),
            )),
        ) { pose, state ->
            pose.pushPose()
            pose.rotateDegrees(Axis.YP, 90f)
            nightSide(pose, state, .9f, 1764f) { k -> 150f - (k - 1440f) }
            pose.popPose()
            pose.pushPose()
            pose.rotateDegrees(Axis.YP, 90f)
            atmosphere(pose, 172f, rgb(120, 90, 90, 1f - state.stars))
            pose.popPose()
        }

        val VENUS = PlanetStationSky(
            SkyProfile("SkyProviderVenusSS", "WorldProviderVenusSS", Sun(4f, SkyData.blankSun, rgb(255, 194, 180), smooth = false),
                sky = ColorCurve(rgb(105, 107, 281), night = rgb(2, 2, 2)), stars = Stars(base = .2f), planetBelow = false),
        ) { pose, state ->
            pose.pushPose()
            pose.scale(.8f, .8f, .8f)
            image(pose, venus, 180f, tint = 1f - state.stars)
            pose.rotateDegrees(Axis.YP, 90f)
            nightSide(pose, state, .8f, 1530f) { k -> 150f - (k - 1200f) }
            pose.popPose()
        }

        /**
         * The shadow GalaxySpace drew over the planet below, from k = day time / 8: it shrinks away over the first 360,
         * grows back from 1440 until [growEnd] with its edge at [edge], and covers everything after that.
         */
        private fun SkyPainter.nightSide(pose: PoseStack, state: SkyState, alpha: Float, growEnd: Float, edge: (Float) -> Float) {
            val k = (state.dayTime % 24000L / 8L).toFloat()
            val size = 180f
            val (near, far) = when {
                k <= size * 2 -> -size to size - k
                k in size * 8..growEnd -> edge(k) to size
                k > size * 8 -> -size to size
                else -> return
            }
            rectangle(pose, -size, near, size, far, -100f, black, alpha)
        }

        /** Eight faint layers of [color] under the planet, as AsmodeusCore hazed an atmosphere. */
        private fun SkyPainter.atmosphere(pose: PoseStack, size: Float, color: SkyColor) {
            if (!AdminConfig.enableRenderAtmosphere.get()) return
            for (layer in 0..7) rectangle(pose, -size, -size, size, size, -75f - layer * 3.5f, color, .09f)
        }

        private fun rotate(angle: Angle, x: Float, y: Float, z: Float) = SkyTransform.Rotate(angle, x, y, z)
        private fun y(degrees: Float) = rotate(Angle(degrees), 0f, 1f, 0f)
        private fun z(degrees: Float) = rotate(Angle(degrees), 0f, 0f, 1f)
        private fun dayX(multiplier: Float) = rotate(Angle(motion = Motion.DAY, multiplier = multiplier), 1f, 0f, 0f)
    }
}
