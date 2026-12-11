package host.bisquit.foundation.sky.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.client.FluidClient
import host.bisquit.foundation.sky.Clouds
import host.bisquit.foundation.sky.FogDensity
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.SkyProfile
import host.bisquit.foundation.sky.Weather
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.util.context.ContextKey
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.Level
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.material.FogType
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.CustomSkyboxRenderer
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent
import net.neoforged.neoforge.client.event.ViewportEvent
import net.neoforged.neoforge.client.registries.NeoForgeClientRegistries
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.RegisterEvent
import kotlin.math.PI
import kotlin.math.cos

/**
 * A skybox drawn from a [SkyState] of its [profile]; [SkyClient] extracts a [SkyFrame] for it every frame and hands it
 * to [prepare] before any render pass opens.
 */
interface ProfileSkybox : CustomSkyboxRenderer {
    val profile: SkyProfile

    fun prepare(frame: SkyFrame)
}

/** A sky's state for this frame; [skyVisible] is false where fog, fluid or blindness hides the sky. */
class SkyFrame(val state: SkyState, val skyVisible: Boolean) {
    companion object {
        val KEY = ContextKey<SkyFrame>(Foundation.id("sky"))
    }
}

/**
 * The skies, clouds and weather of the bodies, each registered under the body's id for its dimension type's
 * `neoforge:custom_skybox`, `custom_clouds` and `custom_weather_effects` attributes, and the Overworld's sky.
 */
object SkyClient {
    /**
     * The Overworld sky of the old combined game: AsmodeusCore replaced it at every height with its SkyProviderOverworld,
     * which also took the place of Galacticraft's sky for a rocket climb. Clouds, weather and fog stay vanilla.
     */
    private val overworld = SpaceSkyRenderer(SkyData.overworld)

    fun register(modBus: IEventBus) {
        modBus.addListener(StarField::onConfigReload)
        modBus.addListener(SkyPipelines::register)
        modBus.addListener(::registerRenderers)
        NeoForge.EVENT_BUS.addListener(::extract)
        NeoForge.EVENT_BUS.addListener(::fogColor)
        NeoForge.EVENT_BUS.addListener(::fogDistance)
    }

    private fun registerRenderers(event: RegisterEvent) {
        for ((name, profile) in SkyData.profiles) {
            val id = Foundation.id(name)
            event.register(NeoForgeClientRegistries.Keys.CUSTOM_SKYBOX_RENDERER, id) { SpaceSkyRenderer(profile) }
            if (profile.clouds == Clouds.BASE || profile.clouds == Clouds.LAYERED) {
                event.register(NeoForgeClientRegistries.Keys.CUSTOM_CLOUDS_RENDERER, id) { SpaceCloudRenderer(profile) }
            }
            if (profile.weather != Weather.VANILLA) {
                event.register(NeoForgeClientRegistries.Keys.CUSTOM_WEATHER_EFFECT_RENDERER, id) { SpaceWeatherRenderer(profile.weather) }
            }
        }
    }

    /** Reads this frame's sky from the level for whichever of our skies is drawn here. */
    private fun extract(event: ExtractLevelRenderStateEvent) {
        val renderState = event.renderState
        val level = event.level
        if (renderState.customSkyboxRenderer == null && level.dimension() == Level.OVERWORLD) renderState.customSkyboxRenderer = overworld
        val sky = renderState.customSkyboxRenderer as? ProfileSkybox ?: return
        val camera = event.camera
        val state = SkyState(level, sky.profile, renderState.worldPartialTicks, camera.position())
        val frame = SkyFrame(state, skyVisible(camera))
        renderState.setRenderData(SkyFrame.KEY, frame)
        sky.prepare(frame)
        (renderState.customWeatherEffectRenderer as? SpaceWeatherRenderer)?.extract(level, state, renderState)
    }

    private fun skyVisible(camera: Camera): Boolean {
        val entity = camera.entity()
        return !Minecraft.getInstance().gui.hud.bossOverlay.shouldCreateWorldFog() && camera.fogType == FogType.NONE &&
            !FluidClient.submerged(camera) && !(entity is LivingEntity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS)))
    }

    private fun state(event: ViewportEvent): SkyState? {
        val level = Minecraft.getInstance().level ?: return null
        val profile = SkyData.profile(level) ?: return null
        return SkyState(level, profile, event.partialTick, event.camera.position())
    }

    /** Mars dust storms and Barnarda C1's frozen storms grey the fog toward 40% of its color as they strengthen. */
    private fun fogColor(event: ViewportEvent.ComputeFogColor) {
        if (event.camera.fogType != FogType.NONE || FluidClient.submerged(event.camera)) return
        val state = state(event) ?: return
        var color = state.color(state.profile.fog)
        if ((state.profile.density == FogDensity.MARS || state.profile.density == FogDensity.BARNARDA_C1) && state.rain > 0f) {
            val brightness = (1f - state.rain).coerceAtLeast(.4f)
            val base = state.profile.fog.color
            color = Vec3((base.red * brightness).toDouble(), (base.green * brightness).toDouble(), (base.blue * brightness).toDouble())
        }
        if (state.profile.density != FogDensity.NONE) {
            val daylight = (cos(state.angle * PI * 2).toFloat() * 2f + .5f).coerceIn(0f, 1f)
            val thunder = 1f - state.thunder * .5f
            color = color.multiply(
                ((daylight * .94f + .06f) * (1f - state.rain * .5f) * thunder).toDouble(),
                ((daylight * .94f + .06f) * (1f - state.rain * .5f) * thunder).toDouble(),
                ((daylight * .91f + .09f) * (1f - state.rain * .4f) * thunder).toDouble())
            val entity = event.camera.entity()
            if (entity is LivingEntity) {
                val blindness = entity.getEffect(MobEffects.BLINDNESS)
                if (blindness != null) {
                    val scale = if (blindness.duration < 20) 1f - blindness.duration / 20f else 0f
                    color = color.scale((scale * scale).toDouble())
                }
                if (entity.hasEffect(MobEffects.NIGHT_VISION)) {
                    val brightness = GameRenderer.nightVisionScale(entity, state.partialTick)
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
     * Approximates the old exponential fog with Minecraft's linear fog: running it from half the e-folding distance
     * before the camera to 2.5 times past it keeps the two curves within about 13% of each other. Like the old fog it
     * replaces vanilla's at every density, for sky, clouds and terrain alike, even where vanilla's short fade at the
     * render distance would come first.
     */
    private fun fogDistance(event: ViewportEvent.RenderFog) {
        if (event.type != FogType.ATMOSPHERIC || FluidClient.submerged(event.camera)) return
        val state = state(event) ?: return
        if (state.profile.density == FogDensity.NONE) return
        var density = 1f - state.density()
        if (density <= 0f) return
        val level = Minecraft.getInstance().level ?: return
        val light = level.getBrightness(LightLayer.SKY, event.camera.blockPosition().above())
        if (light < 12) density = if (light == 0) .001f else density / ((12 - light) * 2)
        if (state.camera.y > 0.0) density /= (state.camera.y / 30.0).toFloat()
        val near = -.5f / density
        val far = 2.5f / density
        event.nearPlaneDistance = near
        event.farPlaneDistance = far
        with(event.fogData) {
            renderDistanceStart = near
            renderDistanceEnd = far
            skyEnd = far
            cloudEnd = far
        }
    }
}
