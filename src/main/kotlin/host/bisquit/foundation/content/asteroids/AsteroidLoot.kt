package host.bisquit.foundation.content.asteroids

import net.minecraft.advancements.predicates.StatePropertiesPredicate
import net.minecraft.data.loot.BlockLootSubProvider
import net.minecraft.data.loot.LootTableSubProvider
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.NetherWartBlock
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.predicates.BonusLevelTableCondition
import net.minecraft.world.level.storage.loot.predicates.MatchBlock
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders

/** Loot builders for blocks with custom ore drops. Only used during data generation. */
internal class AsteroidLoot(context: LootTableSubProvider.Context) :
    BlockLootSubProvider(emptySet<Item>(), FeatureFlags.REGISTRY.allFlags(), context) {
    override fun generate() {}

    fun ilmenite(block: Block): LootTable.Builder {
        val table = LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
            .`when`(hasSilkTouch()).add(LootItem.lootTableItem(block)))
        val fortune = enchantments.getOrThrow(Enchantments.FORTUNE)
        listOf(AsteroidContent.IRON_SHARD, AsteroidContent.TITANIUM_SHARD).forEach { shard ->
            table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).`when`(doesNotHaveSilkTouch())
                .add(LootItem.lootTableItem(shard).apply(SetItemCountFunction.setCount(ContextIntProviders.exactly(1), true)
                    .`when`(BonusLevelTableCondition.bonusLevelFlatChance(fortune, 0f, 0.04f, 0.33f, 0.62f, 0.91f, 1f)))))
        }
        return table
    }

    fun wart(block: Block): LootTable.Builder {
        val ripe = MatchBlock.blockMatches(blocks, block, StatePropertiesPredicate.Builder.properties().hasProperty(NetherWartBlock.AGE, 3))
        return LootTable.lootTable().withPool(
            LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(Items.NETHER_WART)
                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4)).`when`(ripe))
                .apply(ApplyBonusCount.addUniformBonusCount(enchantments.getOrThrow(Enchantments.FORTUNE)).`when`(ripe))),
        )
    }

    companion object {
        fun counted(item: ItemLike, count: Int): LootTable.Builder = LootTable.lootTable().withPool(
            LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(item)
                .apply(SetItemCountFunction.setCount(ContextIntProviders.exactly(count)))))
    }
}
