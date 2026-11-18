package host.bisquit.foundation.sky.client

import host.bisquit.foundation.sky.SideSun
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.core.Direction

/** Face shading under the [SideSun]; called from `ClientLevelShadeMixin` and `ModelBlockRendererShadeMixin`. */
object SideSunShading {
    private fun shines(level: ClientLevel?) = (level?.effects() as? SpaceEffects)?.profile?.sideSun == true

    /** The sun's shade for a face, or null where the level has no side sun. */
    @JvmStatic
    fun shade(level: ClientLevel, x: Float, y: Float): Float? = if (shines(level)) SideSun.shade(x, y) else null

    /**
     * Block light brings back the ordinary face shading the sun took away, so a torch lights the faces around it
     * whichever way they turn. [brightness] already holds ambient occlusion times the sun's shade.
     */
    @JvmStatic
    fun withBlockLight(brightness: FloatArray, quad: BakedQuad, lightmap: IntArray): FloatArray {
        if (!quad.isShade || !shines(Minecraft.getInstance().level)) return brightness
        val direction = quad.direction
        val sun = SideSun.shade(direction.stepX.toFloat(), direction.stepY.toFloat())
        val lamp = when (direction) {
            Direction.DOWN -> .5f
            Direction.UP -> 1f
            Direction.NORTH, Direction.SOUTH -> .8f
            Direction.WEST, Direction.EAST -> .6f
        }
        if (lamp <= sun) return brightness
        for (i in brightness.indices) brightness[i] *= (sun + (lamp - sun) * LightTexture.block(lightmap[i]) / 15f) / sun
        return brightness
    }
}
