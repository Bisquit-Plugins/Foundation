package host.bisquit.foundation.core.registry

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.sounds.SoundEvent
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister

/** Sound events, one per entry of assets/foundation/sounds.json. */
object ModSounds {
    private val register = DeferredRegister.create(Registries.SOUND_EVENT, Foundation.ID)

    val MUSIC_SPACE: DeferredHolder<SoundEvent, SoundEvent> = sound("music.space")
    val MUSIC_MOON: DeferredHolder<SoundEvent, SoundEvent> = sound("music.moon")
    val MUSIC_MARS: DeferredHolder<SoundEvent, SoundEvent> = sound("music.mars")
    val MUSIC_ORBIT: DeferredHolder<SoundEvent, SoundEvent> = sound("music.orbit")
    val MUSIC_HOT: DeferredHolder<SoundEvent, SoundEvent> = sound("music.hot")
    val MUSIC_ICE: DeferredHolder<SoundEvent, SoundEvent> = sound("music.ice")
    val MUSIC_BELT: DeferredHolder<SoundEvent, SoundEvent> = sound("music.belt")
    val MUSIC_DEEP: DeferredHolder<SoundEvent, SoundEvent> = sound("music.deep")
    val PLAYER_UNLOCKCHEST: DeferredHolder<SoundEvent, SoundEvent> = sound("player.unlockchest")
    val PLAYER_PARACHUTE: DeferredHolder<SoundEvent, SoundEvent> = sound("player.parachute")
    val PLAYER_OPENAIRLOCK: DeferredHolder<SoundEvent, SoundEvent> = sound("player.openairlock")
    val PLAYER_CLOSEAIRLOCK: DeferredHolder<SoundEvent, SoundEvent> = sound("player.closeairlock")
    val ENTITY_OOH: DeferredHolder<SoundEvent, SoundEvent> = sound("entity.ooh")
    val ENTITY_OUCH: DeferredHolder<SoundEvent, SoundEvent> = sound("entity.ouch")
    val ENTITY_BOSSLAUGH: DeferredHolder<SoundEvent, SoundEvent> = sound("entity.bosslaugh")
    val ENTITY_BOSSDEATH: DeferredHolder<SoundEvent, SoundEvent> = sound("entity.bossdeath")
    val ENTITY_ASTROMINER: DeferredHolder<SoundEvent, SoundEvent> = sound("entity.astrominer")
    val AMBIENCE_SINGLEDRIP: DeferredHolder<SoundEvent, SoundEvent> = sound("ambience.singledrip")
    val AMBIENCE_SCARYSCAPE: DeferredHolder<SoundEvent, SoundEvent> = sound("ambience.scaryscape")
    val SHUTTLE_SHUTTLE: DeferredHolder<SoundEvent, SoundEvent> = sound("shuttle.shuttle")
    val BLOCK_DECONSTRUCTOR: DeferredHolder<SoundEvent, SoundEvent> = sound("block.deconstructor")
    val LASER_CHARGE: DeferredHolder<SoundEvent, SoundEvent> = sound("laser.charge")
    val LASER_SHOOT: DeferredHolder<SoundEvent, SoundEvent> = sound("laser.shoot")
    val SCANNER_FOUND: DeferredHolder<SoundEvent, SoundEvent> = sound("item.geological_scanner.found")
    val SCANNER_NOTHING: DeferredHolder<SoundEvent, SoundEvent> = sound("item.geological_scanner.nothing")
    val SCANNER_EMPTY: DeferredHolder<SoundEvent, SoundEvent> = sound("item.geological_scanner.empty")

    private fun sound(name: String) = register.register(name) { -> SoundEvent.createVariableRangeEvent(Foundation.id(name)) }

    fun register(bus: IEventBus) = register.register(bus)
}
