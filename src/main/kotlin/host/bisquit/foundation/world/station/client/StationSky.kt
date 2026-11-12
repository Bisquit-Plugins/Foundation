package host.bisquit.foundation.world.station.client

import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexBuffer
import com.mojang.blaze3d.vertex.VertexFormat
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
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
import host.bisquit.foundation.sky.client.SkyGeometry
import host.bisquit.foundation.sky.client.SkyState
import host.bisquit.foundation.sky.client.SpaceSkyRenderer
import host.bisquit.foundation.sky.rgb
import host.bisquit.foundation.world.zerog.client.ZeroGClient
import net.minecraft.client.Camera
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.FogRenderer
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.material.FogType
import org.joml.Matrix4f
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal sealed interface StationSky {
    fun draw(level: ClientLevel, partialTick: Float, pose: PoseStack, camera: Camera, projection: Matrix4f, setupFog: Runnable)

    /** Draws the sky unless the camera is in fog, fluid, blindness or darkness, as the planet skies do. */
    fun render(level: ClientLevel, partialTick: Float, modelView: Matrix4f, camera: Camera, projection: Matrix4f, foggy: Boolean, setupFog: Runnable) {
        val entity = camera.entity
        if (foggy || camera.fluidInCamera != FogType.NONE || FluidClient.submerged(camera) ||
            entity is LivingEntity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))) return
        val pose = PoseStack()
        pose.mulPose(modelView)
        ZeroGClient.rotateSky(pose, partialTick)
        try {
            draw(level, partialTick, pose, camera, projection, setupFog)
        } finally {
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            RenderSystem.depthMask(true)
            RenderSystem.enableCull()
            RenderSystem.disableBlend()
            RenderSystem.defaultBlendFunc()
            setupFog.run()
        }
    }
}

private val black = SkyColor(0f, 0f, 0f)

/** 1.12's `SkyProviderOrbit` over the Overworld: a fixed star field, the orbital sun, the moon and Earth below. */
internal object OrbitSky : StationSky {
    private val sun = Foundation.id("textures/gui/planets/orbitalsun.png")
    private val moon = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png")
    private val earth = SkyData.bodyTexture("overworld")
    private val stars by lazy(::starField)

    override fun draw(level: ClientLevel, partialTick: Float, pose: PoseStack, camera: Camera, projection: Matrix4f, setupFog: Runnable) {
        RenderSystem.depthMask(false)
        RenderSystem.disableCull()
        FogRenderer.levelFogColor()
        SkyGeometry.rectangle(pose.last().pose(), -384f, -384f, 448f, 448f, 16f, black)
        FogRenderer.setupNoFog()
        RenderSystem.enableBlend()
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(-90f))
        RenderSystem.setShaderColor(.8f, .8f, .8f, .8f)
        GameRenderer.getPositionShader()?.let { shader ->
            stars.bind()
            stars.drawWithShader(pose.last().pose(), projection, shader)
            VertexBuffer.unbind()
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)

        pose.pushPose()
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partialTick) * 360f))
        val matrix = pose.last().pose()
        RenderSystem.defaultBlendFunc()
        SkyGeometry.rectangle(matrix, -8f, -8f, 8f, 8f, 99.9f, black)
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE)
        quad(matrix, sun, 28f, 100f, 0f, 1f, 0f, 1f)
        RenderSystem.defaultBlendFunc()
        SkyGeometry.rectangle(matrix, -11.3f, -11.3f, 11.3f, 11.3f, -99.9f, black)
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE)
        val phase = level.moonPhase
        val column = phase % 4
        val row = phase / 4 % 2
        quad(matrix, moon, 40f, -100f, (column + 1) / 4f, column / 4f, row / 2f, (row + 1) / 2f)
        pose.popPose()

        RenderSystem.disableBlend()
        val lift = 400f + camera.position.y.toFloat() / 2f
        val scale = (100f * (.3f - lift / 10000f)).coerceAtLeast(.2f)
        pose.translate(0f, -lift / 10f, 0f)
        pose.mulPose(Axis.YP.rotationDegrees(90f))
        SkyGeometry.image(pose.last().pose(), earth, scale, tint = .5f, height = 0f)
        pose.popPose()
    }

    /** A textured square of half-width [size] at [height]; the u and v values belong to its -x, +x, -z and +z edges. */
    private fun quad(matrix: Matrix4f, texture: ResourceLocation, size: Float, height: Float, uWest: Float, uEast: Float, vNorth: Float, vSouth: Float) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader)
        RenderSystem.setShaderTexture(0, texture)
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX)
        buffer.addVertex(matrix, -size, height, -size).setUv(uWest, vNorth)
        buffer.addVertex(matrix, size, height, -size).setUv(uEast, vNorth)
        buffer.addVertex(matrix, size, height, size).setUv(uEast, vSouth)
        buffer.addVertex(matrix, -size, height, size).setUv(uWest, vSouth)
        BufferUploader.drawWithShader(buffer.buildOrThrow())
    }

    /** 1.12's orbit star field with its "more stars" default: 20000 small stars 75 to 125 blocks out. */
    private fun starField(): VertexBuffer {
        val random = Random(10842L)
        val vertices = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION)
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
        return VertexBuffer(VertexBuffer.Usage.STATIC).also { buffer ->
            buffer.bind()
            buffer.upload(vertices.buildOrThrow())
            VertexBuffer.unbind()
        }
    }
}

