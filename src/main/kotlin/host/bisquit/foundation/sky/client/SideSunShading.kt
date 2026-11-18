package host.bisquit.foundation.sky.client

import host.bisquit.foundation.sky.SideSun
import net.minecraft.client.multiplayer.ClientLevel

/** Face shading under the [SideSun], or null where the level has none; called from `ClientLevelShadeMixin`. */
object SideSunShading {
    @JvmStatic
    fun shade(level: ClientLevel, x: Float, y: Float): Float? =
        if ((level.effects() as? SpaceEffects)?.profile?.sideSun == true) SideSun.shade(x, y) else null
}
