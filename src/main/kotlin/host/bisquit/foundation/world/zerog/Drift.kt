package host.bisquit.foundation.world.zerog

import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.physics.Physics
import host.bisquit.foundation.world.station.StationOrbit
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.item.FallingBlockEntity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.item.PrimedTnt
import net.minecraft.world.entity.monster.Ghast
import net.minecraft.world.entity.monster.Phantom
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.tick.EntityTickEvent

/** The environment of [level] if it is weightless. */
val Level.weightless: Environment? get() = celestialBody?.value()?.environment?.takeIf { it.zeroGravity }

/** The environment of [player]'s level if it leaves them weightless, which `/gravity earth` stops. */
val Player.weightless: Environment? get() = level().weightless?.takeIf { !getData(Physics.earthGravity) }

/** Things that float: items, mobs, primed TNT and falling blocks. Players move themselves. */
fun drifts(entity: Entity) = entity is ItemEntity || entity is LivingEntity && entity !is Player || entity is PrimedTnt || entity is FallingBlockEntity

/** Reads blocks without loading chunks; unloaded ones are vacuum. */
fun Level.loadedBlock(pos: BlockPos) = if (isLoaded(pos)) getBlockState(pos) else Blocks.VOID_AIR.defaultBlockState()

/**
 * What a weightless world does to [entity] after it moved this tick. Away from everything it undoes the drag vanilla
 * just applied. The provider's weak gravity still applies; next to a block, vanilla drag is retained so things settle
 * on floors.
 */
fun drift(entity: Entity, environment: Environment) {
    if (!environment.zeroGravity && StationOrbit.forDimension(entity.level().dimension()) == null) return
    if (entity.onGround() || !entityFloats(entity.boundingBox, entity.level()::loadedBlock)) return
    entity.deltaMovement = undrag(entity, entity.deltaMovement)
}

/** Velocity before the drag of this tick, at most 10 along any axis. */
fun undrag(entity: Entity, motion: Vec3): Vec3 = when (entity) {
    is LivingEntity -> Vec3(motion.x / 0.91, motion.y / if (entity is Ghast || entity is Phantom) 0.91 else 0.98, motion.z / 0.91)
    is FallingBlockEntity -> Vec3(motion.x, motion.y / 0.98, motion.z)
    else -> motion.scale(1 / 0.98)
}.let { Vec3(it.x.coerceIn(-10.0, 10.0), it.y.coerceIn(-10.0, 10.0), it.z.coerceIn(-10.0, 10.0)) }

/**
 * Floats [EntityTickEvent.Post]'s entity right after it moved. A client moves only its own items, TNT and falling blocks; mobs follow the server.
 */
internal fun afterEntityTick(event: EntityTickEvent.Post) {
    val entity = event.entity
    if (entity.isRemoved || !drifts(entity)) return
    val level = entity.level()
    val environment = level.celestialBody?.value()?.environment ?: return
    if (level is ServerLevel || entity !is LivingEntity && environment.zeroGravity) drift(entity, environment)
}
