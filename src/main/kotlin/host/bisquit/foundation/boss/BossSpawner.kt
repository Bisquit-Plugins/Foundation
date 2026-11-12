package host.bisquit.foundation.boss

import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.AABB

/** Implement on the dungeon's block entity. Defeat is reported after the 200-tick death sequence.
 * Store the treasure in the tier's locked chest and start its 15-minute respawn cooldown there.
 * Removal means an abandoned fight, with no cooldown or treasure. Chunk unload is neither event.
 */
interface BossSpawner {
    val roomBounds: AABB
    fun bossDefeated(boss: Boss, treasure: ItemStack)
    fun bossRemoved(boss: Boss)
}

/** A hanging minion can opt into the queen's ceiling spawn pose. */
interface QueenMinion {
    var hanging: Boolean
}
