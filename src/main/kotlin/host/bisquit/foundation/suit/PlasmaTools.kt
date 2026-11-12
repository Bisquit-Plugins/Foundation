package host.bisquit.foundation.suit

import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.*
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.VineBlock
import net.minecraft.world.level.block.state.BlockState
import java.util.Locale

internal fun plasmaHeat(stack: ItemStack) = data(stack).getFloat("plasma_heat")

private fun heat(stack: ItemStack, amount: Float, max: Float) {
    if (plasmaHeat(stack) < max) update(stack) { it.putFloat("plasma_heat", it.getFloat("plasma_heat") + amount) }
}

private fun wear(stack: ItemStack, amount: Int) {
    stack.damageValue = minOf(stack.maxDamage, stack.damageValue + amount)
}

internal fun tickPlasma(stack: ItemStack, level: Level, entity: Entity) {
    if (level.isClientSide || entity !is Player) return
    if (entity.tickCount % 20 == 0) update(stack) { it.putFloat("plasma_heat", (it.getFloat("plasma_heat") - 0.2f).coerceAtLeast(0f)) }
    if (stack.damageValue < stack.maxDamage - 10) return
    val cell = entity.inventory.items.firstOrNull { it.`is`(item("filled_plasma_cell")) } ?: return
    cell.shrink(1)
    give(entity, stack("empty_plasma_cell"))
    stack.damageValue = 0
}

private fun plasmaTooltip(stack: ItemStack, tooltip: MutableList<Component>) {
    tooltip += suitText("plasma_tools.desc")
    tooltip += suitText("status.heat.name").append(": ${String.format(Locale.ROOT, "%.1f", plasmaHeat(stack))}")
}

class PlasmaSwordItem(tier: Tier, properties: Properties) : SwordItem(tier, properties) {
    override fun inventoryTick(stack: ItemStack, level: Level, entity: Entity, slot: Int, selected: Boolean) = tickPlasma(stack, level, entity)
    override fun hurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity): Boolean {
        if (stack.damageValue >= stack.maxDamage) return false
        heat(stack, 0.5f, 20f)
        return true
    }
    override fun postHurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity) = wear(stack, 1)
    override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, miner: LivingEntity): Boolean {
        if (stack.damageValue >= stack.maxDamage - 1) return false
        if (!level.isClientSide && state.getDestroySpeed(level, pos) != 0f) { heat(stack, 1.5f, 20f); wear(stack, 2) }
        return true
    }
    override fun getDestroySpeed(stack: ItemStack,
        state: BlockState) = if (stack.damageValue >= stack.maxDamage || plasmaHeat(stack) >= 20f) 0f else super.getDestroySpeed(stack, state)
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) = plasmaTooltip(stack, tooltip)
}

class PlasmaAxeItem(tier: Tier, properties: Properties) : AxeItem(tier, properties) {
    override fun inventoryTick(stack: ItemStack, level: Level, entity: Entity, slot: Int, selected: Boolean) = tickPlasma(stack, level, entity)
    override fun hurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity): Boolean {
        if (stack.damageValue >= stack.maxDamage) return false
        heat(stack, 0.5f, 50f)
        return true
    }
    override fun postHurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity) = wear(stack, 2)
    override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, miner: LivingEntity): Boolean {
        if (!level.isClientSide && state.getDestroySpeed(level, pos) != 0f) { heat(stack, 0.5f, 50f); wear(stack, 1) }
        return true
    }
    override fun getDestroySpeed(stack: ItemStack, state: BlockState): Float = when {
        stack.damageValue >= stack.maxDamage || plasmaHeat(stack) >= 50f -> 0f
        state.soundType in listOf(SoundType.WOOD, SoundType.NETHER_WOOD, SoundType.CHERRY_WOOD,
            SoundType.BAMBOO_WOOD) || state.block is BushBlock || state.block is VineBlock -> 30f
        else -> super.getDestroySpeed(stack, state)
    }
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) = plasmaTooltip(stack, tooltip)
}

class PlasmaPickaxeItem(tier: Tier, properties: Properties) : PickaxeItem(tier, properties) {
    override fun inventoryTick(stack: ItemStack, level: Level, entity: Entity, slot: Int, selected: Boolean) = tickPlasma(stack, level, entity)
    override fun hurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity): Boolean {
        if (stack.damageValue >= stack.maxDamage) return false
        heat(stack, 1.5f, 20f)
        return true
    }
    override fun postHurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity) = wear(stack, 2)
    override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, miner: LivingEntity): Boolean {
        if (!level.isClientSide && state.getDestroySpeed(level, pos) != 0f) { heat(stack, 0.5f, 20f); wear(stack, 1) }
        return true
    }
    override fun getDestroySpeed(stack: ItemStack,
        state: BlockState) = if (stack.damageValue >= stack.maxDamage || plasmaHeat(stack) >= 20f) 0f else super.getDestroySpeed(stack, state)
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) = plasmaTooltip(stack, tooltip)
}
