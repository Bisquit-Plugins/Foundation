package host.bisquit.foundation.oxygen

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.MultiblockPartBlock
import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.core.datagen.ExtraTags
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.EnchantingTableBlock
import net.minecraft.world.level.block.FarmlandBlock
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.piston.PistonBaseBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.SlabType

/** A block can seal individual outward faces even when its collision shape does not fill a cube. */
fun interface PartialSealableBlock {
    fun isSealed(level: BlockGetter, pos: BlockPos, state: BlockState, face: Direction): Boolean
}

object SealableBlocks {
    val TAG: TagKey<Block> = TagKey.create(Registries.BLOCK, Foundation.id("sealable"))
    private val complete = setOf(
        "sealable_aluminum_wire", "sealable_heavy_aluminum_wire", "sealable_fluid_pipe", "basic_solar_panel", "advanced_solar_panel",
        "compact_rocket_assembler", "communications_dish", "display_screen", "rocket_assembler", "air_lock_seal", "terraformer",
        "launch_controller", "geothermal_generator", "solar_array_controller", "laser_turret",
    )
    private val horizontalFaces = setOf("vacuum_glass", "clear_vacuum_glass", "strong_vacuum_glass", "tin_vacuum_glass", "tin_clear_vacuum_glass",
        "tin_strong_vacuum_glass")
    private val undersides = setOf("landing_pad", "buggy_fueling_pad", "landing_pad_full", "buggy_fueling_pad_full", "hydraulic_platform",
        "advanced_landing_pad", "advanced_landing_pad_full")
    private val verticalFaces = setOf("emergency_post", "solar_array_module")
    private val porous = setOf("grating", "multiblock_part", "cryogenic_chamber", "advanced_landing_pad_part")

    fun registerTags() {
        ExtraTags.block(TAG, "minecraft:glass_pane", *(complete + horizontalFaces + undersides + verticalFaces + porous).toTypedArray())
    }

    fun seals(level: BlockGetter, pos: BlockPos, face: Direction): Boolean {
        val state = level.getBlockState(pos)
        val block = state.block
        if (block is PartialSealableBlock) return block.isSealed(level, pos, state, face)
        val id = BuiltInRegistries.BLOCK.getKey(block)
        if (id.namespace == Foundation.ID) when (id.path) {
            "multiblock_part" -> return when (state.getValue(MultiblockPartBlock.TYPE)) {
                MultiblockType.ROCKET_PAD, MultiblockType.BUGGY_PAD -> face == Direction.UP
                MultiblockType.SOLAR_PANEL -> face == Direction.DOWN
                else -> false
            }
            in horizontalFaces -> return face.axis != Direction.Axis.Y
            in undersides -> return face == Direction.DOWN
            in verticalFaces -> return face.axis == Direction.Axis.Y
            in porous -> return false
        }
        if (state.isAir || state.`is`(BlockTags.LEAVES) || state.`is`(BlockTags.WOOL) || state.`is`(Blocks.GRAVEL) || state.`is`(Blocks.SPONGE) ||
            state.`is`(Blocks.WET_SPONGE)) return false
        if (state.`is`(TAG) || state.isCollisionShapeFullBlock(level, pos)) return true
        if (block is SlabBlock) return when (state.getValue(SlabBlock.TYPE)) {
            SlabType.DOUBLE -> true
            SlabType.TOP -> face == Direction.UP
            SlabType.BOTTOM -> face == Direction.DOWN
        }
        if (block is FarmlandBlock || block is EnchantingTableBlock || block is LiquidBlock) return face == Direction.DOWN
        if (block is PistonBaseBlock) return !state.getValue(PistonBaseBlock.EXTENDED) || face == state.getValue(PistonBaseBlock.FACING).opposite
        return state.isFaceSturdy(level, pos, face)
    }
}
