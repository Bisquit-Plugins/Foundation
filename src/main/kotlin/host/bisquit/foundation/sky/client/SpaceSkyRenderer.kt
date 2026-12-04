package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import com.mojang.math.Axis
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.fluid.client.FluidClient
import host.bisquit.foundation.sky.Blend
import host.bisquit.foundation.sky.ImageLight
import host.bisquit.foundation.sky.SkyColor
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.SkyImage
import host.bisquit.foundation.sky.SkyProfile
import host.bisquit.foundation.sky.SkyTransform
import host.bisquit.foundation.sky.SpecialDrawing
import host.bisquit.foundation.space.celestialBody
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.FogRenderer
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.material.FogType
import org.joml.Matrix4f
import org.joml.Quaternionf
import org.joml.Vector3f
import org.lwjgl.opengl.GL11
import java.time.LocalDate

/** Whether the game started around Halloween, when suns are drawn as pumpkins. */
private val halloween = LocalDate.now().let { it.monthValue == 10 && it.dayOfMonth >= 30 || it.monthValue == 11 && it.dayOfMonth <= 1 }

internal class SpaceSkyRenderer(private val profile: SkyProfile) {
    private val special = BodySkyDrawing()

    fun render(level: ClientLevel, partialTick: Float, modelView: Matrix4f, camera: Camera,
        projection: Matrix4f, foggy: Boolean, setupFog: Runnable) {
        setupFog.run()
        val entity = camera.entity
        if (foggy || camera.fluidInCamera != FogType.NONE || FluidClient.submerged(camera) ||
            entity is LivingEntity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))) return
        val state = SkyState(level, profile, partialTick, camera.position)
        val pose = PoseStack()
        pose.mulPose(modelView)
        RenderSystem.depthMask(false)
        RenderSystem.disableCull()
        try {
            val color = if (profile.vanillaSky) level.getSkyColor(camera.position, partialTick) else state.color(profile.sky)
            val altitude = if (profile.special == SpecialDrawing.VENUS) 0f else (camera.position.y / 400.0).toFloat()
            FogRenderer.levelFogColor()
            SkyGeometry.skyPlane(pose.last().pose(), 16f,
                SkyColor((color.x.toFloat() - altitude).coerceAtLeast(0f),
                    (color.y.toFloat() - altitude).coerceAtLeast(0f), (color.z.toFloat() - altitude).coerceAtLeast(0f)))
            FogRenderer.setupNoFog()
            RenderSystem.enableBlend()
            RenderSystem.defaultBlendFunc()
            stars(pose, state, projection)
            if (profile.special == SpecialDrawing.VENUS) {
                special.venus(pose, state)
                setupFog.run()
                venusHorizon(pose, state)
                return
            }
            sun(pose, state)
            if (profile.backgrounds) backgrounds(pose, state)
            special.draw(this, pose, state)
            if (profile.planetBelow && camera.position.y >= AdminConfig.renderBodyPosY.get() && AdminConfig.enableRenderBody.get()) planetBelow(pose, state)
        } finally {
            RenderSystem.polygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL)
            RenderSystem.lineWidth(1f)
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            RenderSystem.depthMask(true)
            RenderSystem.enableCull()
            RenderSystem.disableBlend()
            RenderSystem.defaultBlendFunc()
            setupFog.run()
        }
    }

    private fun stars(pose: PoseStack, state: SkyState, projection: Matrix4f) {
        if (profile.stars.count == 0) return
        val venus = profile.special == SpecialDrawing.VENUS
        val brightness = if (venus) state.stars else state.renderedStars
        if (brightness <= 0f) return
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(-90f))
        pose.mulPose(Axis.XP.rotationDegrees(state.angle * 360f * if (venus) -1f else 1f))
        if (venus) pose.mulPose(Axis.YP.rotationDegrees(-19f))
        RenderSystem.setShaderColor(if (venus) brightness else 1f, if (venus) brightness else 1f,
            if (venus) brightness else 1f, brightness.coerceIn(0f, 1f))
        val colored = !venus && AdminConfig.enableColorStars.get()
        if (colored) RenderSystem.setShaderColor(150f / 255f, 150f / 255f, 150f / 255f, brightness.coerceIn(0f, 1f))
        repeat(profile.stars.layers) { layer ->
            if (!venus) {
                pose.mulPose(Axis.XP.rotationDegrees(-37f))
                pose.mulPose(Axis.YP.rotationDegrees(-15f * layer))
            }
            StarField.draw(profile.stars.count, pose.last().pose(), projection)
        }
        if (colored) {
            for ((color, count) in listOf(SkyColor(1f, 121f / 255f, 0f) to 2,
                SkyColor(11f / 255f, 42f / 255f, 241f / 255f) to 1, SkyColor(54f / 255f, 199f / 255f, 254f / 255f) to 1)) {
                repeat(count) { layer ->
                    RenderSystem.setShaderColor(color.red, color.green, color.blue, brightness.coerceIn(0f, 1f))
                    pose.mulPose(Axis.XP.rotationDegrees(-37f))
                    pose.mulPose(Axis.YP.rotationDegrees(-15f * layer))
                    StarField.draw(profile.stars.count, pose.last().pose(), projection)
                }
            }
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        pose.popPose()
    }

    private fun sun(pose: PoseStack, state: SkyState) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(-90f))
        pose.mulPose(Axis.XP.rotationDegrees(state.angle * 360f))
        val visible = !(profile.sun.hiddenInRain && state.raining)
        val brightness = state.light(ImageLight.SUN).coerceAtMost(1f)
        val size = profile.sun.size + 5.5f + profile.sun.expandAura
        RenderSystem.defaultBlendFunc()
        profile.sun.aura?.let { aura ->
            if (visible) SkyGeometry.aura(pose, size, aura, brightness, if (brightness > 0f) 1f / brightness - state.rain else 0f)
            if (profile.sun.smooth) {
                RenderSystem.lineWidth(2f)
                RenderSystem.polygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_LINE)
            }
            SkyGeometry.aura(pose, size + 5f, aura, brightness,
                if (profile.sun.smooth && brightness > 0f) 1f / brightness - state.rain else .5f * brightness,
                smooth = profile.sun.smooth)
            RenderSystem.polygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL)
        }
        if (visible) {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO)
            if (profile.sun.smooth) RenderSystem.disableBlend()
            SkyGeometry.image(pose.last().pose(), if (halloween) SkyData.pumpkinSun else profile.sun.texture,
                profile.sun.size, 1f - state.rain, height = 99.9f)
            RenderSystem.enableBlend()
        }
        pose.popPose()
        RenderSystem.defaultBlendFunc()
    }

    private fun backgrounds(pose: PoseStack, state: SkyState) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(-90f))
        pose.mulPose(Axis.XP.rotationDegrees(state.angle * 360f))
        val brightness = when {
            profile.sun.hiddenInRain && state.raining -> 0f
            profile.alwaysLitBackgrounds -> 1f
            else -> state.renderedStars
        }
        for (image in SkyData.backgrounds) image(pose, state, image, brightness)
        for (image in SkyData.galaxy) image(pose, state, image, brightness - .2f)
        pose.popPose()
    }

    fun transform(pose: PoseStack, state: SkyState, image: SkyImage) {
        for (transform in image.transforms) when (transform) {
            is SkyTransform.Scale -> pose.scale(transform.x, transform.y, transform.z)
            is SkyTransform.Translate -> pose.translate(transform.x, transform.y, transform.z)
            is SkyTransform.Rotate -> pose.mulPose(Quaternionf().rotationAxis(
                Math.toRadians(state.angle(transform.angle).toDouble()).toFloat(), Vector3f(transform.x, transform.y, transform.z).normalize()))
        }
    }

    /** Draws [image] blended as 1.12 did; it leaves the default blend function set. */
    fun image(pose: PoseStack, state: SkyState, image: SkyImage, alpha: Float = image.alpha * state.light(image.light)) {
        if (image.clearWeatherOnly && state.raining) return
        val titan = image.light == ImageLight.TITAN
        val drawn = if (titan) image.alpha else alpha
        val visible = image.size != 0f && if (image.blend == Blend.OPAQUE) drawn >= .1f else drawn > 0f
        if (!visible && image.shadow <= 0f && image.atmosphere == null) {
            RenderSystem.defaultBlendFunc()
            return
        }
        pose.pushPose()
        transform(pose, state, image)
        if (visible) {
            if (image.blend == Blend.ADDITIVE) RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO)
            SkyGeometry.image(pose.last().pose(), image.texture, image.size,
                if (image.blend == Blend.OPAQUE) 1f else drawn, if (titan) state.light(image.light) else image.tint)
        }
        RenderSystem.defaultBlendFunc()
        if (image.shadow > 0f) {
            SkyGeometry.rectangle(pose.last().pose(), -image.size, -image.size, image.size, image.size, -100f, SkyColor(0f, 0f, 0f), image.shadow)
        }
        image.atmosphere?.let { atmosphere ->
            SkyGeometry.atmosphere(pose, atmosphere.size, state.atmosphereColor(atmosphere.color, atmosphere.light, atmosphere.offset))
        }
        pose.popPose()
    }

    private fun planetBelow(pose: PoseStack, state: SkyState) {
        val texture = state.level.celestialBody?.value()?.icon ?: return
        val far = Minecraft.getInstance().options.effectiveRenderDistance * 16f * 8f
        val near = .05f
        val projection = Matrix4f(RenderSystem.getProjectionMatrix())
            .m22(-(far + near) / (far - near)).m32(-2f * far * near / (far - near))
        RenderSystem.backupProjectionMatrix()
        RenderSystem.setProjectionMatrix(projection, RenderSystem.getVertexSorting())
        pose.pushPose()
        try {
            pose.mulPose(Axis.YP.rotationDegrees(180f))
            pose.translate(0f, -state.camera.y.toFloat() / 4f, 0f)
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ZERO,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO)
            SkyGeometry.image(pose.last().pose(), texture, 800f, (state.camera.y / 255.0 - .3).toFloat(), state.sun)
            profile.atmosphere?.let { atmosphere ->
                SkyGeometry.atmosphere(pose, atmosphere.size, state.atmosphereColor(atmosphere.color, atmosphere.light, atmosphere.offset))
            }
        } finally {
            pose.popPose()
            RenderSystem.restoreProjectionMatrix()
            RenderSystem.defaultBlendFunc()
        }
    }

    private fun venusHorizon(pose: PoseStack, state: SkyState) {
        val color = state.color(profile.sky)
        val height = state.camera.y - state.level.levelData.getHorizonHeight(state.level)
        if (height < 0.0) {
            SkyGeometry.skyPlane(pose.last().pose(), -4f, SkyColor(0f, 0f, 0f))
            val matrix = pose.last().pose()
            val lower = -(height.toFloat() + 65f)
            RenderSystem.setShader(GameRenderer::getPositionColorShader)
            val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR)
            for ((x0, z0, x1, z1) in listOf(
                listOf(-1f, 1f, 1f, 1f), listOf(1f, -1f, -1f, -1f),
                listOf(-1f, -1f, -1f, 1f), listOf(1f, 1f, 1f, -1f))) {
                buffer.addVertex(matrix, x0, lower, z0).setColor(0f, 0f, 0f, 1f)
                buffer.addVertex(matrix, x1, lower, z1).setColor(0f, 0f, 0f, 1f)
                buffer.addVertex(matrix, x1, -1f, z1).setColor(0f, 0f, 0f, 1f)
                buffer.addVertex(matrix, x0, -1f, z0).setColor(0f, 0f, 0f, 1f)
            }
            BufferUploader.drawWithShader(buffer.buildOrThrow())
            SkyGeometry.rectangle(matrix, -1f, -1f, 1f, 1f, -1f, SkyColor(0f, 0f, 0f))
        }
        SkyGeometry.skyPlane(pose.last().pose(), -height.toFloat(),
            SkyColor(color.x.toFloat() * .2f + .04f, color.y.toFloat() * .2f + .04f, color.z.toFloat() * .6f + .1f))
    }
}
