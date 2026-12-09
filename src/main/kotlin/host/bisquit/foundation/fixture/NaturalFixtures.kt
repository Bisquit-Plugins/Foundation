package host.bisquit.foundation.fixture

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.renderUpdatePacket
import host.bisquit.foundation.mob.MobEntities
import host.bisquit.foundation.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.BlockTags
import net.minecraft.tags.EnchantmentTags
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.attribute.EnvironmentAttributes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.InsideBlockEffectApplier
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.level.*
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.redstone.Orientation
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext

class FallenMeteorBlock(properties: Properties) : Block(properties), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = MeteorBlockEntity(pos, state)
    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (type != FixtureEntities.METEOR.get()) null else BlockEntityTicker { _, _, _, entity -> (entity as? MeteorBlockEntity)?.tick() }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) { level.scheduleTick(pos, this, 10) }
    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?,
        moving: Boolean) { level.scheduleTick(pos, this, 10) }
    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        (level.getBlockEntity(pos) as? MeteorBlockEntity)?.setHeat(0)
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (!canFallThrough(level.getBlockState(pos.below()))) return
        val heat = (level.getBlockEntity(pos) as? MeteorBlockEntity)?.heat ?: return
        var landing = pos.below()
        while (landing.y > level.minY && canFallThrough(level.getBlockState(landing))) landing = landing.below()
        level.removeBlock(pos, false)
        if (landing.y >= level.minY) {
            level.setBlockAndUpdate(landing.above(), state)
            (level.getBlockEntity(landing.above()) as? MeteorBlockEntity)?.setHeat(heat)
        }
    }

    private fun canFallThrough(state: BlockState) = state.isAir || state.`is`(Blocks.FIRE) || state.liquid()

    override fun getDestroyProgress(state: BlockState, player: Player, level: BlockGetter, pos: BlockPos): Float {
        val hardness = state.getDestroySpeed(level, pos)
        if (hardness < 0f) return 0f
        val power = if (BuiltInRegistries.ITEM.getKey(player.mainHandItem.item) == Foundation.id("titanium_pickaxe")) 2 else 1
        return power * player.getDestroySpeed(state, pos) / hardness / 30f
    }

    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity, effects: InsideBlockEffectApplier, precise: Boolean) {
        if (level.isClientSide || entity !is LivingEntity || (level.getBlockEntity(pos) as? MeteorBlockEntity)?.heat?.let { it > 0 } != true) return
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.5f, 2.6f + (level.random.nextFloat() - level.random.nextFloat()) * 0.8f)
        if (!entity.isOnFire) entity.igniteForSeconds(2f)
        entity.knockback(1.0, pos.x + 0.5 - entity.x, entity.z - pos.z, level.damageSources().inFire(), 0f)
        (level as? ServerLevel)?.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x + 0.5, pos.y + 0.7, pos.z + 0.5, 8, 0.5, 0.5, 0.5, 0.0)
    }

    override fun getDrops(state: BlockState, params: LootParams.Builder): MutableList<ItemStack> {
        val drops = super.getDrops(state, params)
        drops.filter { it.`is`(BuiltInRegistries.ITEM.getValue(Foundation.id("raw_meteoric_iron"))) }
            .forEach { it.count = 1 + (params.level.random.nextFloat() + 0.75f).toInt() }
        return drops
    }

    override fun getExpDrop(state: BlockState, level: LevelAccessor, pos: BlockPos, blockEntity: BlockEntity?, breaker: Entity?,
        tool: ItemStack) = 3 + level.random.nextInt(5)

    private companion object { val SHAPE = box(2.4, 0.8, 2.4, 13.6, 12.0, 13.6) }
}

class MeteorBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(FixtureEntities.METEOR.get(), pos, state) {
    var heat = MAX_HEAT
        private set

