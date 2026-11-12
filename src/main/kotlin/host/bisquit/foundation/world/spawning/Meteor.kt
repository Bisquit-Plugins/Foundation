package host.bisquit.foundation.world.spawning

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult

class Meteor(type: EntityType<out Meteor>, level: Level) : Entity(type, level) {
    var meteorSize: Int
        get() = entityData.get(SIZE)
        set(value) { entityData.set(SIZE, value) }

    /** Meteoric rain uses a wider blast (divisor 2) and usually leaves no block behind. */
    var blastDivisor = 3
    var leavesBlock = true

    init {
        noPhysics = true
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(SIZE, 1)
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        meteorSize = tag.getInt("Size").coerceAtLeast(1)
        if (tag.contains("BlastDivisor")) blastDivisor = tag.getInt("BlastDivisor").coerceAtLeast(1)
        if (tag.contains("LeavesBlock")) leavesBlock = tag.getBoolean("LeavesBlock")
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        tag.putInt("Size", meteorSize)
        tag.putInt("BlastDivisor", blastDivisor)
        tag.putBoolean("LeavesBlock", leavesBlock)
    }

    override fun displayFireAnimation() = false

    override fun tick() {
        super.tick()
        yRot += 2f
        xRot += 2f
        deltaMovement = deltaMovement.add(0.0, -0.03999999910593033, 0.0)
        move(MoverType.SELF, deltaMovement)
        if (level().isClientSide) smoke()

        val start = position()
        val end = start.add(deltaMovement)
        val blockHit = level().clip(ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this))
        val entityHit = ProjectileUtil.getEntityHitResult(level(), this, start,
            if (blockHit.type == HitResult.Type.MISS) end else blockHit.location,
            boundingBox.expandTowards(deltaMovement).inflate(2.0), { it.canBeHitByProjectile() }, 0.01f)
        val hit = entityHit ?: blockHit
        if (hit.type != HitResult.Type.MISS) impact(hit)
        if (y <= level().minBuildHeight - 20 || y >= level().maxBuildHeight + 144) discard()
    }

    private fun smoke() {
        val offsets = listOf(
            doubleArrayOf(0.0, 1 + random.nextDouble(), 0.0),
            doubleArrayOf(random.nextDouble() / 2, 1 + random.nextDouble() / 2, 0.0),
            doubleArrayOf(0.0, 1 + random.nextDouble(), random.nextDouble()),
            doubleArrayOf(-random.nextDouble() / 2, 1 + random.nextDouble() / 2, 0.0),
            doubleArrayOf(0.0, 1 + random.nextDouble(), -random.nextDouble()),
        )
        for (offset in offsets) {
            level().addParticle(ParticleTypes.LARGE_SMOKE, true, x + offset[0], y + offset[1], z + offset[2], 0.0, 0.0, 0.0)
        }
    }

    private fun impact(hit: HitResult) {
        if (!level().isClientSide) {
            level().explode(this, x, y, z, (meteorSize / blastDivisor + 2).toFloat(), false,
                if (AdminConfig.meteorBlockDamage.get()) Level.ExplosionInteraction.TNT else Level.ExplosionInteraction.NONE)
            val pos = if (hit is BlockHitResult) hit.blockPos else {
                level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, (hit as? EntityHitResult)?.entity?.blockPosition() ?: blockPosition())
            }
            val above = pos.above()
            if (leavesBlock && level().getBlockState(above).isAir) {
                level().setBlockAndUpdate(above, BuiltInRegistries.BLOCK.get(Foundation.id("fallen_meteor")).defaultBlockState())
            }
            if (hit is EntityHitResult) hit.entity.hurt(damageSources().thrown(this, null), if (AdminConfig.hardMode.get()) 12f else 6f)
        }
        discard()
    }

    companion object {
        private val SIZE = SynchedEntityData.defineId(Meteor::class.java, EntityDataSerializers.INT)
    }
}
