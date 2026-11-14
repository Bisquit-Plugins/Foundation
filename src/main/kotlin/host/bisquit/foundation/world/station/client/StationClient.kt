package host.bisquit.foundation.world.station.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.sky.client.SkyState
import host.bisquit.foundation.fluid.client.FluidClient
import host.bisquit.foundation.world.station.StationOrbit
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.DimensionSpecialEffects
import net.minecraft.client.renderer.LightTexture
import net.minecraft.world.level.material.FogType
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent
import net.neoforged.neoforge.client.event.ViewportEvent
import net.neoforged.neoforge.common.NeoForge
import org.joml.Matrix4f

/** Sky effects of the station dimensions, registered under each station body's id. */
internal object StationClient {
    fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterDimensionSpecialEffectsEvent ->
            event.register(StationOrbit.OVERWORLD.body.location(), StationEffects(OrbitSky))
            event.register(StationOrbit.MARS.body.location(), StationEffects(PlanetStationSky.MARS))
            event.register(StationOrbit.VENUS.body.location(), StationEffects(PlanetStationSky.VENUS, clouds = 10f))
        }
        NeoForge.EVENT_BUS.addListener(::venusFog)
    }

    /** `WorldProviderVenusSS.getFogColor`: amber by day, near black by night. */
    private fun venusFog(event: ViewportEvent.ComputeFogColor) {
        val level = Minecraft.getInstance().level ?: return
        if (level.dimensionType().effectsLocation() != StationOrbit.VENUS.body.location() ||
            event.camera.fluidInCamera != FogType.NONE || FluidClient.submerged(event.camera)) return
        val night = SkyState(level, PlanetStationSky.VENUS.profile, event.partialTick.toFloat(), event.camera.position).stars
        val day = 1f - night
        event.red = (203f * day + night) / 255f
        event.green = (147f * day + night) / 255f
        event.blue = night / 255f
    }
}

/** A station's void: its own [sky], vanilla clouds at [clouds] if set, no weather. */
private class StationEffects(private val sky: StationSky, clouds: Float = Float.NaN) :
    DimensionSpecialEffects(clouds, false, SkyType.NORMAL, false, false) {
    override fun getBrightnessDependentFogColor(color: Vec3, brightness: Float) = color
    override fun isFoggyAt(x: Int, z: Int) = false
    override fun getSunriseColor(time: Float, partialTick: Float): FloatArray? = null

    override fun renderSky(level: ClientLevel, ticks: Int, partialTick: Float, modelViewMatrix: Matrix4f, camera: Camera,
        projectionMatrix: Matrix4f, isFoggy: Boolean, setupFog: Runnable): Boolean {
        sky.render(level, partialTick, modelViewMatrix, camera, projectionMatrix, isFoggy, setupFog)
        return true
    }

    override fun renderClouds(level: ClientLevel, ticks: Int, partialTick: Float, poseStack: PoseStack, camX: Double,
        camY: Double, camZ: Double, modelViewMatrix: Matrix4f, projectionMatrix: Matrix4f) = false

    override fun renderSnowAndRain(level: ClientLevel, ticks: Int, partialTick: Float, lightTexture: LightTexture,
        camX: Double, camY: Double, camZ: Double) = true

    override fun tickRain(level: ClientLevel, ticks: Int, camera: Camera) = true
}
