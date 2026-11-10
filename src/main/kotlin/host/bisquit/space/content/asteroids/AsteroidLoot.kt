package host.bisquit.space.content.asteroids

import net.minecraft.core.registries.Registries
import net.minecraft.core.HolderLookup
import net.minecraft.data.loot.BlockLootSubProvider
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount
import net.minecraft.world.level.storage.loot.predicates.BonusLevelTableCondition
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
import net.minecraft.advancements.critereon.StatePropertiesPredicate
import net.minecraft.world.level.block.NetherWartBlock

/** Loot builders for blocks whose legacy drops differ from normal ores. Only used during data generation. */
internal class AsteroidLoot private constructor(lookup: HolderLookup.Provider) : BlockLootSubProvider(emptySet<Item>(), FeatureFlags.REGISTRY.allFlags(), lookup) {
    override fun generate() {}

    fun ilmenite(block: Block): LootTable.Builder {
        val table = LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
            .`when`(hasSilkTouch()).add(LootItem.lootTableItem(block)))
        val fortune = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE)
        listOf(AsteroidContent.IRON_SHARD, AsteroidContent.TITANIUM_SHARD).forEach { shard ->
            table.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).`when`(hasSilkTouch().invert())
                .add(LootItem.lootTableItem(shard).apply(SetItemCountFunction.setCount(ConstantValue.exactly(1f), true)
                    .`when`(BonusLevelTableCondition.bonusLevelFlatChance(fortune, 0f, 0.04f, 0.33f, 0.62f, 0.91f, 1f)))))
        }
        return table
    }

    fun ice(block: Block): LootTable.Builder = createSilkTouchOnlyTable(block)
    fun wart(block: Block): LootTable.Builder = LootTable.lootTable().withPool(
        LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).add(LootItem.lootTableItem(Items.NETHER_WART)
            .apply(SetItemCountFunction.setCount(UniformGenerator.between(2f, 4f)).`when`(
                LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(
                    StatePropertiesPredicate.Builder.properties().hasProperty(NetherWartBlock.AGE, 3))))
            .apply(ApplyBonusCount.addUniformBonusCount(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE)).`when`(
                LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(
                    StatePropertiesPredicate.Builder.properties().hasProperty(NetherWartBlock.AGE, 3))))))
    fun counted(item: ItemLike, count: Float): LootTable.Builder = LootTable.lootTable().withPool(
        LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).add(LootItem.lootTableItem(item)
            .apply(SetItemCountFunction.setCount(ConstantValue.exactly(count)))))

    companion object {
        lateinit var instance: AsteroidLoot
            private set
        fun prepare(lookup: HolderLookup.Provider) { instance = AsteroidLoot(lookup) }
    }
}
