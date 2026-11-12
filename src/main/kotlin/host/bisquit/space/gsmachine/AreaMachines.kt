package host.bisquit.space.gsmachine

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.gs.blocks.ActivePadBlock
import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.machine.*
import host.bisquit.space.space.celestialBody
import host.bisquit.space.world.physics.AntiGravity
import host.bisquit.space.world.physics.GravityArmor
import host.bisquit.space.world.physics.gravityScale
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.item.FallingBlockEntity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.EntityTickEvent
import java.util.WeakHashMap

object GsAreas : MachineFamily() {
    val GRAVITY = blockEntity("gravitation_module", { pos, state -> AreaBlockEntity(pos, state, AreaKind.GRAVITY) })
    val RADIATION = blockEntity("radiation_stabiliser", { pos, state -> AreaBlockEntity(pos, state, AreaKind.RADIATION) })
    val SHIELD = blockEntity("planet_shield", { pos, state -> AreaBlockEntity(pos, state, AreaKind.SHIELD) })
    val GRAVITY_MENU = menu<AreaBlockEntity>("gravitation_module") {
        slot(0, 78, 99)
        repeat(4) { slot(1 + it, 178, 18 + 21 * it) }
        playerInventory(137)
    }
    val RADIATION_MENU = menu<AreaBlockEntity>("radiation_stabiliser") {
        slot(0, 79, 99)
        repeat(4) { slot(1 + it, 179, 18 + 21 * it) }
        playerInventory(137)
    }
    val SHIELD_MENU = menu<AreaBlockEntity>("planet_shield") {
        slot(0, 79, 101)
        slot(5, 80, 17)
        repeat(4) { slot(1 + it, 178, 18 + 21 * it) }
        playerInventory(135)
    }
}

enum class AreaKind { GRAVITY, RADIATION, SHIELD }

