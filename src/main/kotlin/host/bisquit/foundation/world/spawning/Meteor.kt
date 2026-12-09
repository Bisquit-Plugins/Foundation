package host.bisquit.foundation.world.spawning

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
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

    override fun readAdditionalSaveData(input: ValueInput) {
        meteorSize = input.getIntOr("Size", 0).coerceAtLeast(1)
        blastDivisor = input.getIntOr("BlastDivisor", blastDivisor).coerceAtLeast(1)
        leavesBlock = input.getBooleanOr("LeavesBlock", leavesBlock)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        output.putInt("Size", meteorSize)
        output.putInt("BlastDivisor", blastDivisor)
        output.putBoolean("LeavesBlock", leavesBlock)
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, damage: Float) = false

    override fun displayFireAnimation() = false

    override fun tick() {
        super.tick()
        yRot += 2f
        xRot += 2f
        deltaMovement = deltaMovement.add(0.0, -0.03999999910593033, 0.0)
        val start = position()
        val end = start.add(deltaMovement)
        val blockHit = level().clip(ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this))
        val entityHit = ProjectileUtil.getEntityHitResult(level(), this, start,
            if (blockHit.type == HitResult.Type.MISS) end else blockHit.location,
            boundingBox.expandTowards(deltaMovement).inflate(2.0), { it.canBeHitByProjectile() }, 0.01f)
        val hit = entityHit ?: blockHit
        setPos(if (hit.type == HitResult.Type.MISS) end else hit.location)
        if (level().isClientSide()) smoke()
        if (hit.type != HitResult.Type.MISS) impact(hit)
        else if (y <= level().minY - 20 || y > level().maxY + 144) discard()
    }

    private fun smoke() {
        fun puff(dx: Double, dy: Double, dz: Double) = level().addParticle(ParticleTypes.LARGE_SMOKE, true, false, x + dx, y + dy, z + dz, 0.0, 0.0, 0.0)
        puff(0.0, 1 + random.nextDouble(), 0.0)
        puff(random.nextDouble() / 2, 1 + random.nextDouble() / 2, 0.0)
        puff(0.0, 1 + random.nextDouble(), random.nextDouble())
        puff(-random.nextDouble() / 2, 1 + random.nextDouble() / 2, 0.0)
        puff(0.0, 1 + random.nextDouble(), -random.nextDouble())
    }

    private fun impact(hit: HitResult) {
        val level = level()
        if (level is ServerLevel) {
            level.explode(this, x, y, z, (meteorSize / blastDivisor + 2).toFloat(), false,
                if (AdminConfig.meteorBlockDamage.get()) Level.ExplosionInteraction.TNT else Level.ExplosionInteraction.NONE)
            val at = if (hit is BlockHitResult) hit.blockPos.relative(hit.direction) else {
                level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, (hit as? EntityHitResult)?.entity?.blockPosition() ?: blockPosition())
            }
            if (leavesBlock && level.getBlockState(at).isAir) {
                level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.getValue(Foundation.id("fallen_meteor")).defaultBlockState())
            }
            if (hit is EntityHitResult) hit.entity.hurtServer(level, damageSources().thrown(this, null), if (AdminConfig.hardMode.get()) 12f else 6f)
        }
        discard()
    }

    companion object {
        private val SIZE = SynchedEntityData.defineId(Meteor::class.java, EntityDataSerializers.INT)
    }
}
