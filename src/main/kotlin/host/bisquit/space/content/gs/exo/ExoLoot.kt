package host.bisquit.space.content.gs.exo

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.registry.Drops
import net.minecraft.advancements.critereon.EnchantmentPredicate
import net.minecraft.advancements.critereon.ItemEnchantmentsPredicate
import net.minecraft.advancements.critereon.ItemPredicate
import net.minecraft.advancements.critereon.ItemSubPredicates
import net.minecraft.advancements.critereon.MinMaxBounds
import net.minecraft.advancements.critereon.StatePropertiesPredicate
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.Holder
import net.minecraft.core.HolderOwner
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.AlternativesEntry
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition
import net.minecraft.world.level.storage.loot.predicates.MatchTool
import java.util.function.Supplier

/** Galacticraft's raw silicon, owned by the core group. */
val RAW_SILICON = Supplier { BuiltInRegistries.ITEM.get(BisquitSpace.id("raw_silicon")) }

private fun table(condition: LootItemCondition.Builder, item: ItemLike) =
    LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(item).`when`(condition)).`when`(ExplosionCondition.survivesExplosion()))

/** Drops [item] with the given [chance], otherwise nothing. */
fun chanceDrop(item: ItemLike, chance: Float) = Drops.Custom { table(LootItemRandomChanceCondition.randomChance(chance), item) }

/**
 * Drops the block only when mined with silk touch. [Drops.Custom] gets no registry lookup, so silk touch is referenced
 * by key through a holder that serializes into any registry set.
 */
val silkTouchOnly = Drops.Custom { block ->
    val anyRegistry = object : HolderOwner<Enchantment> {
        override fun canSerializeIn(owner: HolderOwner<Enchantment>) = true
    }
    val silkTouch = EnchantmentPredicate(Holder.Reference.createStandAlone(anyRegistry, Enchantments.SILK_TOUCH), MinMaxBounds.Ints.atLeast(1))
    table(
        MatchTool.toolMatches(ItemPredicate.Builder.item().withSubPredicate(ItemSubPredicates.ENCHANTMENTS, ItemEnchantmentsPredicate.enchantments(listOf(silkTouch)))),
        block,
    )
}

/** Leaves: themselves under shears, otherwise a one in twenty chance of [sapling]. */
fun leafDrops(sapling: ItemLike) = Drops.Custom { leaves ->
    LootTable.lootTable().withPool(
        LootPool.lootPool().add(
            AlternativesEntry.alternatives(
                LootItem.lootTableItem(leaves).`when`(MatchTool.toolMatches(ItemPredicate.Builder.item().of(Items.SHEARS))),
                LootItem.lootTableItem(sapling).`when`(LootItemRandomChanceCondition.randomChance(0.05f)).`when`(ExplosionCondition.survivesExplosion()),
            ),
        ),
    )
}

/** A door drops itself from its lower half only. */
val doorDrops = Drops.Custom { door ->
    table(
        LootItemBlockStatePropertyCondition.hasBlockStateProperties(door)
            .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(DoorBlock.HALF, DoubleBlockHalf.LOWER)),
        door,
    )
}
