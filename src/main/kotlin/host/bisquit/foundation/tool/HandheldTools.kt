package host.bisquit.foundation.tool

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.SlimelingEggBlock
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.utility.TelemetryBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.AxeItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.PickaxeItem
import net.minecraft.world.item.SwordItem
import net.minecraft.world.item.Tier
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.BambooStalkBlock
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.GrowingPlantBlock
import net.minecraft.world.level.block.SugarCaneBlock
import net.minecraft.world.level.block.VineBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.DirectionProperty
import net.neoforged.neoforge.event.level.BlockDropsEvent
import java.util.UUID

class SensorGlassesItem(material: Holder<ArmorMaterial>, properties: Properties) : ArmorItem(material, Type.HELMET, properties) {
    override fun isEnchantable(stack: ItemStack) = false
    override fun getArmorTexture(stack: ItemStack, entity: Entity, slot: EquipmentSlot, layer: ArmorMaterial.Layer, innerModel: Boolean) = TEXTURE

    private companion object {
        val TEXTURE = Foundation.id("textures/model/armor/sensor_1.png")
    }
}

class VolcanicPickaxeItem(tier: Tier, properties: Properties) : PickaxeItem(tier, properties) {
    private val harvesting = mutableSetOf<UUID>()

    override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, entity: LivingEntity): Boolean {
        val result = super.mineBlock(stack, level, state, pos, entity)
        val player = entity as? ServerPlayer ?: return result
        if (!harvesting.add(player.uuid)) return result
        try {
            val facing = when {
                player.xRot < -45f -> Direction.UP
                player.xRot > 45f -> Direction.DOWN
                else -> player.direction
            }
            for (adjacent in pattern(pos, facing)) {
                if (stack.isEmpty) break
                val adjacentState = level.getBlockState(adjacent)
                if (!adjacentState.isAir && adjacentState.getDestroySpeed(level, adjacent) >= 0f) player.gameMode.destroyBlock(adjacent)
            }
        } finally {
            harvesting.remove(player.uuid)
        }
        return result
    }

    companion object {
        fun pattern(pos: BlockPos, facing: Direction) = (-1..1).flatMap { i ->
            (-1..1).filter { j -> i != 0 || j != 0 }.map { j ->
                when (facing.axis) {
                    Direction.Axis.Y -> pos.offset(i, 0, j)
                    Direction.Axis.X -> pos.offset(0, i, j)
                    Direction.Axis.Z -> pos.offset(i, j, 0)
                }
            }
        }
    }
}

class DeshPickaxeItem(tier: Tier, properties: Properties, val sticky: Boolean = false) : PickaxeItem(tier, properties)

/** Collecting a slimeling egg with Silk Touch coats a plain desh pickaxe in slime, preserving its components. */
internal fun coatDeshPickaxe(event: BlockDropsEvent) {
    if (event.state.block !is SlimelingEggBlock) return
    val pickaxe = event.tool.item as? DeshPickaxeItem ?: return
    if (pickaxe.sticky) return
    val silkTouch = event.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH)
    if (event.tool.getEnchantmentLevel(silkTouch) == 0) return
    val player = event.breaker as? ServerPlayer ?: return
    if (player.mainHandItem.item !== pickaxe) return
    val sticky = BuiltInRegistries.ITEM.get(Foundation.id("sticky_desh_pickaxe"))
    player.setItemSlot(EquipmentSlot.MAINHAND, player.mainHandItem.transmuteCopy(sticky))
}

class TitaniumSwordItem(tier: Tier, properties: Properties) : SwordItem(tier, properties) {
    override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, entity: LivingEntity): Boolean {
        val hardness = state.getDestroySpeed(level, pos)
        if (!level.isClientSide && hardness > 0f) stack.hurtAndBreak(if (hardness > 0.2001f) 2 else 1, entity, EquipmentSlot.MAINHAND)
        return true
    }
}

class TitaniumAxeItem(private val material: Tier, properties: Properties) : AxeItem(material, properties) {
    override fun getDestroySpeed(stack: ItemStack, state: BlockState): Float = when (state.block) {
        is BushBlock,
        is VineBlock,
        is GrowingPlantBlock,
        is SugarCaneBlock,
        is BambooStalkBlock -> material.speed
        else -> super.getDestroySpeed(stack, state)
    }
}

class StandardWrenchItem(properties: Properties) : Item(properties) {
    override fun doesSneakBypassUse(stack: ItemStack, level: LevelReader, pos: BlockPos, player: Player) = true

    override fun onItemUseFirst(stack: ItemStack, context: UseOnContext): InteractionResult {
        val player = context.player ?: return InteractionResult.PASS
        if (context.level.isClientSide || player.isShiftKeyDown) return InteractionResult.PASS
        val state = context.level.getBlockState(context.clickedPos)
        if (state.block is MachineBlock || state.block is TelemetryBlock) return InteractionResult.PASS
        val rotated = rotate(state) ?: return InteractionResult.PASS
        context.level.setBlockAndUpdate(context.clickedPos, rotated)
        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.hand))
        return InteractionResult.SUCCESS
    }

    companion object {
        fun rotate(state: BlockState): BlockState? {
            val facing = state.properties.filterIsInstance<DirectionProperty>().firstOrNull { it.name == "facing" } ?: return null
            val values = facing.possibleValues.toList()
            val current = state.getValue(facing)
            val next = if (values.size == 4 && Direction.UP !in values && Direction.DOWN !in values) current.clockWise
                else values[(values.indexOf(current) + 1) % values.size]
            return state.setValue(facing, next)
        }
    }
}
