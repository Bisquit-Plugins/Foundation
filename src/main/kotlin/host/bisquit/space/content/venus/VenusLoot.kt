package host.bisquit.space.content.venus

import net.minecraft.data.loot.BlockLootSubProvider
import net.minecraft.core.HolderLookup
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.item.Item
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.storage.loot.LootTable

/** Keeps quartz and solar dust at one drop regardless of Fortune, as in the source blocks. */
internal class VenusLoot(lookup: HolderLookup.Provider) : BlockLootSubProvider(emptySet<Item>(), FeatureFlags.REGISTRY.allFlags(), lookup) {
    override fun generate() {}
    fun mineral(block: Block, item: ItemLike): LootTable.Builder = createSingleItemTableWithSilkTouch(block, item)
    fun web(block: Block): LootTable.Builder = createShearsOnlyDrop(block)
}
