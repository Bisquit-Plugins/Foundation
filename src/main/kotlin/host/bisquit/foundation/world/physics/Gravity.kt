@file:JvmName("Gravity")

package host.bisquit.foundation.world.physics

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gsmachine.areaGravity
import host.bisquit.foundation.oxygen.OxygenAirBlock
import host.bisquit.foundation.oxygen.OxygenBubbles
import host.bisquit.foundation.oxygen.SealableBlocks
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.station.StationOrbit
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.ai.attributes.AttributeInstance
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.animal.chicken.Chicken
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.arrow.AbstractArrow
import net.minecraft.world.level.Level
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent
import net.neoforged.neoforge.event.entity.living.LivingFallEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.EntityTickEvent

internal const val LIVING_GRAVITY = 0.08
internal val GRAVITY_MODIFIER = Foundation.id("celestial_gravity")
internal val AREA_GRAVITY_MODIFIER = Foundation.id("gravitation_module")

/** The environment whose gravity [this] feels: none (the Overworld's) for a player who chose `/gravity earth`. */
val Entity.gravityEnvironment: Environment?
    get() = if (this is Player && getData(Physics.earthGravity)) null else level().celestialBody?.value()?.environment

/** Entities with their own propulsion ignore gravity outside celestial dimensions. */
interface AntiGravity

/** Armor offsets a percentage of a body's difference from Overworld gravity, summed across worn pieces. */
interface GravityArmor {
    fun gravityOverrideIfLow(player: Player): Int
    fun gravityOverrideIfHigh(player: Player): Int
}

internal enum class GravityKind { LIVING, ITEM, ARROW, OTHER }

/** Environment gravity values are Overworld multipliers; items retain their distinct acceleration curve. */
internal fun gravityMultiplier(environment: Environment?, kind: GravityKind): Double {
    if (environment == null) return 1.0
    return when (kind) {
        GravityKind.LIVING -> environment.gravity.toDouble()
        GravityKind.ITEM -> {
            val reduction = LIVING_GRAVITY * (1.0 - environment.gravity)
            maxOf(0.002, 0.04 - reduction / 1.75) / 0.04
        }
        GravityKind.ARROW -> environment.arrowGravity.toDouble()
        GravityKind.OTHER -> 1.0
    }
}

/** The body's natural living acceleration divided by vanilla's 0.08. */
fun gravityScale(level: Level): Double = gravityMultiplier(level.celestialBody?.value()?.environment, GravityKind.LIVING)

internal fun entityGravity(entity: Entity, vanillaGravity: Double): Double {
    if (entity is ItemEntity && StationOrbit.forDimension(entity.level().dimension()) != null)
        return vanillaGravity * (0.04 - 0.06 / 1.75) / 0.04
    val kind = when (entity) {
        is LivingEntity -> return vanillaGravity
        is ItemEntity -> GravityKind.ITEM
        is AbstractArrow -> GravityKind.ARROW
        else -> return vanillaGravity
    }
    return vanillaGravity * gravityMultiplier(entity.level().celestialBody?.value()?.environment, kind)
}

internal fun livingGravityMultiplier(
    environment: Environment?,
    antiGravity: Boolean = false,
    chickenWithoutAir: Boolean = false,
    armorOverride: Int = 0,
): Double = when {
    environment == null -> if (antiGravity) 0.0 else 1.0
    chickenWithoutAir -> 1.0
    else -> 1.0 + (gravityMultiplier(environment, GravityKind.LIVING) - 1.0) * (100 - armorOverride.coerceIn(0, 100)) / 100
}

/**
 * Sets the body's gravity multiplier and, when [area] is given, a gravity module's extra acceleration on top of it. A zero body
 * multiplier is left off inside a module so the added acceleration is not multiplied away. Modifiers are written only on change,
 * since every write resyncs the attribute to trackers. Vanilla player travel already preserves vertical motion during flight;
 * the attribute also leaves no-gravity entities alone.
 */