class AreaBlockEntity(pos: BlockPos, state: BlockState, val kind: AreaKind) : MachineBlockEntity(
    when (kind) { AreaKind.GRAVITY -> GsAreas.GRAVITY; AreaKind.RADIATION -> GsAreas.RADIATION; AreaKind.SHIELD -> GsAreas.SHIELD }.get(), pos, state,
) {
    override val energy = EnergyBuffer(gj(if (kind == AreaKind.SHIELD) 20000 else if (kind == AreaKind.GRAVITY) 15000 else 16000),
        if (kind == AreaKind.SHIELD) machinePower(205, 250) else if (kind == AreaKind.GRAVITY) machinePower(45, 60) else machinePower(45, 90))
    override val energyInput = when (kind) { AreaKind.GRAVITY -> Face.BOTTOM; AreaKind.RADIATION -> Face.FRONT; AreaKind.SHIELD -> Face.TOP }
    override val batterySlot = 0
    override val inventory = slots(batterySlot(1), *Array(4) { upgradeSlot() },
        *if (kind == AreaKind.SHIELD) arrayOf(outputSlot()) else emptyArray())
    override val menuType = when (kind) { AreaKind.GRAVITY -> GsAreas.GRAVITY_MENU; AreaKind.RADIATION -> GsAreas.RADIATION_MENU; AreaKind.SHIELD ->
        GsAreas.SHIELD_MENU }
    var bubbleSize by saved(0f)
    var visible by saved(kind != AreaKind.GRAVITY)
    var strength by saved(1f)
    var radius by saved(8)
    var active by saved(false)
    private val expanders get() = (1..4).count { inventory[it].isItem("module_expander") }
    private val efficiency get() = (1..4).count { inventory[it].isItem("module_energy") }
    override val energyUsage get() = when (kind) {
        AreaKind.GRAVITY -> if (active) machinePower(130 - 15 * efficiency, 150 - 20 * efficiency) else machinePower(45, 60)
        AreaKind.RADIATION -> machinePower(45 + 45 * expanders - 15 * efficiency, 90 + 60 * expanders - 20 * efficiency)
        AreaKind.SHIELD -> machinePower(205 + 45 * expanders - 15 * efficiency, 250 + 60 * expanders - 20 * efficiency)
    }.coerceAtLeast(0)
    override fun shouldUseEnergy() = !disabled

    override fun tick() {
        val level = level ?: return
        active = (if (energyUsage == 0) !redstoneOff else hasEnoughEnergyToRun) && !disabled && energy.stored > 0
        if (kind != AreaKind.GRAVITY || active) energy.maxExtract = energyUsage
        if (kind == AreaKind.GRAVITY) {
            radius = 8 + 2 * expanders
            if (blockState.getValue(ActivePadBlock.ACTIVE) != active) {
                level.setBlock(worldPosition, blockState.setValue(ActivePadBlock.ACTIVE, active), Block.UPDATE_CLIENTS)
            }
        } else {
            val step = if (kind == AreaKind.SHIELD) { if (active) 0.1f else -0.5f } else { if (active) 0.01f else -0.05f }
            val max = if (kind == AreaKind.SHIELD) 30f + 10 * expanders else 10f + 5 * expanders
            bubbleSize = (bubbleSize + step).coerceIn(0f, max)
        }
        if (active || bubbleSize > 0f) AreaEffects.add(this) else AreaEffects.remove(this)
        if (kind == AreaKind.GRAVITY) {
            level.getEntitiesOfClass(LivingEntity::class.java, bounds()).forEach(AreaEffects::gravity)
        }
        if (ticks % 5 == 0L) syncIfChanged()
    }

    fun contains(point: Vec3): Boolean = if (kind == AreaKind.GRAVITY) active && bounds().contains(point)
        else Vec3.atCenterOf(worldPosition).distanceToSqr(point) < bubbleSize * bubbleSize

    private fun bounds() = AABB(worldPosition.x - radius.toDouble(), worldPosition.y - 4.0, worldPosition.z - radius.toDouble(),
        worldPosition.x + radius.toDouble(), worldPosition.y + 16.0, worldPosition.z + radius.toDouble())

    fun intercept(meteor: Entity): Boolean {
        if (kind != AreaKind.SHIELD || !contains(meteor.position()) || meteor.y < worldPosition.y) return false
        val level = level ?: return false
        val position = meteor.position()
        meteor.discard()
        level.explode(null, position.x, position.y, position.z, 5f, Level.ExplosionInteraction.MOB)
        if (level.random.nextInt(3) == 0) {
            val fragments = ItemStack(item("meteoric_iron_fragments"), 1 + level.random.nextInt(3))
            val stable = (1..4).any { inventory[it].isItem("module_stabiliser") }
            val remainder = if (stable) inventory.output(listOf(5), fragments) else fragments
            if (!remainder.isEmpty) level.addFreshEntity(ItemEntity(level, position.x, position.y, position.z, remainder))
        }
        energy.stored -= minOf(gj(500), energyUsage)
        return true
    }

    override fun setRemoved() {
        AreaEffects.remove(this)
        super.setRemoved()
    }

    override fun onChunkUnloaded() {
        AreaEffects.remove(this)
        super.onChunkUnloaded()
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply {
        putFloat("bubbleSize", bubbleSize)
        putBoolean("visible", visible)
        if (kind == AreaKind.GRAVITY) {
            putBoolean("active", active)
            putInt("radius", radius)
        }
    }
    override fun getUpdatePacket() = updatePacketIfChanged()
}

/** Protection follows the bubble's radius, including its contraction after power is lost. */
fun isRadiationShielded(level: Level, pos: BlockPos): Boolean = AreaEffects.at(level).any {
    it.kind == AreaKind.RADIATION && it.contains(Vec3.atCenterOf(pos))
}

internal object AreaEffects {
    private data class SuspendedGravity(val dimension: ResourceKey<Level>, val modifier: AttributeModifier)
    private val machines = WeakHashMap<Level, MutableSet<AreaBlockEntity>>()
    private val suspendedGravity = WeakHashMap<LivingEntity, SuspendedGravity>()
    private val gravityId = BisquitSpace.id("gravitation_module")
    private val celestialId = BisquitSpace.id("celestial_gravity")
    fun at(level: Level) = machines[level].orEmpty().filter {
        !it.isRemoved && level.hasChunkAt(it.blockPos) && if (it.kind == AreaKind.GRAVITY)
            it.active && !it.disabled && !it.redstoneOff && it.energy.stored > 0 else it.bubbleSize > 0f
    }
    fun add(machine: AreaBlockEntity) { machine.level?.let { machines.getOrPut(it) { mutableSetOf() }.add(machine) } }
    fun remove(machine: AreaBlockEntity) { machines[machine.level]?.remove(machine) }
    fun unload(event: LevelEvent.Unload) {
        machines.remove(event.level)
        suspendedGravity.keys.removeIf { it.level() === event.level }
    }

    fun beforeEntityTick(event: EntityTickEvent.Pre) {
        val entity = event.entity as? LivingEntity ?: return
        if (!entity.level().isClientSide) gravity(entity)
    }

    fun entityTick(event: EntityTickEvent.Post) {
        val entity = event.entity
        if (entity.level().isClientSide) return
        val meteor = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type) == BisquitSpace.id("meteor") ||
            entity is FallingBlockEntity && BuiltInRegistries.BLOCK.getKey(entity.blockState.block) == BisquitSpace.id("fallen_meteor")
        if (meteor) at(entity.level()).firstOrNull { it.kind == AreaKind.SHIELD && it.intercept(entity) }
    }

    /** A zero celestial multiplier is suspended and restored so this independent modifier can add acceleration. */
    fun gravity(entity: LivingEntity) {
        val attribute = entity.getAttribute(Attributes.GRAVITY) ?: return
        attribute.removeModifier(gravityId)
        suspendedGravity.remove(entity)?.let { suspended ->
            if (suspended.dimension == entity.level().dimension()) attribute.addOrUpdateTransientModifier(suspended.modifier)
        }
        if (entity.level().celestialBody == null || entity.level().dimension() == Level.OVERWORLD) return
        if (entity is AntiGravity || entity is Player && (entity.abilities.flying ||
                (entity.getItemBySlot(EquipmentSlot.FEET).item as? GravityArmor)?.gravityOverrideIfLow(entity)?.let { it > 0 } == true)) return
        val modules = at(entity.level()).filter { it.kind == AreaKind.GRAVITY && it.contains(entity.position()) }
        if (modules.isEmpty()) return
        val scale = gravityScale(entity.level())
        val gravity = modules.sumOf { (it.strength - 0.08 * (1 - scale)) / 0.08 }
        val acceleration = gravity / (if (entity is Player) 300 else 200)
        val target = attribute.value + acceleration
        attribute.getModifier(celestialId)?.takeIf {
            it.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL && it.amount() == -1.0
        }?.let { modifier ->
            suspendedGravity[entity] = SuspendedGravity(entity.level().dimension(), modifier)
            attribute.removeModifier(celestialId)
        }
        val modifiers = attribute.modifiers
        val total = modifiers.filter { it.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL }.fold(1.0) { n, m -> n * (1 + m.amount()) }
        val base = 1 + modifiers.filter { it.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE }.sumOf { it.amount() }
        if (total * base != 0.0) {
            attribute.addOrUpdateTransientModifier(AttributeModifier(gravityId, (target - attribute.value) / (total * base),
                AttributeModifier.Operation.ADD_VALUE))
        }
        entity.fallDistance = (entity.fallDistance - gravity.toFloat() * 10).coerceAtLeast(0f)
    }
}
