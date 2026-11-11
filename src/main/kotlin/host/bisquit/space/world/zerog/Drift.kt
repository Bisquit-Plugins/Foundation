package host.bisquit.space.world.zerog

import host.bisquit.space.space.Environment
import host.bisquit.space.space.celestialBody
import host.bisquit.space.world.physics.LIVING_GRAVITY
import host.bisquit.space.world.station.StationGrid
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.FlyingMob
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.item.FallingBlockEntity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.item.PrimedTnt
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The environment of [level] if it is weightless. */
val Level.weightless: Environment? get() = celestialBody?.value()?.environment?.takeIf { it.zeroGravity }

/** The things 1.12 let float and spin: items, mobs, primed TNT and falling blocks. Players move themselves. */
fun drifts(entity: Entity) = entity is ItemEntity || entity is LivingEntity && entity !is Player || entity is PrimedTnt || entity is FallingBlockEntity

/** Reads blocks without loading chunks; unloaded ones are vacuum. */
fun Level.loadedBlock(pos: BlockPos) = if (isLoaded(pos)) getBlockState(pos) else Blocks.VOID_AIR.defaultBlockState()

/**
 * What a weightless world does to [entity] after it moved this tick. Away from everything (or outside its station) it
 * keeps its velocity: the drag vanilla just applied is undone, and a spinning station carries it round. Next to a block
 * it feels the body's weak [Environment.gravity] instead, so things settle on floors.
 */
fun drift(entity: Entity, environment: Environment, spin: SpinView?) {
    val box = entity.boundingBox
    val level = entity.level()
    val floats = !entity.onGround() && (spin?.outside(box) == true || entityFloats(box, level::loadedBlock))
    if (!floats) {
        val weight = when (entity) {
            is LivingEntity -> LIVING_GRAVITY
            is ItemEntity -> ITEM_GRAVITY
            else -> 0.0
        }
        entity.deltaMovement = entity.deltaMovement.subtract(0.0, weight * environment.gravity, 0.0)
        return
    }
    if (spin != null && spin.omega != 0.0 && !carry(entity, spin)) return
    entity.deltaMovement = undrag(entity, entity.deltaMovement)
}

private const val ITEM_GRAVITY = 0.04

/** Velocity before the drag of this tick, at most 10 along any axis. */
fun undrag(entity: Entity, motion: Vec3): Vec3 = when (entity) {
    is LivingEntity -> Vec3(motion.x / 0.91, motion.y / if (entity is FlyingMob) 0.91 else 0.98, motion.z / 0.91)
    is FallingBlockEntity -> Vec3(motion.x, motion.y / 0.98, motion.z)
    else -> motion.scale(1 / 0.98)
}.let { Vec3(it.x.coerceIn(-10.0, 10.0), it.y.coerceIn(-10.0, 10.0), it.z.coerceIn(-10.0, 10.0)) }

/** Carries [entity] round the spin axis with its heading and velocity; false when that took it into an unloaded chunk. */
private fun carry(entity: Entity, spin: SpinView): Boolean {
    val offset = spin.carry(entity.x, entity.z)
    entity.setPos(entity.x + offset.x, entity.y, entity.z + offset.z)
    entity.xo += offset.x
    entity.zo += offset.z
    if (!entity.level().isLoaded(BlockPos.containing(entity.x, 64.0, entity.z))) {
        entity.discard()
        return false
    }
    entity.yRot += spin.degrees.toFloat()
    val motion = entity.deltaMovement
    val angle = atan2(motion.z, motion.x) + spin.omega
    val speed = hypot(motion.x, motion.z)
    entity.deltaMovement = Vec3(speed * cos(angle), motion.y, speed * sin(angle))
    return true
}

/** One server tick of a level: station spin, then, if it is weightless, everything that floats. */
internal fun tickLevel(level: ServerLevel) {
    ServerSpin.tick(level)
    val environment = level.weightless ?: return
    val spins = HashMap<Int?, SpinView?>()
    for (entity in level.allEntities.filter(::drifts)) {
        val spin = spins.getOrPut(StationGrid.indexAt(entity.x, entity.z)) {
            ServerSpin.spinAt(level, entity.x, entity.z)?.view
        }
        drift(entity, environment, spin)
    }
}
