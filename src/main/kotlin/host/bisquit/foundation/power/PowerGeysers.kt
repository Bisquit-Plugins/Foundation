package host.bisquit.foundation.power

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks

object PowerGeysers {
    fun active(level: Level, spout: BlockPos): Boolean {
        val id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(spout).block)
        if (id.namespace != Foundation.ID) return false
        return when (id.path) {
            "venus_vapor_spout" -> {
                for (depth in 1..18) {
                    val state = level.getBlockState(spout.below(depth))
                    if (acid(state.block)) return true
                    if (!state.isAir) return false
                }
                false
            }
            "europa_geyser", "europa_uwgeyser", "triton_geyser", "triton_geyser_2" -> level.getBlockState(spout.below()).`is`(Blocks.WATER)
            "io_lava_geyser" -> level.getBlockState(spout.below()).`is`(Blocks.LAVA)
            "io_sulfur_geyser" -> (0 until 15).any { acid(level.getBlockState(spout.below(it)).block) }
            else -> false
        }
    }

    private fun acid(block: Block) = BuiltInRegistries.BLOCK.getKey(block) == Foundation.id("sulphuric_acid")
}
