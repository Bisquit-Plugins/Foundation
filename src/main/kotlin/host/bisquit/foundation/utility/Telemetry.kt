package host.bisquit.foundation.utility

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.GearSlotChangedEvent
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.rocket.RocketEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.UUIDUtil
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import java.util.UUID
import kotlin.jvm.optionals.getOrNull

class TelemetryBlock(properties: Properties) : UtilityBlock(properties, UtilityRegistries.TELEMETRY) {
    init { registerDefaultState(stateDefinition.any().setValue(FacingBlock.FACING, Direction.NORTH)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(FacingBlock.FACING) }
    override fun getStateForPlacement(context: BlockPlaceContext) = defaultBlockState().setValue(FacingBlock.FACING, context.horizontalDirection.opposite)
    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult {
        if (MachineBlock.isWrench(stack)) {
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, state.setValue(FacingBlock.FACING, Rotation.CLOCKWISE_90.rotate(state.getValue(FacingBlock.FACING))))
            }
            return InteractionResult.SUCCESS
        }
        if (!isModule(stack)) return InteractionResult.TRY_WITH_EMPTY_HAND
        if (!level.isClientSide) {
            val data = stack.get(DataComponents.CUSTOM_DATA)?.copyTag() ?: CompoundTag()
            val linked = data.read("TelemetryEntity", UUIDUtil.CODEC).getOrNull()
            if (linked != null) (level.getBlockEntity(pos) as? TelemetryBlockEntity)?.link(linked)
            player.sendSystemMessage(telemetryMessage(if (linked != null) "succeed" else "fail"))
            data.putLong("TelemetryPosition", pos.asLong())
            data.putString("TelemetryDimension", level.dimension().identifier().toString())
            CustomData.set(DataComponents.CUSTOM_DATA, stack, data)
        }
        return InteractionResult.SUCCESS
    }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (player is ServerPlayer) {
            val wearing = PlayerGear.inventory(player)[GearSlot.FREQUENCY_MODULE]
            val data = wearing.get(DataComponents.CUSTOM_DATA)?.copyTag()
            if (data?.contains("TelemetryDimension") != true) player.sendSystemMessage(telemetryMessage(if (
                wearing.isEmpty) "fail_no_frequency_module" else "fail_wearing_it"))
        }
        return InteractionResult.SUCCESS
    }
}

/** A persisted entity link and its last sample. Missing or unloaded entities are retried without loading chunks. */
class TelemetryBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.TELEMETRY.get(), pos, state) {
    var linkedId: UUID? = null
        private set
    var data = TelemetryData(unitPresent = true)
        private set
    private var ticks = 0
    private var pulse = 400
    private var lastHurt = 0

    fun link(entity: Entity) = link(entity.uuid)
    fun link(id: UUID?) {
        linkedId = id
        pulse = 400
        lastHurt = 0
        sample()
        setChanged()
    }

    override fun tick() {
        if (level?.isClientSide != false || ++ticks % 2 != 0) return
        val previous = data
        val previousPulse = pulse
        sample()
        if (data != previous || pulse != previousPulse) setChanged()
    }

    fun sample() {
        val level = level as? ServerLevel ?: return
        val id = linkedId ?: run { data = TelemetryData(unitPresent = true); return }
        val entity = level.getEntityInAnyDimension(id)
        if (entity == null || !entity.isAlive) { data = TelemetryData(unitPresent = true); return }
        val motion = entity.deltaMovement
        val corrected = if (entity is LivingEntity) motion.add(0.0, 0.078, 0.0) else motion
        val speed = (corrected.length() * 2000).toInt()
        var health = -1f
        var maxHealth = -1f
        var hurt = -1
        if (entity is LivingEntity) {
            health = entity.health
            maxHealth = entity.maxHealth
            hurt = entity.hurtTime
            pulse--
            if (hurt > lastHurt) pulse += 100
            lastHurt = hurt
            val effort = if (entity.isPassenger) speed / 4 else speed
            if (!entity.isPassenger && effort > 1) pulse += 2
            pulse = (pulse + maxOf(effort - pulse, 0) / 4).coerceIn(400, 2000)
        }
        val player = entity as? ServerPlayer
        val tanks = player?.let { p -> listOf(GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK).map { PlayerGear.inventory(p)[it] } }
        val rocket = entity as? RocketEntity
        data = TelemetryData((if (player != null) entity.name else entity.type.description).string, entity.position(), motion.length(), health, maxHealth,
            hurt, if (health >= 0) pulse / 10 else -1,
            player?.foodData?.foodLevel?.times(5) ?: -1,
            tanks?.get(0)?.let { if (it.isEmpty) 0 else it.maxDamage - it.damageValue } ?: -1,
            tanks?.get(1)?.let { if (it.isEmpty) 0 else it.maxDamage - it.damageValue } ?: -1,
            rocket?.fuelPercent ?: -1, rocket?.countdown ?: -1, unitPresent = true)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.storeNullable("Entity", UUIDUtil.CODEC, linkedId)
        output.putInt("Pulse", pulse)
        output.store("Data", CompoundTag.CODEC, data.save())
    }
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        linkedId = input.read("Entity", UUIDUtil.CODEC).getOrNull()
        pulse = input.getIntOr("Pulse", 400)
        data = TelemetryData.load(input.read("Data", CompoundTag.CODEC).orElseGet(::CompoundTag))
    }
}