/**
 * GalaxySpace's Mars and Venus station skies (`SkyProviderMarsSS`, `SkyProviderVenusSS`): AsmodeusCore's base sky of
 * [profile], then the planet below with its night side sweeping across it through the day.
 */
internal class PlanetStationSky(val profile: SkyProfile, private val below: (PoseStack, SkyState) -> Unit) : StationSky {
    private val base = SpaceSkyRenderer(profile)

    override fun draw(level: ClientLevel, partialTick: Float, pose: PoseStack, camera: Camera, projection: Matrix4f, setupFog: Runnable) {
        base.render(level, partialTick, pose.last().pose(), camera, projection, false, setupFog)
        RenderSystem.depthMask(false)
        RenderSystem.disableCull()
        FogRenderer.setupNoFog()
        below(pose, SkyState(level, profile, partialTick, camera.position))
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
            RenderSystem.enableBlend()
            RenderSystem.defaultBlendFunc()
            pose.pushPose()
            pose.mulPose(Axis.YP.rotationDegrees(90f))
            nightSide(pose, state, .9f, 1764f) { k -> 150f - (k - 1440f) }
            pose.popPose()
            pose.pushPose()
            pose.mulPose(Axis.YP.rotationDegrees(90f))
            val light = 1f - state.stars
            SkyGeometry.atmosphere(pose, 172f, rgb(120, 90, 90, light))
            pose.popPose()
        }

        val VENUS = PlanetStationSky(
            SkyProfile("SkyProviderVenusSS", "WorldProviderVenusSS", Sun(4f, SkyData.blankSun, rgb(255, 194, 180), smooth = false),
                sky = ColorCurve(rgb(105, 107, 281), night = rgb(2, 2, 2)), stars = Stars(base = .2f), planetBelow = false),
        ) { pose, state ->
            pose.pushPose()
            pose.scale(.8f, .8f, .8f)
            RenderSystem.disableBlend()
            SkyGeometry.image(pose.last().pose(), venus, 180f, tint = 1f - state.stars)
            RenderSystem.enableBlend()
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.DST_ALPHA)
            pose.mulPose(Axis.YP.rotationDegrees(90f))
            nightSide(pose, state, .8f, 1530f) { k -> 150f - (k - 1200f) }
            pose.popPose()
        }

        /**
         * The shadow GalaxySpace drew over the planet below, from k = day time / 8: it shrinks away over the first 360,
         * grows back from 1440 until [growEnd] with its edge at [edge], and covers everything after that.
         */
        private fun nightSide(pose: PoseStack, state: SkyState, alpha: Float, growEnd: Float, edge: (Float) -> Float) {
            val k = (state.level.dayTime % 24000L / 8L).toFloat()
            val size = 180f
            val (near, far) = when {
                k <= size * 2 -> -size to size - k
                k in size * 8..growEnd -> edge(k) to size
                k > size * 8 -> -size to size
                else -> return
            }
            SkyGeometry.rectangle(pose.last().pose(), -size, near, size, far, -100f, black, alpha)
        }

        private fun rotate(angle: Angle, x: Float, y: Float, z: Float) = SkyTransform.Rotate(angle, x, y, z)
        private fun y(degrees: Float) = rotate(Angle(degrees), 0f, 1f, 0f)
        private fun z(degrees: Float) = rotate(Angle(degrees), 0f, 0f, 1f)
        private fun dayX(multiplier: Float) = rotate(Angle(motion = Motion.DAY, multiplier = multiplier), 1f, 0f, 0f)
    }
}
