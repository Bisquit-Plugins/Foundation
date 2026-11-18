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
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.CactusBlock
import net.minecraft.world.level.block.DeadBushBlock
import net.minecraft.world.level.block.DoublePlantBlock
import net.minecraft.world.level.block.FlowerBlock
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.TallGrassBlock
import net.minecraft.world.level.block.WaterlilyBlock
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
        val protectedPlant = block is CactusBlock || block is BushBlock && block !is TallGrassBlock && block !is DeadBushBlock &&
            block !is DoublePlantBlock && block !is WaterlilyBlock && block !is FlowerBlock
        return protectedPlant || state.getDestroySpeed(miner.level(), pos) < 0 || state.hasBlockEntity()
    }

    fun drops(miner: AstroMiner, pos: BlockPos, state: BlockState): List<ItemStack> {
        val id = BuiltInRegistries.BLOCK.getKey(state.block)
        if (id == Foundation.id("fallen_meteor")) return listOf(ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("raw_meteoric_iron"))))
        if (state.`is`(BlockTags.LEAVES) || state.block is BushBlock) return emptyList()
        if (state.block is SpaceGlassBlock) return Block.getDrops(state, miner.serverLevel(), pos, null)
        val item = state.block.asItem()
        return if (item === Blocks.AIR.asItem()) emptyList() else listOf(ItemStack(item))
    }
}
