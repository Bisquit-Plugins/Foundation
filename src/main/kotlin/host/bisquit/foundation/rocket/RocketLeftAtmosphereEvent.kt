package host.bisquit.foundation.rocket

import net.minecraft.world.entity.Entity
import net.minecraft.world.item.ItemStack
import net.neoforged.bus.api.Event

/**
 * Posted on the NeoForge event bus, server side, once a launched [rocket] passes its body's exit height. The rocket
 * then hangs still with its [passengers], immune to damage, until a handler takes over (open the celestial map,
 * change dimension) and removes it, typically after keeping [RocketEntity.toItemStack] to recreate it with
 * [RocketItem.create] on arrival. If the world reloads while it waits, the event is posted again.
 */
class RocketLeftAtmosphereEvent(val rocket: RocketEntity) : Event() {
    internal var waitingForChunk = false
    val tier: Int get() = rocket.tier.tier
    val passengers: List<Entity> get() = rocket.passengers

    /** The pads the rocket took off from, to give back on landing; empty if it launched without one. */
    val launchPad: ItemStack get() = rocket.launchPad
}
