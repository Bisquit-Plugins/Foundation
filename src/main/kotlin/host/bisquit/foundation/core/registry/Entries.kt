package host.bisquit.foundation.core.registry

import net.minecraft.core.HolderLookup
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.storage.loot.LootTable
import net.neoforged.neoforge.registries.DeferredBlock
import net.neoforged.neoforge.registries.DeferredItem
import java.util.function.Supplier

/** Creative tabs that content can be listed under. */
enum class Tab { BLOCKS, MACHINES, ITEMS, GEAR, WIP }

/** Minimum tool tier needed for a block to drop anything. */
enum class ToolLevel(val tag: TagKey<Block>?) {
    ANY(null),
    STONE(BlockTags.NEEDS_STONE_TOOL),
    IRON(BlockTags.NEEDS_IRON_TOOL),
    DIAMOND(BlockTags.NEEDS_DIAMOND_TOOL),
}

/** What a block's generated loot table contains. */
sealed interface Drops {
    data object Self : Drops

    /** No loot table at all; use for blocks that never drop (air-like, fluids, fake multiblock parts). */
    data object Nothing : Drops

    /** Drops [item] with fortune applied, or the block itself under silk touch. */
    class Ore(val item: Supplier<out ItemLike>, val min: Float = 1f, val max: Float = 1f) : Drops

    /** Drops another item or block instead of itself. */
    class Other(val item: Supplier<out ItemLike>) : Drops

    /** Drops nothing unless mined with silk touch, like glass. */
    data object SilkTouchOnly : Drops

    class Custom(val table: (Block) -> LootTable.Builder) : Drops

    /** Like [Custom], with registry access for enchantment and other holder lookups. */
    class WithLookup(val table: (Block, HolderLookup.Provider) -> LootTable.Builder) : Drops
}

/**
 * A registered block plus the metadata data generation needs (loot and tags).
 * Configure it fluently where it is declared: `block("tin_ore", props).pickaxe(ToolLevel.STONE)`.
 */
class BlockEntry<T : Block>(val holder: DeferredBlock<T>, val item: DeferredItem<out BlockItem>?) : Supplier<T>, ItemLike {
    var drops: Drops = Drops.Self
        private set
    val tags = mutableListOf<TagKey<Block>>()
    val itemTags = mutableListOf<TagKey<Item>>()

    val id: ResourceLocation get() = holder.id

    override fun get(): T = holder.get()
    override fun asItem(): Item = holder.asItem()

    fun drops(drops: Drops) = apply { this.drops = drops }
    fun dropsNothing() = drops(Drops.Nothing)
    fun dropsOre(item: Supplier<out ItemLike>, min: Float = 1f, max: Float = 1f) = drops(Drops.Ore(item, min, max))
    fun dropsOther(item: Supplier<out ItemLike>) = drops(Drops.Other(item))
    fun dropsWithSilkTouch() = drops(Drops.SilkTouchOnly)

    fun tag(vararg tags: TagKey<Block>) = apply { this.tags += tags }
    fun itemTag(vararg tags: TagKey<Item>) = apply { itemTags += tags }

    fun pickaxe(level: ToolLevel = ToolLevel.ANY) = mineable(BlockTags.MINEABLE_WITH_PICKAXE, level)
    fun shovel(level: ToolLevel = ToolLevel.ANY) = mineable(BlockTags.MINEABLE_WITH_SHOVEL, level)
    fun axe(level: ToolLevel = ToolLevel.ANY) = mineable(BlockTags.MINEABLE_WITH_AXE, level)
    fun hoe(level: ToolLevel = ToolLevel.ANY) = mineable(BlockTags.MINEABLE_WITH_HOE, level)

    private fun mineable(tool: TagKey<Block>, level: ToolLevel) = apply {
        tags += tool
        level.tag?.let { tags += it }
    }
}

/** A registered item plus its tags. */
class ItemEntry<T : Item>(val holder: DeferredItem<T>) : Supplier<T>, ItemLike {
    val tags = mutableListOf<TagKey<Item>>()

    val id: ResourceLocation get() = holder.id

    override fun get(): T = holder.get()
    override fun asItem(): Item = holder.get()

    fun tag(vararg tags: TagKey<Item>) = apply { this.tags += tags }
}
