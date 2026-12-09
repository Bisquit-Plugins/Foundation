package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.ByteBufferBuilder
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import host.bisquit.foundation.admin.AdminConfig
import net.minecraft.client.Minecraft
import net.neoforged.fml.event.config.ModConfigEvent
import org.joml.Matrix4fc
import org.joml.Vector4f
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Cached star geometry shared by all skies, rebuilt when client configuration changes. */
internal object StarField {
    private class Field(val buffer: GpuBuffer, val vertices: Int)

    private val fields = mutableMapOf<Int, Field>()
    private var moreStars = true

    fun onConfigReload(event: ModConfigEvent.Reloading) {
        if (event.config.spec === AdminConfig.CLIENT_SPEC) Minecraft.getInstance().execute(::clear)
    }

    private fun clear() {
        fields.values.forEach { it.buffer.close() }
        fields.clear()
    }

    fun draw(canvas: SkyCanvas, count: Int, matrix: Matrix4fc, color: Vector4f) {
        val configured = AdminConfig.moreStars.get()
        if (moreStars != configured) {
            clear()
            moreStars = configured
        }
        val field = fields.getOrPut(count) { generate(count) }
        canvas.stars(matrix, field.buffer, field.vertices, color)
    }

    private fun generate(count: Int): Field {
        val random = Random(10842L)
        val starCount = if (moreStars) count else when (count) {
            1000 -> 500
            35000 -> 6000
            else -> 1200
        }
        return ByteBufferBuilder(starCount * 4 * DefaultVertexFormat.POSITION.vertexSize).use { memory ->
            val vertices = BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION)
            repeat(starCount) {
                var x = (random.nextFloat() * 2f - 1f).toDouble()
                var y = (random.nextFloat() * 2f - 1f).toDouble()
                var z = (random.nextFloat() * 2f - 1f).toDouble()
                val size = (.15f + random.nextFloat() * .1f).toDouble()
                val lengthSquared = x * x + y * y + z * z
                if (lengthSquared < 1.0 && lengthSquared > .01) {
                    val reciprocal = 1.0 / sqrt(lengthSquared)
                    x *= reciprocal
                    y *= reciprocal
                    z *= reciprocal
                    val centerX = x * (if (moreStars) random.nextDouble() * 150.0 + 130.0 else 100.0)
                    val centerY = y * (if (moreStars) random.nextDouble() * 150.0 + 130.0 else 100.0)
                    val centerZ = z * (if (moreStars) random.nextDouble() * 150.0 + 130.0 else 100.0)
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
                            (centerZ + rotatedY * sin(yaw) + horizontal * cos(yaw)).toFloat())
                    }
                }
            }
            vertices.buildOrThrow().use { mesh ->
                Field(RenderSystem.getDevice().createBuffer({ "Sky stars" }, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()), mesh.drawState().vertexCount())
            }
        }
    }
}