data class TelemetryData(
    val name: String = "", val position: Vec3 = Vec3.ZERO, val speed: Double = 0.0, val health: Float = -1f, val maxHealth: Float = -1f,
    val hurtTime: Int = -1, val pulse: Int = -1, val food: Int = -1, val oxygenLeft: Int = -1, val oxygenRight: Int = -1, val fuel: Int = -1,
        val countdown: Int = -1,
    val unitPresent: Boolean = false,
) {
    val healthPercent get() = if (maxHealth > 0) (health * 100 / maxHealth).toInt() else -1
    val oxygenPacked get() = if (oxygenLeft >= 0) oxygenLeft * 4096 + oxygenRight else -1

    fun save() = CompoundTag().apply {
        putString("Name", name); putDouble("X", position.x); putDouble("Y", position.y); putDouble("Z", position.z); putDouble("Speed", speed)
        putFloat("Health", health); putFloat("MaxHealth", maxHealth); putInt("Hurt", hurtTime); putInt("Pulse", pulse); putInt("Food", food)
        putInt("OxygenLeft", oxygenLeft); putInt("OxygenRight", oxygenRight); putInt("Fuel", fuel); putInt("Countdown", countdown)
        putBoolean("UnitPresent", unitPresent)
    }
    companion object {
        fun load(tag: CompoundTag) = if (!tag.contains("Name")) TelemetryData() else TelemetryData(tag.getStringOr("Name", ""),
            Vec3(tag.getDoubleOr("X", 0.0), tag.getDoubleOr("Y", 0.0), tag.getDoubleOr("Z", 0.0)), tag.getDoubleOr("Speed", 0.0),
            tag.getFloatOr("Health", -1f), tag.getFloatOr("MaxHealth", -1f), tag.getIntOr("Hurt", -1), tag.getIntOr("Pulse", -1),
            tag.getIntOr("Food", -1), tag.getIntOr("OxygenLeft", -1), tag.getIntOr("OxygenRight", -1), tag.getIntOr("Fuel", -1),
            tag.getIntOr("Countdown", -1), tag.getBooleanOr("UnitPresent", false))
    }
}

internal fun isModule(stack: ItemStack) = BuiltInRegistries.ITEM.getKey(stack.item) == Foundation.id("frequency_module")
private fun telemetryMessage(key: String) = Component.translatable("gui.foundation.telemetry.$key")

internal object TelemetryLinks {
    fun onEntityClick(event: PlayerInteractEvent.EntityInteract) {
        val stack = event.itemStack
        if (!isModule(stack)) return
        if (!event.level.isClientSide) CustomData.update(DataComponents.CUSTOM_DATA, stack) { it.store("TelemetryEntity", UUIDUtil.CODEC, event.target.uuid) }
        event.isCanceled = true
        event.cancellationResult = InteractionResult.SUCCESS
    }

    fun onGearChanged(event: GearSlotChangedEvent) {
        if (event.slot != GearSlot.FREQUENCY_MODULE) return
        val player = event.player as? ServerPlayer ?: return
        linked(event.previous, player)?.let { if (it.linkedId == player.uuid) it.link(null) }
        linked(event.current, player)?.link(player)
    }

    private fun linked(stack: ItemStack, player: ServerPlayer): TelemetryBlockEntity? {
        val data = stack.get(DataComponents.CUSTOM_DATA)?.copyTag() ?: return null
        if (!data.contains("TelemetryDimension")) return null
        val dimension = data.getString("TelemetryDimension").getOrNull()?.let(Identifier::tryParse) ?: return null
        val level = player.level().server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension)) ?: return null
        val pos = BlockPos.of(data.getLongOr("TelemetryPosition", 0L))
        return if (level.hasChunkAt(pos)) level.getBlockEntity(pos) as? TelemetryBlockEntity else null
    }
}
