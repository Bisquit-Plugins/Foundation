package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.vertex.QuadInstance
import host.bisquit.foundation.sky.SideSun
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.block.BlockAndTintGetter
import net.minecraft.client.resources.model.geometry.BakedQuad
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.level.CardinalLighting

/** Face shading under the [SideSun]; called from `ClientLevelShadeMixin` and `ModelBlockRendererShadeMixin`. */
object SideSunShading {
    /** Face brightness in a level the side sun lights. */
    @JvmField
    val LIGHTING = CardinalLighting(SideSun.shade(0f, -1f), SideSun.shade(0f, 1f), SideSun.shade(0f, 0f), SideSun.shade(0f, 0f),
        SideSun.shade(-1f, 0f), SideSun.shade(1f, 0f))

    /** The side sun's face shading for [level], or null where it has no side sun. */
    @JvmStatic
    fun lighting(level: ClientLevel): CardinalLighting? = if (SideSun.shines(level)) LIGHTING else null

    /**
     * Block light brings back the ordinary face shading the sun took away, so a torch lights the faces around it
     * whichever way they turn. [quad]'s vertex brightness already holds ambient occlusion times the sun's shade.
     */
    @JvmStatic
    fun withBlockLight(level: BlockAndTintGetter, quad: BakedQuad, instance: QuadInstance) {
        if (level.cardinalLighting() !== LIGHTING) return
        val direction = quad.materialInfo().shadeDirectionOverride() ?: quad.direction()
        val sun = LIGHTING.byFace(direction)
        val lamp = CardinalLighting.DEFAULT.byFace(direction)
        if (lamp <= sun) return
        for (vertex in 0..3) {
            val scale = (sun + (lamp - sun) * LightCoordsUtil.block(instance.getLightCoords(vertex)) / 15f) / sun
            instance.setBrightness(vertex, (instance.getBrightness(vertex) * scale).toInt().coerceIn(0, 255).toShort())
        }
    }
}
