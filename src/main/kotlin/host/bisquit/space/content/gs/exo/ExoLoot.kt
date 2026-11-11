package host.bisquit.space.content.gs.exo

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.registry.Drops
import net.minecraft.advancements.critereon.StatePropertiesPredicate
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition
import java.util.function.Supplier

/** Galacticraft's raw silicon, owned by the core group. */
val RAW_SILICON = Supplier { BuiltInRegistries.ITEM.get(BisquitSpace.id("raw_silicon")) }

private fun table(condition: LootItemCondition.Builder, item: ItemLike) =
    LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(item).`when`(condition)).`when`(ExplosionCondition.survivesExplosion()))

/** Drops [item] with the given [chance], otherwise nothing. */
fun chanceDrop(item: ItemLike, chance: Float) = Drops.Custom { table(LootItemRandomChanceCondition.randomChance(chance), item) }

/** Leaves preserve shears, silk touch and the sapling Fortune chances. */
fun leafDrops(sapling: ItemLike) = Drops.WithLookup { leaves, lookup ->
    host.bisquit.space.content.core.blocks.ContentLoot(lookup).leaves(leaves, sapling)
}

/** A door drops itself from its lower half only. */
val doorDrops = Drops.Custom { door ->
    table(
        LootItemBlockStatePropertyCondition.hasBlockStateProperties(door)
            .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(DoorBlock.HALF, DoubleBlockHalf.LOWER)),
        door,
    )
}
