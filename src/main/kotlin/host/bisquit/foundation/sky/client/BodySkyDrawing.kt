package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.sky.ImageLight
import host.bisquit.foundation.sky.SkyColor
import host.bisquit.foundation.sky.SpecialDrawing
import host.bisquit.foundation.sky.rgb
import net.minecraft.resources.ResourceLocation
import kotlin.math.abs
import kotlin.math.sin

/** Stateful draw order and moving masks used by the legacy moon sky providers. */
internal class BodySkyDrawing {
    private companion object {
        val MOON: ResourceLocation = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png")
    }

    private var behind = false
    private var wait = 5
    private val black = SkyColor(0f, 0f, 0f)

    fun draw(renderer: SpaceSkyRenderer, pose: PoseStack, state: SkyState) {
        val images = state.profile.images
        when (state.profile.special) {
            SpecialDrawing.EUROPA, SpecialDrawing.GANYMEDE, SpecialDrawing.CALLISTO -> transits(renderer, pose, state)
            SpecialDrawing.ENCELADUS -> {
                renderer.image(pose, state, images[0])
                renderer.image(pose, state, images[1])
                pose.pushPose()
                renderer.transform(pose, state, images[1])
                SkyGeometry.rectangle(pose.last().pose(), -20f, -50f, 50f, 50f, -100f, black, .95f)
                pose.popPose()
                renderer.image(pose, state, images[2])
                pose.pushPose()
                renderer.transform(pose, state, images[2])
                SkyGeometry.image(pose.last().pose(), images[2].texture, images[2].size, .9f, tint = 0f, minX = 0f, minU = .5f)
                pose.popPose()
            }
            SpecialDrawing.TRITON -> {
                renderer.image(pose, state, images.single())
                pose.pushPose()
                renderer.transform(pose, state, images.single())
                val dayLength = state.dayLength.coerceAtLeast(24000L)
                var k = ((state.level.dayTime % dayLength / 8L) / (dayLength / 24000L)).toFloat()
                if (k < 1500f) {
                    if (k >= 280f) k = (k - 280f) / 50f else k = 0f
                    SkyGeometry.rectangle(pose.last().pose(), -10f, -10f + k, 10f, 10f, -100f, black, .95f)
                }
                pose.popPose()
            }
            SpecialDrawing.PHOBOS -> {
                images.take(3).forEach { renderer.image(pose, state, it) }
                pose.pushPose()
                pose.mulPose(Axis.XP.rotationDegrees(90f))
                pose.mulPose(Axis.ZP.rotationDegrees(-90f))
                val angle = state.angle * 360f % 360f
                var k = 60f
                val l = when {
                    angle > 300f && angle < 360f -> -60f + angle - 290f
                    angle > 0f && angle < 50f -> 60f - 50f + angle
                    angle > 180f && angle < 300f -> { k = 60f - (angle - 180f); 60f }
                    else -> 60f
                }
                SkyGeometry.rectangle(pose.last().pose(), -60f, -l, 60f, k, -100f, black, .7f)
                pose.popPose()
                renderer.image(pose, state, images.last())
            }
            SpecialDrawing.PROXIMA -> {
                pose.pushPose()
                pose.mulPose(Axis.ZP.rotationDegrees(state.angle * 360f))
                pose.mulPose(Axis.XP.rotationDegrees(60f))
                pose.mulPose(Axis.ZP.rotationDegrees(1.5f))
                companionAura(pose, state)
                pose.mulPose(Axis.XP.rotationDegrees(9f))
                pose.mulPose(Axis.ZP.rotationDegrees(-1.5f))
                companionAura(pose, state)
                pose.popPose()
                images.forEach { renderer.image(pose, state, it) }
            }
            SpecialDrawing.OVERWORLD -> moon(pose, state)
            else -> images.forEach { renderer.image(pose, state, it) }
        }
    }

    /** The vanilla moon in its phase, additive like the sun, at AsmodeusCore's size. */
    private fun moon(pose: PoseStack, state: SkyState) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(-90f))
        pose.mulPose(Axis.XP.rotationDegrees(state.angle * 360f))
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO)
        val phase = state.level.moonPhase
        val u = phase % 4 / 4f
        val v = phase / 4 % 2 / 2f
        SkyGeometry.image(pose.last().pose(), MOON, 20f, 1f - state.rain, minU = u + .25f, maxU = u, minV = v, maxV = v + .5f)
        RenderSystem.defaultBlendFunc()
        pose.popPose()
    }

    private fun companionAura(pose: PoseStack, state: SkyState) {
        val brightness = state.light(ImageLight.SUN).coerceAtMost(1f)
        if (!state.raining) SkyGeometry.aura(pose, .1f, rgb(254, 230, 8), brightness, if (brightness > 0f) 1f / brightness - state.rain else 0f)
        SkyGeometry.aura(pose, 5.1f, rgb(254, 230, 8), brightness, .5f * brightness)
    }

    private fun transits(renderer: SpaceSkyRenderer, pose: PoseStack, state: SkyState) {
        val kind = state.profile.special
        val images = state.profile.images
        val amplitude = when (kind) { SpecialDrawing.EUROPA -> 40f; SpecialDrawing.GANYMEDE -> 25f; else -> 15f }
        val divisor = if (kind == SpecialDrawing.EUROPA) 10f else 40f
        val x = (amplitude * sin((state.angle * 360f / divisor).toDouble())).toFloat()
        val jupiter = if (kind == SpecialDrawing.CALLISTO) 0 else if (kind == SpecialDrawing.EUROPA) 2 else 1
        val firstMoon = jupiter + 1
        for (i in 0 until jupiter) renderer.image(pose, state, images[i])
        if (kind == SpecialDrawing.GANYMEDE && !behind) renderer.image(pose, state, images[jupiter])
        if (wait == 0 && abs(x) >= amplitude) { wait = 150; behind = !behind }
        if (wait > 0) wait--
        if (kind == SpecialDrawing.CALLISTO) {
            pose.pushPose()
            if (!behind) {
                renderer.image(pose, state, images[jupiter])
                pose.mulPose(Axis.YP.rotationDegrees(90f))
                SkyGeometry.atmosphere(pose, 18f, rgb(120, 110, 120, .9f))
            }
            for (i in firstMoon until images.size) renderer.image(pose, state, images[i])
            if (behind) {
                renderer.image(pose, state, images[jupiter])
                pose.mulPose(Axis.YP.rotationDegrees(90f))
                SkyGeometry.atmosphere(pose, 18f, rgb(120, 110, 120, .9f))
            }
            pose.popPose()
        } else {
            if (kind == SpecialDrawing.EUROPA && !behind) renderer.image(pose, state, images[jupiter])
            for (i in firstMoon until images.size) renderer.image(pose, state, images[i])
            if (behind) renderer.image(pose, state, images[jupiter])
        }
    }

    /** The sun through Venus's haze: two auras only. 1.12's black quad under them was blended additively, so it drew nothing. */
    fun venus(pose: PoseStack, state: SkyState) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(-90f))
        pose.mulPose(Axis.XP.rotationDegrees(-state.angle * 360f))
        val brightness = 1f - state.stars
        SkyGeometry.aura(pose, 20f, rgb(255, 194, 180), brightness, .6f / brightness, blueEdgeDivisor = 20f)
        SkyGeometry.aura(pose, 20f, rgb(255, 194, 180), brightness, .3f * brightness)
        RenderSystem.defaultBlendFunc()
        pose.popPose()
    }
}
