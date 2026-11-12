package host.bisquit.space.sky.client

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import host.bisquit.space.admin.AdminConfig
import host.bisquit.space.sky.SkyColor
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import org.joml.Matrix4f

internal object SkyGeometry {
    fun image(matrix: Matrix4f, texture: ResourceLocation, size: Float, alpha: Float = 1f, tint: Float = 1f,
        height: Float = -100f, minX: Float = -size, maxX: Float = size, minU: Float = 0f, maxU: Float = 1f) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader)
        RenderSystem.setShaderTexture(0, texture)
        RenderSystem.setShaderColor(tint, tint, tint, alpha.coerceIn(0f, 1f))
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX)
        buffer.addVertex(matrix, minX, height, size).setUv(minU, 1f)
        buffer.addVertex(matrix, maxX, height, size).setUv(maxU, 1f)
        buffer.addVertex(matrix, maxX, height, -size).setUv(maxU, 0f)
        buffer.addVertex(matrix, minX, height, -size).setUv(minU, 0f)
        BufferUploader.drawWithShader(buffer.buildOrThrow())
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
    }

    fun rectangle(matrix: Matrix4f, x0: Float, z0: Float, x1: Float, z1: Float, height: Float,
        color: SkyColor, alpha: Float = 1f) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR)
        buffer.addVertex(matrix, x0, height, z1).setColor(color.red, color.green, color.blue, alpha.coerceIn(0f, 1f))
        buffer.addVertex(matrix, x1, height, z1).setColor(color.red, color.green, color.blue, alpha.coerceIn(0f, 1f))
        buffer.addVertex(matrix, x1, height, z0).setColor(color.red, color.green, color.blue, alpha.coerceIn(0f, 1f))
        buffer.addVertex(matrix, x0, height, z0).setColor(color.red, color.green, color.blue, alpha.coerceIn(0f, 1f))
        BufferUploader.drawWithShader(buffer.buildOrThrow())
    }

    /** The vanilla-sized sky plane at [height], fogged as 1.12 drew it so the sky fades into the fog at the horizon. */
    fun skyPlane(matrix: Matrix4f, height: Float, color: SkyColor) {
        RenderSystem.setShader(GameRenderer::getPositionShader)
        RenderSystem.setShaderColor(color.red, color.green, color.blue, 1f)
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION)
        buffer.addVertex(matrix, -384f, height, 448f)
        buffer.addVertex(matrix, 448f, height, 448f)
        buffer.addVertex(matrix, 448f, height, -384f)
        buffer.addVertex(matrix, -384f, height, -384f)
        BufferUploader.drawWithShader(buffer.buildOrThrow())
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
    }

    fun atmosphere(pose: PoseStack, size: Float, color: SkyColor) {
        if (!AdminConfig.enableRenderAtmosphere.get()) return
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        for (layer in 0..7) rectangle(pose.last().pose(), -size, -size, size, size, -75f - layer * 3.5f, color, .09f)
    }

    fun aura(pose: PoseStack, size: Float, color: SkyColor, brightness: Float, alpha: Float,
        smooth: Boolean = false, blueEdgeDivisor: Float = 1f) {
        if (brightness <= 0f) return
        RenderSystem.setShader(GameRenderer::getPositionColorShader)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        val matrix = pose.last().pose()
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR)
        buffer.addVertex(matrix, 0f, 100f, 0f).setColor(color.red * brightness, color.green * brightness,
            color.blue * brightness, alpha.coerceIn(0f, 1f))
        val inset = if (smooth) 8f else 0f
        val corners = listOf(
            -size - inset to -size - inset, 0f to (-size - inset) * 1.5f,
            size - inset to -size + inset, (size - inset) * 1.5f to 0f,
            size to size, 0f to size * 1.5f, -size + inset to size - inset,
            (-size + inset) * 1.5f to 0f, -size + inset to -size + inset,
        )
        for ((x, z) in corners) buffer.addVertex(matrix, x, 100f, z)
            .setColor(color.red * brightness, color.green * brightness, color.blue * brightness / blueEdgeDivisor, 0f)
        BufferUploader.drawWithShader(buffer.buildOrThrow())
    }
}
