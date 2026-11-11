package host.bisquit.space.sky.client

import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexBuffer
import com.mojang.blaze3d.vertex.VertexFormat
import net.minecraft.client.renderer.GameRenderer
import org.joml.Matrix4f
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Immutable star geometry shared by all effects; no world or texture state is retained. */
internal object StarField {
    private val buffers = mutableMapOf<Int, VertexBuffer>()

    fun draw(count: Int, matrix: Matrix4f, projection: Matrix4f) {
        val shader = GameRenderer.getPositionShader() ?: return
        val buffer = buffers.getOrPut(count) { generate(count) }
        buffer.bind()
        buffer.drawWithShader(matrix, projection, shader)
        VertexBuffer.unbind()
    }

    private fun generate(count: Int): VertexBuffer {
        val random = Random(10842L)
        val vertices = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION)
        repeat(count) {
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
                val centerX = x * (random.nextDouble() * 150.0 + 130.0)
                val centerY = y * (random.nextDouble() * 150.0 + 130.0)
                val centerZ = z * (random.nextDouble() * 150.0 + 130.0)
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
        return VertexBuffer(VertexBuffer.Usage.STATIC).also { buffer ->
            buffer.bind()
            buffer.upload(vertices.buildOrThrow())
            VertexBuffer.unbind()
        }
    }
}
