package host.bisquit.foundation.rocket.client

import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.rocket.RocketEntity
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundSource

/**
 * The engine roar of an ignited rocket, heard everywhere as in 1.12. Its pitch winds up through the countdown;
 * it fades out between heights 200 and 1000 and stops when the tank runs dry.
 */
internal class RocketSound(private val rocket: RocketEntity) :
    AbstractTickableSoundInstance(ModSounds.SHUTTLE_SHUTTLE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom()) {
    init {
        attenuation = SoundInstance.Attenuation.NONE
        volume = 0.00001f
        pitch = 0f
        looping = true
        delay = 0
        follow()
    }

    override fun tick() {
        if (rocket.isRemoved || rocket.fuel <= 0 || rocket.y > 1000 && rocket.phase != RocketEntity.Phase.LANDING) return stop()
        pitch = if (rocket.phase == RocketEntity.Phase.IGNITED) {
            if (rocket.countdown < rocket.tier.preLaunchTicks) (pitch + 0.0025f).coerceAtMost(1f) else pitch
        } else 1f
        volume = if (rocket.y > 200) (1f - ((rocket.y - 200) / 800).toFloat()).coerceAtLeast(0f) else 1f
        follow()
    }

    private fun follow() {
        x = rocket.x
        y = rocket.y
        z = rocket.z
    }
}
