package host.bisquit.space.sky.client

import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import com.mojang.math.Axis
import host.bisquit.space.BisquitSpace
import host.bisquit.space.rocket.RocketEntity
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.DimensionSpecialEffects
import net.minecraft.client.renderer.FogRenderer
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.Level
import net.minecraft.world.level.dimension.BuiltinDimensionTypes
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent
import net.neoforged.neoforge.client.event.ViewportEvent
import net.neoforged.neoforge.common.NeoForge
import org.joml.Matrix4f
import kotlin.math.sqrt

/**
 * Galacticraft's SkyProviderOverworld: above y 200 in a rocket the overworld sky gives way to space. The sky dome is
 * left out, the fog (and so the background) darkens with height, stars come out, and the Earth shrinks below.
 */
internal object RocketOverworldSky {
    private const val START = 200f
    private val SUN = ResourceLocation.withDefaultNamespace("textures/environment/sun.png")
    private val MOON = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png")
    private val EARTH = BisquitSpace.id("textures/gui/celestialbodies/earth.png")

    fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterDimensionSpecialEffectsEvent -> event.register(BuiltinDimensionTypes.OVERWORLD_EFFECTS, Effects) }
        NeoForge.EVENT_BUS.addListener(::fogColor)
    }

    /** How far into the climb the camera is, `sqrt((y - 200) / 1000)`, or null while the overworld sky is normal. */
    private fun height(): Float? {
        val player = Minecraft.getInstance().player ?: return null
        if (player.level().dimension() != Level.OVERWORLD || player.vehicle !is RocketEntity || player.y <= START) return null
        return sqrt((player.y.toFloat() - START) / 1000f)
    }

    private fun fogColor(event: ViewportEvent.ComputeFogColor) {
        val height = height() ?: return
        val dim = (1f - height * 1.29f).coerceAtLeast(0f)
        event.red *= dim
        event.green *= dim
        event.blue *= dim
    }

    private object Effects : DimensionSpecialEffects.OverworldEffects() {
        override fun renderSky(level: ClientLevel, ticks: Int, partialTick: Float, modelViewMatrix: Matrix4f, camera: Camera,
            projectionMatrix: Matrix4f, isFoggy: Boolean, setupFog: Runnable): Boolean {
            val height = height() ?: return false
            val pose = PoseStack()
            pose.mulPose(modelViewMatrix)
            FogRenderer.setupNoFog()
            RenderSystem.depthMask(false)
            RenderSystem.disableCull()
            RenderSystem.enableBlend()
            RenderSystem.defaultBlendFunc()
            try {
                draw(level, partialTick, pose, projectionMatrix, height, camera.position.y.toFloat())
            } finally {
                RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
                RenderSystem.depthMask(true)
                RenderSystem.enableCull()
                RenderSystem.disableBlend()
                setupFog.run()
            }
            return true
        }

        private fun draw(level: ClientLevel, partialTick: Float, pose: PoseStack, projection: Matrix4f, height: Float, y: Float) {
            val rain = 1f - level.getRainLevel(partialTick)
            pose.pushPose()
            pose.mulPose(Axis.YP.rotationDegrees(-90f))
            pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partialTick) * 360f))
            val fog = RenderSystem.getShaderFogColor()
            val threshold = maxOf(.1f, sqrt(fog[0] * fog[0] + fog[1] * fog[1] + fog[2] * fog[2]) - .1f)
            val brightness = minOf(.9f, height * 3f)
            // The old renderer left the GL color at the bright stars' value, or white, for its three further star lists.
            val starColor = if (brightness > threshold) brightness else 1f
            if (brightness > threshold) {
                RenderSystem.setShaderColor(brightness, brightness, brightness, 1f)
                StarField.draw(1200, pose.last().pose(), projection)
            }
            RenderSystem.setShaderColor(starColor, starColor, starColor, if (starColor == 1f) rain else 1f)
            StarField.draw(3600, pose.last().pose(), projection)
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE)
            SkyGeometry.image(pose.last().pose(), SUN, 30f, height = 100f)
            val phase = level.moonPhase
            val u = phase % 4 / 4f
            val v = phase / 4 % 2 / 2f
            moon(pose.last().pose(), u, v)
            RenderSystem.defaultBlendFunc()
            pose.popPose()
            if (y - 64 > Minecraft.getInstance().options.renderDistance().get() * 16) earth(pose, height, y)
        }

        private fun moon(matrix: Matrix4f, u: Float, v: Float) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader)
            RenderSystem.setShaderTexture(0, MOON)
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX)
            buffer.addVertex(matrix, -40f, -100f, 40f).setUv(u + .25f, v + .5f)
            buffer.addVertex(matrix, 40f, -100f, 40f).setUv(u, v + .5f)
            buffer.addVertex(matrix, 40f, -100f, -40f).setUv(u, v)
            buffer.addVertex(matrix, -40f, -100f, -40f).setUv(u + .25f, v)
            BufferUploader.drawWithShader(buffer.buildOrThrow())
        }

        /** The Earth image the old code laid at y 0 under the camera, moved 100 blocks below it at the same angular size. */
        private fun earth(pose: PoseStack, height: Float, y: Float) {
            val theta = height * 400f
            val shade = (theta / 100f - .2f).coerceIn(0f, .5f)
            val scale = maxOf(850f * (.25f - theta / 10000f), .2f) * 100f / y
            RenderSystem.disableBlend()
            SkyGeometry.image(pose.last().pose(), EARTH, scale, tint = shade)
        }
    }
}
