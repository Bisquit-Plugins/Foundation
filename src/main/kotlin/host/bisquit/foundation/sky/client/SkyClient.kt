package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.shaders.FogShape
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.client.FluidClient
import host.bisquit.foundation.sky.FogDensity
import host.bisquit.foundation.sky.SkyData
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.material.FogType
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent
import net.neoforged.neoforge.client.event.ViewportEvent
import net.neoforged.neoforge.common.NeoForge
import kotlin.math.PI
import kotlin.math.cos

object SkyClient {
    fun register(modBus: IEventBus) {
        modBus.addListener(StarField::onConfigReload)
        modBus.addListener { event: RegisterDimensionSpecialEffectsEvent ->
            SkyData.profiles.forEach { (id, profile) -> event.register(Foundation.id(id), SpaceEffects(profile)) }
        }
        NeoForge.EVENT_BUS.addListener(::fogColor)
        NeoForge.EVENT_BUS.addListener(::fogDistance)
        NeoForge.EVENT_BUS.addListener { _: ClientPlayerNetworkEvent.LoggingOut -> SkyGeometry.release() }
        OverworldSky.register(modBus)
    }

    private fun state(event: ViewportEvent): SkyState? {
        val level = Minecraft.getInstance().level ?: return null
        val effects = level.dimensionType().effectsLocation()
        if (effects.namespace != Foundation.ID) return null
        val profile = SkyData.profiles[effects.path] ?: return null
        return SkyState(level, profile, event.partialTick.toFloat(), event.camera.position)
    }

    /** Mars dust storms and Barnarda C1's frozen storms grey the fog toward 40% of its color as they strengthen. */
    private fun fogColor(event: ViewportEvent.ComputeFogColor) {
        if (event.camera.fluidInCamera != FogType.NONE || FluidClient.submerged(event.camera)) return
        val state = state(event) ?: return
        var color = state.color(state.profile.fog)
        if ((state.profile.density == FogDensity.MARS || state.profile.density == FogDensity.BARNARDA_C1) && state.rain > 0f) {
            val brightness = (1f - state.rain).coerceAtLeast(.4f)
            val base = state.profile.fog.color
            color = Vec3((base.red * brightness).toDouble(), (base.green * brightness).toDouble(), (base.blue * brightness).toDouble())
        }
        if (state.profile.density != FogDensity.NONE) {
            val daylight = (cos(state.angle * PI * 2).toFloat() * 2f + .5f).coerceIn(0f, 1f)
            val thunder = 1f - state.level.getThunderLevel(state.partialTick) * .5f
            color = color.multiply(
                ((daylight * .94f + .06f) * (1f - state.rain * .5f) * thunder).toDouble(),
                ((daylight * .94f + .06f) * (1f - state.rain * .5f) * thunder).toDouble(),
                ((daylight * .91f + .09f) * (1f - state.rain * .4f) * thunder).toDouble())
            val entity = event.camera.entity
            if (entity is LivingEntity) {
                val blindness = entity.getEffect(MobEffects.BLINDNESS)
                if (blindness != null) {
                    val scale = if (blindness.duration < 20) 1f - blindness.duration / 20f else 0f
                    color = color.scale((scale * scale).toDouble())
                }
                if (entity.hasEffect(MobEffects.NIGHT_VISION)) {
                    val brightness = GameRenderer.getNightVisionScale(entity, state.partialTick)
                    val maximum = maxOf(color.x, color.y, color.z)
                    if (maximum > 0.0) color = color.scale(1.0 - brightness + brightness / maximum)
                }
            }
        }
        val altitude = (state.camera.y / 700.0).toFloat() % 255f
        event.red = (color.x.toFloat() - altitude).coerceIn(0f, 1f)
        event.green = (color.y.toFloat() - altitude).coerceIn(0f, 1f)
        event.blue = (color.z.toFloat() - altitude).coerceIn(0f, 1f)
    }

    /**
     * Approximates the old exponential fog with Minecraft's smoothstep fog: running it from half the e-folding
     * distance before the camera to 2.5 times past it keeps the two curves within about 13% of each other. Like the
     * old fog it replaces vanilla's at every density, for sky and terrain alike, even where vanilla's short fade at the
     * render distance would come first.
     */
    private fun fogDistance(event: ViewportEvent.RenderFog) {
        if (event.type != FogType.NONE || FluidClient.submerged(event.camera)) return
        val state = state(event) ?: return
        if (state.profile.density == FogDensity.NONE) return
        var density = 1f - state.density()
        if (density <= 0f) return
        val light = state.level.getBrightness(LightLayer.SKY, event.camera.blockPosition.above())
        if (light < 12) density = if (light == 0) .001f else density / ((12 - light) * 2)
        if (state.camera.y > 0.0) density /= (state.camera.y / 30.0).toFloat()
        event.nearPlaneDistance = -.5f / density
        event.farPlaneDistance = 2.5f / density
        event.fogShape = FogShape.SPHERE
        event.isCanceled = true
    }
}
