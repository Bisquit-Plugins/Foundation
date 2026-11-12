package host.bisquit.foundation.miner.client

import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.miner.AstroMiner
import host.bisquit.foundation.miner.MinerState
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource

internal class MinerSound(private val miner: AstroMiner) :
    AbstractTickableSoundInstance(ModSounds.ENTITY_ASTROMINER.get(), SoundSource.AMBIENT, RandomSource.create()) {
    init {
        volume = 0.00001f
        pitch = 1f
        looping = true
        delay = 0
        location()
    }

    override fun tick() {
        if (miner.isRemoved || miner.displayState.id < MinerState.ATBASE.id) { stop(); return }
        val docked = miner.displayState == MinerState.ATBASE || miner.displayState == MinerState.DOCKING
        val targetVolume = if (docked) 0.6f else 1f
        val targetPitch = if (docked) 0.1f else 1f
        volume += (targetVolume - volume).coerceIn(-0.1f, 0.1f)
        pitch += (targetPitch - pitch).coerceIn(-0.05f, 0.05f)
        location()
    }

    fun finish() = stop()

    private fun location() {
        x = miner.x
        y = miner.y
        z = miner.z
    }
}
