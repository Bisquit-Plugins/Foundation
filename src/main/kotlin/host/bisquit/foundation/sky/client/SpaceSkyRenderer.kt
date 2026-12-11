package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import com.mojang.renderpearl.api.commands.RenderPass
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.sky.Blend
import host.bisquit.foundation.sky.ImageLight
import host.bisquit.foundation.sky.SkyColor
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.SkyImage
import host.bisquit.foundation.sky.SkyProfile
import host.bisquit.foundation.sky.SkyTransform
import host.bisquit.foundation.sky.SpecialDrawing
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.client.renderer.state.level.SkyRenderState
import org.joml.Matrix4fc
import org.joml.Quaternionf
import org.joml.Vector3f
import org.joml.Vector4f
import java.time.LocalDate

/** Whether the game started around Halloween, when suns are drawn as pumpkins. */
private val halloween = LocalDate.now().let { it.monthValue == 10 && it.dayOfMonth >= 30 || it.monthValue == 11 && it.dayOfMonth <= 1 }

/**
 * AsmodeusCore's sky for one [profile]: prepared from the [SkyFrame] extracted for this frame, through a [SkyCanvas], in
 * place of vanilla's sky. A frame whose sky is hidden by fog, fluid or blindness draws nothing.
 */
class SpaceSkyRenderer(override val profile: SkyProfile) : ProfileSkybox {
    private val special = BodySkyDrawing()

    override fun prepare(frame: SkyFrame) {
        if (frame.skyVisible) canvas.prepare { draw(this, frame.state) }
    }

    override fun renderSky(renderPass: RenderPass, levelRenderState: LevelRenderState, skyRenderState: SkyRenderState,
        modelViewMatrix: Matrix4fc): Boolean {
        if (levelRenderState.getRenderData(SkyFrame.KEY)?.skyVisible == true) canvas.draw(renderPass, modelViewMatrix)
        return true
    }

    /** Adds this sky for [state] to [canvas]. */
    fun draw(canvas: SkyCanvas, state: SkyState) {
        val pose = PoseStack()
        val color = state.skyColor
        val altitude = if (profile.special == SpecialDrawing.VENUS) 0f else (state.camera.y / 400.0).toFloat()
        canvas.plane(pose.last().pose(), 16f, SkyColor((color.x.toFloat() - altitude).coerceAtLeast(0f),
            (color.y.toFloat() - altitude).coerceAtLeast(0f), (color.z.toFloat() - altitude).coerceAtLeast(0f)))
        stars(canvas, pose, state)
        if (profile.special == SpecialDrawing.VENUS) {
            special.venus(canvas, pose, state)
            venusHorizon(canvas, pose, state)
            return
        }
        sun(canvas, pose, state)
        if (profile.backgrounds) backgrounds(canvas, pose, state)
        special.draw(this, canvas, pose, state)
        if (profile.planetBelow && state.camera.y >= AdminConfig.renderBodyPosY.get() && AdminConfig.enableRenderBody.get()) planetBelow(canvas, pose, state)
    }

