package host.bisquit.foundation.fixture

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.level.storage.loot.LootParams
import org.joml.Vector3f
import java.lang.ref.WeakReference

enum class GeyserKind { IO_LAVA, IO_SULFUR, EUROPA, EUROPA_UNDERWATER, TRITON, TRITON_JET, MUSHROOM }

class GeyserBlock(properties: Properties, val kind: GeyserKind) : Block(properties) {
    private val serverTicked = kind == GeyserKind.IO_LAVA || kind == GeyserKind.IO_SULFUR
    private val clientTicked = kind == GeyserKind.TRITON || kind == GeyserKind.TRITON_JET || kind == GeyserKind.MUSHROOM

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        if (!level.isClientSide && serverTicked) level.scheduleTick(pos, this, 10 + level.random.nextInt(10))
    }

    override fun isRandomlyTicking(state: BlockState) = serverTicked

    /** Restarts the eruption loop of a geyser that lost its scheduled tick or was placed without [onPlace]. */
    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (!level.blockTicks.hasScheduledTick(pos, this)) level.scheduleTick(pos, this, 10 + random.nextInt(10))
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (!serverTicked) return
        if (active(level, pos)) {
            when (kind) {
                GeyserKind.IO_LAVA -> if (random.nextInt(2) == 0) {
                    repeat(3) { particle(level, pos, GeyserParticle(if (it == 2) 6 else 4, 200 + random.nextInt(40), false, Vector3f(0.1f), 1f), 0.01) }
                    if (random.nextInt(2) == 0) repeat(4) { particle(level, pos, GeyserParticle(48, 100 + random.nextInt(40), true, Vector3f(1f),
                        if (it == 0) 1f else 2f), if (it == 3) 1.2 + random.nextDouble() else 0.8, 5) }
                }
                GeyserKind.IO_SULFUR -> if (random.nextInt(10) == 0) repeat(3) { particle(level, pos, GeyserParticle(4 + it, if (it == 0) 20 else 10,
                    false, Vector3f(0.6f, 0.8f, 0.2f), 1f), if (it == 0) 0.25 else 0.15) }
                else -> {}
            }
        }
        level.scheduleTick(pos, this, 20 + random.nextInt(10))
    }

    /** Triton and mushroom plumes, emitted every client tick while [GeyserEmitters] tracks this geyser. */
    fun emit(level: Level, pos: BlockPos) {
        val random = level.random
        when (kind) {
            GeyserKind.TRITON, GeyserKind.TRITON_JET -> repeat(3) {
                val jet = kind == GeyserKind.TRITON_JET
                val lifetime = if (level.dimension() == Level.OVERWORLD) { if (jet) -60 else -250 } else 1
                val color = when (it) { 0 -> Vector3f(0.3f, 0.35f, 0.3f); 1 -> Vector3f(0.4f); else -> Vector3f(0.1f) }
                val options = GeyserParticle(7, if (jet) 40 + random.nextInt(14) + lifetime else 200 + random.nextInt(100) + lifetime, jet, color,
                    if (jet) 1f else 1.9f, if (jet) 1f else 5f)
                particle(level, pos, options, if (jet) 1.0 + random.nextFloat() else 0.0001, if (it == 0) { if (jet) 5 else 10 } else 20,
                    if (jet && it == 0) 5 else 20)
            }
            GeyserKind.MUSHROOM -> if (random.nextInt(20) == 0) particle(level, pos, GeyserParticle(7, 26 + random.nextInt(5), false, Vector3f(0.6f,
                0.6f, 0.2f), 0.9f, 0.4f), 0.01, 10, 20)
            else -> {}
        }
    }

    fun active(level: Level, pos: BlockPos): Boolean {
        val below = level.getBlockState(pos.below())
        val above = level.getBlockState(pos.above())
        return when (kind) {
            GeyserKind.IO_LAVA -> below.fluidState.type.isSame(Fluids.LAVA) && !above.isSolidRender(level, pos.above())
            GeyserKind.IO_SULFUR -> above.isAir && (0 until 15).any { acid(level.getBlockState(pos.below(it))) }
            GeyserKind.EUROPA, GeyserKind.EUROPA_UNDERWATER -> below.`is`(Blocks.WATER) && (above.isAir || above.`is`(Blocks.SNOW) || above.`is`(Blocks.WATER))
            GeyserKind.TRITON, GeyserKind.TRITON_JET -> above.isAir && (below.`is`(Blocks.WATER) || below.block is IceBlock)
            GeyserKind.MUSHROOM -> above.isAir && acid(below)
        }
    }

    override fun stepOn(level: Level, pos: BlockPos, state: BlockState, entity: Entity) {
        when (kind) {
            GeyserKind.EUROPA -> entity.deltaMovement = entity.deltaMovement.add(0.0, 0.5, 0.0)
            GeyserKind.EUROPA_UNDERWATER -> entity.deltaMovement = entity.deltaMovement.add(0.0, 0.8, 0.0)
            GeyserKind.IO_LAVA -> if (entity is LivingEntity) entity.igniteForSeconds(5f)
            GeyserKind.IO_SULFUR -> if (entity is Player && !level.isClientSide) entity.addEffect(MobEffectInstance(MobEffects.POISON, 800))
            else -> {}
        }
        super.stepOn(level, pos, state, entity)
    }

    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (clientTicked) GeyserEmitters.track(level, pos)
        if (kind != GeyserKind.EUROPA && kind != GeyserKind.EUROPA_UNDERWATER || !active(level, pos)) return
        val underwater = level.getBlockState(pos.above()).`is`(Blocks.WATER)
        val speed = if (underwater) 0.3 else (if (kind == GeyserKind.EUROPA_UNDERWATER) 0.6 else 0.3) * if (level.dimension() == Level.OVERWORLD) 0.05 else 1.0
        repeat(3) {
            level.addParticle(GeyserParticle(if (underwater) 32 else 5, 50, false, Vector3f(1f), 1f), pos.x + random.nextDouble(),
                pos.y + 1.0 + random.nextDouble(), pos.z + random.nextDouble(), 0.0, speed, 0.0)
        }
        if (!underwater) {
            val offsets = listOf(0.03 to 0.03, 0.0 to 0.0, -0.03 to -0.03, 0.03 to -0.03, -0.03 to 0.03, 0.03 to 0.03, 0.0 to 0.0, -0.03 to -0.03)
            for ((dx, dz) in offsets) level.addParticle(GeyserParticle(17, 160, true, Vector3f(1f), 1f), pos.x + random.nextDouble(),
                pos.y + 1.0 + random.nextDouble(), pos.z + random.nextDouble(), dx, speed, dz)
        }
    }

    private fun particle(level: Level, pos: BlockPos, options: GeyserParticle, speed: Double, spreadX: Int = 10, spreadZ: Int = spreadX) {
        val random = level.random
        val x = pos.x + random.nextDouble()
        val y = pos.y + 1.0 + random.nextDouble()
        val z = pos.z + random.nextDouble()
        val dx = random.nextFloat().toDouble() / spreadX * if (random.nextBoolean()) -1 else 1
        val dz = random.nextFloat().toDouble() / spreadZ * if (random.nextBoolean()) -1 else 1
        if (level is ServerLevel) level.sendParticles(options, x, y, z, 0, dx, speed, dz, 1.0) else level.addParticle(options, x, y, z, dx, speed, dz)
    }
    private fun acid(state: BlockState) = state.`is`(sulphuricAcid)
}

