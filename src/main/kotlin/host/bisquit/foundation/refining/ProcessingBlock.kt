package host.bisquit.foundation.refining

import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import java.util.function.Supplier

class ProcessingBlock(properties: Properties, entity: Supplier<out BlockEntityType<out MachineBlockEntity>>,
    private val refinery: Boolean) : MachineBlock(properties, entity) {
    init { registerDefaultState(defaultBlockState().setValue(ACTIVE, false)) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(ACTIVE)
    }

    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (!state.getValue(ACTIVE)) return
        if (refinery) {
            for (x in -1..1) for (z in -1..1) {
                level.addParticle(ParticleTypes.SMOKE, pos.x + .5 + x * .2, pos.y + 1.1, pos.z + .5 + z * .2, 0.0, .01, 0.0)
                level.addParticle(ParticleTypes.FLAME, pos.x + .5 + x * .1, pos.y + .9, pos.z + .5 + z * .1, 0.0, .0001, 0.0)
            }
        } else {
            val y = pos.y + .8 + .05 * random.nextInt(3)
            var offset = -.41 + .16 * random.nextFloat()
            while (offset < .5) {
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, pos.x + .5 + offset, y, pos.z + .09, 0.0, -.015, -.0015)
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, pos.x + .5 + offset, y, pos.z + 1.037, 0.0, -.015, .0015)
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, pos.x + .09, y, pos.z + .5 + offset, -.0015, -.015, 0.0)
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, pos.x + 1.037, y, pos.z + .5 + offset, .0015, -.015, 0.0)
                offset += .167
            }
        }
    }

    companion object {
        val ACTIVE = BlockStateProperties.LIT
    }
}