    fun setHeat(value: Int) {
        heat = value.coerceIn(0, MAX_HEAT)
        setChanged()
        level?.sendBlockUpdated(blockPos, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    fun tick() {
        val world = level ?: return
        if (world.isClientSide || heat <= 0) return
        heat--
        world.getChunkAt(blockPos).markUnsaved()
        if (heat % 100 == 0) world.sendBlockUpdated(blockPos, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt("Heat", heat)
    }
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        heat = input.getIntOr("Heat", 0).coerceIn(0, MAX_HEAT)
    }
    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply { putInt("Heat", heat) }
    override fun getUpdatePacket() = renderUpdatePacket()
    companion object { const val MAX_HEAT = 5000 }
}

/**
 * Asteroid ice, melting in light like vanilla ice, but not within two blocks of bright air, as far as its light is bright
 * enough to melt ice, so arc lamps and other bright air leave it standing.
 */
class DenseIceBlock(properties: Properties) : HalfTransparentBlock(properties.randomTicks()) {
    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (level.getBrightness(LightLayer.BLOCK, pos) <= 13 - state.lightDampening) return
        val brightAir = BuiltInRegistries.BLOCK.getValue(Foundation.id("bright_air"))
        if (BlockPos.withinBoxByManhattanDistance(pos, 2, 2, 2).none { level.getBlockState(it).`is`(brightAir) }) melt(level, pos)
    }

    override fun playerDestroy(level: ServerLevel, player: ServerPlayer, pos: BlockPos, state: BlockState, entity: BlockEntity?, tool: ItemStack) {
        super.playerDestroy(level, player, pos, state, entity, tool)
        player.causeFoodExhaustion(0.02f)
        if (EnchantmentHelper.hasTag(tool, EnchantmentTags.PREVENTS_ICE_MELTING)) return
        val below = level.getBlockState(pos.below())
        if (evaporates(level, pos)) level.removeBlock(pos, false)
        else if (below.`is`(BlockTags.ICE_MELTS_WHEN_DESTROYED_ABOVE) || below.liquid()) level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState())
    }

    private fun melt(level: Level, pos: BlockPos) {
        if (evaporates(level, pos)) level.removeBlock(pos, false) else level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState())
    }
    private fun evaporates(level: Level, pos: BlockPos) = level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos) ||
        level.dimension() != Level.OVERWORLD && level.celestialBody != null
}

class CreeperEggBlock : DragonEggBlock(Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3f, 9f).noOcclusion()) {
    override fun attack(state: BlockState, level: Level, pos: BlockPos, player: Player) {}
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult) = InteractionResult.PASS
    override fun getCloneItemStack(level: LevelReader, pos: BlockPos, state: BlockState, includeData: Boolean, player: Player): ItemStack = ItemStack.EMPTY
    override fun canHarvestBlock(state: BlockState, level: BlockGetter, pos: BlockPos, player: Player) =
        if (player.mainHandItem.isEmpty) player.hasCorrectToolForDrops(state) else sticky(player.mainHandItem)
    override fun getDestroyProgress(state: BlockState, player: Player, level: BlockGetter, pos: BlockPos) =
        if (sticky(player.mainHandItem)) 0.2f else super.getDestroyProgress(state, player, level, pos)
    override fun canDropFromExplosion(state: BlockState, level: BlockGetter, pos: BlockPos, explosion: Explosion) = false
    override fun onBlockExploded(state: BlockState, level: ServerLevel, pos: BlockPos, explosion: Explosion) {
        MobEntities.EVOLVED_CREEPER.get().create(level, EntitySpawnReason.TRIGGERED)?.let { creeper ->
            creeper.snapTo(pos.x + 0.5, pos.y + 3.0, pos.z + 0.5)
            creeper.isBaby = true
            level.addFreshEntity(creeper)
        }
        level.removeBlock(pos, false)
    }
    private fun sticky(stack: ItemStack) = BuiltInRegistries.ITEM.getKey(stack.item) == Foundation.id("sticky_desh_pickaxe")
}

class VenusWebBlock(properties: Properties, private val glowing: Boolean) : Block(properties) {
    private val shape = box(5.6, if (glowing) 4.0 else 0.0, 5.6, 10.4, 16.0, 10.4)
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = shape
    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos): Boolean {
        val above = level.getBlockState(pos.above())
        return above.isSolid || (above.block as? VenusWebBlock)?.glowing == false
    }
    override fun getStateForPlacement(context: BlockPlaceContext) = defaultBlockState().takeIf { it.canSurvive(context.level, context.clickedPos) }
    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, side: Direction, neighborPos: BlockPos,
        neighbor: BlockState, random: RandomSource): BlockState = if (state.canSurvive(level, pos)) state else Blocks.AIR.defaultBlockState()
}

class ScorchedRockBlock(properties: Properties) : Block(properties) {
    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        level.addParticle(ParticleTypes.SMOKE, pos.x + random.nextDouble(), pos.y + 1.0, pos.z + random.nextDouble(), 0.0, 0.0, 0.0)
    }
}
