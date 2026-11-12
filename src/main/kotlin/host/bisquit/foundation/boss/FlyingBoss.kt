package host.bisquit.foundation.boss

import net.minecraft.core.BlockPos
import net.minecraft.world.BossEvent
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MoverType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3

abstract class FlyingBoss(type: EntityType<out Boss>, level: Level, tier: Int, key: String, color: BossEvent.BossBarColor) :
    Boss(type, level, tier, key, color) {
    override fun getDefaultGravity() = 0.0
    override fun shouldDespawnInPeaceful() = false
    override fun causeFallDamage(distance: Float, multiplier: Float, source: DamageSource) = false
    override fun checkFallDamage(y: Double, grounded: Boolean, state: BlockState, pos: BlockPos) {}
    override fun onClimbable() = false
    override fun isInWater() = false
    @Suppress("OVERRIDE_DEPRECATION")
    override fun isPushedByFluid() = false

    override fun travel(input: Vec3) {
        if (isControlledByLocalInstance) {
            val friction = if (onGround()) level().getBlockState(blockPosBelowThatAffectsMyMovement)
                .getFriction(level(), blockPosBelowThatAffectsMyMovement, this) * 0.91f else 0.91f
            moveRelative(if (onGround()) 0.1f * (0.16277137f / (friction * friction * friction)) else 0.02f, input)
            move(MoverType.SELF, deltaMovement)
            deltaMovement = deltaMovement.scale(friction.toDouble())
        }
        calculateEntityAnimation(false)
    }
}
