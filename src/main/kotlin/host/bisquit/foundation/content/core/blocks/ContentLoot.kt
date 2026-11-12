package host.bisquit.foundation.content.core.blocks

import host.bisquit.foundation.core.registry.Drops
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.Registries
import net.minecraft.data.loot.BlockLootSubProvider
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.item.Item
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.predicates.BonusLevelTableCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue
import java.util.function.Supplier

/** Loot rules shared by the ores whose count is independent of vanilla Fortune multipliers. */
class ContentLoot(lookup: HolderLookup.Provider) : BlockLootSubProvider(emptySet<Item>(), FeatureFlags.REGISTRY.allFlags(), lookup) {
    override fun generate() {}

    fun mineral(block: Block, item: ItemLike): LootTable.Builder = createSingleItemTableWithSilkTouch(block, item)

    fun leaves(block: Block, sapling: ItemLike): LootTable.Builder = createSilkTouchOrShearsDispatchTable(block,
        applyExplosionCondition(block, LootItem.lootTableItem(sapling)).`when`(
            BonusLevelTableCondition.bonusLevelFlatChance(
                registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE),
                0.05f, 0.0625f, 0.083333336f, 0.1f,
            ),
        ),
    )

    fun bonusOre(block: Block, item: ItemLike, bonus: Float): LootTable.Builder = createSilkTouchDispatchTable(block,
        LootItem.lootTableItem(item)
            .apply(ApplyBonusCount.addOreBonusCount(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE)))
            .apply(SetItemCountFunction.setCount(ConstantValue.exactly(bonus), true)),
    )

    fun cheese(block: Block, item: ItemLike): LootTable.Builder = createSilkTouchDispatchTable(block,
        LootItem.lootTableItem(item).apply(SetItemCountFunction.setCount(ConstantValue.exactly(1f), true).`when`(
            BonusLevelTableCondition.bonusLevelFlatChance(
                registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE),
                0f, 0.04f, 0.33f, 0.62f, 0.91f, 1f,
            ),
        )),
    )

    fun meteor(block: Block, item: ItemLike): LootTable.Builder = createSilkTouchDispatchTable(block,
        LootItem.lootTableItem(item).apply(SetItemCountFunction.setCount(ConstantValue.exactly(1f), true)
            .`when`(LootItemRandomChanceCondition.randomChance(0.75f))),
    )
}

fun mineralDrop(item: Supplier<out ItemLike>) = Drops.WithLookup { block, lookup -> ContentLoot(lookup).mineral(block, item.get()) }
