package host.bisquit.foundation.world.station.client

import com.mojang.renderpearl.api.commands.RenderPass
import host.bisquit.foundation.fluid.client.FluidClient
import host.bisquit.foundation.sky.client.SkyState
import host.bisquit.foundation.world.station.StationOrbit
import net.minecraft.client.Camera
import net.minecraft.client.CloudStatus
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.oit.OitStage
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.client.renderer.state.level.WeatherRenderState
import net.minecraft.world.level.material.FogType
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.CustomCloudsRenderer
import net.neoforged.neoforge.client.CustomWeatherEffectRenderer
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent
import net.neoforged.neoforge.client.event.ViewportEvent
import net.neoforged.neoforge.client.registries.NeoForgeClientRegistries
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.RegisterEvent
import org.joml.Matrix4fc

/**
 * The station dimensions' void: their own sky, no clouds and no weather. Each is registered under its station body's id,
 * which the station dimension types name as their `neoforge:visual/custom_skybox`, `custom_clouds` and
 * `custom_weather_effects`.
 */
internal object StationClient {
    fun register(modBus: IEventBus) {
        modBus.addListener(SkyPainter::registerPipelines)
        modBus.addListener { event: RegisterEvent ->
            mapOf(StationOrbit.OVERWORLD to OrbitSky, StationOrbit.MARS to PlanetStationSky.MARS, StationOrbit.VENUS to PlanetStationSky.VENUS)
                .forEach { (orbit, sky) ->
                    val id = orbit.body.identifier()
                    event.register(NeoForgeClientRegistries.Keys.CUSTOM_SKYBOX_RENDERER, id) { sky }
                    event.register(NeoForgeClientRegistries.Keys.CUSTOM_CLOUDS_RENDERER, id) { NoClouds() }
                    event.register(NeoForgeClientRegistries.Keys.CUSTOM_WEATHER_EFFECT_RENDERER, id) { NoWeather() }
                }
        }
        NeoForge.EVENT_BUS.addListener { event: ExtractLevelRenderStateEvent ->
            (event.renderState.customSkyboxRenderer as? StationSky)?.prepare(event.level, event.renderState, event.camera)
        }
        NeoForge.EVENT_BUS.addListener(::venusFog)
    }

    /** A registry holds each value once, so every station gets its own instance. */
    private class NoClouds : CustomCloudsRenderer {
        override fun renderClouds(levelRenderState: LevelRenderState, cloudStatus: CloudStatus, modelViewMatrix: Matrix4fc, renderPass: RenderPass) =
            true
    }

    private class NoWeather : CustomWeatherEffectRenderer {
        override fun renderSnowAndRain(levelRenderState: LevelRenderState, weatherRenderState: WeatherRenderState, camPos: Vec3,
            stage: OitStage?, renderPass: RenderPass) = true

        override fun tickRain(level: ClientLevel, ticks: Long, camera: Camera) = true
    }

    /** `WorldProviderVenusSS.getFogColor`: amber by day, near black by night. */
    private fun venusFog(event: ViewportEvent.ComputeFogColor) {
        val level = Minecraft.getInstance().level ?: return
        if (level.dimension() != StationOrbit.VENUS.dimension || event.camera.fogType != FogType.NONE ||
            FluidClient.submerged(event.camera)) return
        val night = SkyState(level, PlanetStationSky.VENUS.profile, event.partialTick.toFloat(), event.camera.position()).stars
        val day = 1f - night
        event.red = (203f * day + night) / 255f
        event.green = (147f * day + night) / 255f
        event.blue = night / 255f
    }
}
