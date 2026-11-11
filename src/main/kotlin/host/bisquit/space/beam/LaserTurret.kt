package host.bisquit.space.beam

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.registry.ModSounds
import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.machine.Face
import host.bisquit.space.machine.MachineBlockEntity
import host.bisquit.space.machine.MachineSlot
import host.bisquit.space.machine.holdsEnergy
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import java.util.UUID
import kotlin.math.asin

/** A charged shot follows the configured list and priority order, with range and sight rechecked at firing time. */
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
    var shotTicks by saved(0)
        private set
    var shotX by saved(0f)
        private set
    var shotY by saved(0f)
        private set
    var shotZ by saved(0f)
        private set
    var owner: UUID? = null
    var ownerName = ""
    val players = mutableSetOf<String>()
    val entities = mutableSetOf<ResourceLocation>()
    val muzzle: Vec3 get() = Vec3.atBottomCenterOf(worldPosition).add(0.0, 1.78, 0.0)
    val powered get() = energy.stored > SHOT_COST && !disabled && !redstoneOff

    fun canConfigure(player: Player) = owner == null || owner == player.uuid

    fun shouldTarget(entity: Entity): Boolean {
        if (!entity.isAlive || entity.isSpectator || entity is Player && entity.isCreative) return false
        val level = level ?: return false
        val ownerEntity = owner?.let(level::getPlayerByUUID)
        val ownerTeam = level.scoreboard.getPlayersTeam(ownerName)
        val listed = when (entity) {
            is Player -> {
                if (ignoreTeam && (entity.uuid == owner || owner?.let { host.bisquit.space.race.SpaceRaces.sameTeam(it, entity.uuid, level) } == true || ownerTeam != null && entity.isAlliedTo(ownerTeam) || ownerEntity?.isAlliedTo(entity) == true)) return false
                players.any { it.equals(entity.gameProfile.name, ignoreCase = true) }
            }
            is TamableAnimal -> {
                val petOwner = entity.owner
                if (entity.ownerUUID != null && (entity.ownerUUID == owner || ignoreTeam && (owner?.let { host.bisquit.space.race.SpaceRaces.sameTeam(it, requireNotNull(entity.ownerUUID), level) } == true || petOwner != null && ownerEntity?.isAlliedTo(petOwner) == true))) return false
                BuiltInRegistries.ENTITY_TYPE.getKey(entity.type) in entities
            }
            else -> BuiltInRegistries.ENTITY_TYPE.getKey(entity.type) in entities
        }
        return if (blacklistMode) listed else !listed
    }

    private fun meteor(entity: Entity) = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type) == BisquitSpace.id("meteor")

    private fun canHit(entity: Entity): Boolean {
        if (!shouldTarget(entity)) return false
        val delta = entity.eyePosition.subtract(muzzle)
        if (delta.lengthSqr() == 0.0 || asin(delta.normalize().y) <= -Math.PI / 3) return false
        if (meteor(entity)) {
            if (!targetMeteors || delta.x * delta.x + delta.z * delta.z >= 90 * 90) return false
        } else if (entity !is LivingEntity || delta.lengthSqr() >= 15 * 15) return false
        val start = muzzle.add(delta.normalize())
        val level = level ?: return false
        if (!loadedBetween(level, BlockPos.containing(start), entity.blockPosition())) return false
        return level.clip(ClipContext(start, entity.eyePosition, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).type == HitResult.Type.MISS
    }

    private fun selectTarget(): Entity? {
        val level = level ?: return null
        val candidates = level.getEntities(null, AABB(worldPosition).inflate(90.0, level.height.toDouble(), 90.0)) {
            (it is LivingEntity || meteor(it)) && canHit(it)
        }
        candidates.firstOrNull(::meteor)?.let { return it }
        val order = listOf(priorityClosest to 0, priorityLowestHealth to 1, priorityHighestHealth to 2).sortedBy { it.first }
        return candidates.filterIsInstance<LivingEntity>().minWithOrNull { first, second ->
            var result = 0
            for ((_, key) in order) {
                result = when (key) {
                    0 -> first.eyePosition.distanceToSqr(muzzle).compareTo(second.eyePosition.distanceToSqr(muzzle))
                    1 -> first.health.compareTo(second.health)
                    else -> second.health.compareTo(first.health)
                }
                if (result != 0) break
            }
            result
        }
    }

    override fun tick() {
        val level = level ?: return
        if (shotTicks > 0) shotTicks--
        if (powered) chargeLevel = minOf(60, chargeLevel + 1) else {
            chargeLevel = 0
            targetId = -1
        }
        if (powered && (ticks % 20 == 0L || targetId == -1)) targetId = selectTarget()?.id ?: -1
        val target = level.getEntity(targetId)
        if (target != null && !canHit(target)) targetId = -1
        if (chargeLevel == 22) level.playSound(null as Player?, worldPosition.above(), ModSounds.LASER_CHARGE.get(), SoundSource.BLOCKS, 1f, 1f)
        if (powered && chargeLevel >= 60 && target != null && targetId != -1) {
            if (target is LivingEntity) target.hurt(level.damageSources().source(BeamDamage.LASER), 1.5f)
            else if (meteor(target)) target.discard()
            shotX = target.eyePosition.x.toFloat()
            shotY = target.eyePosition.y.toFloat()
            shotZ = target.eyePosition.z.toFloat()
            shotTicks = 5
            level.playSound(null as Player?, worldPosition.above(), ModSounds.LASER_SHOOT.get(), SoundSource.BLOCKS, 1f, 1f)
            energy.stored -= SHOT_COST
            chargeLevel = 0
            sync()
        }
        if (ticks % 3 == 0L) sync()
    }

    fun sync() {
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        owner?.let { tag.putUUID("Owner", it) }
        tag.putString("OwnerName", ownerName)
        tag.put("Players", ListTag().also { list -> players.forEach { list.add(StringTag.valueOf(it)) } })
        tag.put("Entities", ListTag().also { list -> entities.forEach { list.add(StringTag.valueOf(it.toString())) } })
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        owner = if (tag.hasUUID("Owner")) tag.getUUID("Owner") else null
        ownerName = tag.getString("OwnerName")
        players.clear()
        tag.getList("Players", Tag.TAG_STRING.toInt()).forEach { players += it.asString }
        entities.clear()
        tag.getList("Entities", Tag.TAG_STRING.toInt()).forEach { entry -> ResourceLocation.tryParse(entry.asString)?.let(entities::add) }
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = saveWithoutMetadata(registries)
    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)

    companion object { val SHOT_COST = gj(1000) }
}