private val sulphuricAcid by lazy { BuiltInRegistries.BLOCK.getValue(Foundation.id("sulphuric_acid")) }

/**
 * Client-side set of continuously venting geysers near the player, found through [GeyserBlock.animateTick] and ticked by the
 * fixture client every tick. Entries drop when the geyser is gone or out of particle range.
 */
object GeyserEmitters {
    private var level = WeakReference<Level>(null)
    private val positions = HashSet<BlockPos>()

    fun track(level: Level, pos: BlockPos) {
        if (this.level.get() !== level) { positions.clear(); this.level = WeakReference(level) }
        positions.add(pos.immutable())
    }

    fun tick(level: Level, viewer: BlockPos) {
        if (this.level.get() !== level) { positions.clear(); return }
        positions.removeIf { pos ->
            val geyser = (if (pos.closerThan(viewer, 40.0) && level.isLoaded(pos)) level.getBlockState(pos).block as? GeyserBlock else null)
                ?: return@removeIf true
            if (geyser.active(level, pos)) geyser.emit(level, pos)
            false
        }
    }
}

class VaporSpoutBlock(properties: Properties) : Block(properties), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = VaporSpoutEntity(pos, state)
    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (!level.isClientSide || type != FixtureEntities.SPOUT.get()) null else BlockEntityTicker { _, _, _, entity -> (entity as? VaporSpoutEntity)?.tick() }
}

class VaporSpoutEntity(pos: BlockPos, state: BlockState) : BlockEntity(FixtureEntities.SPOUT.get(), pos, state) {
    fun tick() {
        val world = level ?: return
        val random = world.random
        if (random.nextInt(400) != 0 || !world.getBlockState(blockPos.above()).isAir) return
        val x = blockPos.x + 0.45 + random.nextDouble() * 0.1
        val z = blockPos.z + 0.45 + random.nextDouble() * 0.1
        repeat(4 + random.nextInt(4)) {
            world.addParticle(GeyserParticle(7, 0, false, Vector3f(1f), 2.5f, acid = true), x, blockPos.y + 1.0, z, random.nextDouble() * 0.5 - 0.25,
                random.nextDouble() * 0.5 + 0.5, random.nextDouble() * 0.5 - 0.25)
        }
    }
}

class EnceladusCrystalBlock(properties: Properties) : FacingBlock(properties), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = CrystalBlockEntity(pos, state)
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
    override fun getDrops(state: BlockState, params: LootParams.Builder): MutableList<ItemStack> =
        mutableListOf(ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("unknow_crystal"))))
}

class CrystalBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(FixtureEntities.CRYSTAL.get(), pos, state)
