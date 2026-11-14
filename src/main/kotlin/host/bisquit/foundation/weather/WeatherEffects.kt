package host.bisquit.foundation.weather

import host.bisquit.foundation.fluid.SpaceLiquidBlock
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.survival.Protection
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.levelgen.Heightmap

/** Open sky outside supplied air is exposed; a breathable planetary atmosphere alone is not shelter. */
fun weatherExposed(entity: LivingEntity) = entity.level().canSeeSky(entity.blockPosition()) &&
    entity.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, entity.blockPosition()).y <= entity.blockPosition().y &&
    Breathability.sourcedAir(entity.level(), entity.eyePosition) == Air.NONE

fun weatherDamage(
    kind: WeatherKind,
    active: Boolean,
    tick: Long,
    exposed: Boolean,
    protected: Boolean,
    enabled: Boolean,
    multiplier: Float,
    undead: Boolean = false,
): Float {
    if (!active || !exposed || !enabled) return 0f
    return when (kind) {
        WeatherKind.DUST_STORM -> if (!undead && tick % 20 == 0L) .5f * multiplier else 0f
        WeatherKind.ACID_RAIN -> if (!protected && tick % 15 == 0L) .5f * multiplier else 0f
        else -> 0f
    }
}

/** Dust does not check armor. Titan rain uses the same full armor protection as radiation. */
fun applyWeatherEffects(entity: LivingEntity, kind: WeatherKind, active: Boolean, tick: Long, exposed: Boolean, enabled: Boolean, multiplier: Float) {
    val protected = entity is Player && Protection.wearsFullSet(entity, Protection.RADIATION_PROOF)
    val damage = weatherDamage(kind, active, tick, exposed, protected, enabled, multiplier, entity.isInvertedHealAndHarm)
    if (damage <= 0f) return
    val source = if (kind == WeatherKind.DUST_STORM) entity.damageSources().cactus() else entity.damageSources().source(SpaceLiquidBlock.ACID_DAMAGE)
    entity.hurt(source, damage)
}

data class MeteorRequest(val dx: Int, val dy: Int, val dz: Int, val motionX: Double, val motionZ: Double, val size: Int, val fallenBlock: Boolean)

/** One 1/12 roll per player per tick, then the nearest-player id check. */
fun meteorRequest(active: Boolean, random: RandomSource, eligible: () -> Boolean = { true }): MeteorRequest? {
    if (!active || random.nextInt(12) != 0 || !eligible()) return null
    val dx = random.nextInt(60) - 30
    val dy = random.nextInt(20) + 200
    val dz = random.nextInt(60) - 30
    val motionX = random.nextDouble() - .5
    val motionZ = random.nextDouble() - .5
    val block = random.nextInt(100) <= 3
    return MeteorRequest(dx, dy, dz, motionX, motionZ, random.nextInt(3), block)
}

/** AsmodeusEvent and GSEventHandler each call LightningStormHandler once per player tick. */
fun lightningRequests(frequency: LightningFrequency, rain: Float, thunder: Float, random: RandomSource): Int {
    val denominator = frequency.denominator(rain, thunder)
    if (denominator == 0) return 0
    var strikes = 0
    repeat(2) {
        if (random.nextInt(denominator) == 0) strikes++
        if (random.nextInt(denominator * 3) == 0) strikes++
    }
    return strikes
}