    private fun stars(canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        if (profile.stars.count == 0) return
        val venus = profile.special == SpecialDrawing.VENUS
        val brightness = if (venus) state.stars else state.renderedStars
        if (brightness <= 0f) return
        val alpha = brightness.coerceIn(0f, 1f)
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, -90f)
        pose.rotateDegrees(Axis.XP, state.angle * 360f * if (venus) -1f else 1f)
        if (venus) pose.rotateDegrees(Axis.YP, -19f)
        val colored = !venus && AdminConfig.enableColorStars.get()
        val white = when {
            venus -> Vector4f(brightness, brightness, brightness, alpha)
            colored -> Vector4f(150f / 255f, 150f / 255f, 150f / 255f, alpha)
            else -> Vector4f(1f, 1f, 1f, alpha)
        }
        repeat(profile.stars.layers) { layer ->
            if (!venus) {
                pose.rotateDegrees(Axis.XP, -37f)
                pose.rotateDegrees(Axis.YP, -15f * layer)
            }
            StarField.draw(canvas, profile.stars.count, pose.last().pose(), white)
        }
        if (colored) {
            for ((color, count) in listOf(SkyColor(1f, 121f / 255f, 0f) to 2,
                SkyColor(11f / 255f, 42f / 255f, 241f / 255f) to 1, SkyColor(54f / 255f, 199f / 255f, 254f / 255f) to 1)) {
                repeat(count) { layer ->
                    pose.rotateDegrees(Axis.XP, -37f)
                    pose.rotateDegrees(Axis.YP, -15f * layer)
                    StarField.draw(canvas, profile.stars.count, pose.last().pose(), Vector4f(color.red, color.green, color.blue, alpha))
                }
            }
        }
        pose.popPose()
    }

    private fun sun(canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, -90f)
        pose.rotateDegrees(Axis.XP, state.angle * 360f)
        val matrix = pose.last().pose()
        val visible = !(profile.sun.hiddenInRain && state.raining)
        val brightness = state.light(ImageLight.SUN).coerceAtMost(1f)
        val size = profile.sun.size + 5.5f + profile.sun.expandAura
        profile.sun.aura?.let { aura ->
            if (visible) canvas.aura(matrix, size, aura, brightness, if (brightness > 0f) 1f / brightness - state.rain else 0f)
            canvas.aura(matrix, size + 5f, aura, brightness,
                if (profile.sun.smooth && brightness > 0f) 1f / brightness - state.rain else .5f * brightness,
                smooth = profile.sun.smooth, outline = profile.sun.smooth)
        }
        if (visible) {
            canvas.image(matrix, if (halloween) SkyData.pumpkinSun else profile.sun.texture, profile.sun.size, 1f - state.rain,
                blend = if (profile.sun.smooth) SkyBlend.OPAQUE else SkyBlend.ADDITIVE, height = 99.9f)
        }
        pose.popPose()
    }

    private fun backgrounds(canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, -90f)
        pose.rotateDegrees(Axis.XP, state.angle * 360f)
        val brightness = when {
            profile.sun.hiddenInRain && state.raining -> 0f
            profile.alwaysLitBackgrounds -> 1f
            else -> state.renderedStars
        }
        for (image in SkyData.backgrounds) image(canvas, pose, state, image, brightness)
        for (image in SkyData.galaxy) image(canvas, pose, state, image, brightness - .2f)
        pose.popPose()
    }

    fun transform(pose: PoseStack, state: SkyState, image: SkyImage) {
        for (transform in image.transforms) when (transform) {
            is SkyTransform.Scale -> pose.scale(transform.x, transform.y, transform.z)
            is SkyTransform.Translate -> pose.translate(transform.x, transform.y, transform.z)
            is SkyTransform.Rotate -> pose.rotate(Quaternionf().rotationAxis(
                Math.toRadians(state.angle(transform.angle).toDouble()).toFloat(), Vector3f(transform.x, transform.y, transform.z).normalize()))
        }
    }

    /** Draws [image] blended as 1.12 did, with its shadow and atmosphere. */
    fun image(canvas: SkyCanvas, pose: PoseStack, state: SkyState, image: SkyImage, alpha: Float = image.alpha * state.light(image.light)) {
        if (image.clearWeatherOnly && state.raining) return
        val titan = image.light == ImageLight.TITAN
        val drawn = if (titan) image.alpha else alpha
        val visible = image.size != 0f && if (image.blend == Blend.OPAQUE) drawn >= .1f else drawn > 0f
        if (!visible && image.shadow <= 0f && image.atmosphere == null) return
        pose.pushPose()
        transform(pose, state, image)
        val matrix = pose.last().pose()
        if (visible) {
            canvas.image(matrix, image.texture, image.size, if (image.blend == Blend.OPAQUE) 1f else drawn,
                if (titan) state.light(image.light) else image.tint, if (image.blend == Blend.ADDITIVE) SkyBlend.ADDITIVE else SkyBlend.NORMAL)
        }
        if (image.shadow > 0f) canvas.rectangle(matrix, -image.size, -image.size, image.size, image.size, -100f, SkyColor(0f, 0f, 0f), image.shadow)
        image.atmosphere?.let { atmosphere ->
            canvas.atmosphere(matrix, atmosphere.size, state.atmosphereColor(atmosphere.color, atmosphere.light, atmosphere.offset))
        }
        pose.popPose()
    }

    private fun planetBelow(canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        val texture = state.icon ?: return
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, 180f)
        pose.translate(0f, -state.camera.y.toFloat() / 4f, 0f)
        val matrix = pose.last().pose()
        canvas.image(matrix, texture, 800f, (state.camera.y / 255.0 - .3).toFloat(), state.sun, SkyBlend.DARKEN)
        profile.atmosphere?.let { atmosphere ->
            canvas.atmosphere(matrix, atmosphere.size, state.atmosphereColor(atmosphere.color, atmosphere.light, atmosphere.offset))
        }
        pose.popPose()
    }

    private fun venusHorizon(canvas: SkyCanvas, pose: PoseStack, state: SkyState) {
        val color = state.color(profile.sky)
        val height = state.camera.y - state.horizonHeight
        val matrix = pose.last().pose()
        val black = SkyColor(0f, 0f, 0f)
        if (height < 0.0) {
            canvas.plane(matrix, -4f, black)
            val lower = -(height.toFloat() + 65f)
            for ((x0, z0, x1, z1) in listOf(
                listOf(-1f, 1f, 1f, 1f), listOf(1f, -1f, -1f, -1f),
                listOf(-1f, -1f, -1f, 1f), listOf(1f, 1f, 1f, -1f))) {
                canvas.wall(matrix, x0, z0, x1, z1, lower, -1f, black)
            }
            canvas.rectangle(matrix, -1f, -1f, 1f, 1f, -1f, black)
        }
        canvas.plane(matrix, -height.toFloat(),
            SkyColor(color.x.toFloat() * .2f + .04f, color.y.toFloat() * .2f + .04f, color.z.toFloat() * .6f + .1f))
    }

    private companion object {
        val canvas = SkyCanvas()
    }
}