internal fun applyGravity(entity: LivingEntity, environment: Environment?, chickenHasAir: Boolean = false, area: Double? = null) {
    val attribute = entity.getAttribute(Attributes.GRAVITY) ?: return
    val armorOverride = if (entity is Player && environment != null) gravityArmorOverride(entity, environment) else 0
    val scale = if (entity is Player && environment?.zeroGravity == true) 0.0 else livingGravityMultiplier(
        environment,
        antiGravity = entity is AntiGravity,
        chickenWithoutAir = entity is Chicken && !chickenHasAir,
        armorOverride = armorOverride,
    )
    val kept = if (area != null && scale == 0.0) 1.0 else scale
    attribute.setModifier(GRAVITY_MODIFIER, if (kept == 1.0) null else kept - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
    attribute.setModifier(AREA_GRAVITY_MODIFIER, area?.let { acceleration ->
        val others = attribute.modifiers.filter { it.id() != GRAVITY_MODIFIER && it.id() != AREA_GRAVITY_MODIFIER }
        val added = attribute.baseValue + others.filter { it.operation() == AttributeModifier.Operation.ADD_VALUE }.sumOf { it.amount() }
        val base = 1 + others.filter { it.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE }.sumOf { it.amount() }
        val total = others.filter { it.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL }.fold(1.0) { n, m -> n * (1 + m.amount()) }
        val factor = base * total * kept
        val sanitize = attribute.attribute.value()::sanitizeValue
        if (factor == 0.0) null else (sanitize(added * base * total * scale) + acceleration - sanitize(added * factor)) / factor
    }, AttributeModifier.Operation.ADD_VALUE)
}

/** The percentage of the body's difference from Overworld gravity that [player]'s worn [GravityArmor] cancels. */
internal fun gravityArmorOverride(player: Player, environment: Environment) = EquipmentSlot.entries
    .filter { it.type == EquipmentSlot.Type.HUMANOID_ARMOR }
    .sumOf { slot ->
        val armor = player.getItemBySlot(slot).item as? GravityArmor ?: return@sumOf 0
        if (environment.gravity < 1f) armor.gravityOverrideIfLow(player) else armor.gravityOverrideIfHigh(player)
    }

private fun AttributeInstance.setModifier(id: Identifier, amount: Double?, operation: AttributeModifier.Operation) {
    if (amount == null) removeModifier(id)
    else if (getModifier(id)?.let { it.amount() == amount && it.operation() == operation } != true) {
        addOrUpdateTransientModifier(AttributeModifier(id, amount, operation))
    }
}

internal object GravityEvents {
    fun onJoin(event: EntityJoinLevelEvent) {
        if (event.level.isClientSide()) return
        val entity = event.entity as? LivingEntity ?: return
        applyGravity(entity, entity.gravityEnvironment)
    }

    fun onDimensionChange(event: PlayerEvent.PlayerChangedDimensionEvent) {
        applyGravity(event.entity, event.entity.gravityEnvironment)
    }

    fun onTick(event: EntityTickEvent.Pre) {
        val entity = event.entity as? LivingEntity ?: return
        if (entity.level().isClientSide()) return
        val environment = entity.gravityEnvironment
        val chickenHasAir = entity is Chicken && environment != null && chickenHasAir(entity)
        applyGravity(entity, environment, chickenHasAir, areaGravity(entity))
    }

    fun onFall(event: LivingFallEvent) {
        event.distance = fallDistance(event.distance, event.entity.gravityEnvironment)
    }
}

/** Chickens use body gravity only inside supplied oxygen, including contact through permeable blocks. */
internal fun chickenHasAir(chicken: Chicken): Boolean {
    val level = chicken.level()
    val box = chicken.boundingBox.deflate(0.001)
    if (OxygenBubbles.contains(level, box.center)) return true
    val checked = hashSetOf<BlockPos>()
    fun contact(pos: BlockPos, depth: Int): Boolean {
        if (!checked.add(pos) || !level.hasChunkAt(pos)) return false
        val state = level.getBlockState(pos)
        if (state.block is OxygenAirBlock) return true
        if (state.isAir || !state.fluidState.isEmpty || depth >= 5) return false
        return Direction.entries.any { side -> !SealableBlocks.seals(level, pos, side) && contact(pos.relative(side), depth + 1) }
    }
    return BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))
        .any { contact(it, 0) }
}

internal fun fallDistance(distance: Double, environment: Environment?): Double = distance * (environment?.fallDamage ?: 1f)
