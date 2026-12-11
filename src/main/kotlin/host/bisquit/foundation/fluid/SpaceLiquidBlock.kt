package host.bisquit.foundation.fluid

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.survival.Protection
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.InsideBlockEffectApplier
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Explosion
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseFireBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.level.material.FlowingFluid
import net.minecraft.world.level.redstone.Orientation
import net.minecraft.world.phys.AABB

enum class FluidEffect { NONE, OIL, FUEL, SLUDGE, ACID, CRYOGENIC, NATURAL_GAS }

class SpaceLiquidBlock(fluid: FlowingFluid, private val entry: SpaceFluids.Entry, properties: BlockBehaviour.Properties) : LiquidBlock(fluid, properties) {
    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity, effects: InsideBlockEffectApplier, precise: Boolean) {
        if (level !is ServerLevel) return
        when (entry.effect) {
            FluidEffect.ACID -> if (entity is LivingEntity && entity.tickCount % 20 == 1 && entity.boundingBox.deflate(0.1, 0.4, 0.1).intersects(AABB(pos))) {
                entity.hurtServer(level, DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ACID_DAMAGE)), 3f)
            }
            FluidEffect.CRYOGENIC -> if (entity is LivingEntity) entity.hurtServer(level, level.damageSources().generic(), 0.5f)
            FluidEffect.NATURAL_GAS -> if (entity is Player && !entity.isCreative) {
                if (!entity.hasEffect(MobEffects.BLINDNESS)) entity.addEffect(MobEffectInstance(MobEffects.BLINDNESS, 100, 4))
                val gear = entity.getData(PlayerFeature.gear)
                val tanks = listOf(GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK).map { gear[it] }
                val tank = tanks.firstOrNull(Protection::hasOxygen)
                val setup = !gear[GearSlot.MASK].isEmpty && !gear[GearSlot.GEAR].isEmpty && tanks.any { !it.isEmpty }
                if (tank == null && !setup) {
                    if (!entity.hasEffect(MobEffects.POISON)) entity.addEffect(MobEffectInstance(MobEffects.POISON, 100, 4))
                } else if (tank != null && entity.tickCount % 10 == 0) {
                    tank.damageValue += 1
                }
            }
            FluidEffect.SLUDGE -> spawnSludgeling(level, pos, entity)
            else -> Unit
        }
    }

    private fun spawnSludgeling(level: Level, pos: BlockPos, entity: Entity) {
        if (entity is Player && entity.abilities.flying) return
        val type = BuiltInRegistries.ENTITY_TYPE.getOptional(Foundation.id("sludgeling")).orElse(null) ?: return
        val nearby = AABB(pos.x - 5.0, pos.y - 5.0, pos.z - 5.0, pos.x + 5.0, pos.y + 5.0, pos.z + 5.0)
        if (entity.type == type) return
        val sludgelings = mutableListOf<Entity>()
        level.getEntities(type, nearby, { true }, sludgelings, 3)
        if (sludgelings.size >= 3) return
        val sludgeling = type.create(level, EntitySpawnReason.MOB_SUMMONED) ?: return
        sludgeling.setPos((pos.x + level.random.nextInt(5) - 2).toDouble(), pos.y.toDouble(), (pos.z + level.random.nextInt(5) - 2).toDouble())
        level.addFreshEntity(sludgeling)
    }

    /** Fire stays on oil without consuming it, since burning oil runs its own course; fuel is consumed, and explodes. */
    override fun isFlammable(state: BlockState, level: BlockGetter, pos: BlockPos, direction: Direction) =
        entry.effect == FluidEffect.OIL || entry.effect == FluidEffect.FUEL

    override fun getFlammability(state: BlockState, level: BlockGetter, pos: BlockPos, direction: Direction) =
        if (entry.effect == FluidEffect.FUEL) 100 else 0

    override fun getFireSpreadSpeed(state: BlockState, level: BlockGetter, pos: BlockPos, direction: Direction) =
        if (entry.effect == FluidEffect.OIL || entry.effect == FluidEffect.FUEL) 30 else 0

    /** Fuel gives way to blasts, so one set off inside a pool of it reaches the blocks around instead of dying in the fuel. */
    override fun getExplosionResistance(state: BlockState, level: BlockGetter, pos: BlockPos, explosion: Explosion) =
        if (entry.effect == FluidEffect.FUEL) 0f else super.getExplosionResistance(state, level, pos, explosion)

    override fun onCaughtFire(state: BlockState, level: Level, pos: BlockPos, direction: Direction?, igniter: LivingEntity?, ignitionItem: ItemStack): Boolean {
        if (!level.isClientSide && entry.effect == FluidEffect.FUEL) explode(level, pos, 6f)
        return true
    }

    private fun explode(level: Level, pos: BlockPos, radius: Float) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)
        level.explode(null, pos.x + .5, pos.y + .5, pos.z + .5, radius, true, Level.ExplosionInteraction.BLOCK)
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(BURN)
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        super.onPlace(state, level, pos, oldState, movedByPiston)
        if (entry.effect == FluidEffect.NATURAL_GAS) level.scheduleTick(pos, this, 5)
        if (Direction.entries.any { level.getBlockState(pos.relative(it)).block is BaseFireBlock }) ignite(level, pos, state)
    }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, isMoving: Boolean) {
        super.neighborChanged(state, level, pos, block, orientation, isMoving)
        if (Direction.entries.any { level.getBlockState(pos.relative(it)).block is BaseFireBlock }) ignite(level, pos, state)
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        super.tick(state, level, pos, random)
        when (entry.effect) {
            FluidEffect.OIL -> burn(state, level, pos)
            FluidEffect.NATURAL_GAS -> {
                val ignition = AdminConfig.enableGasExplosion.get() && BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1)).any {
                    val block = level.getBlockState(it).block
                    block == Blocks.FIRE || block == Blocks.TORCH || block == Blocks.MAGMA_BLOCK
                }
                if (ignition) explode(level, pos, 5f) else level.scheduleTick(pos, this, 5)
            }
            else -> Unit
        }
    }

    /**
     * Sets unburnt oil open to the air on its top or a side alight: the fire spreads over the open oil it touches within
     * [SPREAD_TICKS], and 30 seconds later the burning oil's source is gone, while oil enclosed by oil and blocks is left.
     */
    private fun ignite(level: Level, pos: BlockPos, state: BlockState) {
        if (level.isClientSide || entry.effect != FluidEffect.OIL || state.getValue(BURN) != 0) return
        if (EXPOSED.none { level.getBlockState(pos.relative(it)).let { side -> side.isAir || side.block is BaseFireBlock } }) return
        level.setBlock(pos, state.setValue(BURN, 1), 2)
        level.scheduleTick(pos, this, SPREAD_TICKS)
    }

    /**
     * Each [BURN] stage but the last spreads the fire to the oil around and keeps fire on its open top and sides. The last removes the source of
     * the burning oil: the block itself, or the source upstream when it is flowing oil, so that a stream burns up a source it
     * leaves covered; oil that still flows here then burns on toward the next source.
     */
    private fun burn(state: BlockState, level: ServerLevel, pos: BlockPos) {
        val stage = state.getValue(BURN)
        if (stage == 0) return
        if (stage == BURN.possibleValues.max()) {
            level.setBlock(upstreamSource(level, pos) ?: pos, Blocks.AIR.defaultBlockState(), 3)
            val remaining = level.getBlockState(pos)
            if (remaining.block == this) {
                level.setBlock(pos, remaining.setValue(BURN, 1), 2)
                level.scheduleTick(pos, this, SPREAD_TICKS)
            }
            return
        }
        for (direction in Direction.entries) {
            val next = pos.relative(direction)
            ignite(level, next, level.getBlockState(next).takeIf { it.block == this } ?: continue)
        }
        for (direction in EXPOSED) {
            val open = pos.relative(direction)
            if (level.isEmptyBlock(open)) level.setBlock(open, BaseFireBlock.getState(level, open), 11)
        }
        level.setBlock(pos, state.setValue(BURN, stage + 1), 2)
        level.scheduleTick(pos, this, STAGE_TICKS)
    }

    /** The source feeding the oil at [pos], followed up falling oil and toward fuller neighbors, or null if none is in reach. */
    private fun upstreamSource(level: Level, pos: BlockPos): BlockPos? {
        var current = pos
        repeat(64) {
            val fluid = level.getFluidState(current)
            if (fluid.isSource) return current
            current = if (level.getBlockState(current.above()).block == this) current.above()
            else Direction.Plane.HORIZONTAL.map(current::relative).filter { level.getBlockState(it).block == this }
                .maxByOrNull { level.getFluidState(it).amount }?.takeIf { level.getFluidState(it).amount > fluid.amount } ?: return null
        }
        return null
    }

    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (entry.effect == FluidEffect.CRYOGENIC && level.isEmptyBlock(pos.above()) && AdminConfig.enableMethaneParticle.get()) {
            repeat(2) { level.addParticle(ParticleTypes.SMOKE, pos.x + random.nextDouble(), pos.y + 1.5, pos.z + random.nextDouble(), 0.0, 0.0, 0.0) }
        }
        if (entry.effect !in listOf(FluidEffect.OIL, FluidEffect.SLUDGE, FluidEffect.ACID)) return
        if (random.nextInt(1200) == 0) {
            level.playLocalSound(pos, SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS, random.nextFloat() * 0.25f + 0.75f,
                0.00001f + random.nextFloat() * 0.5f, false)
        }
    }

    companion object {
        val ACID_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Foundation.id("sulphuric_acid"))

        /** How far burning oil is through its 30 seconds: 0 unburnt, then one stage per [STAGE_TICKS] after the first [SPREAD_TICKS]. */
        val BURN: IntegerProperty = IntegerProperty.create("burn", 0, 6)
        const val SPREAD_TICKS = 5

        /** The faces of burning oil that carry fire: all but the bottom. */
        val EXPOSED = Direction.entries - Direction.DOWN
        const val STAGE_TICKS = (600 - SPREAD_TICKS) / 5
    }
}
