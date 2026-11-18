package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.sky.Clouds
import host.bisquit.foundation.sky.SkyProfile
import host.bisquit.foundation.sky.Weather
import net.minecraft.client.Camera
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.DimensionSpecialEffects
import net.minecraft.client.renderer.LightTexture
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.joml.Vector3f

internal class SpaceEffects(val profile: SkyProfile) : DimensionSpecialEffects(profile.cloudHeight, profile.skyColored, SkyType.NORMAL, false, false) {
    private val renderer = SpaceSkyRenderer(profile)
    private val clouds = SpaceCloudRenderer(profile)

    override fun getBrightnessDependentFogColor(color: Vec3, brightness: Float) = color
    override fun isFoggyAt(x: Int, z: Int) = false
    override fun getSunriseColor(time: Float, partialTick: Float): FloatArray? = if (profile.sunrise) super.getSunriseColor(time, partialTick) else null

    override fun renderSky(level: ClientLevel, ticks: Int, partialTick: Float, modelViewMatrix: Matrix4f, camera: Camera,
        projectionMatrix: Matrix4f, isFoggy: Boolean, setupFog: Runnable): Boolean {
        renderer.render(level, partialTick, modelViewMatrix, camera, projectionMatrix, isFoggy, setupFog)
        return true
    }

    override fun renderClouds(level: ClientLevel, ticks: Int, partialTick: Float, poseStack: PoseStack, camX: Double,
        camY: Double, camZ: Double, modelViewMatrix: Matrix4f, projectionMatrix: Matrix4f): Boolean {
        if (profile.clouds == Clouds.VANILLA) return false
        if (profile.clouds != Clouds.NONE) clouds.render(level, ticks, partialTick, camX, camY, camZ, modelViewMatrix)
        return true
    }

    override fun renderSnowAndRain(level: ClientLevel, ticks: Int, partialTick: Float, lightTexture: LightTexture,
        camX: Double, camY: Double, camZ: Double): Boolean {
        if (profile.weather == Weather.VANILLA) return false
        if (profile.weather != Weather.NONE) SpaceWeatherRenderer.render(profile.weather, level, ticks, partialTick, lightTexture, camX, camY, camZ)
        return true
    }

    /** Under a side sun nothing is darker than sunlight; face shading then sets each face's brightness. */
    override fun adjustLightmapColors(level: ClientLevel, partialTicks: Float, skyDarken: Float, blockLightRedFlicker: Float,
        skyLight: Float, pixelX: Int, pixelY: Int, colors: Vector3f) {
        if (profile.sideSun) colors.max(SUNLIGHT)
    }

    override fun tickRain(level: ClientLevel, ticks: Int, camera: Camera) = profile.weather != Weather.VANILLA

    private companion object {
        val SUNLIGHT = Vector3f(.9f, .9f, .9f)
    }
}
