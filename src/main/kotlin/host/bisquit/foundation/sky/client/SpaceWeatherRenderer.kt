package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.Weather
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.LightTexture
import net.minecraft.core.BlockPos
import net.minecraft.world.level.levelgen.Heightmap
import java.util.Random
import kotlin.math.floor
import kotlin.math.sqrt

internal object SpaceWeatherRenderer {
    fun render(weather: Weather, level: ClientLevel, ticks: Int, partialTick: Float, lightTexture: LightTexture,
        camX: Double, camY: Double, camZ: Double) {
        val strength = level.getRainLevel(partialTick)
        if (strength <= 0f) return
        val radius = if (Minecraft.useFancyGraphics()) 8 else 4
        val px = floor(camX).toInt()
        val py = floor(camY).toInt()
        val pz = floor(camZ).toInt()
        lightTexture.turnOnLightLayer()
        RenderSystem.disableCull()
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        RenderSystem.setShader(GameRenderer::getParticleShader)
        RenderSystem.setShaderTexture(0, if (weather == Weather.DUST) SkyData.dustTexture else SkyData.rainTexture)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE)
        try {
            val random = Random()
            for (z in pz - radius..pz + radius) for (x in px - radius..px + radius) {
                val xDifference = (x - px).toFloat()
                val zDifference = (z - pz).toFloat()
                val distance = sqrt(xDifference * xDifference + zDifference * zDifference)
                if (distance == 0f) continue
                val height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 4 - (4.8f * strength).toInt()
                val bottom = maxOf(py - radius, height)
                val top = maxOf(py + radius, height)
                if (bottom == top) continue
                random.setSeed((x * x * 3121 + x * 45238971 xor (z * z * 418711 + z * 13761)).toLong())
                val dx = -zDifference / distance * .5
                val dz = xDifference / distance * .5
                var dy = -(((ticks + x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761) and 31) + partialTick).toDouble() /
                    80.0 * ((if (weather == Weather.VENUS) 3.0 else 6.0) + random.nextDouble())
                val u = if (weather == Weather.DUST) {
                    dy = -((ticks and 511) + partialTick) / 512.0
                    random.nextDouble() + ticks * .3 * random.nextGaussian().toFloat()
                } else 0.0
                val yOffset = random.nextDouble() / 1.8
                val xx = x + .5 - camX
                val zz = z + .5 - camZ
                val radial = (sqrt(xx * xx + zz * zz) / radius).toFloat()
                val alpha = (((1f - radial * radial) * .5f + .5f) * strength / .6f).coerceIn(0f, 1f)
                val light = LevelRenderer.getLightColor(level, BlockPos(x, maxOf(height, py), z))
                val xc = x + .5 - camX
                val zc = z + .5 - camZ
                val upper = top - yOffset - camY
                val lower = bottom - yOffset - camY
                val lowerV = bottom * .25 + dy
                val upperV = top * .25 + dy
                vertex(buffer, xc - dx, upper, zc - dz, u, lowerV, weather, alpha, light)
                vertex(buffer, xc + dx, upper, zc + dz, 1.0 + u, lowerV, weather, alpha, light)
                vertex(buffer, xc + dx, lower, zc + dz, 1.0 + u, upperV, weather, alpha, light)
                vertex(buffer, xc - dx, lower, zc - dz, u, upperV, weather, alpha, light)
            }
            buffer.build()?.let(BufferUploader::drawWithShader)
        } finally {
            RenderSystem.enableCull()
            RenderSystem.disableBlend()
            RenderSystem.defaultBlendFunc()
            lightTexture.turnOffLightLayer()
        }
    }

    private fun vertex(buffer: BufferBuilder, x: Double, y: Double, z: Double, u: Double, v: Double, weather: Weather, alpha: Float, light: Int) {
        buffer.addVertex(x.toFloat(), y.toFloat(), z.toFloat()).setUv(u.toFloat(), v.toFloat())
            .setColor(if (weather == Weather.VENUS) 1f else .8f, if (weather == Weather.VENUS) 1f else .4f,
                if (weather == Weather.VENUS) 1f else .6f, alpha).setLight(light)
    }
}
