package host.bisquit.foundation.gadget

import com.mojang.serialization.Codec
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.EventHooks

/** Meteor chunks and hooks share arrow-style embedding, lifetime and pickup rules. */
abstract class EmbeddedProjectile(type: EntityType<out EmbeddedProjectile>, level: Level) : Projectile(type, level) {
    var pickup = 0
    protected var groundTicks = 0
    protected var airTicks = 0
    protected var shake = 0
    private var hitPos: BlockPos? = null
    private var hitState: BlockState? = null
    val stuck: Boolean get() = entityData.get(STUCK)
    protected abstract val pickupItem: ItemStack

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(STUCK, false)
    }

    override fun getMovementToShoot(x: Double, y: Double, z: Double, speed: Float, uncertainty: Float): Vec3 {
        fun spread() = random.nextGaussian() * (if (random.nextBoolean()) -1 else 1) * 0.007499999832361937 * uncertainty
        return Vec3(x, y, z).normalize().add(spread(), spread(), spread()).scale(speed.toDouble())
    }

    override fun tick() {
        super.tick()
        if (shake > 0) shake--
        if (stuck) {
            val pos = hitPos
            if (pos != null && level().getBlockState(pos) != hitState) {
                entityData.set(STUCK, false)
                deltaMovement = deltaMovement.multiply(random.nextFloat() * 0.2, random.nextFloat() * 0.2, random.nextFloat() * 0.2)
                groundTicks = 0
                airTicks = 0
                unstick()
            } else {
                if (++groundTicks >= 1200 && !level().isClientSide) discard()
                embeddedTick()
            }
        } else {
            airTicks++
            flightTick()
        }
    }

    protected open fun embeddedTick() {}
    protected open fun unstick() {}
    protected abstract fun flightTick()

    protected fun traceFlight() {
        val hit = ProjectileUtil.getHitResultOnMoveVector(this) { target ->
            target.isPickable && !target.isSpectator && (target != getOwner() || airTicks >= 5) &&
                (target !is Player || !target.abilities.invulnerable && (getOwner() as? Player)?.canHarmPlayer(target) != false)
        }
        if (hit.type != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, hit)) onHit(hit)
    }

    override fun onHitBlock(hit: BlockHitResult) {
        super.onHitBlock(hit)
        hitPos = hit.blockPos
        hitState = level().getBlockState(hit.blockPos)
        val motion = hit.location.subtract(position())
        setPos(hit.location.subtract(motion.normalize().scale(0.05000000074505806)))
        deltaMovement = motion
        entityData.set(STUCK, true)
        needsSync = true
    }

    protected fun bubbles() {
        if (!isInWater) return
        val motion = deltaMovement
        repeat(4) {
            level().addParticle(ParticleTypes.BUBBLE, x - motion.x * 0.25, y - motion.y * 0.25, z - motion.z * 0.25,
                motion.x, motion.y, motion.z)
        }
    }

    override fun playerTouch(player: Player) {
        if (level().isClientSide || !stuck || shake > 0) return
        if (pickup != 1 && !(pickup == 2 && player.abilities.instabuild)) return
        val stack = pickupItem.copy()
        if (pickup == 1 && !stack.isEmpty && !player.inventory.add(stack)) return
        playSound(SoundEvents.ITEM_PICKUP, 0.2f, ((random.nextFloat() - random.nextFloat()) * 0.7f + 1f) * 2f)
        player.take(this, 1)
        discard()
    }

    override fun isPickable() = false
    override fun broadcastToPlayer(player: ServerPlayer) =
        super.broadcastToPlayer(player) && player.position().subtract(position()).horizontalDistanceSqr() <= 150.0 * 150
    override fun shouldRenderAtSqrDistance(distance: Double): Boolean {
        val range = boundingBox.size * 64.0 * 10.0
        return distance < range * range
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.storeNullable("HitPos", PACKED_POS, hitPos)
        output.storeNullable("HitState", BlockState.CODEC, hitState)
        output.putBoolean("Stuck", stuck)
        output.putInt("GroundTicks", groundTicks)
        output.putInt("AirTicks", airTicks)
        output.putInt("Pickup", pickup)
        output.putInt("Shake", shake)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        hitPos = input.read("HitPos", PACKED_POS).orElse(null)
        hitState = input.read("HitState", BlockState.CODEC).orElse(null)
        entityData.set(STUCK, input.getBooleanOr("Stuck", false))
        groundTicks = input.getIntOr("GroundTicks", 0)
        airTicks = input.getIntOr("AirTicks", 0)
        pickup = input.getIntOr("Pickup", 0)
        shake = input.getIntOr("Shake", 0)
    }

    companion object {
        private val PACKED_POS: Codec<BlockPos> = Codec.LONG.xmap(BlockPos::of, BlockPos::asLong)
        private val STUCK = SynchedEntityData.defineId(EmbeddedProjectile::class.java, EntityDataSerializers.BOOLEAN)
    }
}
