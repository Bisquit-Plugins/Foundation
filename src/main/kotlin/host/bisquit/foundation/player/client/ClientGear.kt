package host.bisquit.foundation.player.client

import host.bisquit.foundation.player.GearPayload
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.client.render.GearLook
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.util.UUID

/** An equipment snapshot for renderers. Returned stacks can be changed without modifying the cache. */
class EquippedGear internal constructor(private val stacks: List<ItemStack>) {
    internal val look = GearLook(stacks)
    operator fun get(slot: GearSlot): ItemStack = stacks[slot.ordinal].copy()

    /** The cached stack itself, for callers that only read it. */
    internal fun peek(slot: GearSlot): ItemStack = stacks[slot.ordinal]
}

fun gearOf(player: Player): EquippedGear = ClientGear.of(player.uuid)

internal object ClientGear {
    private val players = mutableMapOf<UUID, EquippedGear>()
    private val empty = EquippedGear(GearSlot.entries.map { ItemStack.EMPTY })

    fun of(player: UUID) = players[player] ?: empty

    fun update(payload: GearPayload) {
        players[payload.player] = EquippedGear(payload.stacks.map { it.copy() })
    }

    fun remove(player: UUID) { players.remove(player) }

    fun clear() = players.clear()
}
