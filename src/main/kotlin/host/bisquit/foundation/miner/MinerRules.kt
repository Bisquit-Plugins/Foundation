package host.bisquit.foundation.miner

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.SpaceGlassBlock
import host.bisquit.foundation.core.datagen.ExtraTags
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.tags.BlockTags
import net.minecraft.tags.FluidTags
import net.minecraft.tags.TagKey
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.CactusBlock
import net.minecraft.world.level.block.DoublePlantBlock
import net.minecraft.world.level.block.DryVegetationBlock
import net.minecraft.world.level.block.FlowerBlock
import net.minecraft.world.level.block.LilyPadBlock
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.TallGrassBlock
import net.minecraft.world.level.block.VegetationBlock
import net.minecraft.world.level.block.state.BlockState

object MinerRules {
    val IMMUNE: TagKey<Block> = TagKey.create(Registries.BLOCK, Foundation.id("astro_miner_immune"))

    fun registerTags() = ExtraTags.block(IMMUNE,
        "minecraft:bedrock", "minecraft:mossy_cobblestone", "minecraft:end_portal", "minecraft:end_portal_frame",
        "minecraft:nether_portal", "minecraft:stone_bricks", "minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks",
        "minecraft:chiseled_stone_bricks", "minecraft:farmland", "minecraft:rail", "minecraft:lever", "minecraft:redstone_wire",
        "walkway", "heavy_aluminum_wire_walkway", "fluid_pipe_walkway",
    )

    fun obstruction(miner: AstroMiner, pos: BlockPos, state: BlockState): Boolean {
        if (state.isAir) return false
        if (state.`is`(IMMUNE)) return true
        if (state.block is LiquidBlock)
            return state.fluidState.`is`(FluidTags.LAVA) && state.fluidState.isSource && miner.aiState != MinerState.RETURNING
        if (!state.fluidState.isEmpty && !state.isSolid) return false
        if (BuiltInRegistries.BLOCK.getKey(state.block) == Foundation.id("fallen_meteor")) return false
        val block = state.block
        val protectedPlant = block is CactusBlock || block is VegetationBlock && block !is TallGrassBlock && block !is DryVegetationBlock &&
            block !is DoublePlantBlock && block !is LilyPadBlock && block !is FlowerBlock
        return protectedPlant || state.getDestroySpeed(miner.level(), pos) < 0 || state.hasBlockEntity()
    }

    fun drops(miner: AstroMiner, pos: BlockPos, state: BlockState): List<ItemStack> {
        val id = BuiltInRegistries.BLOCK.getKey(state.block)
        if (id == Foundation.id("fallen_meteor")) return listOf(ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("raw_meteoric_iron"))))
        if (state.`is`(BlockTags.LEAVES) || state.block is VegetationBlock) return emptyList()
        if (state.block is SpaceGlassBlock) return Block.getDrops(state, miner.serverLevel(), pos, null, null, ItemStack.EMPTY)
        return Block.getDrops(state, miner.serverLevel(), pos, null, miner, tool(miner))
    }

    /** The miner collects blocks as a silk touch diamond pickaxe would, which keeps ores whole without turning loot-less blocks into items. */
    private fun tool(miner: AstroMiner) = ItemStack(Items.DIAMOND_PICKAXE).apply {
        enchant(miner.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1)
    }
}
