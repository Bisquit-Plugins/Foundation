package host.bisquit.foundation.fixture

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.oxygen.OxygenTorches
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.TorchBlock
import net.minecraft.world.level.block.WallTorchBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.redstone.Orientation
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.level.BlockEvent

object FixtureTorches {
    fun placed(event: BlockEvent.EntityPlaceEvent) {
        val level = event.level as? ServerLevel ?: return
        if (!event.isCanceled && OxygenTorches.isTorch(event.placedBlock)) update(level, event.pos)
    }

    fun update(level: Level, pos: BlockPos, breathable: ((Level, Vec3) -> Boolean)? = null) {
        if (level.isClientSide) return
        OxygenTorches.update(level, pos)
        val state = level.getBlockState(pos)
        if (!OxygenTorches.isTorch(state)) return
        val roomLit = state.`is`(Blocks.TORCH) || state.`is`(Blocks.WALL_TORCH) || BuiltInRegistries.BLOCK.getKey(state.block).path.endsWith("_lit")
        val center = Vec3.atCenterOf(pos)
        val lit = breathable?.invoke(level, center) ?: (Breathability.isBreathable(level, center) || roomLit)
        val wall = state.block is WallTorchBlock
        val atmospheric = Breathability.atmosphereBreathable(level, center)
        val target = if (lit && atmospheric) { if (wall) Blocks.WALL_TORCH else Blocks.TORCH }
        else BuiltInRegistries.BLOCK.getValue(Foundation.id("unlit_${if (wall) "wall_" else ""}torch${if (lit) "_lit" else ""}"))
        val next = target.withPropertiesOf(state)
        if (next != state) level.setBlock(pos, next, Block.UPDATE_CLIENTS)
    }
}

class OxygenTorchBlock(private val lit: Boolean, properties: Properties) : TorchBlock(if (lit) ParticleTypes.FLAME else ParticleTypes.SMOKE,
    properties.randomTicks()) {
    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (lit) super.animateTick(state, level, pos, random)
        else level.addParticle(ParticleTypes.SMOKE, pos.x + 0.5, pos.y + 0.7, pos.z + 0.5, 0.0, 0.0, 0.0)
    }
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState,
        moving: Boolean) { if (!level.isClientSide) level.scheduleTick(pos, this, 1) }
    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) = FixtureTorches.update(level, pos)
    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) = FixtureTorches.update(level, pos)
    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, moving: Boolean) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 1)
    }
}

class OxygenWallTorchBlock(private val lit: Boolean, properties: Properties) : WallTorchBlock(if (lit) ParticleTypes.FLAME else ParticleTypes.SMOKE,
    properties.randomTicks()) {
    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (lit) super.animateTick(state, level, pos, random)
        else {
            val side = state.getValue(FACING).opposite
            level.addParticle(ParticleTypes.SMOKE, pos.x + 0.5 + 0.27 * side.stepX, pos.y + 0.7 + 0.22, pos.z + 0.5 + 0.27 * side.stepZ, 0.0, 0.0, 0.0)
        }
    }
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState,
        moving: Boolean) { if (!level.isClientSide) level.scheduleTick(pos, this, 1) }
    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) = FixtureTorches.update(level, pos)
    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) = FixtureTorches.update(level, pos)
    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, moving: Boolean) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 1)
    }
}
