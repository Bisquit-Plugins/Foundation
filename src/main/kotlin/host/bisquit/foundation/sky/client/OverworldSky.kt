package host.bisquit.foundation.sky.client

import host.bisquit.foundation.sky.SkyData
import net.minecraft.client.Camera
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.DimensionSpecialEffects
import net.minecraft.world.level.dimension.BuiltinDimensionTypes
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent
import org.joml.Matrix4f

/**
 * The Overworld sky of the old combined game: AsmodeusCore replaced it at every height with its SkyProviderOverworld,
 * which also took the place of Galacticraft's sky for a rocket climb. Clouds, weather and fog stay vanilla.
 */
internal object OverworldSky : DimensionSpecialEffects.OverworldEffects() {
    private val renderer = SpaceSkyRenderer(SkyData.overworld)

    fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterDimensionSpecialEffectsEvent -> event.register(BuiltinDimensionTypes.OVERWORLD_EFFECTS, this) }
    }

    override fun renderSky(level: ClientLevel, ticks: Int, partialTick: Float, modelViewMatrix: Matrix4f, camera: Camera,
        projectionMatrix: Matrix4f, isFoggy: Boolean, setupFog: Runnable): Boolean {
        renderer.render(level, partialTick, modelViewMatrix, camera, projectionMatrix, isFoggy, setupFog)
        return true
    }
}
