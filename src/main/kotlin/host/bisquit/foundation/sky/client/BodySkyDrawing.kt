package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.sky.ImageLight
import host.bisquit.foundation.sky.SkyColor
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.SpecialDrawing
import host.bisquit.foundation.sky.rgb
import net.minecraft.world.level.MoonPhase
import kotlin.math.abs
import kotlin.math.sin

/** Stateful draw order and moving masks used by the legacy moon sky providers. */
internal class BodySkyDrawing {
    private var behind = false
    private var wait = 5
    private val black = SkyColor(0f, 0f, 0f)

    fun draw(renderer: SpaceSkyRenderer, canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        val images = state.profile.images
        when (state.profile.special) {
            SpecialDrawing.EUROPA, SpecialDrawing.GANYMEDE, SpecialDrawing.CALLISTO -> transits(renderer, canvas, pose, state)
            SpecialDrawing.ENCELADUS -> {
                renderer.image(canvas, pose, state, images[0])
                renderer.image(canvas, pose, state, images[1])
                pose.pushPose()
                renderer.transform(pose, state, images[1])
                canvas.rectangle(pose.last().pose(), -20f, -50f, 50f, 50f, -100f, black, .95f)
                pose.popPose()
                renderer.image(canvas, pose, state, images[2])
                pose.pushPose()
                renderer.transform(pose, state, images[2])
                canvas.image(pose.last().pose(), images[2].texture, images[2].size, .9f, tint = 0f, minX = 0f, minU = .5f)
                pose.popPose()
            }
            SpecialDrawing.TRITON -> {
                renderer.image(canvas, pose, state, images.single())
                pose.pushPose()
                renderer.transform(pose, state, images.single())
                val dayLength = state.dayLength.coerceAtLeast(24000L)
                var k = ((state.dayTime % dayLength / 8L) / (dayLength / 24000L)).toFloat()
                if (k < 1500f) {
                    if (k >= 280f) k = (k - 280f) / 50f else k = 0f
                    canvas.rectangle(pose.last().pose(), -10f, -10f + k, 10f, 10f, -100f, black, .95f)
                }
                pose.popPose()
            }
            SpecialDrawing.PHOBOS -> {
                images.take(3).forEach { renderer.image(canvas, pose, state, it) }
                pose.pushPose()
                pose.rotateDegrees(Axis.XP, 90f)
                pose.rotateDegrees(Axis.ZP, -90f)
                val angle = state.angle * 360f % 360f
                var k = 60f
                val l = when {
                    angle > 300f && angle < 360f -> -60f + angle - 290f
                    angle > 0f && angle < 50f -> 60f - 50f + angle
                    angle > 180f && angle < 300f -> { k = 60f - (angle - 180f); 60f }
                    else -> 60f
                }
                canvas.rectangle(pose.last().pose(), -60f, -l, 60f, k, -100f, black, .7f)
                pose.popPose()
                renderer.image(canvas, pose, state, images.last())
            }
            SpecialDrawing.PROXIMA -> {
                pose.pushPose()
                pose.rotateDegrees(Axis.ZP, state.angle * 360f)
                pose.rotateDegrees(Axis.XP, 60f)
                pose.rotateDegrees(Axis.ZP, 1.5f)
                companionAura(canvas, pose, state)
                pose.rotateDegrees(Axis.XP, 9f)
                pose.rotateDegrees(Axis.ZP, -1.5f)
                companionAura(canvas, pose, state)
                pose.popPose()
                images.forEach { renderer.image(canvas, pose, state, it) }
            }
            SpecialDrawing.OVERWORLD -> moon(canvas, pose, state)
            else -> images.forEach { renderer.image(canvas, pose, state, it) }
        }
    }

    /** The vanilla moon in its phase, additive like the sun, at AsmodeusCore's size. */
    private fun moon(canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, -90f)
        pose.rotateDegrees(Axis.XP, state.angle * 360f)
        canvas.image(pose.last().pose(), SkyData.moonTexture(MoonPhase.entries[state.moonPhase]), 20f, 1f - state.rain, blend = SkyBlend.ADDITIVE, minU = 1f, maxU = 0f)
        pose.popPose()
    }

    private fun companionAura(canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        val brightness = state.light(ImageLight.SUN).coerceAtMost(1f)
        val matrix = pose.last().pose()
        if (!state.raining) canvas.aura(matrix, .1f, rgb(254, 230, 8), brightness, if (brightness > 0f) 1f / brightness - state.rain else 0f)
        canvas.aura(matrix, 5.1f, rgb(254, 230, 8), brightness, .5f * brightness)
    }

    private fun transits(renderer: SpaceSkyRenderer, canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        val kind = state.profile.special
        val images = state.profile.images
        val amplitude = when (kind) { SpecialDrawing.EUROPA -> 40f; SpecialDrawing.GANYMEDE -> 25f; else -> 15f }
        val divisor = if (kind == SpecialDrawing.EUROPA) 10f else 40f
        val x = (amplitude * sin((state.angle * 360f / divisor).toDouble())).toFloat()
        val jupiter = if (kind == SpecialDrawing.CALLISTO) 0 else if (kind == SpecialDrawing.EUROPA) 2 else 1
        val firstMoon = jupiter + 1
        for (i in 0 until jupiter) renderer.image(canvas, pose, state, images[i])
        if (kind == SpecialDrawing.GANYMEDE && !behind) renderer.image(canvas, pose, state, images[jupiter])
        if (wait == 0 && abs(x) >= amplitude) { wait = 150; behind = !behind }
        if (wait > 0) wait--
        if (kind == SpecialDrawing.CALLISTO) {
            pose.pushPose()
            if (!behind) {
                renderer.image(canvas, pose, state, images[jupiter])
                pose.rotateDegrees(Axis.YP, 90f)
                canvas.atmosphere(pose.last().pose(), 18f, rgb(120, 110, 120, .9f))
            }
            for (i in firstMoon until images.size) renderer.image(canvas, pose, state, images[i])
            if (behind) {
                renderer.image(canvas, pose, state, images[jupiter])
                pose.rotateDegrees(Axis.YP, 90f)
                canvas.atmosphere(pose.last().pose(), 18f, rgb(120, 110, 120, .9f))
            }
            pose.popPose()
        } else {
            if (kind == SpecialDrawing.EUROPA && !behind) renderer.image(canvas, pose, state, images[jupiter])
            for (i in firstMoon until images.size) renderer.image(canvas, pose, state, images[i])
            if (behind) renderer.image(canvas, pose, state, images[jupiter])
        }
    }

    /** The sun through Venus's haze: two auras only. 1.12's black quad under them was blended additively, so it drew nothing. */
    fun venus(canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, -90f)
        pose.rotateDegrees(Axis.XP, -state.angle * 360f)
        val brightness = 1f - state.stars
        val matrix = pose.last().pose()
        canvas.aura(matrix, 20f, rgb(255, 194, 180), brightness, .6f / brightness, blueEdgeDivisor = 20f)
        canvas.aura(matrix, 20f, rgb(255, 194, 180), brightness, .3f * brightness)
        pose.popPose()
    }
}
