package host.bisquit.foundation.boss

import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.monster.RangedAttackMob
import java.util.EnumSet

/** Dungeon ranged attackers keep approaching even while they have a clear shot. */
internal class BossRangedGoal<T>(private val boss: T, private val radius: Float) : Goal()
    where T : Boss, T : RangedAttackMob {
    private var cooldown = -1
    private var repath = 0

    init { flags = EnumSet.of(Flag.MOVE, Flag.LOOK) }

    override fun canUse() = boss.target?.isAlive == true
    override fun canContinueToUse() = canUse() || !boss.navigation.isDone
    override fun requiresUpdateEveryTick() = true
    override fun stop() {
        cooldown = -1
        repath = 0
    }

    override fun tick() {
        val target = boss.target ?: return
        if (--repath <= 0) {
            boss.navigation.moveTo(target, 1.0)
            repath = 4 + boss.random.nextInt(7)
        }
        boss.lookControl.setLookAt(target, 30f, 30f)
        cooldown--
        if (cooldown == 0) {
            if (boss.distanceToSqr(target) > radius * radius || !boss.sensing.hasLineOfSight(target)) return
            boss.performRangedAttack(target, (boss.distanceTo(target) / radius).coerceIn(0.1f, 1f))
        }
        if (cooldown <= 0) cooldown = 25
    }
}
