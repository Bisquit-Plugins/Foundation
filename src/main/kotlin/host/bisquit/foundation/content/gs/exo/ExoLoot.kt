package host.bisquit.foundation.content.gs.exo

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.ContentLoot
import host.bisquit.foundation.core.registry.Drops
import net.minecraft.advancements.predicates.StatePropertiesPredicate
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition
import net.minecraft.world.level.storage.loot.predicates.MatchBlock
import java.util.function.Supplier

val RAW_SILICON = Supplier { BuiltInRegistries.ITEM.getValue(Foundation.id("raw_silicon")) }

private fun table(condition: LootItemCondition.Builder, item: ItemLike) =
    LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(item).`when`(condition)).`when`(ExplosionCondition.survivesExplosion()))

/** Drops [item] with the given [chance], otherwise nothing. */
fun chanceDrop(item: ItemLike, chance: Float) = Drops.Custom { table(LootItemRandomChanceCondition.randomChance(chance), item) }

/** Leaves preserve shears, silk touch and the sapling Fortune chances. */
fun leafDrops(sapling: ItemLike) = Drops.WithLookup { leaves, context -> ContentLoot(context).leaves(leaves, sapling) }

/** A door drops itself from its lower half only. */
val doorDrops = Drops.WithLookup { door, context ->
    table(
        MatchBlock.blockMatches(context.lookup(Registries.BLOCK), door,
            StatePropertiesPredicate.Builder.properties().hasProperty(DoorBlock.HALF, DoubleBlockHalf.LOWER)),
        door,
    )
}
