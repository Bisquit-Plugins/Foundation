package host.bisquit.foundation.beam

import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.holdsEnergy
import host.bisquit.foundation.race.SpaceRaces
import host.bisquit.foundation.world.spawning.Meteor
import com.mojang.serialization.Codec
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderGetter
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import java.util.UUID
import kotlin.math.asin

/** A charged shot follows the target selected on the turret's twenty-tick scan. */
class LaserTurret(pos: BlockPos, state: BlockState) : MachineBlockEntity(BeamMachines.TURRET.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(10))
    override val energyInput get() = Face.entries[inputSide]
    override val energyUsage = gj(10)
    override val batterySlot = 0
    override val inventory = slots(MachineSlot(::holdsEnergy, extract = true))
    override val menuType = BeamMachines.TURRET_MENU
    var blacklistMode by saved(false)
    var targetMeteors by saved(true)
    var ignoreTeam by saved(true)
    var priorityClosest by saved(1)
    var priorityLowestHealth by saved(2)
    var priorityHighestHealth by saved(3)
    var inputSide by saved(Face.LEFT.ordinal)
    var chargeLevel by saved(0)
        private set
    var targetId by saved(-1)
        private set
    private var targetUuid: UUID? = null
    var shotTicks by saved(0)
        private set
    var shotX by saved(0f)
        private set
    var shotY by saved(0f)
        private set
    var shotZ by saved(0f)
        private set
    private var syncedVisual: Visual? = null
    var owner: UUID? = null
    var ownerName = ""
    val players = mutableSetOf<String>()
    val entities = mutableSetOf<Identifier>()
    val muzzle: Vec3 get() = Vec3.atBottomCenterOf(worldPosition).add(0.0, 1.78, 0.0)
    val powered get() = energy.stored > SHOT_COST && !disabled && !redstoneOff

    fun canConfigure(player: Player) = owner == null || owner == player.uuid

    fun shouldTarget(entity: Entity): Boolean {
        val level = level as? ServerLevel ?: return false
        if (!entity.isAlive || entity.isSpectator) return false
        if (entity is LivingEntity && entity.isInvulnerableTo(level, level.damageSources().source(BeamDamage.LASER))) return false
        val listed = when (entity) {
            is Player -> {
                if (ignoreTeam && (entity.uuid == owner || owner?.let { SpaceRaces.sameTeam(it, entity.uuid, level) } == true)) return false
                players.any { it.equals(entity.nameAndId().name(), ignoreCase = true) }
            }
            is TamableAnimal -> {
                val petOwner = entity.ownerReference?.uuid
                if (petOwner != null) {
                    if (petOwner == owner || ignoreTeam && owner?.let { SpaceRaces.sameTeam(it, petOwner, level) } == true) return false
                    false
                } else BuiltInRegistries.ENTITY_TYPE.getKey(entity.type) in entities
            }
            else -> BuiltInRegistries.ENTITY_TYPE.getKey(entity.type) in entities
        }
        return if (blacklistMode) listed else !listed
    }

    /** In reach and allowed; the line of sight is checked by [visible], only for the candidates [selectTarget] tries. */
    private fun inReach(entity: Entity): Boolean {
        if (!shouldTarget(entity)) return false
        val delta = entity.eyePosition.subtract(muzzle)
        if (delta.lengthSqr() == 0.0 || asin(delta.normalize().y) <= -Math.PI / 3) return false
        return if (entity is Meteor) targetMeteors && delta.x * delta.x + delta.z * delta.z < 90 * 90
            else entity is LivingEntity && delta.lengthSqr() < 15 * 15
    }

    private fun visible(entity: Entity): Boolean {
        val level = level ?: return false
        val start = muzzle.add(entity.eyePosition.subtract(muzzle).normalize())
        if (!loadedBetween(level, BlockPos.containing(start), entity.blockPosition())) return false
        return level.clip(ClipContext(start, entity.eyePosition, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
            CollisionContext.empty())).type == HitResult.Type.MISS
    }

    private fun selectTarget(): Entity? {
        val level = level ?: return null
        if (targetMeteors) level.getEntitiesOfClass(Meteor::class.java, AABB(worldPosition).inflate(90.0, level.height.toDouble(), 90.0), ::inReach)
            .firstOrNull()?.let { return it }
        val candidates = level.getEntitiesOfClass(LivingEntity::class.java, AABB.ofSize(muzzle, 32.0, 32.0, 32.0), ::inReach)
        val order = when {
            priorityClosest < priorityLowestHealth && priorityClosest < priorityHighestHealth ->
                listOf(0, if (priorityLowestHealth < priorityHighestHealth) 1 else 2)
            priorityLowestHealth < priorityHighestHealth && priorityLowestHealth < priorityClosest -> listOf(1, 0)
            else -> listOf(2, 0)
        }
        return candidates.sortedWith { first, second ->
            var result = 0
            for (key in order) {
                result = when (key) {
                    0 -> first.eyePosition.distanceToSqr(muzzle).compareTo(second.eyePosition.distanceToSqr(muzzle))
                    1 -> first.health.compareTo(second.health)
                    else -> second.health.compareTo(first.health)
                }
                if (result != 0) break
            }
            result
        }.firstOrNull(::visible)
    }

    override fun tick() {
        val level = level ?: return
        if (shotTicks > 0) shotTicks--
        if (powered) chargeLevel = minOf(60, chargeLevel + 1) else {
            chargeLevel = 0
            targetId = -1
            targetUuid = null
        }
        if (powered && ticks % 20 == 0L) targetUuid = selectTarget()?.uuid
        val target = targetUuid?.let { (level as? ServerLevel)?.getEntity(it) }
        targetId = target?.id ?: -1
        if (chargeLevel == 22) level.playSound(null as Player?, worldPosition.above(), ModSounds.LASER_CHARGE.get(), SoundSource.BLOCKS, 1f, 1f)
        if (powered && chargeLevel >= 60 && target != null && targetId != -1) {
            if (target is LivingEntity && level is ServerLevel) target.hurtServer(level, level.damageSources().source(BeamDamage.LASER), 1.5f)
            else if (target is Meteor) target.discard()
            shotX = target.eyePosition.x.toFloat()
            shotY = target.eyePosition.y.toFloat()
            shotZ = target.eyePosition.z.toFloat()
            shotTicks = 5
            level.playSound(null as Player?, worldPosition.above(), ModSounds.LASER_SHOOT.get(), SoundSource.BLOCKS, 1f, 1f)
            energy.stored -= SHOT_COST
            chargeLevel = 0
            sync()
        }
        if (ticks % 3 == 0L) {
            val visual = Visual(targetId, chargeLevel, shotTicks, shotX, shotY, shotZ)
            if (visual != syncedVisual) {
                syncedVisual = visual
                sync()
            }
        }
    }

    private data class Visual(val targetId: Int, val chargeLevel: Int, val shotTicks: Int, val shotX: Float, val shotY: Float, val shotZ: Float)

    fun sync() {
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.storeNullable("Owner", UUIDUtil.CODEC, owner)
        output.putString("OwnerName", ownerName)
        output.storeNullable("TargetUuid", UUIDUtil.CODEC, targetUuid)
        output.store("Players", Codec.STRING.listOf(), players.toList())
        output.store("Entities", Codec.STRING.listOf(), entities.map { it.toString() })
    }

    /** An `Owner` that is not a UUID, as menu packets send for no owner, clears it. */
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        owner = input.read("Owner", UUIDUtil.CODEC).orElse(null)
        ownerName = input.getStringOr("OwnerName", "")
        targetUuid = input.read("TargetUuid", UUIDUtil.CODEC).orElse(null)
        players.clear()
        input.read("Players", Codec.STRING.listOf()).ifPresent { players += it }
        entities.clear()
        input.read("Entities", Codec.STRING.listOf()).ifPresent { list -> list.mapNotNullTo(entities, Identifier::tryParse) }
    }

    override fun getUpdateTag(registries: HolderGetter.Provider) = CompoundTag().apply {
        putInt("targetId", targetId)
        putInt("chargeLevel", chargeLevel)
        putInt("shotTicks", shotTicks)
        putFloat("shotX", shotX)
        putFloat("shotY", shotY)
        putFloat("shotZ", shotZ)
    }
    override fun getUpdatePacket() = updatePacketIfChanged()

    companion object { val SHOT_COST = gj(1000) }
}
