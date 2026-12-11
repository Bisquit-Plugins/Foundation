package host.bisquit.foundation.mob

import net.minecraft.core.dispenser.DispenseBehaviorIds
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.Item
import net.minecraft.world.item.SpawnEggItem
import java.util.function.Supplier

/**
 * The mod's spawn eggs; [host.bisquit.foundation.mob.client.SpawnEggModels] gives them their 1.12 look. Eggs are
 * registered after entity types, so [item] can resolve its type at construction.
 */
internal object SpawnEggs {
    fun item(type: Supplier<out EntityType<*>>) = SpawnEggItem(Item.Properties().spawns(type.get()).dispensed(DispenseBehaviorIds.SPAWN_EGG))
}
