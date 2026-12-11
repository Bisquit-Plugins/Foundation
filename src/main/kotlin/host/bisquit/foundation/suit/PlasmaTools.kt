package host.bisquit.foundation.suit

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ToolMaterial
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.item.component.Weapon
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.VegetationBlock
import net.minecraft.world.level.block.VineBlock
import net.minecraft.world.level.block.state.BlockState
import java.util.Locale
import java.util.function.Consumer

internal fun plasmaHeat(stack: ItemStack) = data(stack).getFloatOr("plasma_heat", 0f)

private fun heat(stack: ItemStack, amount: Float, max: Float) {
    if (plasmaHeat(stack) < max) update(stack) { it.putFloat("plasma_heat", it.getFloatOr("plasma_heat", 0f) + amount) }
}

private fun wear(stack: ItemStack, amount: Int) {
    stack.damageValue = minOf(stack.maxDamage, stack.damageValue + amount)
}

internal fun tickPlasma(stack: ItemStack, entity: Entity) {
    if (entity !is Player) return
    if (entity.tickCount % 20 == 0) update(stack) { it.putFloat("plasma_heat", (it.getFloatOr("plasma_heat", 0f) - 0.2f).coerceAtLeast(0f)) }
    if (stack.damageValue < stack.maxDamage - 10) return
    val cell = entity.inventory.nonEquipmentItems.firstOrNull { it.`is`(item("filled_plasma_cell")) } ?: return
    cell.shrink(1)
    give(entity, stack("empty_plasma_cell"))
    stack.damageValue = 0
}

private val PLASMA = ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1500, 8f, 8f, 1, TagKey.create(Registries.ITEM, Foundation.id("plasma_tool_materials")))

/**
 * A plasma tool: it heats with use and stops working at [maxHeat], wears instead of breaking, and refills its charge
 * from a filled plasma cell in the holder's inventory. Not enchantable.
 */
sealed class PlasmaToolItem(properties: Properties, val maxHeat: Float) : Item(properties) {
    override fun supportsEnchantment(stack: ItemStack, enchantment: Holder<Enchantment>) = false

    override fun inventoryTick(stack: ItemStack, level: ServerLevel, owner: Entity, slot: EquipmentSlot?) = tickPlasma(stack, owner)

    protected fun broken(stack: ItemStack) = stack.damageValue >= stack.maxDamage

    override fun getDestroySpeed(stack: ItemStack, state: BlockState) =
        if (broken(stack) || plasmaHeat(stack) >= maxHeat) 0f else super.getDestroySpeed(stack, state)

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(suitText("plasma_tools.desc"))
        tooltip.accept(suitText("status.heat.name").append(": ${String.format(Locale.ROOT, "%.1f", plasmaHeat(stack))}"))
    }

    protected fun hit(stack: ItemStack, heat: Float, wear: Int) {
        if (broken(stack)) return
        heat(stack, heat, maxHeat)
        wear(stack, wear)
    }

    protected fun mined(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, heat: Float, wear: Int) {
        if (!level.isClientSide && state.getDestroySpeed(level, pos) != 0f) {
            heat(stack, heat, maxHeat)
            wear(stack, wear)
        }
    }
}

class PlasmaSwordItem : PlasmaToolItem(Properties().sword(PLASMA, 3f, -2.4f).component(DataComponents.WEAPON, Weapon(0)), 20f) {
    override fun postHurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity) = hit(stack, 0.5f, 1)
    override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, miner: LivingEntity): Boolean {
        if (stack.damageValue >= stack.maxDamage - 1) return false
        mined(stack, level, state, pos, 1.5f, 2)
        return true
    }
}

class PlasmaAxeItem : PlasmaToolItem(Properties().axe(PLASMA, 0f, -3f).component(DataComponents.WEAPON, Weapon(0, Weapon.AXE_DISABLES_BLOCKING_FOR_SECONDS)),
    50f) {
    override fun postHurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity) = hit(stack, 0.5f, 2)
    override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, miner: LivingEntity): Boolean {
        mined(stack, level, state, pos, 0.5f, 1)
        return true
    }
    override fun getDestroySpeed(stack: ItemStack, state: BlockState): Float = when {
        broken(stack) || plasmaHeat(stack) >= maxHeat -> 0f
        state.sounds.orElse(null) in woodSounds || state.block is VegetationBlock || state.block is VineBlock -> 30f
        else -> super.getDestroySpeed(stack, state)
    }

    private companion object {
        val woodSounds = listOf(BlockSoundSets.WOOD, BlockSoundSets.NETHER_WOOD, BlockSoundSets.CHERRY_WOOD, BlockSoundSets.BAMBOO_WOOD)
    }
}

class PlasmaPickaxeItem : PlasmaToolItem(Properties().pickaxe(PLASMA, 1f, -2.8f).component(DataComponents.WEAPON, Weapon(0)), 20f) {
    override fun postHurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity) = hit(stack, 1.5f, 2)
    override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, miner: LivingEntity): Boolean {
        mined(stack, level, state, pos, 0.5f, 1)
        return true
    }
}
