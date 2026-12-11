package host.bisquit.foundation.gadget

import host.bisquit.foundation.race.SpaceRaces
import net.minecraft.core.registries.Registries
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.sounds.BlockSoundSet
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3

class Flag(type: EntityType<out Flag>, level: Level) : Entity(type, level) {
    var ownerName: String
        get() = entityData.get(OWNER)
        set(value) { entityData.set(OWNER, value) }
    var facingAngle: Int
        get() = entityData.get(ANGLE)
        set(value) { entityData.set(ANGLE, value) }
    var design: FlagDesign
        get() = entityData.get(DESIGN)
        set(value) { entityData.set(DESIGN, value) }
    var indestructible = false

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(OWNER, "")
        builder.define(ANGLE, -1)
        builder.define(DAMAGE, 0f)
        builder.define(DESIGN, FlagDesign.DEFAULT)
    }

    override fun tick() {
        super.tick()
        val world = level() as? ServerLevel
        if (world != null && (tickCount - 1) % 20 == 0) {
            val current = SpaceRaces.data(world).all
                .firstOrNull { ownerName in it.members.values }?.flag ?: FlagDesign.DEFAULT
            if (design != current) design = current
        }
        if (world != null) {
            if (level().isEmptyBlock(blockPosition().below())) deltaMovement = deltaMovement.add(0.0, -0.02, 0.0)
            move(MoverType.SELF, deltaMovement)
        }
    }

    override fun isPickable() = true
    override fun canBeCollidedWith(other: Entity?) = true
    override fun isPushable() = false
    override fun getMovementEmission() = MovementEmission.NONE
    override fun getPickResult() = ItemStack(gadgetItem("flag"))
    override fun broadcastToPlayer(player: ServerPlayer) =
        super.broadcastToPlayer(player) && player.position().subtract(position()).horizontalDistanceSqr() <= 150.0 * 150

    override fun interact(player: Player, hand: InteractionHand, location: Vec3): InteractionResult {
        if (!level().isClientSide) facingAngle += 3
        return InteractionResult.SUCCESS
    }

    override fun hurtClient(source: DamageSource) = true

    override fun hurtServer(level: ServerLevel, source: DamageSource, amount: Float): Boolean {
        if (isInvulnerableToBase(source)) return false
        if (isRemoved || indestructible) return true
        markHurt()
        val damage = entityData.get(DAMAGE) + amount * 10
        entityData.set(DAMAGE, damage)
        val metal = level.metalSounds()
        metal.breakSound.ifPresent { playSound(it.value(), metal.volume, metal.pitch + 1f) }
        val creative = (source.entity as? Player)?.abilities?.instabuild == true
        if (creative || damage > 40f) {
            ejectPassengers()
            discard()
            if (!creative) spawnAtLocation(level, pickResult)
        }
        return true
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        output.putString("Owner", ownerName)
        output.putInt("Angle", facingAngle)
        output.putBoolean("Indestructible", indestructible)
        output.store("Design", FlagDesign.CODEC, design)
        output.putFloat("Damage", entityData.get(DAMAGE))
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        ownerName = input.getStringOr("Owner", "")
        facingAngle = input.getIntOr("Angle", -1)
        indestructible = input.getBooleanOr("Indestructible", false)
        design = input.read("Design", FlagDesign.CODEC).orElse(FlagDesign.DEFAULT)
        entityData.set(DAMAGE, input.getFloatOr("Damage", 0f))
    }

    companion object {
        private val OWNER = SynchedEntityData.defineId(Flag::class.java, EntityDataSerializers.STRING)
        private val ANGLE = SynchedEntityData.defineId(Flag::class.java, EntityDataSerializers.INT)
        private val DAMAGE = SynchedEntityData.defineId(Flag::class.java, EntityDataSerializers.FLOAT)
        private val DESIGN = SynchedEntityData.defineId(Flag::class.java, FlagDesign.SERIALIZER)
    }
}

/** The sounds of metal blocks, which flags make when placed and hit. */
internal fun Level.metalSounds(): BlockSoundSet =
    registryAccess().lookupOrThrow(Registries.BLOCK_SOUND_SET).getValue(BlockSoundSets.METAL) ?: BlockSoundSet.EMPTY
